# 🚆⌚ Transit Watch

**Les prochains trains et bus, les retards, les horaires et les vibrations avant ton départ — pour la Belgique.**

Deux apps qui travaillent ensemble :

| 📱 App téléphone (Android) | ⌚ App montre (Wear OS) |
|---|---|
| Tu configures tes **gares**, tes **trajets A → B** et tes **arrêts de bus/tram** | Tes trajets arrivent automatiquement sur la montre |
| Départs en direct, retards, voies, suppressions | Compte à rebours en grand, retard en couleur, voie |
| Touche un départ → vibration X min avant | Touche un départ → la montre vibre X min avant |
| Réglage du délai de vibration (1 à 30 min) | Fonctionne aussi seule (wifi / LTE) |

## Ce que ça couvre

- **Trains SNCB** en temps réel (retards, changements de voie, trains supprimés) — via [iRail](https://api.irail.be)
- **Bus, trams et métros** : **TEC** (Wallonie), **De Lijn** (Flandre), **STIB** (Bruxelles) — via [Transitous](https://transitous.org), avec le temps réel quand l'opérateur le publie
- Aucune clé d'API ni compte nécessaire. Rafraîchissement toutes les 30 secondes.

## Installation

1. Va dans **[Releases](../../releases/latest)** et télécharge :
   - `TransitWatch-telephone.apk` → installe-le sur ton téléphone Android (autorise « sources inconnues »)
   - `TransitWatch-montre.apk` → installe-le sur ta montre Wear OS
2. Pour la montre : active le **mode développeur** + **débogage ADB par wifi** sur la montre, puis depuis un ordinateur :
   ```bash
   adb connect <ip-de-la-montre>:<port>
   adb install TransitWatch-montre.apk
   ```
   (ou utilise une app comme *Wear Installer* / *Easy Fire Tools* depuis ton téléphone)
3. Ouvre l'app sur le téléphone, ajoute tes trajets → ils apparaissent sur la montre.

> Les deux APK sont signés avec la même clé (`keystore/`) : c'est indispensable pour que le téléphone et la montre se parlent.

## Accès testeurs

Tant que l'app n'est pas sur les stores, elle est réservée aux personnes autorisées (même principe que Repère) :

- la personne installe l'app et tape **son nom** : l'app lui affiche un **code à 8 chiffres** ;
- elle donne ce code à l'équipe, qui le tape dans l'app de gestion : son app se **débloque toute seule** (1 à 2 minutes) ;
- les administrateurs peuvent aussi se connecter avec un code d'accès + un mot de passe ;
- la montre suit automatiquement le téléphone ;
- la liste des accès (`access.json`) est **chiffrée** : elle ne contient aucun nom, code ou mot de passe lisible, seulement des empreintes. Seuls les administrateurs peuvent l'afficher ;
- elle se gère avec l'**[app de gestion des accès](https://noa-wj.github.io/transit-watch/acces/)** (ajouter, couper, rouvrir, nouveau mot de passe, administrateurs).

## Utilisation

- **Gare** : tous les trains au départ (ex. *Charleroi-Central*)
- **Trajet A → B** : les prochaines liaisons avec heure d'arrivée, durée et correspondances (ex. *Farciennes → Bruxelles-Midi*)
- **Bus / Tram** : un arrêt TEC, De Lijn ou STIB, avec filtre de lignes optionnel (ex. *Charleroi Palais*, lignes `41, 154`)
- **Vibration** : touche un départ (téléphone ou montre) → ça vibre quelques minutes avant, avec l'heure et la voie.

## Technique

- Kotlin + Jetpack Compose (téléphone) / Compose for Wear OS (montre)
- Modules : `core` (API iRail + Transitous, favoris, alertes), `mobile`, `wear`
- Synchronisation téléphone → montre via le Wear OS Data Layer
- Les APK sont compilés automatiquement par GitHub Actions à chaque push (`.github/workflows/build.yml`)

Compiler soi-même : `gradle :mobile:assembleRelease :wear:assembleRelease` (Android SDK 35, JDK 17).
