# Changelog

## 0.2.4-beta — 2026-12-23

- Fixed: the Mod Menu list (Fabric), the key binds screen of Controlling and the settings of Xaero's Minimap now close with the
  effect. Before, they could close without any effect, and on 1.21.1 the mod icons could turn into black squares.
- Fixed: item lists and buttons that other mods add around an inventory (REI, EMI, Inventory Profiles Next) now break into pieces
  together with it. Before, they disappeared at once.
- Fixed: on Minecraft 1.21.1, the EMI item list stayed tiny and out of place after a screen flew in from its block, until you turned
  the page or searched. The 1.20.1 build has the same fix.
- Fixed: on Minecraft 26.1, 26.2 and 26.3, leaving the world while an interface was still gathering from its pieces went wrong. If
  the server kicked you or the connection dropped at that moment, the game crashed. With "Save and Quit" a glitched menu could stay
  on the screen.
- Fixed: while a screen gathers from its pieces or flies in from its block, the item list and the search field of REI no longer show
  up ready-made before the window. They now appear together with it.
- Fixed: the same for the search field of JEI on Fabric 1.21.1 and for the whole item list of JEI on Fabric 1.20.1. They now also
  break together with the screen. On Minecraft 26.1, 26.2 and 26.3, the lists of JEI now fly in from the block with the screen.
- Known: the big map of Xaero's World Map still breaks into empty pieces (on 26.x only its icons are visible).
- Known: on Minecraft 26.1, 26.2 and 26.3, with the gathering opening effect, the world is black while the big map of Xaero's World
  Map gathers.

### The closing screen is captured before it closes

- The mod used to draw the closing screen once more on the next frame, when the game already considered it closed. Mod Menu frees its
  icons on closing, REI, EMI and Inventory Profiles Next draw only while the screen is open, and Controlling and Xaero's settings
  failed with an error. The picture is now taken at the moment of closing, while the screen is still open.
- If the picture cannot be taken at that moment (a screen that closes itself while it is being drawn, or an error in another mod), the
  old way is used.
- The average frame time is the same. The first frames of a close can take up to 1.5 ms longer.

### Item lists while a screen opens

- While a screen gathers, the mod does not let the screen draw itself. REI noticed that its lists had not been drawn with the
  screen and drew all of them after it, at their final place. On 26.x the lists also ignored the fly-in for another reason: REI
  starts from a fresh position when it draws them. JEI on Fabric draws its search field (and on 1.20.1 its whole list) together
  with the background of the screen, which was drawn at once.
- JEI on 26.x puts its lists back to their final place right before it draws them, which undid the fly-in.
- REI and JEI are now told to wait until the screen itself is drawn, and on 26.x both follow the fly-in. This is a small optional
  hook for each of the two mods. Nothing changes when they are not installed.

### Item lists after a fly-in on 1.21.1 and 1.20.1

- A fly-in used to move the interface with the same matrix EMI prepares its item icons with, so EMI kept them small and shifted. The
  fly-in now moves the interface another way and looks the same as before.

### Leaving the world while pieces gather

- It could happen when an interface was closed and opened again right away, so that its pieces flew back together, and the world
  was left before they were done (within about a second). Minecraft 26.x removes the world first and changes the screen after
  that, and the mod still tried to scatter the pieces in the world that was gone. Now the pieces are simply removed.
- The bug was in the earlier versions for 26.x too. Minecraft 1.20.1 and 1.21.1 change the screen while the world still exists, so
  they were not affected.

### Inside

- New game tests: `-PtestOnly=closecapture` (what is captured on closing and when), `exits` (dying, respawning and leaving the world
  with a screen open), `exitgather` (leaving while the pieces gather) and `exitkick` (being kicked while the pieces gather and while
  they fly).
- `tools/compat` runs the game with sets of popular mods and checks the effects on their screens. It is not part of the jars.

## 0.2.3-beta — 2026-12-15

