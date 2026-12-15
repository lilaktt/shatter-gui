# Promo recorder (tools/promo)

A separate tool for recording promo videos frame by frame. It is not part of `dist/` and changes no jar: the
`promo` source set exists only when Gradle gets `-Ppromo`, and only in `platform-1.21.1`.

## Scenes

Everything the recorder films is described in `tools/promo/scenes.json`: the world (seed, template name, spot, time
of day), the mod's preset, quality and parameters, the inventory, and a list of scenes. One scene is one clip:

| Field | Meaning |
|---|---|
| `name` | clip name (`<name>.mp4`; the run with the mod off writes `<name>_vanilla.mp4`) |
| `screen` | `inventory` (E), `block` (right-click on `block`), `pause` (Esc) |
| `block` | block placed `blockDistance` blocks ahead, with NBT; `{facing}` faces it to the player |
| `yaw`, `pitch` | camera; with a block the aim is computed so the crosshair is on the block |
| `effect`, `open` | close and open effect (`none`, `glass`, `burn`, `dissolve`, `vortex`, a data effect id) |
| `params` | mod parameters `group.param` (on top of the global `params`) |
| `items` | extra items (`/item replace` slots) on top of the global inventory |
| `actions` | what the hand does (below) |
| `lead`, `after` | seconds before the open and after the close |
| `slowmo` | `after` (effect seconds after the close), `factor`, `rampIn`, `hold` (effect seconds), `rampOut` |
| `zoom` | FOV scale `to`, over `seconds`, plus a pitch `tilt` in degrees, from the close on |
| `vanilla` | also recorded by the run with the mod off (the hook) |
| `keepOpen` | the screen stays open at the end (no close, no wait for one) |

