package fr.stoptabac.app;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.WebBackForwardList;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.LinearLayout;
import android.widget.TextView;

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
    private WebView web;
    private TextView backBar;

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
                backBar.setVisibility(url != null && url.startsWith("file:") ? View.GONE : View.VISIBLE);
            }
        });
        root.addView(web, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);

        if (savedInstanceState != null) {
            web.restoreState(savedInstanceState);
        } else {
            web.loadUrl(HOME);
        }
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
