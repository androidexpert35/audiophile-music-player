# Menus, panels and sheets "Editorial": specification

Canvas: https://claude.ai/artifact/GM6GPmbEW58ULXPNnrK55i. Each section below is self-contained:
read §0 and §1 plus the sections of your own task, nothing else.

**Where the numbers are.** `geometry.json` holds the measured position, size, font, colour, fill and
radius of every element, one element per line, keyed by state:

| Key | State | Key | State |
|---|---|---|---|
| `track-options` | song ⋮ | `player-go-to` | player ⋯ |
| `album-options` | album ⋯ | `playlist-picker` | add to playlist |
| `create-playlist` | name a playlist | `queue`, `queue-edit` | queue, edit mode |
| `delete-playlist` | confirm delete | `queue-clear` | confirm clear |
| `sort-closed`, `sort-open` | sort pill and menu | `dsp-info` | how the DSP works |

Format: `k` kind, `n` name, `screen` = surface [x, y, w, h] on the 390 × 844 artboard, `b` = box
**relative to that surface**, `f` = [size sp, weight, tracking], `c` text colour, `r` radius,
`#RRGGBB@nn%` = alpha. 1 px = 1 dp = 1 sp. Read only your key:
`sed -n '/"queue": \[/,/^ \]/p' geometry.json`. Text boxes are glyph boxes, so compare centres.
Images inside a mosaic are sample art, not a requirement. The `*-mockup.html` files are the original
source: open one only if a value is in neither this file nor the JSON, and then `grep` it.

Song, artist, playlist names, counts and the "Tastiera di sistema" block are sample data.

---

## 0. Rules for every surface

### 0.1 Same size on every phone (binding, decided by the user)
390 dp is the **only** reference width. On Oppo, Samsung, Xiaomi, Pixel or any other phone, with any
DPI and any "display size" setting, every element must cover the **same share of the screen width**
as on the 390 px artboard. A physically wider phone shows it proportionally larger, never re-laid out.

- All content is measured inside the shared `AppViewport` (`screen/common/components/AppViewport.kt`),
  which multiplies density by `window width / 390` (clamped 0.8–1.15). Write mockup values unchanged.
  Never convert to 411 or another width, never read `LocalConfiguration.screenWidthDp`, never write a
  second viewport.
- **Every new surface is its own window** (sheet or dialog). Wrap its content in `AppViewport` exactly
  once, inside the window, as `TelemetrySheetContent` does. This works both when the caller sits inside
  a viewport (scale inherited) and when it does not: `LibraryScreen` and `LibraryFacetTracksScreen`
  open their dialogs **outside** `LibraryViewport`.
- **Bundled fonts only.** `MaterialTheme.typography` uses `FontFamily.Default`, which Samsung, Xiaomi
  and Oppo replace with their own font: widths and line breaks would differ. Provide `EditorialRoboto`
  once at the root of each surface (`ProvideTextStyle`) and set size, line height, weight and tracking
  from the tokens. `EditorialRobotoMono` for specs and step numbers. No `MaterialTheme.typography.*`.
- Keep the user's font scale (`useSystemFontScale = true`). At font scale 1.0 sizes are identical
  everywhere. At larger scales text may wrap and surfaces grow and scroll; nothing is cut off.
- Insets and drag thresholds stay in system density. Touch targets ≥ 48 **system** dp, expanded
  without changing the drawn size.
- Windows wider than 448.5 system dp: floating panels centre at `ShellEditorialTokens.MaxWidth`.

### 0.2 Colours
`#090B10` `AudiophileBlack` · `#1E2430` `AudiophileSurfaceContainer` · `#F4F7FF` `AudiophileOnSurface`
· `#BCC6D8` `AudiophileOnSurfaceVariant` · `#6AE7D4` `AudiophilePrimary` · `#06231F`
`LibraryEditorialTokens.OnTeal`. New tokens: menu surface `#1B202B` 94 %, muted icon `#9EA7B8`,
danger fill `#FFB4AB`, danger ink `#3A1E28`.
Hairline: 1 dp, white 8 %. Outline of pills and circles: white 14 % (pill), 12 % (circle button).

### 0.3 Line heights (CSS `normal` = 1.172 × size, unless listed)
9→11 · 11→13 · 12→14 · 13→15 · 14→20 · 15→18 · 16→19 · 19→24 · 21→25 · 26→32 · 32→38.
DSP sheet body: 14→21, steps 15→21.

### 0.4 Motion
Panels and sheets use the spring of `SmoothModalBottomSheet`; the CSS animations in the mockups are
only for the canvas. Popover: scale 0.94 → 1 and fade, `MotionTokens.DurationShort`, origin top-end;
reverse on close; no animation when the animator duration scale is 0.