- New: NeoForge builds for Minecraft 1.21.1, 26.1.2, 26.2 and 26.3. Settings open from the mod list, since NeoForge has no Mod Menu.
- Fixed: after a long frame, the opening animation could skip ahead or not be visible at all. Effects no longer jump forward after a stutter.
- NeoForge builds now show the mod icon in Prism Launcher.
- README now explains which interfaces get effects ("applyTo": all or containers only).
- Known: the first interface opened in a session can hitch for a moment. NeoForge 26.1 is tested on 26.1.2 only. On NeoForge 26.2 and 26.3, YACL, Iris and Sodium trigger a warnings screen. On NeoForge 26.2, Iris 1.11.4 crashes on the first frame in a world (an Iris issue, not ours).

### Icon in Prism Launcher for the NeoForge 26.x jars

- The `+mc26.1-neoforge`, `+mc26.2-neoforge` and `+mc26.3-neoforge` jars named their icon only with `iconFile`, which
  Prism Launcher and NeoForge before 26.1.2.130 do not read, so the mod had no icon there. `neoforge.mods.toml` now has
  both `iconFile` and `logoFile`; NeoForge 26.x does not warn about `logoFile` when `iconFile` is present.
- `dist` checks every jar: the icon named in `fabric.mod.json` or `neoforge.mods.toml` (`logoFile`, and `iconFile` on
  26.x) is a square 8-bit PNG inside the jar. `./gradlew checkDistIcons` runs the same check on `dist/`.
- The Modrinth App and the CurseForge App show the icon of the project page, not the one in the jar.

### Which interfaces get effects

- README explains General → Interfaces: "All" (the default) animates the pause menu and chat too, "Only with items"
  (`"applyTo": "containers"`) leaves them without effects by design, and a screen opened from another one (Options from
  the pause menu) replaces it without an effect in both modes.
- Game test `esc` checks both modes: with "All" the pause menu opens and closes with the effect, with "Only with items"
  it has neither while a chest still has both.

### Effects no longer skip ahead after a stutter

- When one frame takes long (a garbage collection, shader or chunk work, another mod, a slow laptop GPU), Minecraft runs the
  missed ticks one after another in the next frame. The effects used to advance with every one of them, so a 0.5 s hitch
  right before or during an opening ate the whole animation: the screen simply appeared. Now a frame longer than 150 ms
  counts for the effects as one tick, and the catch-up ticks after it are skipped for them (the game itself still runs
  them). An opening plays from the first frame that is shown, and so does a close effect.
- Normal play is not affected: from 144 down to about 7 frames per second the effects get every tick, as before.
- Profiling (`"profiling": true`) now also logs, for every opening: the time from `setScreen` to the open hook, the 4
  frames before and 12 frames after the opening (frame interval, `GameRenderer.render` time, client ticks and the ticks the
  effects got, memory allocated on the render thread) and the time until the first frame with the opening drawn.
- Game test `-PtestOnly=openperf`: opens the inventory, the creative inventory, a furnace and a chest (real blocks, opened
  with the keys) four times each, without and with the effect, and logs a table of frame times; on the NeoForge and
  1.20.1/1.21.1 test harness it also lets the game run freely (key clicked as a player would) and adds a 450 ms stall before
  and during an opening to check that the animation survives it.

### NeoForge for Minecraft 26.1.2, 26.2 and 26.3

- `shatter-gui-<version>+mc26.1-neoforge.jar` (26.1.2 only), `+mc26.2-neoforge` and `+mc26.3-neoforge` (Java 25),
  built from the same code as the Fabric jars. Each jar accepts only the Minecraft version it is tested on: NeoForge for
  26.1 and 26.1.1 exists only as beta builds, and NeoForge refuses to start the jar there with its usual message. No library
  besides NeoForge is needed; the settings open from the "Config" button in NeoForge's mod list.
- "Copy diagnostics" and the game log name NeoForge and FancyModLoader with their versions.
- Spatial GUI for NeoForge 26.x: 1.8 to 1.13.2-hotfix with the bridge (it shatters the 3D plane), as on Fabric.
- Iris + Sodium for NeoForge: tested on 26.1.2 (Iris 1.11.4, Sodium 0.9.2) and 26.3 (Iris 1.12.3, Sodium 0.9.4). On 26.2,
  Iris 1.11.4 for NeoForge crashes on the first frame in a world with a shader pack; Shatter GUI is not in the crash report,
  and no newer Iris for NeoForge 26.2 exists yet.
