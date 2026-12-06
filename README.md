# CutEdit

CutEdit is a native Android video editor built with Kotlin and Jetpack Compose. It combines a dark,
premium editing workspace with a multitrack timeline, real ExoPlayer preview playback, and real
H.264/AAC export through Media3 Transformer.

The app is original work. It uses CapCut only as a broad workflow reference and does not include
CapCut branding, assets, source code, or copied layouts.

> **Verification status:** the project compiles, the JVM test suite passes, and a debug APK is
> generated. There was no Android device or emulator available in the build environment, so the
> runtime preview, touch interactions, and export have **not** been device-verified. See
> [Known limitations](#known-limitations).

---

## What is in the app

### Home
- CutEdit branding and a focused "New project" workflow.
- Recent projects from Room, with cover thumbnails, duration, clip count and modified time.
- Search across project names.
- Rename, duplicate and delete with confirmation.
- A designed empty state that starts a first project.
- Settings access.

### Media library
- Videos and photos from `MediaStore`, with thumbnails, duration, resolution and file size.
- Runtime permission handling for Android 8–15, including Android 14 selected-photo access.
- System photo picker fallback / "allow access" recovery card.
- Multi-select up to 30 items, selected-strip with removal, long-press media preview.
- Real import into app-private storage before a project is created.
- "Add media" from inside an existing editor, appending clips without losing the project.

### Editor
- Large aspect-correct preview for video and photos.
- Real play/pause, one-second jump, seek, current time and total duration.
- Zoomable timeline with ruler, thumbnails, playhead, clip selection, trim handles, drag-to-reorder,
  audio lane, text lane, and optional clip badges.
- Undo/redo with coalescing for slider gestures.
- Auto-save, manual save, save-before-leaving, and save-on-stop.
- Portrait and landscape layouts, plus keep-screen-on support.
- Missing-media detection and a safe "remove missing clips" repair action.
- Real-time playback and synced audio-track preview.

### Clip tools
- Trim video and photo duration; trim audio.
- Split at the playhead, delete, duplicate, move earlier/later, and drag-reorder.
- Crop (left/top/right/bottom), rotate 90°, volume, mute, playback speed from 0.25× to 4×.
- Filter presets: Original, Warm, Cool, Vintage, Cinematic and Black & White.
- Brightness, contrast and saturation adjustments with live preview.

### Text and captions
- Add text at the playhead and edit it in place.
- Sans, serif and monospace system font families; size, colour and alignment.
- Draggable position with bounds, optional solid background and background colour.
- Start/end timing controls and duration slider.
- Text is rasterised into the exported MP4 at the exact project resolution.

### Audio
- Import music/audio from the system file picker.
- Timeline-based audio tracks with trim, volume, fade in/out and mute.
- Audio-only preview inside the editor and synced playback with the video preview.
- Audio tracks are mixed into the export, with silence gaps for their timeline offsets.

### Transitions
- Fade, Dissolve, Slide and Zoom incoming transitions.
- Configurable duration between 100 ms and 2 s; the first clip correctly has no incoming transition.
- Fade/Dissolve ramp the outgoing tail to black and the incoming clip up from black; Slide/Zoom
  animate the incoming clip with a frame transform. The preview mirrors these alpha/transform ramps.
- Dissolve is currently a soft fade rather than a true two-frame cross-dissolve (see limitations).

### Export
- 720p or 1080p, 30 or 60 fps, Standard / High / Maximum quality.
- Portrait and landscape output with H.264 video and AAC audio.
- Real progress from Media3 Transformer; cancel removes the partial file.
- Foreground-service keep-alive with progress notification while encoding.
- Explicit failure messages instead of fake success; success is only shown after the file is checked.
- On Android 10+ the result is published to `Movies/CutEdit` in Gallery; on Android 8–9 it stays in app
  storage and is offered through Share. Open and Share actions are provided on every success.

### Storage
- Room database for projects, assets, clips, audio clips and text overlays.
- DataStore preferences for keep-screen-on, auto-save, timeline badges and default export settings.
- Media is copied into app-private project folders (`filesDir/media/<projectId>/`), so projects remain
  readable after the original picker grant expires.
- Project file and thumbnail cleanup on delete; imported files are kept while a project exists so undo
  can restore deleted clips.

---

## Project structure

```
app/src/main/java/com/cutedit/app/
├── core/
│   ├── common/            ids, time formatting, ViewModel factory
│   ├── designsystem/      colour, type, icons, reusable Compose components
│   ├── export/            export foreground service
│   └── media/             permissions, text rasterisation, shared video effects
├── data/
│   ├── export/            export plan, Media3 pipeline, gain processor
│   ├── local/             Room database, entities, DAO, mappers
│   ├── media/             private media storage
│   └── repository/        project, media, settings and thumbnail repositories
├── domain/
│   ├── model/             Project, clips, overlays, settings
│   ├── repository/        repository and exporter contracts
│   ├── timeline/          deterministic timeline calculations
│   └── usecase/           pure editing transformations
├── feature/
│   ├── home/              project library
│   ├── media/             picker and preview dialog
│   ├── editor/            workspace, timeline, panels, preview player, ViewModel
│   ├── export/            export UI and encoder coordination
│   └── settings/          DataStore-backed preferences
├── navigation/            Compose navigation graph
├── CutEditApp.kt          application container / manual dependency injection
└── MainActivity.kt        single-activity host
```

See [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) for the data flow and engine details.

---

## Build

### Requirements
- JDK 17
- Android SDK Platform 35 and Build-Tools 35.0.0
- Android Studio Ladybug or newer is convenient, but Android Studio is not required
- A machine with 4 GB+ RAM; the checked-in Gradle settings are deliberately low-memory

### Command line

1. Create `local.properties` in the repository root (it is intentionally git-ignored):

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

### Android Studio
1. **File → Open** the repository root.
2. Let Gradle sync with JDK 17.
3. Select the `app` configuration and a connected phone, then Run.

### Install on a physical phone
```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Alternatively, copy the APK to the phone and open it; allow "install unknown apps" for the file
manager if Android asks. The debug build is signed with the local Android debug key and is not a
Play Store release.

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

### JVM tests (run in this build)
```bash
./gradlew testDebugUnitTest
```

53 tests across:
- timeline placement, duration, source-position mapping, snapping and range overlap;
- trimming, splitting, duplicating, reordering and transition edge cases;
- text, audio and asset editing;
- export plan boundaries, alpha ramps, short clips, missing media and error messages;
- Room entity round-trips for every persisted clip/audio/text/export field, including corrupt enum
  fallback.

All 53 pass in this build.

### Instrumented tests
```bash
./gradlew connectedDebugAndroidTest
```

Includes a Room project save/load/delete test and Compose smoke tests for Home and the Media Picker.
They compile in this environment, but require a connected device or emulator to run. They were not
executed here.

### Lint
```bash
./gradlew lintDebug
```

---

## Known limitations

These are deliberate boundaries of this version, not hidden fake behavior:

- **No device verification in this environment.** The APK builds and the JVM tests pass, but playback,
  touch gestures, gallery publishing and export were not run on hardware. Test on your phone before
  relying on it for a real edit.
- **Export runs in the app process** with a foreground service keeping it alive. If Android force-stops
  CutEdit or the user swipes it away from Recents, the export can stop. The UI blocks navigating away
  during export without confirmation.
- **Dissolve is exported as a soft fade.** A true cross-dissolve would require overlapping two video
  sequences; the current plan uses a single sequential composition. Fade behaves the same way. Slide
  and Zoom animate the incoming clip but do not overlap the outgoing clip.
- **The video track is sequential.** Clips can be trimmed, split, reordered, duplicated and deleted, but
  not freely positioned or stacked as picture-in-picture. Audio and text are independent overlay tracks.
- **Photo handling.** Photos use the project aspect and `ContentScale.Crop`; crop/rotate/filter are
  applied. Photo duration is 3 s by default and can be changed up to 30 s. Default framing matches the
  MP4 (crop-to-fill), but an extreme crop combined with rotation can frame slightly differently because
  Compose and Media3 transform the image in different coordinate spaces. Video is letterboxed to the
  project frame in both preview and export.
- **Text uses system font families only** (sans, serif, monospace) so there are no bundled font licence
  obligations. There is no stroke/outline, gradient, animation or per-word styling.
- **Original clip audio has volume and mute**, but fade-in/out envelopes are implemented for imported
  audio tracks, not for a video clip's original audio.
- **Export FPS does not invent frames.** 60 fps is requested when selected, but the final frame rate is
  bounded by the source clips and the device encoder. H.264/AAC is the target; HEVC/AV1 source support
  depends on the phone's decoder.
- **Fade and Dissolve dip through black** between the outgoing and incoming clips; they do not overlap
  the two video sequences and do not crossfade the audio mix. Slide and Zoom animate the incoming clip
  only.
- **No CapCut integration.** CapCut has no public editing API, so CutEdit cannot log into, control or
  edit inside CapCut. Use Share after export to send the finished MP4 to CapCut or any other app.
- **No cloud sync or account system.** Everything is local to the device. Uninstalling CutEdit removes
  its projects and private media copies.
- **Release APK is unsigned until you provide a keystore.** The debug APK is ready to install.
- **No downloadable effect packs, keyframes, speed curves, chroma key, masks, or multi-video overlay
  compositing** in this first version.

---

## CapCut

There is no supported public CapCut API for third-party apps to open a project, apply edits, or drive
its timeline. CutEdit therefore does not claim a CapCut connection. The honest workflow is:

1. Edit in CutEdit.
2. Export the MP4.
3. Tap **Share** on the success screen and choose CapCut (or any other installed editor) if you want to
   continue there manually.

The exported file is a standard H.264/AAC MP4, so it is compatible with CapCut's normal import flow.

---

## Privacy

CutEdit does not upload media or analytics. Media stays in app-private storage, Room stores only project
metadata, and exports go to app storage or the device Gallery. No network permission is requested or
needed.
