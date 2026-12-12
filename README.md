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
- Implementation ported from Argon (MinerovyLP/argon, tag `build-20250925-e52e5bc`, `AutoCrystal.java` / `CrystalUtils.java`).
  Crosshair driven: with an End Crystal in the main hand and the activate key held, it places a crystal on the
  Obsidian/Bedrock you look at and breaks the crystal/Slime you look at.
- Settings: Activate Key (Right Mouse / Left Mouse / Middle Mouse / Always), Place Delay, Break Delay, Place Chance,
  Break Chance, Stop on Kill, Fake Punch, Damage Tick, Anti-Weakness, Particle Chance, Hold To Use, Notifications.
  Default key: none (bind it in the module settings).
- Not ported: the reference's *Click Simulation* (needs a Mouse accessor and a CPS HUD that CrystalHub does not have).
- RMB the module in the ClickGUI -> `Advanced GUI` opens the Ocean-themed (deep blue / cyan / turquoise) settings screen. Enabled state and all values
  are saved in `config/crystalhub.json` (old keys from the previous implementation are ignored).
- Use it only where server rules allow.

## Notes
- Block ESP draws highlights through walls (radius up to 64); pick blocks/colour in its settings (right-click the module).
- Use Block ESP / Freecam / Fast* only where server rules allow.
- Mixin handlers are written for the exact 1.21.4 signatures; a wrong descriptor makes the game crash at launch (see latest.log).

## Build tanpa PC (GitHub Actions)
Upload folder project ke repo GitHub -> tab Actions -> "Build Crystal Hub" -> unduh artifact `crystalhub-jar`
(JAR utama adalah `crystalhub-1.0.0.jar`, bukan yang `-sources`). Workflow memakai Gradle 8.12 langsung,
jadi `gradle-wrapper.jar` tidak diperlukan.
