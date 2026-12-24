# Shatter GUI (0.2.4-beta)

![Closing an interface: it flies back into its block](gifs/fly.gif)
![The vortex effect](gifs/vortex.gif)
![The visual effect editor](gifs/editor.gif)

A client-side mod for Minecraft 26.1.x, 26.2, 26.3, 1.21.1 and 1.20.1 on Fabric, and for 26.1.2, 26.2, 26.3 and 1.21.1 on NeoForge. When you close an interface (chest, furnace, inventory, pause menu…)
its last frame breaks into pieces that live in the world: glass shards, fire, ice, sand, confetti, a portal vortex…
Effects can also play backwards when you open an interface, so it gathers from its pieces.

- Client only, no server needed, no real entities.
- 5 built-in effects (glass, burn, fly back into the block, dissolve, vortex) and 27 shipped data effects:
  frost, sand, ender portal, runes, lightning, glitch, paper plane, tiles, explosion, confetti, bubbles, soul fire,
  pixelate, blinds, and 13 quick light ones (0.45–0.9 s, at most 60 pieces): pop, slide, card flip, recede, door,
  ripple, twirl, drop, accordion, sticker, spring, tear, iris. All of them, and glass, burn ("rises from embers"),
  dissolve and vortex, also work for opening: the interface gathers from its pieces, with or without Spatial GUI.
- Visual effect editor with live preview, timeline, curves, textures, particles and sounds.
- Thematic mode (off by default): furnaces burn, enchanting tables break into runes, ender chests vanish into a
  portal… The table is editable in the Screens tab.
- Works with Spatial GUI (shatters its 3D plane) and Iris shader packs. Mod Menu (Fabric) or NeoForge's mod list adds a
  config button.
- Accessibility: "Reduce motion" (calmer versions, no flicker), at most 3 flashes per second.

<p align="center"><img src="gifs/divider.png" width="100%" alt=""></p>

## Screenshots

Taken by the automated game tests (Minecraft 26.1.2, no shader pack unless noted).

| | |
|---|---|
| ![Glass](docs/screenshots/glass.jpg) Glass | ![Burn](docs/screenshots/burn.jpg) Burn |
| ![Fly back into the chest](docs/screenshots/fly_back.jpg) Fly back into the chest | ![Vortex](docs/screenshots/vortex.jpg) Vortex |
| ![Frost](docs/screenshots/frost.jpg) Frost | ![Ender portal](docs/screenshots/portal.jpg) Ender portal |
| ![Spatial GUI plane](docs/screenshots/spatial_plane.jpg) Spatial GUI's plane… | ![Spatial GUI plane breaking](docs/screenshots/spatial_glass.jpg) …breaks in place |
| ![Over blocks](docs/screenshots/over_blocks_on.jpg) Flying through a wall, drawn over blocks | ![Settings](docs/screenshots/settings_effects.jpg) Effects tab |

More in `docs/screenshots/`: dissolve, runes, lightning, paper plane, explosion, confetti, soul fire, pixelate, card flip,
door, pieces bouncing off blocks, the same flight with "Draw over blocks" off, the fly-out, the General tab and the
effect editor.

## Requirements

- Minecraft 26.1, 26.1.1 or 26.1.2 (one jar, `+mc26.1`), 26.2 (`+mc26.2`) or 26.3 (`+mc26.3`), on OpenGL or Vulkan.
  Fabric Loader ≥ 0.19.3, Fabric API, Java 25. Optional: Mod Menu, Spatial GUI, Iris + Sodium (Spatial GUI 1.10.1,
  1.11.0, 1.11.1, 1.12.0 and 1.12.0-hotfix are tested; they, and Iris on 26.3, need a Fabric Loader newer than 0.19.3; 0.20.1
  works).
- Minecraft 1.21.1 or 1.21 (one jar, `+mc1.21.1`). Fabric Loader ≥ 0.19.3, Fabric API (tested with 0.116.17+1.21.1 and
  0.102.0+1.21), Java 21. Optional: Mod Menu, Spatial GUI 1.8 to 1.12.0-hotfix (Spatial GUI exists only for 1.21.1),
  Iris + Sodium (tested on 1.21.1: Iris 1.8.8 + Sodium 0.6.13).