- On 26.2 and 26.3, NeoForge shows a loading warnings screen when YACL, Iris or Sodium is installed (their metadata uses the
  old `logoFile`); it is not an error of Shatter GUI.
- Inside: what differs between 26.1, 26.2 and 26.3 moved from the Fabric modules into `platform-26.x-era` layers used by
  both loaders; the version-neutral part of the game test harness moved to `platform-gt-shared`; `dist` and `verifyDist`
  cover the three new jars.
- Game tests on NeoForge 26.x: the flat test world is cleared of mobs and the player starts exactly at the world spawn;
  NeoForge's loading warnings screen is skipped; chunk readiness works under Sodium; a screenshot no longer advances the
  game while the frame is read back (it cost 2 to 4 ticks on a slow client with Spatial GUI).

### First build for NeoForge (Minecraft 1.21.1 and 1.21)

- NeoForge 21.1 for Minecraft 1.21.1, and NeoForge 21.0 for 1.21 (Java 21): `shatter-gui-<version>+mc1.21.1-neoforge.jar`,
  built from the same code as the Fabric jars, with the same features: all effects, the editor with the real preview,
  opening and closing effects, fly-in, follow camera, reopening from the pieces, pieces in water, behind the hand and the
  player model, walking bob, draw over blocks, config, About, diagnostics and the 12 languages. No library besides
  NeoForge is needed.
- The settings open from the "Config" button in NeoForge's mod list (Mod Menu on Fabric). About and its links are the same
  as on Fabric; the links also are in `neoforge.mods.toml`.
- Spatial GUI for NeoForge 1.21.1: 1.8 to 1.13.2 with the bridge (it shatters the 3D plane); older versions play the flat
  effects, as on Fabric. Iris + Sodium for NeoForge work (tested with Iris 1.8.8 and Sodium 0.6.13).
- "Copy diagnostics" and the game log name NeoForge and FancyModLoader with their versions.
- On NeoForge a fly-in also blocks mouse drags on the screen, not only clicks, releases and scrolling.

### Inside

- `platform-1.21.1-neoforge` (ModDevGradle) builds from the same shared sources and rename rules as `platform-1.21.1`, with
  one more layer, `platform-neoforge-shared`: small adapters for the Fabric Loader and Fabric API names the shared code uses,
  the NeoForge entry point and metadata, and the test mod. No shared file changed: the Fabric jars are the same file for
  file (`docs/PORTING.md`, "NeoForge").
- `dist` builds the NeoForge jar after the Fabric ones; `verifyDist` checks it with Spatial GUI 1.8 to 1.13.2
  (`-PverifyOnly=1.21.1-neoforge`).

## 0.2.2-beta — 2026-12-05

### First build for Minecraft 1.20 and 1.20.1

- Minecraft 1.20.1 and 1.20 (Fabric, Java 17): `shatter-gui-<version>+mc1.20.1-fabric.jar`, built from the same code as 26.x and
  1.21.1, with the same features: all effects, the editor with the real preview, opening and closing effects, fly-in,
  follow camera, reopening from the pieces, pieces in water, behind the hand and the player model, walking bob, draw over
  blocks, Iris + Sodium, config, About, diagnostics and the 12 languages.
- Spatial GUI on 1.20.1: 1.8 to 1.13.1. Versions 1.7–1.7.2 are not supported (no closing animation, as on 1.21.1).
- 1.20.1 has no menu blur, copper bulb or crafter: see Known limitations in the README.

### Smoother settings on 1.20.1 and 1.21.1

- The settings screen on 1.20.1 and 1.21.1 drew every rectangle and every line of text as a separate draw call (about
  5,000 per frame on the Effects tab, 3,000 on General). It now draws them in batches, as 26.x does: about 500 on Effects.
  On the Effects tab the median frame went from 43 ms to 17 ms on 1.20.1 and from 33 ms to 15 ms on 1.21.1; 26.x is
  unchanged. What the screen shows is the same.

### Inside

- `core` and the shared 26.x code use only the Java 17 API, Gson 2.10 and SLF4J 2.0.1; 26.x still builds with Java 25 and
  1.21.1 with Java 21.