### 0.5 Icons
To match the mockup, build these as `ImageVector`s (24 × 24 viewport, `addPathNodes`, round caps and
joins, no fill unless stated) in one file `EditorialMenuIcons.kt`. Default stroke 1.9.

| Icon | Path | Stroke |
|---|---|---|
| next | `M4 6h16M4 18h9M4 12h6M15 9.5v7l5.5-3.5z` | 1.9 (tile 22) |
| queue | `M4 6h16M4 12h10M4 18h7M18 13v7M14.5 16.5h7` | 1.9 (tile 22) |
| playlist | `M4 6h11M4 11h11M4 16h6M19 5v11.5M19 5l2.5 1.5M16.5 19a2.5 2.5 0 1 0 0-5 2.5 2.5 0 0 0 0 5z` | 1.9 (tile 22) |
| album | `M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18zM12 14.6a2.6 2.6 0 1 0 0-5.2 2.6 2.6 0 0 0 0 5.2z` | 1.8 |
| person | `M12 12a4 4 0 1 0 0-8 4 4 0 0 0 0 8zM4.5 20.5c.8-3.6 3.8-5.5 7.5-5.5s6.7 1.9 7.5 5.5` | 1.8 |
| chev | `M9 6l6 6-6 6` | 2 |
| down | `M6 9l6 6 6-6` | 2.2 |
| up | `M6 15l6-6 6 6` | 2.2 |
| close | `M6 6l12 12M18 6L6 18` | 2 |
| check | `M5 12.5l4.5 4.5L19 7.5` | 2.2; 2.4 in circles |
| plus | `M12 5v14M5 12h14` | 2 |
| list | `M8 6h12M8 12h12M8 18h12M4 6h.01M4 12h.01M4 18h.01` | 2 |
| grid | `M4 4h6.5v6.5H4zM13.5 4H20v6.5h-6.5zM4 13.5h6.5V20H4zM13.5 13.5H20V20h-6.5z` | 2 |
| edit | `M4 20h4L19 9a2.1 2.1 0 0 0-3-3L5 17z` | 1.9 |
| clear | `M4 6h16M4 12h8M4 18h6M15 14l6 6M21 14l-6 6` | 2 |
| grip | `M5 9h14M5 15h14` | 2 |

The heart, ⋮ and ⋯ triggers keep the icons the app already uses (filled teal heart when liked,
outline `#BCC6D8` otherwise).

---

## 1. The three shared surfaces (`screen/common/components/`)

All numbers in one `EditorialMenuTokens` object (pattern: `LibraryEditorialTokens`).

### 1.1 `EditorialPanelSheet`: floating panel
Same margins and corner as the bottom bar, so the bar seems to open up.
- Built on `SmoothModalBottomSheet`: transparent container, `dragHandle = null`, `DarkSheetProperties`,
  scrim `#05070A` 62 %, `rememberSmoothSheetState(dismissDistance = MotionTokens.SwipeDismissShortSheetDistance)`.
- Side margin 10; bottom = max(14, navigation inset + 4), the same rule as `ShellBottomPanel`; with the
  keyboard open: keyboard top + 10. Corner 30, fill = menu surface, border 1 white 10 %, shadow as
  the shell tokens, padding 8. Wraps its content; scrolls if it would exceed the window.
- No blur: a window cannot sample the screen behind it and at 94 % it would be invisible.

### 1.2 `EditorialPopover`: menu anchored to its trigger
- Edge-to-edge transparent window with the platform dim turned off, its own scrim `#05070A` 45 %, Back
  and outside tap dismiss. Do not use Material `DropdownMenu` (fixed paddings and minimum widths).
- Takes the anchor's bounds **on screen**; convert to the window by subtracting the window root's own
  on-screen position. Top = anchor bottom + 6. End edges aligned (both 16 from the screen edge).
  Opens upwards when there is no room below; stays 16 inside the window; scrolls if taller.
- Draws the trigger again, in its open style, at the anchor's bounds above the scrim, hidden from
  accessibility.
- Corner 22, fill = menu surface, border 1 white 10 %, shadow as 1.1, padding 6. Menu semantics.

### 1.3 `EditorialContentSheet`: full-width sheet
- Same construction as `AudioTelemetryDialog` (read that file once, copy the pattern, **do not edit the
  telemetry package**): top corners 28, fill `#090B10`, outline white 6 %, content padding 20, surface
  behind the navigation bar, fully expanded, close button hides the sheet before dismissing.