- Minecraft 1.20.1 or 1.20 (one jar, `+mc1.20.1`). Fabric Loader ≥ 0.19.3, Fabric API (tested with 0.92.12+1.20.1 and
  0.83.0+1.20), Java 17. Optional: Mod Menu, Spatial GUI 1.8 to 1.13.1 (Spatial GUI exists only for 1.20.1), Iris + Sodium
  (tested on 1.20.1: Iris 1.7.6 + Sodium 0.5.13).
- NeoForge: Minecraft 1.21.1 or 1.21 (one jar, `+mc1.21.1-neoforge`). NeoForge 21.1.x for 1.21.1 or 21.0.x for 1.21 (tested
  with 21.1.268 and 21.0.167), Java 21; no other library is needed. Optional: Spatial GUI 1.8 to 1.13.2 for NeoForge (with
  YACL, which Spatial GUI requires), Iris + Sodium for NeoForge (tested: Iris 1.8.8 + Sodium 0.6.13). The settings open from
  the "Config" button in NeoForge's mod list.
- NeoForge: Minecraft 26.1.2 (`+mc26.1-neoforge`), 26.2 (`+mc26.2-neoforge`) or 26.3 (`+mc26.3-neoforge`), Java 25; no other
  library is needed. NeoForge 26.1 is tested on 26.1.2 only, so the jar does not load on 26.1 and 26.1.1 (NeoForge for them
  exists only as beta builds). Tested with NeoForge 26.1.2.130, 26.2.0.95 and 26.3.0.119.
  Optional: Spatial GUI 1.8 to 1.13.2-hotfix for NeoForge (with YACL), Iris + Sodium for NeoForge (tested on 26.1.2: Iris 1.11.4
  + Sodium 0.9.2; on 26.3: Iris 1.12.3 + Sodium 0.9.4). On 26.2, Iris 1.11.4 for NeoForge crashes on the first frame in a
  world with a shader pack on; the crash report shows only Iris and the game, and the same Iris works on Fabric 26.2. On
  26.2 and 26.3 NeoForge shows a screen of loading warnings at start when YACL, Iris or Sodium is installed; the warnings
  come from those mods' metadata, and the screen's button goes on to the title screen.

<p align="center"><img src="gifs/divider.png" width="100%" alt=""></p>

## Configuration

In game: Mod Menu → Shatter GUI, or the "Shatter GUI settings" key. Tabs: General (open/close effect, thematic mode,
style, playback, performance — effect quality and how many effects play at once —, reduce motion), Effects (settings per effect; under the selected card "For opening / For closing /
For both / Remove", a double click uses a card for both, ★ marks favourites), Screens (per-screen effects, thematic
table), Custom (effect editor). The "Next favourite close effect" key (unbound by default) switches between the
favourites. Pieces in flight are drawn over the world by default ("Draw over blocks"): blocks in front never cut into
them; a piece that has settled on the ground is hidden by blocks like the rest of the world, and so is a piece in flight
once a solid block stands between it and the camera (you walk under a roof or behind a wall). Pieces that start behind a
wall right in front of you stay over it until they come into view, and pieces flying into their container ("Fly") always
stay over blocks. The player's hand, the HUD
and screens stay on top, with or without a shader pack. The config is `config/shatter_gui.json`.

**Which interfaces get effects.** General → Interfaces: "All" (the default, `"applyTo": "all"`) plays the opening and
closing effects on any interface opened in the world, the pause menu and chat included; "Only with items"
(`"applyTo": "containers"`) limits them to chests, furnaces, the inventory and other screens with slots, so the pause
menu, chat, signs and books open and close without an effect. In both modes a screen opened from another one (Options
from the pause menu) replaces it without an effect; the close effect plays when you go back to the world. To keep "All"
but leave out one interface, switch it off in the Screens tab.

**Page status in About.** By each page button a dot says whether the page is up: green (yes), yellow (not published yet
or in moderation; the button explains before opening the link), grey (could not check). To know this the mod asks
`api.modrinth.com` and `api.github.com` once per session, only while the About section is open, off the game's thread,
for 3 seconds at most, with the User-Agent `lilaktt/shatter-gui/<version>` and nothing else. CurseForge has no public
API without a key and is not checked. It never blocks the game and does nothing without a network. Turn it off with
"Check the mod's pages" (`"linkStatusCheck": false`).

