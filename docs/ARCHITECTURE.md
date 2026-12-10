# CutEdit architecture

CutEdit is a single-activity Compose app using a pragmatic Clean Architecture split. Dependencies are
assembled manually in `CutEditApp.AppContainer`, which keeps the build simple and avoids annotation
processor overhead on low-memory machines.

## Layers

```
Compose screens
   │  StateFlow<UiState> / user intents
ViewModels (feature)
   │  pure use cases + repository interfaces
Domain (model, timeline, usecase, repository contracts)
   │
Data (Room, DataStore, private media files, Media3 Transformer)
```

- **core** contains reusable UI, permissions, icons, text rasterisation and the shared video-effect
  factory. It does not know about projects or navigation destinations.
- **domain** has no Android framework dependency for the timeline and editing logic. Timeline maths and
  every edit are pure functions over immutable `Project` data, which is why they are easy to unit test.
- **data** owns Room entities and mappers, private media copies, settings and the Media3 export engine.
- **feature** owns screen state and user actions. ViewModels never touch Views, and Composables never
  perform persistence.
- **navigation** wires routes and ViewModel factories. `main` hosts the five-destination shell;
  `media/new?template=&tab=`, `media/add/{id}`, `template/{id}`, `editor/{id}`, `export/{id}`,
  `music` and `help` are separate destinations. The recipe preview, editor, picker, export,
  library and help are full-screen so the shell bar never competes with their chrome, and the
  preview uses the activity window so the system navigation bar stays dark.
- **Root gate**: `CutEditRoot` reads the onboarding flag from DataStore and shows either the
  first-run intro or the nav host. A failed preference write still continues the session.

## Domain model

```
Project
├── id, name, createdAt, updatedAt, aspect, thumbnailPath
├── assets: List<MediaAsset>          private file URI + origin URI + probe metadata
├── clips: List<VideoClip>            ordered video/photo track
├── audioClips: List<AudioClip>       absolute timeline offsets
├── textOverlays: List<TextOverlay>   absolute start/end + frame-relative geometry
└── exportSettings
```

A `VideoClip` stores source trim points, speed, volume, mute, filter plus its strength,
brightness/contrast/saturation, rotation, four crop insets, fill-frame mode, audio fades and its
incoming transition. `FilterRecipe` turns a preset plus strength into neutral-relative numbers; the
preview builds a colour matrix from it and the exporter builds Media3 effects from the same values.
A clip's timeline duration is derived:

```
timelineDuration = (trimEnd - trimStart) / speed
```

`TimelineCalculator` computes cumulative start/end times, source positions, total duration, snapping
and the clip at a playhead position. This means clip order is the single source of truth; there is no
second copy of timeline positions to drift out of sync.

Audio and text are overlay tracks with absolute timeline times. They can start anywhere and are clipped
to the project duration by the playback/export planners.

## Templates and project creation

`domain/template/Templates.kt` holds two things:

- `TemplateCatalog`, a list of original recipes. Each recipe declares a canvas, a per-clip slot,
  a maximum slot count, a soundtrack id from the packaged catalogue, a grade, a transition, a
  generated cover style/palette and styled text layers.
- `TemplateComposer`, a pure function `(Project, TemplateSpec, MediaAsset?) -> Project`. It trims
  each imported clip to the slot (never past the source duration), applies the grade and incoming
  transition, clamps text timings to the resulting duration, and attaches the copied soundtrack as a
  normal `AudioClip`.

The media picker owns the whole creation transaction because it already owns import. It copies the
chosen visual files into `files/media/<projectId>/`, copies the packaged track through
`MediaRepository.importPackagedAudio`, composes the project and inserts one Room row. If the
soundtrack copy ever fails, the project is still created and the picker reports the omission rather
than claiming a silent success.