- The 1.21.1 adapters moved to `platform-gl-shared`, which 1.21.1 and 1.20.1 share (`docs/PORTING.md`).
- Game tests: a click on a drop-down header in the editor test waits past the double-click time, so it no longer fails on
  fast machines.

## 0.2.1-beta — 2026-12-02

### First build for Minecraft 1.21 and 1.21.1

- Minecraft 1.21.1 and 1.21 (Fabric, Java 21): `shatter-gui-<version>+mc1.21.1-fabric.jar`, built from the same
  code as 26.x. All built-in and data effects, the effect editor with the real preview, opening and closing effects,
  fly-in from the container, reopening from the pieces, pieces over blocks or behind them, in water, behind the hand and
  the player model, walking bob, Iris + Sodium with shader packs, config, About, diagnostics and the 12 languages.
- Spatial GUI on 1.21.1: 1.8 to 1.12.0-hotfix. Versions 1.4–1.7.2 are not supported (see Known limitations).

### Spatial GUI 1.12 on every version

- Spatial GUI 1.12.0 and 1.12.0-hotfix work on 26.1.x, 26.2, 26.3 and 1.21.1: they renamed two members the bridge uses,
  so it turned itself off and Spatial GUI played its own close next to our effect. The bridge now knows both names.

### Double click fixed

- On 1.21.1 a double click did nothing: double-clicking an effect card (use it for opening and closing) or a layer in
  the effect editor (rename it) now works there too.
- On 26.x two quick clicks on two different effect cards counted as a double click on the second one and asked to use
  it. Now a double click needs both clicks on the same spot within 250 ms, the same as the game's own lists.
- On every version the second click of a double click in a dropdown list (for example the effect for one screen) went
  through to whatever was under the closed list and could open another list. It is now ignored.
- Single clicks, dragging and scrolling work as before.

### Inside

- `core` compiles for Java 17 (for the coming 1.20.1 port); the platforms still use Java 21 or 25.
- The shared 26.x game tests also run on 1.21.1 (a small replacement for Fabric's client game test API, which Fabric API
  does not have for 1.21.1).
- Building with Loom 1.15.5 no longer fails on 26.2 (lwjgl-freetype version).

## 0.2.0-beta — 2026-11-18

### New Minecraft versions: 26.2 and 26.3

- Minecraft 26.2 and 26.3: separate jars from the same code (`shatter-gui-<version>+mc26.2-fabric.jar`, `+mc26.3`), with
  Spatial GUI 1.10.1 and Iris + Sodium on each. On 26.3 both OpenGL and Vulkan work. Known: 26.3 on Vulkan sometimes
  crashes while loading resources at start, with or without the mod (3 of 20 starts with it, 2 of 20 without).
- One jar for every Minecraft 26.1.x: 26.1, 26.1.1 and 26.1.2 (`shatter-gui-<version>+mc26.1-fabric.jar`).
- Known: 26.3 on Windows sometimes crashes on a resource reload in game (F3+T, resource packs), with or without the mod
  (20 reloads: 5 crashes with Fabric API only, 2 with the mod).

### Spatial GUI

- Spatial GUI 1.11.0 and 1.11.1 work again: they renamed the class that draws the 3D plane, so the bridge failed at the
  first close and Spatial GUI played its own closing animation next to our effect (on 26.1.x, 26.2 and 26.3). The bridge
  no longer checks version numbers: at start it looks for the classes, methods and fields it uses and turns itself on only
  when they are all there. One line in the game log says which Spatial GUI was found and whether the bridge is on and why;
  the same line is in About (small print) and in "Copy diagnostics".
- Spatial GUI, third person: closing a screen no longer leaves the screen empty for about 0.3 s before the pieces appear
  (on 26.1.x and 26.2; 26.3 was fine). The first frame of the pieces now matches the last frame of Spatial GUI's plane:
  same place, angle and size, in first and third person.
- Opening effects play in the creative inventory. The game replaces the survival inventory with the creative one while
  opening it, and the opening was skipped (with or without Spatial GUI, on 26.1.x, 26.2 and 26.3). With Spatial GUI the
  opening plays on its plane: Spatial GUI's own plane and opening animation appear only once our effect has put the
  screen together.