## Reopening from the pieces

Close an interface and open the same one again while its glass pieces are still in the world, and instead of the usual
opening those pieces fly back and put it together: same screen class and menu type, the closing effect allows it
(`glass/reassembleOnReopen`, on by default; schema 2 field `reassembleOnReopen`, off by default), at least 50% of the
pieces alive and their mean opacity at least 0.35. With the default glass both limits are reached about 3 s after the
close (measured: 48% alive / 0.45 opacity at tick 60, 36% / 0.29 at tick 64), after that a usual opening plays. Each
piece moves from where it lies to its place with smooth acceleration, through blocks; pieces that are gone fade in on
their places in the last third; then the pieces fade over the real screen in 4 ticks. With Spatial GUI they gather on
its plane. Closing during the gathering breaks the pieces again from where they are. It reuses the closing wave, so the
limit of effects at once does not apply.

<p align="center"><img src="gifs/divider.png" width="100%" alt=""></p>

## Custom effects

Effects are JSON files (schema 2) in `config/shatter_gui/effects/`, packages (`.shatterfx`, a ZIP with
`effect.json` and `textures/*.png`) in `config/shatter_gui/packages/`, or `assets/<ns>/shatter_gui/effects/` in a
resource pack. The format is described in `docs/EFFECT_FORMAT.md`. The easiest start: open a shipped effect with
"Copy to my effects" and change it in the editor.

## Languages

English (source of truth) and Ukrainian are written by hand. German, Spanish, French, Brazilian Portuguese, Polish,
Simplified Chinese, Russian, Japanese, Korean and Italian are **machine translations** and need review by native
speakers. Missing keys fall back to English.

To send a correction: change `core/src/main/resources/assets/shatter_gui/lang/<code>.json` and open a pull request on the
mod's source page, or open an issue with the key, the current text and your text. Keep the terms of
`docs/i18n/GLOSSARY.md` and every `%s`/`%d`; `./gradlew test` checks keys and placeholders. The same note is in
the mod: General tab → About.

<p align="center"><img src="gifs/divider.png" width="100%" alt=""></p>

## Known limitations

- While the darkened world behind a closed interface fades out, the hotbar is not darkened (it stays over the close
  effect, as before), so it brightens at once when the close starts. The menu blur fades in steps of one pixel.
- With "Draw over blocks" switched off and a shader pack, a close is drawn over the world while the darkened background
  fades (about 0.5 s) and in the world after that, where the pack lights and colours it: its colour changes at that
  moment. Openings are always drawn over the world, unlit, like the interface they become.
- Minecraft 26.3 on Vulkan sometimes crashes (`0xC0000005`, no `hs_err` file) while it loads resources at start, before
  the title screen, with or without the mod: on an NVIDIA RTX 3050 with driver 610.62, 3 of 20 starts with the mod and 2
  of 20 without it (Fabric API only), at the same moment. It is not caused by the mod; start the game again or use
  OpenGL.
- Minecraft 26.3 on Windows sometimes crashes (`0xC0000005` or `0xC0000409`, no `hs_err` file) on a resource reload in
  game (F3+T, changing resource packs), without the mod too: 20 reloads in a world on Intel RaptorLake-S (OpenGL, driver
  32.0.101.7026) crashed 5 times with Fabric API only and 2 times with Fabric API + Shatter GUI, always at "Reloading
  ResourceManager". It is not caused by the mod; start the game again.
- Minecraft 1.21.1 with Spatial GUI 1.4 to 1.7.2: these old versions have no closing animation or fade of their plane,
  which the bridge takes over, so the bridge stays off (the reason is in the game log and in About) and closing a screen
  shown by Spatial GUI plays the normal flat effect. Spatial GUI 1.8 and newer are supported.
- Minecraft 1.21.1: Spatial GUI there has no blur pass of its own (`WorldBlurRenderer.applyBlur`), so nothing is held back
  while the pieces gather on its plane; the vanilla menu blur still fades in with the opening. During a fly-in only clicks,
  releases and scrolling are blocked: Fabric API for 1.21.1 has no drag event (a drag needs a click, which is blocked). On
  NeoForge drags are blocked too.
