# CutEdit

CutEdit is a native Android video editor built with Kotlin and Jetpack Compose. It combines a dark,
premium editing workspace with a real multitrack timeline, ExoPlayer preview playback, an original
offline sound library, and real H.264/AAC export through Media3 Transformer.

The app is original work. CapCut is used only as a broad capability reference; CutEdit does not
include CapCut branding, assets, source code, layouts or music. The bundled instrumentals are
synthesised from scratch by `tools/generate_music.py`.

> **Verification status:** the project compiles, **64 JVM tests pass**, **14 instrumented tests pass
> on an Android 14 emulator**, lint reports **0 errors**, and a debug APK is generated. The shell, onboarding, new hero and
> carousel, import, editor, sound library, template browser and recipe preview, projects, settings,
> help and a 1080p portrait H.264/AAC export were exercised on an Android 14 emulator. Physical
> devices and Android 8–13 permission flows are still untested. See
> [Feature matrix](#feature-matrix) and [Known limitations](#known-limitations).

---

## What is in the app

### Visual system
- Near-black *ink* surfaces, an electric-cyan signal accent, rose/gold/ice supporting accents and soft
  aurora gradients; no light theme and no third-party UI kit.
- **Inter** for UI text and **Space Grotesk** for display headings, bundled as static Latin subsets
  (~276 KB total) with their SIL OFL licences in `app/src/main/assets/licenses/`.
- A nine-step type scale, 12–22 dp rounded surfaces, gradient primary actions with press-scale
  feedback, glass badges and animated tab transitions.
- Edge-to-edge dark system bars; dialogs and the editor keep the same ink surface, and the template
  preview is a real route rather than a dialog window so the system navigation bar stays dark.

### App shell
- Bottom navigation with **Home, Templates, Create, Projects and Settings**; Create is the prominent
  centre action.
- First-run onboarding: three short pages, skippable, stored once in DataStore. It explains the
  local-first design before any permission is requested.
- Portrait phone layout with safe-area handling and 44–48 dp controls.

### Home
- Studio wordmark header and a cinematic **continue editing** hero for the latest draft: cover art,
  category and clip tags, duration, a play orb and a quick add button.
- First-run **aurora hero** with New project, plus tinted quick actions for **Photo video**,
  **Templates** and **Drafts**.
- **Recent edits** carousel of 158 dp cover cards with duration, clip count and modified time; a dashed
  "no drafts yet" banner keeps the empty state honest and compact.
- A "Made for you" rail of original templates that opens the same recipe preview as the Templates
  tab, plus a local-first privacy note.
- The home feed waits for the first Room result before drawing, so a cold start never flashes
  "No drafts yet" over an existing library.

### Templates (11 original recipes)
- A full-width **featured recipe** card, category chips with live counts, search, and a two-column
  grid of generated covers. No stock artwork is bundled.
- Opening a recipe pushes a **full-screen preview** with the cover, canvas, clip and length facts,
  grade, motion, text-layer count, soundtrack and a short explanation of how slots are filled. The
  primary action stays pinned above the navigation bar.
- Using a template creates a **real editable project**: the chosen clips are trimmed to the slot
  length, the grade and transition are applied, two styled text layers are added at their timings,
  and one sound-library track is copied in as a normal audio clip.
- Nothing is flattened. Every trim, text layer, transition and music clip can be changed or deleted
  in the editor afterwards.
- Templates never overwrite source media and never reuse another editor's assets or wording.

### Projects
- Grid and list views, search, and sorting by **Recent**, **Name** or **Longest**.
- Rename, duplicate, delete and open, with a busy state while an operation runs.
- Shared cards with Home so project behaviour is identical in both places.

### Media library
- Videos and photos from `MediaStore`, with thumbnails, duration and resolution.
- Runtime permission handling for Android 8–15, including Android 14 selected-photo access.
- System photo picker fallback and a clear "allow access" recovery card.
- Multi-select up to 30 items (or the template's slot count), selected-strip with removal,
  long-press preview.
- **Canvas presets** at project setup: 16:9, 9:16, 1:1, 4:5 and 3:4, pre-filled from Settings.
- Real import into app-private storage before the project is created.
- "Add media" from inside the editor appends clips without losing the project.

### Editor
- Large aspect-correct preview for video and photos.
- Real play/pause, seek, current time and total duration.
- Zoomable timeline with ruler, thumbnails, playhead, clip selection, trim handles,
  drag-to-reorder, audio lane, text lane and optional clip badges.
- Undo/redo with coalescing for slider gestures.
- Auto-save, manual save, save-before-leaving and save-on-stop; a failed save blocks exit with a
  reason instead of silently discarding work.
- Missing-media detection and a safe "remove missing clips" repair action.
- Synced preview for video, music and text overlays.

### Clip tools
- Trim video and photo duration; trim audio.
- Split at the playhead, delete, duplicate, move earlier/later, drag-reorder.
- Crop (left/top/right/bottom), rotate 90°, volume, mute, speed from 0.25× to 4×.
- Filter presets: Original, Warm, Cool, Vintage, Cinematic, Black & White, Faded, Golden, Teal and Noir.
- Filter strength from 0% to 100%, so a grade can be a hint or the whole look.
- Brightness, contrast and saturation with live preview and reset.
- Fade in and fade out for a clip's own sound, written into the MP4.

### Canvas
- Change the project frame from inside the editor: 16:9, 9:16, 1:1, 4:5 or 3:4.
  Every clip, text layer and music track stays; the preview and the export use the new shape.
- Per-clip **Fill the frame** switch: crop the edges to cover the canvas, or show the whole picture
  with bars. Photos start filled; video starts whole.

### Text
- Add text at the playhead and edit it in place.
- One-tap **Title**, **Caption**, **Label** and **Pop** styles.
- Sans, serif, monospace and display system families; size, colour, alignment.
- Outline (stroke) with four colours, drawn in the preview and the export alike.
- Draggable position, optional solid background and background colour.
- Start/end timing controls and duration slider.
- Duplicate a styled layer in one tap.
- **12 one-tap emoji stickers** that behave like text layers: move, time, style and export.
- Rasterised into the exported MP4 at the exact project resolution.

### Audio
- A built-in sound library with **28 original instrumentals** across Chill, Upbeat, Cinematic,
  Hip-Hop, Electronic, Acoustic and Ambient moods.
- Instant offline preview, search, genre filters and a now-playing dock.
- Library tracks are copied into the project when used, so they trim, fade and export like phone
  audio. The catalogue is listed in `app/src/main/assets/music/library.json`.
- Import music/audio from the system file picker.
- Timeline audio with trim, volume, fade in/out and mute.
- Audio-only preview inside the editor and synced playback with the video preview.
- Audio is mixed into the export, with silence for timeline gaps.

### Transitions
- Fade, Dissolve, Slide and Zoom incoming transitions.
- Configurable 100 ms – 2 s; capped at a third of either neighbour so short clips stay stable.
- The first clip correctly has no incoming transition.
- Fade/Dissolve dip through black; Slide/Zoom animate the incoming clip. They do not overlap two
  video sequences (documented below).

### Export
- 720p or 1080p, 30 or 60 fps, Standard / High / Maximum quality.
- Portrait, landscape, square and portrait-feed output with H.264 video and AAC audio. Vertical projects
  are encoded at their real dimensions (for example 1080 × 1920). If a device encoder rejects portrait
  dimensions, CutEdit retries once with the widely-supported landscape frames plus a 90° rotation flag and
  says so on the export result instead of failing silently.
- Estimated file size and **free-space check** before encoding; a low-storage export is blocked with
  an explanation rather than failing halfway.
- Real progress from Media3 Transformer; cancel removes the partial file.
- Foreground-service keep-alive with progress notification while encoding.
- Explicit failure messages instead of fake success; success is only shown after the file is checked.
- **Preview in app** plays the encoded MP4 before you leave; Open and Share use system apps.
- Android 10+ publishes to `Movies/CutEdit` in Gallery; Android 8–9 keeps the file in app storage and
  offers Share. Open and Share actions are available on success.

### Settings, storage and help
- Editor: keep screen on, auto-save, timeline badges.
- New projects: default canvas (16:9, 9:16, 1:1, 4:5, 3:4), export resolution, frame rate and quality.
- Storage: real project-media size, temporary cache size and free space measured with `StatFs`;
  **Clear cache** removes temporary image files only and keeps project thumbnails, media, originals and
  exports.
- Help & FAQ: searchable answers for editing, gestures, music, export, storage, permissions and
  privacy, plus an honest "working / partial / not in this build" support list.
- Privacy and licence dialogs, version, and Reset preferences.
- `android:allowBackup="false"` so Android does not back app data up to a cloud account.

---

## Feature matrix

Status against the product brief. "Not in this build" means there is no button and no fake result.

| Area | Status | Detail |
|---|---|---|
| App shell + onboarding | **Done** | 5-destination shell, centre Create, first-run intro |
| Home, projects, search | **Done** | Grid/list, sort, rename, duplicate, delete |
| Media import + canvas setup | **Done** | Multi-select, picker fallback, 5 ratios |
| Templates | **Done** | 11 editable recipes, real project generation |
| Safe zones / saved style presets | **Not in this build** | No platform-overlay guides; templates are recipes, not reusable saved presets |
| Sequential video timeline | **Done** | Trim, split, reorder, duplicate, delete, undo/redo |
| Filters / colour adjustment | **Done** | 10 presets with strength, brightness/contrast/saturation, reset |
| Crop / rotate / volume / speed | **Done** | 90° rotation, four-inset crop, 0.25×–4× |
| Canvas ratio + frame fill | **Done** | 5 ratios in the editor, per-clip fill or fit |
| Text layers | **Done** | Styles, outline, duplicate, position, timing, background |
| Music library + phone audio | **Done** | 28 original tracks, offline preview, fades |
| Transitions | **Partial** | Dip/fade and incoming transform, no true overlap |
| Export | **Partial** | Real 720p/1080p H.264 + AAC, size/space checks and in-app result preview; no 4K/HEVC, background export or per-export audio settings |
| Autosave / recovery | **Done** | Debounced save, save-on-stop, blocked exit on failure |
| Settings / storage / help | **Partial** | Defaults, real storage, privacy, licences, searchable FAQ; dark theme and English only, no haptics/feedback form |
| Phone + tablet layouts | **Partial** | Phone portrait is the designed target; landscape editor exists |
| Accessibility | **Partial** | Labels, 48 dp targets, font scaling; no full TalkBack audit |
| Captions / SRT import | **Not in this build** | No parser and no caption track UI |
| Voice-over recorder | **Not in this build** | No microphone pipeline |
| Keyframes / speed curves | **Not in this build** | No keyframe model or renderer |
| Masks / chroma key / blend modes | **Not in this build** | No compositing pipeline |
| Emoji stickers | **Done** | 12 one-tap emoji text layers; no licensed sticker packs |
| Beat detection / auto montage | **Not in this build** | No audio analysis |
| Stabilisation / background removal | **Not in this build** | No processor or model |
| Auto captions / translation / TTS / AI | **Not in this build** | Requires a model or cloud service |
| Cloud sync / accounts | **Not in this build** | Deliberately local-only |
| 4K / HEVC export | **Not in this build** | Device encoder coverage not proven |

---

## Project structure

```
app/src/main/java/com/cutedit/app/
├── core/
│   ├── common/            ids, time/date formatting, storage measurement
│   ├── designsystem/      colour tokens, bundled typography, icons, reusable Compose components
│   ├── export/            export foreground service
│   └── media/             permissions, text rasterisation, shared video effects
├── data/
│   ├── export/            export plan, Media3 pipeline, gain processor
│   ├── local/             Room database, entities, DAO, mappers
│   ├── media/             private media storage
│   └── repository/        project, media, settings and thumbnail repositories
├── domain/
│   ├── model/             Project, clips, overlays, settings, export presets
│   ├── music/             original instrumental catalogue
│   ├── repository/        repository and exporter contracts
│   ├── template/          template catalogue + pure template composer
│   ├── timeline/          deterministic timeline calculations
│   └── usecase/           pure editing transformations and project factory
├── feature/
│   ├── onboarding/        first-run pages
│   ├── shell/             app root, bottom navigation, tab shell
│   ├── home/              recent drafts, quick actions, template strip
│   ├── templates/         template browser, generated covers, recipe preview route
│   ├── projects/          shared project cards/rows/dialogs and Projects tab
│   ├── media/             picker, canvas selector, template banner, preview dialog
│   ├── music/             sound-library browser with offline preview
│   ├── editor/            workspace, timeline, panels, preview player, ViewModel
│   ├── export/            export UI and encoder coordination
│   ├── help/              searchable FAQ and support matrix
│   └── settings/          preferences, storage, privacy and licences
├── navigation/            Compose navigation graph
├── CutEditApp.kt          application container / manual dependency injection
└── MainActivity.kt        single-activity host
```

See [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) for data flow and engine details.

---

## Build

### Requirements
- JDK 17
- Android SDK Platform 35 and Build-Tools 35.0.0
- Android Studio Ladybug or newer is convenient, but not required
- 4 GB+ RAM; the checked-in Gradle settings are deliberately low-memory

### Command line

1. Create `local.properties` in the repository root (git-ignored):

   ```properties
   sdk.dir=/absolute/path/to/Android/Sdk
   ```

2. Build and test:

   ```bash
   export JAVA_HOME=/path/to/jdk-17
   ./gradlew testDebugUnitTest
   ./gradlew assembleDebug
   ```

3. The installable debug APK is written to:

   ```
   app/build/outputs/apk/debug/app-debug.apk
   ```

The APK is not committed. `*.apk` is in `.gitignore`.

### Install on a phone
```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Or copy the APK to the phone and open it, allowing "install unknown apps" for the file manager if
asked. The debug build is signed with the local debug key and is not a Play Store release.

### Release build
A release APK is generated only when a signing configuration is present. Keep keys and passwords out
of git (`*.keystore`, `keystore.properties` are ignored).

```bash
keytool -genkeypair -v -keystore cutedit-release.keystore \
  -alias cutedit -keyalg RSA -keysize 2048 -validity 10000
```

Create `keystore.properties` in the repository root:

```properties
storeFile=cutedit-release.keystore
storePassword=...
keyAlias=cutedit
keyPassword=...
```

Then:
```bash
./gradlew assembleRelease
# app/build/outputs/apk/release/app-release.apk
```

---

## Tests

### JVM tests
```bash
./gradlew testDebugUnitTest
```

**73 tests** across:
- timeline placement, duration, source-position mapping, snapping and range overlap;
- trimming, splitting, duplicating, reordering and transition edge cases;
- filter strength blending, canvas fill defaults, clip audio fades and text duplication;
- text, audio and asset editing;
- export plan boundaries, alpha ramps, short clips, missing media and error messages;
- Room entity round-trips for every persisted clip/audio/text/export field, including corrupt enum
  fallback;
- sound-library catalogue integrity (unique ids, every mood covered, every packaged asset present);
- template integrity (unique ids, packaged soundtracks, supported slot ranges, category coverage) and
  template composition (clip fitting, filter, transition order, text clamping, music asset);
- the portrait-export fallback policy (only encoder failures trigger a rotated compatibility retry).

All 73 pass in this build.

### Instrumented tests
```bash
./gradlew connectedDebugAndroidTest
```

Includes a Room project save/load/delete test, a real **version 1 → 2 migration** test (rows survive and
the new columns reproduce the old look), and Compose smoke tests for Home, the media picker and the
full-screen recipe preview (single-fire Use template, and using it again after returning from the
picker), plus text rasterisation with an outline stroke. **16/16 pass** on the Android 14 emulator used
for this build. The Canvas tool, one-tap text styles, emoji stickers, filter strength and a 720 × 720
export were also exercised by hand on that emulator, and the 1.0.0 debug APK was upgraded in place to
this build to prove the migration.

### Lint
```bash
./gradlew lintDebug
```

---

## Known limitations

These are deliberate boundaries, not hidden fake behaviour:

- **Verified on an emulator, not a phone.** The shell, import, editor, sound library, templates,
  settings and a 1080p portrait export ran on Android 14 x86_64 with software rendering. Real hardware
  encoders, touch feel, Bluetooth audio and Android 8–13 permission flows still need device testing.
- **Portrait phone is the designed target.** The manifest locks the activity to portrait because the
  preview, timeline, template grid and library are designed for it; a landscape editor layout still
  exists in code but is not the primary target.
- **The music library is a bundled original catalogue.** It is not CapCut's catalogue or a streaming
  service and works offline. 28 tracks, no online search. Import your own audio for anything else.
- **Music longer than the video is cut at the last video clip on export.** The timeline keeps the
  whole track for future extension, but the MP4 ends with the video.
- **Export runs in the app process** with a foreground service keeping it alive. Swiping CutEdit out
  of Recents can stop the encoder; the UI warns before leaving during export.
- **Transitions do not overlap two video sequences.** Fade/Dissolve dip through black; Slide/Zoom
  animate the incoming clip. The audio mix is not crossfaded.
- **The video track is sequential.** Clips can be trimmed, split, reordered, duplicated and deleted,
  but not freely positioned or stacked as picture-in-picture. Audio and text are overlay tracks.
- **Photos start crop-to-fill, video starts fit.** The Canvas tool changes either per clip. Crop,
  rotate and filters apply in both cases; an extreme crop plus rotation can differ slightly because
  Compose and Media3 transform images in different coordinate spaces.
- **Text overlays use system font families only** (sans, serif, monospace, display), independent of the
  app's bundled UI fonts: no gradient, animation or per-word styling.
- **Video clip audio has volume, mute and fade in/out.** Only the source's first audio track is used.
- **Stickers are emoji text layers**, not licensed artwork or animated stickers.
- **60 fps does not invent frames.** The final rate is bounded by the source clips and device encoder.
  H.264/AAC is the target; HEVC/AV1 input depends on the phone's decoder.
- **Settings are dark-only and English-only.** There is no theme switch, language picker, preview-quality
  selector, haptics/sound-effect toggle or in-app feedback form. These are listed in Help under
  "Not in this build".
- **No safe-zone guides or saved style presets.** Templates generate editable recipes, but you cannot save
  a custom style for reuse or toggle platform UI safe-zone overlays.
- **Export stays in the foreground.** The success card previews the encoded file in a full-screen player
  and offers system Open/Share, but there is no background export queue, 1440p/4K, HEVC or per-export
  audio-bitrate control.
- **No account, cloud, AI, keyframes, masks, chroma key, stickers, captions/SRT, voice-over, beat
  detection or effect packs.** None of these are exposed as buttons.
- **Release APK is unsigned until you provide a keystore.** The debug APK is ready to install.

---

## CapCut

There is no supported public CapCut API for third-party apps to open a project, apply edits or drive
its timeline. CutEdit therefore does not claim a CapCut connection. The honest workflow is:

1. Edit in CutEdit.
2. Export the MP4.
3. Tap **Share** and choose CapCut (or any installed editor) to continue manually.

The exported file is a standard H.264/AAC MP4, compatible with normal import flows.

---

## Privacy

CutEdit has no network permission, no analytics, no ads and no account. Projects live in a local Room
database, imported copies in app-private storage, and exports in app storage or the device Gallery.
Android backup is disabled so app data is not uploaded by the OS. Media access is requested only to
show the library; the system picker works without broad access. Uninstalling the app removes its
projects and private media copies, not the original gallery files.