- `./gradlew verifyDist` starts the game with each `dist/` jar in a clean `mods/` folder with Spatial GUI and checks the
  bridge on the jar itself.

### Glass pieces in water

- Glass pieces in water stay visible: under water and on the bottom they show through the water, tinted by it, from above
  and from inside the water, with and without a shader pack and with Spatial GUI. Before, a piece that came to rest under
  water vanished long before the end of its life, because the water surface was drawn in front of it. A solid block
  between the camera and a piece still hides it, in water too. In water the pieces sink slowly: gravity ×0.35 and more
  drag (glide ×0.8).

### Reopening from the pieces

- Reopening from the pieces: close an interface and open the same one again while its glass pieces are still around, and
  they fly back and put it together instead of the usual opening (same screen class and menu type, at least 50% of the
  pieces alive, mean opacity at least 0.35 — about the first 3 s with default glass). Each piece moves from where it lies
  and how it is turned to its place, with smooth acceleration and through blocks; pieces that are already gone fade in on
  their places in the last third; then the pieces fade over the real screen in 4 ticks. Works with Spatial GUI (onto its
  plane) in first and third person. Closing during the gathering breaks the pieces again from where they are; a resize
  clears it. New effect setting `reassembleOnReopen`: on by default for glass (and schema 1 effects based on it), shown in
  the effect editor; schema 2 field `reassembleOnReopen` (off by default). Translated into all 12 languages.

### Glass fixes with shader packs and in third person

- Pieces never cover the player's hand, with or without a shader pack, on 26.1.x, 26.2 and 26.3. Before, pieces close to
  the camera (the first moments of a close, pieces lying a block or two away) showed over the hand, and with a shader
  pack every piece in flight did.
- Pieces in flight no longer cover the player's model or other mobs standing in front of them: a piece behind a model is
  hidden by it, a piece in front still shows over it. This is the same with and without Spatial GUI and with a shader
  pack.
- Pieces behind a wall: the exception for pieces that start behind a block (you stand right at a wall) ends once the
  camera has moved more than a block. With Spatial GUI in third person the camera stands away from the player, and
  pieces kept showing through walls for their whole flight. Pieces in flight in the open still show over blocks.
- Pieces in flight behind a wall or roof are hidden by it once a solid block is between them and the camera, with or
  without a shader pack (before, they showed through the blocks until they settled, about 1–2 seconds). Pieces that start
  behind a wall in front of you, and "Fly" pieces flying into their container, still show over blocks.
- "Draw over blocks" now applies to pieces in motion only: a piece that has settled on the ground (or is older than 5
  seconds) is hidden by walls and the block above it like the rest of the world, and the switch shows nothing on screen.
  The same for the overlays and particles of data effects. Off: unchanged.
- Settled pieces no longer flicker at their edges: a piece at rest was turned by a slightly different amount every frame.
- Glass shards land on their lowest corner and fall over onto a face, so they lie flat on the ground instead of half in it.
- With a shader pack, pieces on the ground now bob with the world while walking, sprinting and when hurt (they stood
  still while the world moved).

### Icons in About

- About: the Modrinth and CurseForge buttons show 8×8 icons drawn by the mod's author, on the text row, 8 GUI pixels wide
  and sharp at every GUI scale; coloured icons keep their colours and lighten a little on hover, light ones would be
  tinted. A picture of the wrong size or a damaged file falls back to the built-in icon with one line in the log. The
  loader needs one `<name>.png` (the 16×16 and `_32` pictures are gone). GitHub and "Report a bug" keep the built-in icons.
- About: the Modrinth, CurseForge, GitHub and "Report a bug" buttons fill with their platform's colour on hover and keyboard
  focus (the text stays readable), have small icons (the mod's own; platform logos can be put into
  `assets/shatter_gui/textures/gui/links/`) and a dot saying whether the page is up: green, yellow (not published yet or in
  moderation; the button explains before opening it), grey (could not check). It asks Modrinth and GitHub once per session,
  only while About is open; "Check the mod's pages" (`linkStatusCheck`) turns it off.