- Minecraft 1.20.1 has no menu blur at all (it came in 1.20.5), so there is nothing to fade with the effect; the darkened
  gradient behind a screen fades as on the other versions. Spatial GUI 1.7–1.7.2 for 1.20.1 has no closing animation, so the
  bridge stays off there, as on 1.21.1. Spatial GUI has no blur pass of its own there either.
- Minecraft 1.20.1 has no copper bulb (1.20.3): the "Off" sound of the glitch effect (`block.copper_bulb.turn_off`) plays
  as `block.stone_button.click_off` there. The crafter (1.20.3) does not exist there either, so it has no icon in the
  Screens tab. Everything else is the same.
- Validation messages of the effect format (with JSON paths) are in English.
- "Darken" overlays are drawn as normal blending with shader packs.

## Building

```
./gradlew dist                  # every ready version from scratch: dist/shatter-gui-<version>+mc<minecraft>-fabric.jar + dist/SHA256SUMS.txt
./gradlew build                 # compiles 26.1.x and runs the unit tests (-Pmc=26.2 or 26.3 for the others)
./gradlew runClientGameTest     # automated tests in a real client (screenshots in platform-26/build/run/clientGameTest)
./gradlew runClientGameTest -PspatialGui=1.10.1 -PmodMenu
./gradlew runClientGameTest -Pshaders -PshaderPack=C:/path/to/Pack.zip
./gradlew runClientGameTest -PtestOnly=lang -Plang=ja_jp   # one language at GUI scales 1–4, screenshots lang_ja_…
./gradlew build -Pmc=1.21.1     # 1.21.1
./gradlew :platform-1.21.1:runClientTest -Pmc=1.21.1 -PrunJavaHome=/path/to/java21   # the same game tests on 1.21.1
./gradlew build -Pmc=1.20.1     # 1.20.1
./gradlew :platform-1.20.1:runClientTest -Pmc=1.20.1 -PrunJavaHome=/path/to/java17   # the same game tests on 1.20.1
./gradlew :platform-1.21.1-neoforge:jar -Pmc=1.21.1-neoforge     # NeoForge 1.21.1 (ModDevGradle)
./gradlew :platform-1.21.1-neoforge:runClientTest -Pmc=1.21.1-neoforge -PrunJavaHome=/path/to/java21   # the same game tests on NeoForge
./gradlew :platform-26.3-neoforge:jar -Pmc=26.3-neoforge         # NeoForge 26.x (also 26.1-neoforge, 26.2-neoforge)
./gradlew :platform-26.3-neoforge:runClientTest -Pmc=26.3-neoforge   # the same game tests on NeoForge 26.x
./gradlew runVersionMatrix --no-daemon -PshaderPack=C:/path/to/Pack.zip   # a short test set on every version, for the night
./gradlew verifyDist --no-daemon   # the dist/ jars themselves with Spatial GUI, see below (long)
```

Take jars only from `dist/`, made by `./gradlew dist`: it runs the unit tests, builds 26.1.x, 26.2 and 26.3 one after another
from a clean state (1.21.1 and 1.20.1 through `remapJar`, then NeoForge 1.21.1, 26.1.x, 26.2 and 26.3) and writes their SHA-256 sums. Game tests run from the compiled classes, not from a jar, so any jar left
somewhere under `build/` is not what was tested. Each jar carries the commit and build time (`-dirty` when the tree had
uncommitted changes): in its manifest, in the game log at start (`Shatter GUI for Minecraft …, build …`), in Settings →
About and in "Copy diagnostics".

