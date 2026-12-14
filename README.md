# Stop Tabac

Appli personnelle de suivi d'arrêt du tabac, de la cigarette électronique ou du cannabis :
compteur de temps sans consommer, économies réalisées, étapes santé, jeux de 5 minutes contre les envies,
numéros d'aide (Tabac info service, Drogues info service) et « Mon histoire ».

Toutes les données restent sur le téléphone. Rien n'est envoyé sur Internet.

Nouveautés de chaque version : voir [CHANGELOG.md](CHANGELOG.md).

## Installer sur iPhone (appli web)

1. Ouvre l'adresse GitHub Pages de ce dépôt dans **Safari** (Réglages du dépôt → Pages).
2. Touche le bouton **Partager** (carré avec une flèche vers le haut).
3. Choisis **Sur l'écran d'accueil**, puis **Ajouter**.
4. Lance « Stop Tabac » depuis l'icône : elle s'ouvre en plein écran et marche hors ligne.

## Installer sur Android

Télécharge [StopTabac.apk](StopTabac.apk) (même adresse que l'appli web, suivie de `StopTabac.apk`), ouvre-le,
autorise l'installation depuis cette source, puis touche **Installer**.
(Android 5.0 ou plus récent.)

## Contenu du dépôt

- `index.html` : toute l'appli (une seule page, sans dépendance).
- `manifest.webmanifest`, `sw.js`, icônes : pour l'installation sur l'écran d'accueil et le mode hors ligne.
- `android/` : la coquille Android (une WebView qui affiche `index.html`) et `build.sh` pour fabriquer l'APK
  (Ubuntu : `apt install aapt zipalign apksigner dalvik-exchange android-sdk-platform-23`).
- `StopTabac.apk` : la dernière version Android.

## Mises à jour

Après une modification de `index.html` :
1. augmente le numéro `app-build` en haut de `index.html` (format AAAAMMJJNN) ;
2. change `VERSION` dans `sw.js` ;
3. ajoute la version et ses nouveautés en haut de `CHANGELOG.md`.

L'iPhone (appli web) et l'APK Android téléchargent alors la nouvelle page tout seuls, environ toutes les 3 heures,
et l'affichent au retour suivant dans l'appli. Les données enregistrées sont conservées.
Seule une modification de la partie Android (`android/`) demande d'installer un nouvel APK.
