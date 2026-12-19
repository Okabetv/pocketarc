# Compatibility check tools (from the Android check)

These are the tools used on 17-19 December 2026 to check the RPG Maker XP games
on the Android emulator, copied as they were so the iOS simulator check can
reuse them. They contain no game files, saves or screenshots. Paths inside them
are the ones of the Windows PC and of the Android app
(`/data/data/io.github.nelloascioneweb.retrodex/files`); on iOS they must point
to the app's container and the simulator (`xcrun simctl`) instead of `adb`.

## How it worked on Android

The engine loads a preload script before every game. For the check, a
debug build read an override from
`files/retrodex/win32_wrap.ota.rb` (env `RETRODEX_PRELOAD` points to it). The
drivers build that file from the normal `win32_wrap.rb` plus the QA Ruby parts,
push it with `adb push`, `chown`/`restorecon` it to the app user, write the
config to `files/qa/cfg.rb`, and start the game with:

    adb shell am start -n io.github.nelloascioneweb.retrodex/com.mkxpz.MainActivity --es gamePath '<files>/games/<game folder>'

Results are written by the game to `files/qa/<game>/` (`*.txt` logs, `shots/`,
`done.txt` when finished, `fatal.txt` on a Ruby error) and pulled with
`adb pull`. `MSYS_NO_PATHCONV=1` is set because the scripts ran in Git Bash.

## ingame/ (Ruby inside the game + Git Bash drivers)

| File | What it does |
|---|---|
| `qa_core.rb` | Harness core: reads `cfg.rb`, logging, error formatting, hooks `Graphics.update` to start the QA once the game is running; static check of every script for methods/constants that do not exist (missing Ruby/RGSS functions). |
| `x_maps.rb` | Map tour: silences blocking popups, teleports to every map (`$game_temp.player_new_map_id`, middle of the map), waits, takes screenshots, logs errors, events and sprites per map; resumable with `from:` / `append:`. |
| `y_play.rb` | Automatic play: key sequences (`seq`) every N frames, wild and trainer battles, menus, shop, PC, naming, egg and evolution scenes, with screenshots. |
| `y_media.rb` | Opens every image and plays every sound (BGM/ME/BGS/SE), logs what fails to load or decode. |
| `y_snap.rb` | Checks `Graphics.snap_to_bitmap` (screen capture) and the resize factor. |
| `y_strip.rb` | Checks animated Pokémon sprite strips and large bitmaps (Unbreakable Ties). |
| `cfg.rb` | Example config (`{game:, parts: [...], scene:, pl:, from:, append:, se:, big:, bmap:}`). |
| `run.sh` | `run.sh <game> "<parts>" [cfg options]`: builds the preload, pushes it and the config, starts the game. Parts: `maps play data strip audio images snap`. |
| `all.sh` | `all.sh "<games>" maps`: full map tour; detects crash (engine process gone) or hang (no progress for 150 s), saves logcat + screenshot, restarts from the next map. |
| `play.sh` | `play.sh "<games>"`: runs `y_play` from an outdoor map of each game. |
| `media.sh` | `media.sh "<games>" "<parts>"`: runs the media parts while recording logcat. |
| `seq.sh` | The sequence of runs used for the full check. |
| `wait.sh`, `wait2.sh` | Wait for `done.txt`, a crash or a hang, then pull the results. |
| `psheet.sh`, `sheet.py`, `sheet.ps1` | Contact sheets of the screenshots, to review them quickly. |
| `xeno/` | Xenoverse only: `qa_extra.rb` (skip the language prompt), `qa_late.rb` (load achievements like the title screen), `atest*.rb` (BGM playback test), `go.sh` (start Xenoverse with a preload and show the log). |

## harness/ (remote Ruby console and quick tour)

| File | What it does |
|---|---|
| `extra_harness.rb` | Appended to the preload: every 20 frames runs `files/retrodex/cmd.rb` if present and writes the result to `cmd.out`; `RdxHarness.tour(ids, wait)` teleports to the middle of each map and logs it. |
| `cmd.rb` | Example command (teleport to map 441). |
| `h.sh` | Git Bash helpers: `lg` start a game with the preload, `rr 'ruby'` run Ruby in the running game and print the answer, `t A B START…` tap the on-screen pad, `shot`, `rl` (logcat), `put`. |
| `mont.ps1`, `crop.ps1` | Screenshot montage and crop. |

## static/ (Python, on the PC, no emulator)

| File | What it does |
|---|---|
| `rmarshal.py` | Minimal Ruby Marshal 4.8 reader for `.rxdata`. |
| `zipnames.py` | Lists the file names in each game zip (paths of the original zips). |
| `assets.py`, `near.py` | Every image/sound referenced by maps, events and scripts vs the files in the zip (case, extension, near-miss names). |
| `audio.py`, `mid.py`, `se.py` | Audio formats per game, MIDI also present in other formats, large sound effects. |
| `black.py`, `ts.py` | Fully black/transparent PNGs, tileset sizes. |
| `dumps.py`, `evs.py` | Dump `Scripts.rxdata` to `.rb` files; search event scripts. |
| `st.py` | Sprite sheet sizes on the device. |
| `ui.py`, `pad.sh`, `shot.sh` | Read/tap the Android UI tree, press a pad button, take an emulator screenshot. |
