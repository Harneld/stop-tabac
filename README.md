# Stop Tabac

Appli personnelle de suivi d'arrêt du tabac, de la cigarette électronique ou du cannabis :
compteur de temps sans consommer, économies réalisées, étapes santé, jeux de 5 minutes contre les envies,
numéros d'aide (Tabac info service, Drogues info service) et « Mon histoire ».

Toutes les données restent sur le téléphone. Rien n'est envoyé sur Internet.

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

Après une modification de `index.html`, change `VERSION` dans `sw.js` pour que les téléphones récupèrent la mise à jour.
