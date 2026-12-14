package fr.stoptabac.app;

import android.app.Activity;
import android.content.ClipData;
import android.content.ContentValues;
import android.content.SharedPreferences;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.util.Base64;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebBackForwardList;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebResourceResponse;
import android.webkit.WebViewClient;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Écran unique de l'appli : il affiche la page assets/index.html,
 * qui contient tout le suivi (compteur, économies, étapes santé).
 * Les données sont gardées sur le téléphone (stockage local de la page).
 *
 * Les sites de Tabac info service et Drogues info service (chat) s'ouvrent
 * dans l'appli, avec une barre « Retour à Stop Tabac » en haut.
 * Les numéros (tel:) ouvrent le composeur, les autres sites le navigateur.
 */
public class MainActivity extends Activity {
    private static final String HOME = "file:///android_asset/index.html";
    /** Dernière version publiée de l'appli (même page que la version iPhone). */
    private static final String UPDATE_URL = "https://harneld.github.io/stop-tabac/index.html";
    /** Délai minimum entre deux vérifications de mise à jour. */
    private static final long CHECK_EVERY = 3L * 60 * 60 * 1000;
    /** Une nouvelle version a été téléchargée pendant que l'appli tournait. */
    private volatile boolean pendingReload = false;
    private volatile boolean checking = false;
    private WebView web;
    private TextView backBar;
    /** Adresse de la page affichée : le partage d'image n'est permis que depuis la page de l'appli. */
    private volatile String currentUrl = "";

    /**
     * « Partager mon étape » : la page dessine l'image, puis l'envoie ici
     * pour ouvrir le menu de partage du téléphone ou l'enregistrer dans les photos.
     */
    private class Bridge {
        private boolean fromApp() {
            return currentUrl != null && currentUrl.startsWith("file:///android_asset/");
        }

        private byte[] decode(String b64) {
            byte[] png = Base64.decode(b64, Base64.DEFAULT);
            if (png.length < 8 || png.length > 8 * 1024 * 1024 || png[1] != 'P' || png[2] != 'N' || png[3] != 'G') return null;
            return png;
        }

        private String safeName(String name) {
            return name != null && name.matches("[a-z0-9-]{1,60}\\.png") ? name : "stop-tabac.png";
        }

        @JavascriptInterface
        public boolean canSave() {
            return Build.VERSION.SDK_INT >= 29;
        }