Actions: `wait a b`, `mark name`, `move <target>`, `click <target>`, `shift <target>`, `drag <t1>,<t2>,...`,
`button <Text_with_underscores>`, `rest`, `close`. Targets: `inv:<item>` / `top:<item>` (first slot with that item in
the player's part / the other part of the menu), `inv#N` (player inventory index, 0-8 hotbar, 9-35 main), `menu#N`
(menu slot index), `at:x/y` (screen pixels). Options after a move-like action: `style=direct|overshoot|undershoot|search`,
`corr=N` (micro-corrections), `label=...`, `hover=seconds`.

## Run

```
py -3 tools/promo/run_scenes.py --out promo-out/v2           # records every unfinished scene, resumable
py -3 tools/promo/run_scenes.py --out promo-out/v2 --status  # what is done and where
py -3 tools/promo/montage.py --out promo-out/v2 --final promo-out/v3 --what promo --no-scenes
py -3 tools/promo/sfx.py --out promo-out/v2 --video promo-out/v3/promo_v3_silent.mp4
```

`run_scenes.py` checks whether the PC answers over ssh. If it does, it syncs `tools/promo` and the world template to
`~/shatter-ci/promo` and records there in gamescope (`run-promo.sh`); otherwise it records on the laptop
(`run-promo-local.sh`, which keeps the display on). The recorder writes `<out>/manifest.json` after every finished clip
(machine, run id, frames, check results); PC clips are pulled back to the laptop with their logs. A second run records
only what the manifest does not list. The hook pair (`hook`, `hook_vanilla`) counts as done only when both clips come from
the same machine and the same run; otherwise both are recorded again, the vanilla one first. `montage.py` refuses to
build while a clip is missing.

Lower level, one session by hand:

```
tools/promo/run-promo-local.sh -PpromoMode=prepare                    # once per template: generates the world and saves it
tools/promo/run-promo-local.sh -PpromoOnly=cursor_test                # one scene
tools/promo/run-promo-local.sh -PpromoMod=off -PpromoOnly=hook        # mod off: only scenes with "vanilla"
```

Record runs need the template (`<out>/world-template/<template>/`): world generation across chunk borders is not
deterministic, so every take opens a copy.

Properties: `promoMode` (record/prepare/scout), `promoMod` (on/off), `promoOnly`, `promoScenes`, `promoSeed` (7),
`promoWorldSeed`, `promoGuiScale` (5), `promoCrf` (16), `promoPreset` (slow), `promoFreshWorld`, `promoBiomes`,
`promoScoutTimes`, `promoMachine`, `promoRun`, `promoMouseLibrary` (`tools/promo/mouse-library.json`), `shaderPack`.

## How it works

- Virtual time: `DeltaTracker.Timer.advanceTime` is replaced. Time advances in units of 1/720 tick; at normal speed
  a frame is 240 units (1/3 tick, 60 fps). Slow motion lowers the step (factor 5: 48 units, 1/15 tick per frame), so
  the effects, particles, water and the shader clock all run slower while the frames stay at 60 fps. The integrated
  server runs one tick per client tick. Iris `frameTimeCounter` follows game time, its frame counter follows frames.
  The pause menu does not pause the game while recording, so its effects run on the same clock.
- Capture: the main render target is read with `glReadPixels` before `updateDisplay` and piped to ffmpeg
  (rawvideo rgba, `vflip`, libx264 High, yuv420p, bt709, 60 fps, no audio).
- Nothing is drawn on the recorded frames. The recorder writes, per frame, whether the cursor is shown and where its
  hotspot is (whole pixels). It is shown only while a `Screen` is open, appears at the window centre when one opens (as
  in the game) and is gone on the first frame without a screen.
- Clicks change nothing but the game's own state: the press and release go to the game, which shows its own slot
  highlight, picked-up item and tooltip. Pause before a click 150-400 ms, held 65-130 ms, after it 100-250 ms.
- Mouse: with `tools/promo/mouse-library.json` present every move is a recorded human move (below), a different one for
  each move of a scene, chosen by length. Without it the synthetic path is used: cubic Bezier with a random bend,
  minimum-jerk speed, styles `overshoot`, `search`, `undershoot`, `direct`, 0-2 micro-corrections. The game sees the
  path rounded to whole GUI pixels with a 0.6 GUI px hysteresis, so tooltips stay still.

## Real mouse recordings

`tools/promo/record_mouse/record_mouse.py` (Windows) samples `GetCursorPos` and the buttons (left 1, right 2, middle 4,
shift 8) at 500 Hz on a high-resolution waitable timer with absolute deadlines and writes `recordings/mouse-*.csv`
(`time_ms,x,y,buttons`, perf counter time) plus a JSON with the rate and the GUI scale; F10 stops it. See its README.
`build_library.py` cuts the recordings into moves: a move starts when the cursor leaves a rest point by 2 px and ends
at the next point where it stays within 1 px for 60 ms; moves shorter than 0.4 slot, longer than 2.5 s, with a path over
3x the chord or with a jump faster than 12 px/ms are dropped. A move with the left button held all the way is a drag.
For a move followed by a press within 1.2 s it stores the pause before the press, the hold and the pause until the next
move. Each move is stored rotated so that it runs from (0,0) to (length,0), in slots. The recorder maps it onto the
scene's start and target by a similarity transform (rotation plus one scale), keeping the time stamps, so the speed
profile, the curve shape and the tremor keep their shape.

## Montage

`montage.py` (ffmpeg decode/encode with explicit bt709, OpenCV compositing, Pillow only to rasterize text) builds:

- The cursor: `system_cursor.py` takes the current Windows arrow (`HKCU\Control Panel\Cursors\Arrow`, checked against
  `GetCursorInfo`), loads it with `LoadImage` at the size it needs, reads its hotspot with `GetIconInfo` and renders it
  with `DrawIconEx` on black and on white to recover the alpha channel. Size A is the system cursor size
  (`CursorBaseSize`) scaled from GUI scale 3 to the recording's GUI scale; B is A x1.6. The rasters are kept in
  `tools/promo/cursor/` (on Linux the stored ones are used). The same raster is pasted at the recorded hotspot position
  in every frame with a screen; after pasting, the hash of its fully opaque pixels is compared with the raster's.
- `cursor_test_A.mp4`: the cursor test as recorded, with the cursor (`--variants A,B` adds `_B`).
- The silent promo, named by `montage.output` in `scenes.json` (`promo_v3_silent.mp4`): the hook (mod frames up to the close, checked against the vanilla
  take by PSNR and by cursor positions, 5 vanilla-only frames, a wipe with cubic ease-out, mod left, vanilla right), the
  scenes with hard cuts, the end card over the blurred last scene. Title and card use Inter (SIL OFL 1.1,
  `tools/promo/fonts/OFL.txt`). Besides the cursor, the title, the card and the hook wipe nothing is drawn.
- `<promo>.timeline.csv`: for every output frame its segment, source clip and clip frame. `sfx.py` reads it.
- `scenes/`: every clip used, with cursor A (skipped with `--no-scenes`).

## Sound

`sfx.py` (numpy and ffmpeg) puts sounds under the silent promo. What plays is described in `tools/promo/sfx.json`; when it
plays comes only from the logs: `timeline.csv` of the montage and `frames.csv` of the clips (first and last frame with a
screen, length of the opening, `rate` of every frame, first frame of the hook wipe).

- Recipes: `assemble` on every open, `glass`, `explosion`, `burn`, `dissolve`, `vortex` on the close of the scene listed in
  `effects`, `suck` ending exactly on the break of a glass close, `wipe` whose loudness, pitch and panning follow the line.
- Layer fields: `sound` (path in the asset index without `minecraft/sounds/` and `.ogg`), `gain` (dB), `pitch` (speed),
  `at` (delay, s), `from` and `dur` (part of the source, s), `env` (points `[position, level]`), `pan` `[start, end]`, `spin`
  (turns per second), `reverse`, `end` (the layer ends on the event). `level` is the loudest 400 ms of the whole recipe in
  LUFS before the mix gain, `soften` is a high cut `[from, to]` in Hz.
- Slow motion: the playback position is the integral of the per-frame `rate`, so speed and pitch fall and come back together
  with the picture.
- Mix: 48 kHz stereo, every layer has a fade-in and a fade-out, stems are cut at `sceneTail` after a hard cut, a look-ahead
  true-peak limiter, gain to `targetLufs`. The ceiling is lowered until the encoded AAC also stays below -3 dBTP.
- Output next to the video: `promo_v3.mp4` (picture copied, AAC 192 kbps), `sfx_mix.wav`, `sfx.txt` (levels and checks),
  `sync.csv` (event frame against the first audible sample, shift after AAC), `sounds.csv` (assets used with their sha1).

The sounds are read from the local Minecraft asset cache (Loom or the launcher). They belong to Mojang, are not CC0 and are
not in this repository; only their names are.

## Checks written by the recorder

- `check clock`: every frame advances the mod's effect clock by exactly the planned step (1/3 tick, less in slow motion).
- `check tooltip`: while the cursor rests for 0.3 s or more with a tooltip, the tooltip must not move.
- `check cursor`: the cursor is shown exactly in the frames with an open screen, first at the window centre.
- `check click`: pause before, hold and pause after, and whether they came from a recording.
- `check smooth`: 8 shards of the close effect are sampled every frame; the ratio between their speeds on neighbouring
  frames (per tick of effect time) shows jerks; reported separately for slow motion and normal speed.
- `<clip>.moves.csv`: path length vs straight line, overshoots, speed peaks and minima per move;
  `<clip>.clicks.csv`: the click numbers; `<clip>.frames.csv`: everything per frame.
