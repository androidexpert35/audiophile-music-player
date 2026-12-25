# Play Store screenshots: Claude Design source

This folder is the editable source of the ten Play Store images in
[`../`](../) (`1-now-playing-hires.png` … `10-equalizer.png`) and of the README
banners `quality-hero.png` and `equalizer-hero.png`. It is an export of the
Claude Design canvas "Audiophile Play Store screenshots", so it does not depend on
the Claude account that made it.

## Layout

| Path | What it is |
|---|---|
| `project/canvas.json` | Canvas layout: board order, positions, titles |
| `project/*.dc.html` | One artboard per image, 1080 × 1920 (README banners: 1920 × 1004 and 1920 × 978) |
| `project/screens/*.png` | Real app captures used inside the artboards (status bar inset, see below) |
| `project/screens/original/*.png` | The same captures as they came from the emulator |
| `inset_statusbar.py` | Script that moves the status-bar clock and icons inward |

| # | Artboard | Image | Headline |
|---|---|---|---|
| 1 | `Main.dc.html` | `1-now-playing-hires.png` | Hear the file. Nothing else. |
| 2 | `Telemetry.dc.html` | `2-telemetry.png` | See the whole signal path. |
| 3 | `UsbDac.dc.html` | `3-usb-dac.png` | Past Android. Into your DAC. |
| 4 | `DSD.dc.html` | `4-dsd.png` | DSD64, DSD128, DSD256. |
| 5 | `DSP.dc.html` | `5-dsp.png` | Rebuild what MP3 left out. |
| 6 | `Home.dc.html` | `6-home.png` | Your music, your folders. |
| 7 | `Songs.dc.html` | `7-songs.png` | Every format, one library. |
| 8 | `QualityTrack.dc.html` | `8-quality-track.png` | Hi-res label. CD inside. |
| 9 | `QualityAlbum.dc.html` | `9-quality-album.png` | Check a whole album at once. |
| 10 | `Equalizer.dc.html` | `10-equalizer.png` | Your headphones, your curve. |
| – | `QualityHero.dc.html` (1920 × 1004) | `quality-hero.png` | Three lossless files. One keeps its promise. |
| – | `EqualizerHero.dc.html` (1920 × 978) | `equalizer-hero.png` | Pull the curve. Hear the change. |

The quality check captures are real results: the app analysed a synthetic album made of
true 24/96 tracks, a CD-rate track upsampled to 24/96 and an MP3 saved again as FLAC.

The equalizer captures show a real curve imported as ParametricEQ text. `equalizer_graph.png`
is the graph cropped from a capture at twice the resolution (2160 × 4800, density 886), so it
stays sharp in the banner. The notification icons were painted out of `original/equalizer.png`.

Images are linked with relative paths (`screens/player_hires.png`), so each
artboard also opens directly in a browser. The `support.js` script is the Claude
Design runtime: it fails to load outside Claude, and the artboard still renders.

## Open it again in Claude Design (any account)

In a Claude Code session in this repo, ask Claude something like:

> Publish `docs/design/play-store/canvas/project` as a new Claude Design canvas,
> keeping every file under `project/` (screens included), then apply my changes.

Claude creates a new canvas from the Claude Design type and uploads these files
with the same paths. Then edit it from the canvas or by asking Claude.

## Rules to keep

- Export size is 1080 × 1920 (9:16), 24-bit PNG, no transparency.
- All copy in English. No price or promo wording ("free", "no ads", "best").
- No real brand names for hardware (the DAC is a generic drawing).
- Font: Roboto / Roboto Mono. A signal-path rail runs across every image at y = 1096.

- Status bar: the emulator screen is square, so its clock and icons sit in the
  corners of the rounded phone frame. Every capture in `screens/` has them moved
  44 px inward and 10 px down (at 1080 px width). Put new captures in
  `screens/original/` and run, from `project/`:
  `uv run --with pillow --with numpy python ../inset_statusbar.py screens/original screens`

After editing, export each artboard to PNG and replace the files in `../`. Headless
Edge or Chrome renders the artboards exactly as the canvas does:
`msedge --headless=new --hide-scrollbars --force-device-scale-factor=1 --window-size=1080,1920 --virtual-time-budget=8000 --screenshot=out.png file:///…/project/Main.dc.html`