- Handle area 28 high, pill 36 × 4 `#F4F7FF` 22 %. Header 6 below. Scrim `#05070A` 72 %.
- Cover wash through the shared `EditorialArtworkWash`: blur 80, image alpha 0.6, height 380, scrim
  `#090B10` 25 % → 60 % at 0.55 → 100 %. Fallback without artwork: navy `#1C2C52` 340 × 260 at
  (−50, −80) and warm `#8A6A2A` circle 200 at (240, −40), both blurred. Fallback colours are parameters.
- Top edge: 64 from the top of the screen, or lower when the content is shorter (picker: 150 in the
  mockup). Status-bar inset wins if larger.

### 1.4 Shared pieces
Dialog buttons: two equal columns, gap 10, height 48, corner 24, 15 sp; left outlined SemiBold, right
filled Bold (teal, or danger). Circle button: 44, fill `#1E2430` 55 %. Section header: 21 sp
ExtraBold + hairline, height 30, gap 12; reuse `LetterHeader`/`SectionHeader` only if they give exactly this.

---

## 2. Song and album options (`track-options`, `album-options`)
`TrackOptionsMenu` keeps its name, trigger and nullable callbacks and gains a **header** argument: the
song, or the album (title, artist, artwork, song count, duration).

- Header: cover 60 corner 12; title 19 ExtraBold one line; artist 13. Song: quality badge
  (`QualityBadge`) + mono spec from `LibraryTrackSpecFormatter`. Album: "9 brani · 58 min", same strings
  as `AlbumEditorialSignalLine`.
- Heart 48 at the end, **only when `onToggleLike` is not null**. It toggles in place; the panel stays open.
- Tiles, in order: Prossimo, In coda, Playlist. One per non-null callback, equal widths, gap 8 (playlist
  detail has two). Fill `#F4F7FF` 7 %, icon teal. Spoken label = the existing full sentence
  (`track_play_next_action`, `track_add_to_queue_action`, `playlist_add_track_action`).
- Rows "Vai all'album" and "Vai all'artista" with the real name under them, 4 apart when both show
  (`OptionNavGap`); omitted when null. No rows →
  the panel ends after the tiles, as in `album-options`.
- Tiles and rows: hide the panel, then run the action once, so two modal windows never overlap.

Call sites: `EditorialTrackRow`, `AlbumEditorialTrackRow`, `PlaylistDetailTrackList`, `TrackArtworkCard`,
`AlbumEditorialTopBar` (needs the album data from `AlbumOverviewScreen`). Keep panel state local to the
row and compose the window only while it is open: list scrolling must not get slower.

## 3. Create and delete playlist (`create-playlist`, `delete-playlist`)
- Create: title, label, field (height 52, corner 26, teal border 1, fill `#090B10` 50 %, 17 sp SemiBold,
  teal cursor). Focus and keyboard open by themselves; Done confirms. "Crea" is disabled while the
  trimmed name is empty: fill `#F4F7FF` 8 %, ink `#9EA7B8`. Name survives rotation, as now.
- Delete: mosaic 52 (`PlaylistArtwork`), name, "24 brani · 1 h 52 min" (same formatting as
  `EditorialPlaylistRow`), title, existing message, Annulla / Elimina (danger).

## 4. Add to playlist (`playlist-picker`)
- Title 26 ExtraBold + close circle. Source line: cover 32 corner 8, "**song** · artist" (one line); for a
  whole album, the album cover, title and artist.
- First row "Nuova playlist" (68 high, hairline on top), teal. Then 72 dp rows: `PlaylistArtwork` 52 corner
  12, name 16 SemiBold, count · duration 12, outlined circle 36 with +. The whole row is the target.
- Tap: the circle turns teal with a check while the sheet closes, then the existing selection event runs
  once; further taps are ignored. Favorites stay excluded (`selectablePlaylistDestinations`).
- No playlists: "Nuova playlist" plus `playlist_picker_empty` under it.
- **New behaviour**, approved with the design. "Nuova playlist" opens the create panel in place of the picker:
  Annulla returns to the picker; Crea creates the playlist, adds the pending song or album, closes
  everything and shows the existing "added" message. If the add fails after the creation: existing error
  message, picker stays open, no second playlist on retry. `LibraryViewModel`: `CreatePlaylist` while
  `playlistPickerTrack != null`. `AlbumOverviewViewModel`: same with `playlistPickerTracks`; it needs
  `CreatePlaylistUseCase` and the two dialog events. Do not change creation from the Library "+".