        @JavascriptInterface
        public boolean shareImage(String b64, String name) {
            if (!fromApp()) return false;
            try {
                byte[] png = decode(b64);
                if (png == null) return false;
                File dir = ShareProvider.dir(MainActivity.this);
                dir.mkdirs();
                File[] old = dir.listFiles();
                if (old != null) for (File o : old) o.delete();
                File f = new File(dir, safeName(name));
                FileOutputStream out = new FileOutputStream(f);
                out.write(png);
                out.close();
                Uri uri = Uri.parse("content://" + ShareProvider.AUTHORITY + "/" + f.getName());
                final Intent send = new Intent(Intent.ACTION_SEND);
                send.setType("image/png");
                send.putExtra(Intent.EXTRA_STREAM, uri);
                send.setClipData(ClipData.newRawUri("", uri));
                send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        try {
                            startActivity(Intent.createChooser(send, "Partager mon étape"));
                        } catch (Exception e) {
                            // aucune appli de partage
                        }
                    }
                });
                return true;
            } catch (Exception e) {
                return false;
            }
        }

        /** Enregistre l'image dans Photos > Pictures/Stop Tabac (Android 10 et plus, sans autorisation à demander). */
        @JavascriptInterface
        public boolean saveImage(String b64, String name) {
            if (!fromApp() || Build.VERSION.SDK_INT < 29) return false;
            try {
                byte[] png = decode(b64);
                if (png == null) return false;
                ContentValues v = new ContentValues();
                v.put(MediaStore.MediaColumns.DISPLAY_NAME, safeName(name));
                v.put(MediaStore.MediaColumns.MIME_TYPE, "image/png");
                v.put("relative_path", "Pictures/Stop Tabac");
                Uri uri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
                if (uri == null) return false;
                OutputStream out = getContentResolver().openOutputStream(uri);
                out.write(png);
                out.close();
                return true;
            } catch (Exception e) {
                return false;
            }
        }
    }

    private static boolean isInApp(String url) {
        Uri u = Uri.parse(url);
        String host = u.getHost();
        if (host == null) return false;
        host = host.toLowerCase();
        return host.endsWith("drogues-info-service.fr") || host.endsWith("tabac-info-service.fr");
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(Color.parseColor("#0f3d2e"));
        getWindow().setNavigationBarColor(Color.parseColor("#0b1f19"));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setFitsSystemWindows(true);
        root.setBackgroundColor(Color.parseColor("#0b1f19"));

        backBar = new TextView(this);
        backBar.setText("←  Retour à Stop Tabac");
        backBar.setTextColor(Color.parseColor("#06251a"));
        backBar.setBackgroundColor(Color.parseColor("#4fd18b"));
        backBar.setTextSize(17);
        backBar.setGravity(Gravity.CENTER_VERTICAL);
        int pad = (int) (14 * getResources().getDisplayMetrics().density);
        backBar.setPadding(pad, pad, pad, pad);
        backBar.setVisibility(View.GONE);
        backBar.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                goHome();
            }
        });
        root.addView(backBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        web = new WebView(this);
        web.setBackgroundColor(Color.parseColor("#0b1f19"));
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(true);
        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, true);
        web.setWebViewClient(new WebViewClient() {
            // Mise à jour automatique : si une version plus récente de la page a été téléchargée,
            // on la sert à la place de celle incluse dans l'APK, à la même adresse
            // (les données enregistrées restent donc les mêmes).
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, String url) {
                if (HOME.equals(url)) {
                    File f = updatedPage();
                    if (f != null) {
                        try {
                            return new WebResourceResponse("text/html", "utf-8", new FileInputStream(f));
                        } catch (Exception e) {
                            // fichier illisible : on garde la page de l'APK
                        }
                    }
                }
                return null;
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                if (url.startsWith("file:")) return false;
                if ((url.startsWith("https:") || url.startsWith("http:")) && isInApp(url)) return false;
                try {
                    Intent i = url.startsWith("tel:")
                            ? new Intent(Intent.ACTION_DIAL, Uri.parse(url))
                            : new Intent(Intent.ACTION_VIEW, Uri.parse(url));
                    startActivity(i);
                } catch (Exception e) {
                    // aucune appli pour ouvrir ce lien : on ignore
                }
                return true;
            }

            @Override
            public void onPageStarted(WebView view, String url, Bitmap favicon) {
                super.onPageStarted(view, url, favicon);
                currentUrl = url == null ? "" : url;
                backBar.setVisibility(url != null && url.startsWith("file:") ? View.GONE : View.VISIBLE);
            }
        });
        web.addJavascriptInterface(new Bridge(), "StopTabacAndroid");
        root.addView(web, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);

        if (savedInstanceState != null) {
            web.restoreState(savedInstanceState);
        } else {
            web.loadUrl(HOME);
        }
    }

    /**
     * Appelé à chaque fois que l'appli revient au premier plan (et pas seulement au premier lancement :
     * Android garde souvent l'appli en mémoire quand on la « ferme »).
     */
    @Override
    protected void onResume() {
        super.onResume();
        if (pendingReload && web != null) {
            String url = web.getUrl();
            if (url == null || url.startsWith("file:")) {
                pendingReload = false;
                web.reload();           // affiche la nouvelle version (les données sont conservées)
            }
        }
        checkForUpdate();
    }

    // ---------- Mise à jour automatique (au plus une fois par jour) ----------

    private File downloadedFile() {
        return new File(getFilesDir(), "index-maj.html");
    }

    /** Numéro de version écrit dans la page : <meta name="app-build" content="..."> */
    private static long buildOf(String html) {
        Matcher m = Pattern.compile("name=\"app-build\" content=\"(\\d+)\"").matcher(html);
        return m.find() ? Long.parseLong(m.group(1)) : 0;
    }

    private static String readAll(InputStream in) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        in.close();
        return out.toString("UTF-8");
    }

    private long bundledBuild() {
        try {
            return buildOf(readAll(getAssets().open("index.html")));
        } catch (Exception e) {
            return 0;
        }
    }

    /** La page téléchargée, seulement si elle est plus récente que celle de l'APK. */
    private File updatedPage() {
        File f = downloadedFile();
        if (!f.exists()) return null;
        SharedPreferences p = getSharedPreferences("maj", MODE_PRIVATE);
        return p.getLong("build", 0) > bundledBuild() ? f : null;
    }

    private void checkForUpdate() {
        final SharedPreferences p = getSharedPreferences("maj", MODE_PRIVATE);
        if (checking || System.currentTimeMillis() - p.getLong("lastCheck", 0) < CHECK_EVERY) return;
        checking = true;
        new Thread(new Runnable() {
            @Override
            public void run() {
                HttpURLConnection c = null;
                try {
                    c = (HttpURLConnection) new URL(UPDATE_URL).openConnection();
                    c.setConnectTimeout(10000);
                    c.setReadTimeout(15000);
                    c.setUseCaches(false);
                    if (c.getResponseCode() != 200) return;
                    String html = readAll(c.getInputStream());
                    p.edit().putLong("lastCheck", System.currentTimeMillis()).apply();
                    long build = buildOf(html);
                    // Vérifications : page complète de l'appli, et plus récente que ce qu'on a déjà.
                    if (html.length() < 10000 || !html.contains("Stop Tabac") || !html.contains("</html>")) return;
                    if (build <= Math.max(bundledBuild(), p.getLong("build", 0))) return;
                    File tmp = new File(getFilesDir(), "index-maj.tmp");
                    FileOutputStream out = new FileOutputStream(tmp);
                    out.write(html.getBytes("UTF-8"));
                    out.close();
                    if (tmp.renameTo(downloadedFile())) {
                        p.edit().putLong("build", build).apply();
                        pendingReload = true;   // affichée au prochain retour dans l'appli
                    }
                } catch (Exception e) {
                    // pas d'Internet ou serveur indisponible : on réessaiera plus tard
                } finally {
                    checking = false;
                    if (c != null) c.disconnect();
                }
            }
        }).start();
    }

    /** Revient à la page de l'appli (dernière page de l'appli dans l'historique). */
    private void goHome() {
        WebBackForwardList list = web.copyBackForwardList();
        int idx = list.getCurrentIndex();
        for (int i = idx; i >= 0; i--) {
            if (list.getItemAtIndex(i).getUrl().startsWith("file:")) {
                web.goBackOrForward(i - idx);
                return;
            }
        }
        web.loadUrl(HOME);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        web.saveState(outState);
    }

    @Override
    public void onBackPressed() {
        if (web.canGoBack()) {
            web.goBack();
        } else {
            super.onBackPressed();
        }
    }
}