- The CurseForge link (About, Mod Menu, `fabric.mod.json`, README) now points to
  https://www.curseforge.com/minecraft/mc-mods/shatter-gui. The project's addresses come from one place in the code, so
  `fabric.mod.json` and About can no longer disagree.

### Other

- Release jars come from `./gradlew dist` only (`dist/`, with `SHA256SUMS.txt`); each jar names its commit and build time
  in the game log at start, in Settings → About and in "Copy diagnostics".
- The darkened world behind a chest, furnace, crafting table or inventory now fades in with the opening effect and
  out with the close effect instead of appearing at the end of the opening and vanishing at the start of the close
  (menus with a blurred background fade their blur too). The same with Spatial GUI and shader packs.
- The first frame of a close no longer shows the world without the interface for a moment: the pieces are there from
  the very first frame.
- Openings follow the camera: walking, sprinting or turning while an interface opens no longer leaves its pieces behind;
  they land exactly where the interface appears. New setting "Follow the camera" (General → Playback: auto / always /
  never) and `"followCamera"` for effect files; with it on, the fly close leaves from where the interface is now.
- Opening pieces are drawn over the HUD and the darkened background like the interface they become, and are no longer
  coloured by a shader pack (the colour jump at the end of an opening with shaders is gone).
- "Copy diagnostics" in Settings → About: versions, graphics card and driver, shader pack, chosen effects and the
  mod's last warnings for bug reports, without user names, file paths or e-mail addresses.

## 0.1.0-beta — 2026-10-31

First public release, for Minecraft 26.1.2 (Fabric).

- When you close an interface its last frame breaks into pieces that live in the world: 5 built-in effects (glass,
  burn, fly back into the block, dissolve, vortex) and 27 shipped data effects (frost, sand, ender portal, runes,
  lightning, glitch, paper plane, tiles, explosion, confetti, bubbles, soul fire, pixelate, blinds and 13 quick light
  ones: pop, slide, card flip, recede, door, ripple, twirl, drop, accordion, sticker, spring, tear, iris).
- Opening effects: the interface flies out of the block or gathers from its pieces (every effect that can play
  backwards), at most 0.35–0.5 s by default, with an "Opening speed" setting.
- Effects are drawn over the world by default ("Draw over blocks", `alwaysOnTop`): walls and floors in front never cut
  into them, the player's hand, the HUD and screens stay on top; the same with Spatial GUI and Iris shader packs
  (with a shader pack the hand is drawn under the pieces).
- Performance settings: effect quality (low / medium / high — low also skips block collisions, glow and texture
  overlays), how many effects play at once (1–8, default 2) and what happens over that limit (finish the oldest in
  about 0.2 s, or skip the new one). The style presets set them too (Subtle = low and one effect at a time).
- Thematic mode (off by default): furnaces burn, enchanting tables break into runes, ender chests vanish into a
  portal…; the table is editable in the Screens tab.
- Visual effect editor with live preview, timeline, curves, textures, particles and sounds; custom effects as JSON
  files or `.shatterfx` packages (format in `docs/EFFECT_FORMAT.md`).
- Works with Spatial GUI (its 3D plane breaks in place, first and third person) and Iris shader packs; Mod Menu shows
  a config button and links to Modrinth, CurseForge and GitHub.
- Accessibility: "Reduce motion", at most 3 flashes per second.
- 12 languages: English and Ukrainian by hand; German, Spanish, French, Portuguese (Brazil), Polish, Simplified Chinese,
  Russian, Japanese, Korean and Italian machine-assisted (corrections welcome).
- "About" in the settings: buttons to Modrinth, CurseForge, GitHub and "Report a bug" (through the game's link
  confirmation).

Fixed before the release:

- Pressing Esc in the world with an opening effect froze the picture for about 10 seconds before the pause menu
  appeared: the pause menu pauses a singleplayer game and its opening waited for game ticks. Openings now run while
  the game is paused; Esc is never delayed or lost. A close that takes over 50 ms logs one warning with the slow step.
- Profiling log lines are off by default (`"profiling": true` to turn them on).
- Labels cut off with "…" in several languages: the "For opening / For closing / For both / Remove" buttons and the
  page links wrap instead, and a few long translations are shorter (checked in all 12 languages at GUI scales 1–4).