## 5. Sort (`sort-closed`, `sort-open`): every list that has a sort control
- **The trigger always reads "Ordina" with a chevron**, never the current order: the long labels
  ("Aggiunti di recente") wrapped next to Riproduci and Casuale. It is an outlined pill like Casuale:
  height 44, padding 16 / 12, gap 6, 14 SemiBold, chevron 16, end-aligned.
  It must never wrap or squeeze the other two pills: if the three do not fit (large font, long
  translation) it becomes a 44 circle with only the chevron.
- Open: fill `#222835`, border teal 55 %, text and chevron teal, chevron up.
- One change in `LibrarySortMenuLabel` covers both hosts: `LibrarySongsToolbar` (Songs, facet lists) and
  `LibrarySortToggleRow` (Albums, Artists, Playlists, other sections, grid and list).
- The current order stays in the spoken description (`cd_library_sort`) and in the menu.
- Menu, width 256: caption "Ordina per", three 48 dp rows (selected: teal Bold, teal 8 % wash, check),
  hairline, caption "Vista", segmented Elenco / Griglia (selected: `#F4F7FF` fill, `#090B10` ink).
- A choice applies and closes the menu. The view segment calls `onToggleViewMode` only if it changes.

## 6. Player "go to" (`player-go-to`)
Popover width 276 from the ⋯ of `PlayerHeader`; trigger when open: circle `#F4F7FF` 12 %, teal dots. Row 60:
album cover 44 + title + "Vai all'album"; hairline with 10 above and below (`GoToDividerGap`); one row per
name in `artistChoices`, 4 apart (`GoToRowGap`): the artist photo in a 44 circle (person icon until it loads
or when there is none), name + "Vai all'artista". Album row and hairline only if `canOpenAlbum`. Events
unchanged.

## 7. Queue (`queue`, `queue-edit`, `queue-clear`)
Restyle of `PlaybackQueueSheet`; all behaviour stays (reorder, scroll to current, clear, select).
- Title "Coda", count below, two circles: clear and edit. In edit mode: edit becomes a teal circle with a
  check, clear is disabled at 38 %.
- Flat 62 dp rows, no cards, elevation or position number: cover 46 corner 10, title 15, "artist · album" 12,
  duration 13 tabular. Current: teal 8 % wash corner 14, teal title, `EqualizerBars` on the cover. Reuse
  the parts of `EditorialTrackRow` where they fit.
- Headers "In riproduzione" and "Prossimi brani". Songs already played stay above at 45 % alpha; the
  sheet opens with the "In riproduzione" header at the top of the list. The header row does not scroll.
- Edit mode: headers hidden (reordering relies on it today), leading grip 28, full opacity for all rows.
  The dragged row keeps the current lift, on `#1B202B`, corner 14.
- Clear: confirmation in `EditorialPanelSheet`. Empty queue: existing texts on the same sheet.
- Wash: cover of the current song.

## 8. How the DSP works (`dsp-info`)
Both `DspInfoDialog` uses. Teal kicker "Come funziona" (`settings_dsp_how_it_works`), 32 sp engine name,
close circle (no "Capito" button). Text before the bullets, then "Cosa fa" with the bullets as numbered steps
(circle 28, border teal 55 %, mono number, 2 dp teal 35 % rail, divider white 8 %), then "Quando non interviene"
with the text after the bullets. A section without content is not shown.
Keep using `DspInfoBodyParser`. In both bodies and both languages split the first paragraph as in the
mockup: the sentence that introduces the engine starts a new paragraph and ends with a full stop instead
of a colon. Wash: `#173F3A` and `#1C2C52`, no artwork.

## 9. Strings (IT / EN, both files; reuse existing ones first)

| Use | Italian | English |
|---|---|---|
| sort trigger | Ordina | Sort |
| menu captions | Ordina per · Vista | Sort by · View |
| view | Elenco · Griglia | List · Grid |
| tiles | Prossimo · In coda · Playlist | Play next · Queue · Playlist |
| create button | Crea | Create |
| queue title | Coda | Queue |
| DSP sections | Cosa fa · Quando non interviene | What it does · When it stays off |
| engine names | Lossy Restorer · Hi-Res Remaster | same |

Missing in `values-it` today, so they appear in English:
`player_queue_clear_title` "Svuotare la coda?", `player_queue_clear_message` "Il brano in riproduzione continua, tutti gli
altri vengono rimossi dalla coda.", `player_queue_clear_action` "Svuota", `player_queue_clear_content_description` "Svuota la
coda", `cd_close_playlist_picker` "Chiudi la selezione della playlist". `playlist_picker_description` is no longer used: delete
it. Delete any other string left unused.

## 10. Out of scope
`PlayerOutputMenu` (no screen opens it), `LyricsSheet`, the audio details sheet, error dialogs of `AppBaseScreen`.