`./gradlew verifyDist` tests the jars, not the classes: for every jar in `dist/` and every Spatial GUI version in
`-PverifySpatial` (default `1.11.0,1.10.1,1.11.1,1.12.0,1.12.0-hotfix` for 26.x and every supported version, 1.8 to
1.12.0-hotfix, for 1.21.1; 1.8 to 1.13.1 for 1.20.1; 1.8 to 1.13.2 for NeoForge 1.21.1, 1.8 to 1.13.2-hotfix for NeoForge 26.x) it starts the game with a clean `mods/`
folder that holds only that jar, Fabric API (or, on NeoForge, nothing but NeoForge itself), Spatial GUI and YACL (the mod's own
classes and the Fabric API modules are taken off the classpath), checks
that the Spatial GUI bridge is on, that closing a furnace and the inventory plays our effect and that Spatial GUI does not
play its own closing plane next to it. Results, game logs and screenshots go to `build/verify-dist/` (`summary.md`).
A run takes about two minutes per jar and Spatial GUI version, so it is not part of `dist`; run it after `dist`.
`-PverifyOnly=26.2` limits it to some versions (`1.21.1-neoforge`, `26.3-neoforge` and so on for the NeoForge jars). The 1.21.1 and 1.20.1 jars need their Java:
`-PverifyJavaHome1_21_1=/path/to/java21 -PverifyJavaHome1_20_1=/path/to/java17`.

The Spatial GUI bridge does not check version numbers: at start the mod reads Spatial GUI's classes and enables the
bridge only if the methods and fields it uses are there (the 3D plane, its texture, its close animation). The game log has
one line about it, e.g. `Spatial GUI: 1.11.0, bridge enabled, plane WorldScreenRenderer via getWorldScreenRenderer(), …`
or `Spatial GUI: 1.7.2, bridge disabled, this version lacks: …`; the same is shown in small print in About and in
"Copy diagnostics". When the bridge is off, closing a screen shown by Spatial GUI plays the normal flat effect.

The shared code (`core`, no Minecraft; `platform-26-shared`, all of 26.x and, through renames, 1.21.1 and 1.20.1;
`platform-26.x-era`, what differs between 26.1, 26.2 and 26.3; `platform-gl-shared`, the OpenGL-era adapters of 1.21.1 and
1.20.1; `platform-neoforge-shared` and `platform-neoforge-26-shared`, the NeoForge layers; `platform-gt-shared`, the game test
harness) and one
module per Minecraft version and loader
(`platform-*`) are described in `docs/PORTING.md`, the versions in `docs/VERSIONS.md`, the last results in
`docs/TEST_MATRIX.md`.

The author is in `gradle.properties` (`mod_author`). The project's addresses (Modrinth, CurseForge, GitHub, bug
reports) live in one place, `core/src/main/java/net/shattergui/links/ProjectLinks.java`: the build fills
`fabric.mod.json` (`contact`, `custom.modmenu.links`) from it and About reads it, and `ProjectLinksTest` checks that
the two match and that each address has its platform's form.

<p align="center"><img src="gifs/divider.png" width="100%" alt=""></p>

## Links

- Modrinth: https://modrinth.com/mod/shattergui
- CurseForge: https://www.curseforge.com/minecraft/mc-mods/shatter-gui
- GitHub: https://github.com/lilaktt/shatter-gui
- Bug reports: https://github.com/lilaktt/shatter-gui/issues

The icons on the Modrinth and CurseForge buttons in About were drawn by the mod's author (8×8 pixels,
`assets/shatter_gui/gui/links/`); the names and logos of Modrinth, CurseForge and GitHub belong to their owners. GitHub
and "Report a bug" show the mod's own simple icons until pictures are added. One file per button, `<name>.png`, 8×8,
in `assets/shatter_gui/textures/gui/links/` or `assets/shatter_gui/gui/links/` (`modrinth.png`, `curseforge.png`,
`github.png`, `bug.png`); each is drawn 8 GUI pixels wide without smoothing at every GUI scale. A white or light picture is
tinted with the platform's colour, a coloured one is drawn as it is and only lightens a little on hover. A file of another
size, or one that cannot be read, gives one line in the log and the built-in icon.

## Author

lilaktt.

## License

Apache License 2.0, see `LICENSE` and `NOTICE` (Copyright 2026 lilaktt). Third-party notes: `THIRD_PARTY.md` —
the idea was inspired by Spatial GUI by tastytrash (MIT); no code from it is included.

<p align="center">
  <img src="gifs/shard_2.png" height="34" alt="">
  <img src="gifs/sparkle.png" height="34" alt="">
  <img src="gifs/shard_4.png" height="34" alt="">
</p>
