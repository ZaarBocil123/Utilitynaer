# Crystal Hub (Fabric 1.21.4)

Client-side utility mod: Freecam, Zoom, Auto Crystal, Fast Crystal, Fast EXP, Fast Obsidian, ClickGUI, HUD.

## Build
1. Java 21 + IntelliJ IDEA -> File > Open > this folder (import as Gradle project).
2. `gradle-wrapper.jar` is NOT included. Generate it once: `gradle wrapper --gradle-version 8.12`
   (or let IntelliJ sync the project, then run `./gradlew build`).
3. Output JAR: `build/libs/crystalhub-1.0.0.jar` (put it in `mods/` with Fabric API).

## Use
- F9 opens and closes the ClickGUI.
- LMB module = toggle, RMB = open module settings (Keybind is the first row there). Type to search.
- Zoom default key: C. Config: `config/crystalhub.json`.

## Auto Crystal (Combat)
- Ported from Remnant (`AutoCrystal.java`). Crosshair driven: with an End Crystal in hand it places on the Obsidian/Bedrock you look at and breaks the End Crystal you look at.
- Settings: Place, Break, On Right Click, Pause On Kill, Damage Tick, Place Delay, Break Delay (ticks), Max Self Damage (estimate, ignores armor), Prevent Minecraft Place, Hold To Use.
- No Fail Chance, random delays or simulated input. Use it only where server rules allow.

## Notes
- Block ESP draws highlights through walls (radius up to 64); pick blocks/colour in its settings (right-click the module).
- Use Block ESP / Freecam / Fast* only where server rules allow.
- Mixin handlers are written for the exact 1.21.4 signatures; a wrong descriptor makes the game crash at launch (see latest.log).

## Build tanpa PC (GitHub Actions)
Upload folder project ke repo GitHub -> tab Actions -> "Build Crystal Hub" -> unduh artifact `crystalhub-jar`
(JAR utama adalah `crystalhub-1.0.0.jar`, bukan yang `-sources`). Workflow memakai Gradle 8.12 langsung,
jadi `gradle-wrapper.jar` tidak diperlukan.