The canvas is chosen before import (template canvas or the user's chip selection) and can be changed
later from the editor's Canvas tool. Changing the aspect is a project field only: clips, overlays and
audio keep their source ranges, and both the preview and the export read the same ratio.

## Editing and persistence

`EditProjectUseCases` is the only place where project edits are defined. Every operation returns a new
`Project`, so the editor can push snapshots onto a bounded 40-step undo stack.

- Room has tables for `projects`, `assets`, `clips`, `audio_clips` and `text_overlays`, with foreign keys
  and CASCADE deletes. Schema version 2 adds filter strength, fill-frame, clip audio fades and text
  outlines through an additive `MIGRATION_1_2`. Every new column has a default that reproduces the
  version 1 look, and a null `fillFrame` on an old row means "photo crops, video fits".
- `ProjectDao.saveSnapshot` replaces a project's child rows transactionally.
- Mappers preserve every editable field; a JVM test round-trips all of them and checks corrupt-enum
  fallback.
- Project snapshots deliberately keep imported source files even when a clip is removed, because undo
  can restore that clip. Files are deleted only with the project.
- DataStore stores preferences: editor toggles, default canvas/export preset, onboarding flag.
  Export settings are persisted per project and merged carefully so an export-screen change is not
  overwritten by an older editor snapshot.
- Settings measures storage on `Dispatchers.IO` with `StatFs` and a bounded directory walk. "Clear
  cache" deletes only `cacheDir` children; project media, thumbnails used by project cards and
  exports are untouched.
- `allowBackup=false` keeps Android from copying app data into a cloud backup.

## Preview and playback

`PreviewPlayer` owns one ExoPlayer for the video track and a small set of ExoPlayers for active audio
tracks.

- Video playback loads only the current clip using `MediaItem.ClippingConfiguration`, so full videos are
  never loaded into memory.
- The player is re-seeked when a seek/trim changes the playhead; the ticker derives timeline time from
  `currentPosition / clip.speed`.
- Photos are rendered by Compose/Coil with fill/fit, crop, rotation and colour filters. The per-clip
  `fillFrame` flag drives `ContentScale.Crop` or `ContentScale.Fit`; the player surface uses
  `RESIZE_MODE_ZOOM` or `RESIZE_MODE_FIT` for the matching video case. Extreme crop+rotation
  combinations use different coordinate spaces and can frame slightly differently (noted in README).
- Text overlays are Compose elements above the video, draggable, and bounded to the preview. An
  enabled outline draws a stroke pass under the fill pass, matching the exported bitmap.
- Audio voices are started at the correct source offset and their volume follows fade envelopes. They
  are paused whenever video playback pauses. The video player's own volume is updated from the
  playhead on every tick, so clip fades are audible in preview too.
- Live effects use Media3 `Crop`, `RgbAdjustment`, `RgbMatrix` and `Presentation` where possible, so what
  the editor shows is produced by the same library family as the export.

## Export pipeline

1. `ExportPlanBuilder` validates the project and turns clips into deterministic render segments.
   Segments are split at text start/end and at transition steps. This lets a stateless composition use
   timed alpha ramps and transform effects without custom frame-by-frame rendering.
2. Each video segment becomes an `EditedMediaItem` with a clipped `MediaItem`; photo segments use
   `setImageDurationMs`. Effects include speed, crop, colour matrix, rotation, fit-to-output (driven by
   the clip's `fillFrame` flag, the same flag the preview uses), transition transform, text bitmap
   overlays, alpha and frame-rate limiting. Text is applied after the transition transform so it
   stays stationary during a slide/zoom and is dimmed by a fade, matching the Compose preview.
3. Text overlays are rasterised once per unique segment overlay set by `TextBitmapRenderer`. Export
   uses a tightly cropped bitmap plus an `OverlaySettings` frame anchor, so a long captioned project
   does not retain a full 1080p ARGB bitmap for every distinct caption set.
4. Audio tracks become additional `EditedMediaItemSequence`s, preceded by silence gaps for their
   timeline offsets. Imported music and video clip audio are normalized to 16-bit stereo PCM
   (`ToInt16PcmAudioProcessor` + `ChannelMixingAudioProcessor`) so Transformer's sequence track rules
   hold for mixed photo/video projects. `experimentalSetForceAudioTrack` fills photo-only or muted
   stretches with silence and guarantees an AAC audio track. Gain, fades and speed processors run on
   that normalized signal. A video clip's own fades run only on its first and last segment, so a
   caption split in the middle cannot restart the ramp. Tracks from the built-in sound library are AAC/MP4 assets copied into the
   project folder before import, so they enter this same pipeline as ordinary music files.
5. `Media3VideoExporter` drives `Transformer` with H.264/AAC encoders and reports progress. Portrait
   plans set `setPortraitEncodingEnabled(true)`, so vertical output is genuinely 1080 × 1920 instead of
   landscape frames plus a 90° display matrix that some desktop tools and upload targets ignore. The
   exporter checks that a non-empty file exists before reporting success; failures delete partial
   output.
6. `ExportViewModel` publishes the completed file to `MediaStore.Movies/CutEdit` on Android 10+, falls
   back to FileProvider sharing on older versions, and removes the duplicate app-private copy after a
   successful gallery publish.
7. `ExportForegroundService` holds a `dataSync` foreground notification while encoding so Android treats
   the process as active. It is not a separate encoder service; the export screen's ViewModel owns the
   export coroutine and cancels it if the screen is destroyed.

## Threading

- Room/DataStore and media copying run on `Dispatchers.IO`.
- Media3 Transformer callbacks are marshalled into the ViewModel's main-thread state.
- Timeline maths and export-plan construction are pure and cheap enough to run on the main thread; the
  actual encoding is asynchronous and handled by Transformer.
- ExoPlayer instances are released in `PreviewPlayer.release()` from `EditorViewModel.onCleared()`.

## Failure handling

- Media that cannot be probed is skipped during import with a visible summary; videos with no readable
  duration or unsupported codecs are rejected with a concrete message instead of crashing.
- Stored assets are checked for existence when a project opens. Missing clips are counted, previews show
  "Media unavailable", and the user can remove them without corrupting the timeline.
- Export errors are mapped to human-readable messages for decoder, encoder, storage, I/O and unsupported
  format failures. Cancellation deletes partial files.
- Save failures are surfaced in the editor, and leaving the editor is blocked until the save succeeds.

## Test strategy

JVM tests cover the deterministic core: timeline placement/source mapping, all editing use cases,
export planning/fade maths, Room mapping, the sound catalogue, the template catalogue and the pure
template composer. Instrumented tests cover the real DAO save/load/delete flow and Compose smoke tests
for Home and the picker. There is no device in the build environment, so instrumented tests are
compiled but not executed; this is called out in the README rather than reported as a pass.
