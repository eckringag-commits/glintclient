# Glint Client (Fabric, Minecraft 1.21.11)

Alleen visueel. Druk in het spel op **rechter Shift** voor de ClickGUI.
Links klikken: aan/uit. Rechts: variant. Scrollwiel-klik: keybind instellen (Delete wist).
HUD-modules: ArrayList, FPS en Coords.

- Glints: Regenboog, Vuur, IJs, Galaxy, Goud, Toxic (items en armor)
- Trails: Regenboog, Vlammen, Sterren, Hartjes
- Halo en vleugels (zichtbaar in third person, F5)
- Hit-effecten: Crits, Magie, Hartjes, Confetti
- SlowSwing: Beetje, Langzaam, Heel langzaam (alleen de animatie)

Cosmetics zie alleen jij. De glint geldt voor alle enchanted items die jij ziet.

Deze code is nog niet gecompileerd of in het spel getest.

## Jar bouwen op je pc

1. Installeer Java 21 (JDK), bijvoorbeeld Temurin van adoptium.net.
2. Open een terminal in deze map.
3. Windows: `gradlew.bat build`. Mac of Linux: `./gradlew build`.
4. De mod staat in `build/libs/glintclient-1.0.0.jar`.

## Of laten bouwen via GitHub

Zet de inhoud van deze map (ook de map `.github`) in een nieuwe repository.
Open het tabblad Actions, wacht op de build en download `glintclient`.

## Installeren

1. Installeer Fabric Loader voor 1.21.11 (fabricmc.net).
2. Zet de jar en Fabric API voor 1.21.11 in je map `mods`.

Zie je de glint slecht? Zet Glint Strength omhoog bij de toegankelijkheidsopties.
Controleer op servers eerst de regels over mods.
