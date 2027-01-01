# StandBy pour Android

Le mode StandBy d'Apple, sur Android. Pose le téléphone à l'horizontale sur son chargeur, verrouillé :
il devient horloge, cadre photo ou tableau de bord. Pensé pour le Galaxy S26 (One UI 9, Android 17) ; fonctionne dès Android 14.

| | |
|---|---|
| ![Widgets](docs/screenshots/widgets.png) | ![Mode nuit](docs/screenshots/night.png) |
| ![Horloge numérique](docs/screenshots/clock-digital.png) | ![Horloge analogique](docs/screenshots/clock-analog.png) |
| ![Solaire](docs/screenshots/clock-solar.png) | ![Float](docs/screenshots/clock-float.png) |
| ![Monde](docs/screenshots/clock-world.png) | ![Photos](docs/screenshots/photo.png) |
| ![Météo](docs/screenshots/weather.png) | ![Réglages](docs/screenshots/settings.png) |
| ![Couleur personnalisée](docs/screenshots/settings-color.png) | |
| ![Batterie et musique](docs/screenshots/widgets-battery-media.png) | ![Alarme et agenda](docs/screenshots/widgets-alarm-agenda.png) |

## Utilisation

- **Avant de s'afficher**, StandBy prévient par une notification silencieuse : « Afficher » l'ouvre tout de suite,
  « Dans 10 min » le repousse. Sans réponse, il s'ouvre au bout de 10 secondes.
- **Tout défile seul** toutes les 30 secondes : widgets, météo, photos, horloge. Toucher l'écran met en pause une minute.
- **La luminosité tombe au minimum** au bout de 10 secondes. Toucher l'écran la rétablit un instant, sauf en mode nuit.
- **Glisser à gauche ou à droite** : widgets, météo, photos, horloges.
- **Google Home** : choisis un widget Google Home dans les réglages. Sa page s'ouvre d'elle-même après l'alarme du matin
  (entre 4 h et midi), qu'elle soit répétée ou arrêtée, et y reste jusqu'à ce que tu glisses ailleurs, deux heures au plus.
- **Glisser en haut ou en bas** : changer de widget (chaque pile est indépendante) ou de style d'horloge.
- **Appui long sur une horloge** : changer de couleur. Les réglages permettent aussi de composer la sienne ou d'en tirer une au hasard.
- **Notification** : toucher une fois pour lire, une deuxième fois pour fermer. Téléphone verrouillé, seul le nom de l'appli s'affiche.
- **Dans le noir** : tout passe en rouge et la luminosité baisse.

StandBy se ferme quand on débranche ou redresse le téléphone. Si tu le quittes toi-même, il ne revient qu'après
avoir débranché, redressé ou déverrouillé le téléphone.

## Installation sur le Galaxy S26

1. Désactive le **Blocage auto** : Paramètres › Sécurité et confidentialité › Blocage auto.
2. Installe l'APK, ouvre StandBy et active **Affichage automatique**.
3. Accorde **Afficher par-dessus les autres applis** et **Batterie sans restriction**.
4. Si Android refuse un accès (« paramètre restreint ») : Infos de l'appli › ⋮ › **Autoriser les paramètres restreints**.

La météo, l'agenda, les notifications et la musique sont facultatifs. Seule la météo utilise Internet : une fois autorisée,
elle envoie ta position arrondie à environ 10 km à [Open-Meteo](https://open-meteo.com/) (données CC BY 4.0). Rien d'autre ne quitte le téléphone.

## Développement

```bash
./gradlew :app:assembleRelease        # APK
./gradlew test verifyRoborazziDebug   # tests et comparaison des captures
./gradlew recordRoborazziDebug        # met à jour docs/screenshots
./gradlew :core:pitest                # tests de mutation
```

### Publier une version

Publier une release GitHub `vX.Y.Z` lance les tests, compile l'APK signé et l'attache à la release.
À faire une seule fois, pour créer la clé de signature et la confier à GitHub :

```bash
keytool -genkeypair -storetype PKCS12 -keystore standby.p12 -alias standby -keyalg RSA -keysize 4096 -validity 10000 -dname "CN=StandBy"
base64 < standby.p12 | gh secret set KEYSTORE_BASE64 --repo tholeb/android-stand-by
gh secret set KEYSTORE_PASSWORD --repo tholeb/android-stand-by
```

Garde `standby.p12` et son mot de passe en lieu sûr : sans eux, impossible de mettre à jour l'appli sans la désinstaller.

`core` contient les règles, en Kotlin pur ; `app` contient Android et Compose.

| Terme | Sens |
|---|---|
| Session | Ce que le téléphone perçoit (charge, orientation, usage) et la phase qui en découle |
| Phase | `Waiting` (en attente), `Announced` (annoncé), `Snoozed` (repoussé de 10 min), `Shown` (affiché), `Dismissed` (quitté par l'utilisateur) |
| Watcher | Service qui alimente la session et ouvre StandBy |
| In use | Écran allumé et déverrouillé : StandBy n'interrompt jamais |
| Notice | Notification montrée en plein écran |
| Accent | Couleur choisie pour les horloges et widgets |

Police Nunito, licence [OFL](licenses/Nunito-OFL.txt).
