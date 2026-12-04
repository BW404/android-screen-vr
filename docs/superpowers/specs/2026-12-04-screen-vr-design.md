# Design: Screen VR — Samsung S21 Ultra + cheap VR box

Date: 2026-12-04 (v2, after builder check)
Status: approved direction; awaiting plan

## Intent

The user has a cheap Google-Cardboard-style VR box (plastic, two plano-convex
lenses, phone slides in landscape) and a Samsung Galaxy S21 Ultra. They want
an app that makes the phone a usable display inside the headset, controlled
with a wireless Bluetooth mouse. No head tracking.

## The fundamental constraint (learned during design review)

A phone screen shows one thing at a time. A stereo magnifier must render on the
physical screen for the lenses, which means the content it magnifies cannot
simultaneously be the fullscreen foreground app. Therefore "mirror the whole
phone" as originally imagined is physically impossible without root. Two
real solutions exist and both are in scope:

1. **VR Screen mode (self-contained):** our app *is* the screen. Local video
   and photos are decoded into a GL texture and drawn twice — once per eye —
   with barrel-distortion correction. No capture APIs, always works.
2. **Pop-up magnifier mode:** Samsung One UI runs most apps in a floating
   *pop-up (freeform) window*. Our FLAG_SECURE activity sits behind it,
   captures the screen via MediaProjection, and stereo-magnifies the pop-up
   window's region, once per eye. The pop-up window is focusable, so the
   wireless mouse controls the other app from inside the headset. FLAG_SECURE
   hides our own view from the capture, eliminating the feedback loop; the
   shader samples only the pop-up region.

This revision was forced by the finding that plain whole-phone mirroring puts
the mirroring app in the foreground, leaving nothing live to mirror and no
window for the mouse but our own.

## Goals

- Local video and photos rendered stereo in the headset (VR Screen mode).
- Any pop-up-capable app usable in the headset via the magnifier (Pop-up mode).
- Control from inside the headset with a wireless mouse; in VR Screen mode the
  mouse drives our own UI (play/pause, file picker) since our window is
  foreground.
- Tunable lens settings: eye separation (IPD), zoom, distortion strength.
- Single self-contained Kotlin app, no external VR SDKs.

## Non-goals

- Head tracking / IMU rotation.
- 360° media.
- Play Store publishing (sideloaded APK).
- Root, screen injection into unfocusable apps, DRM circumvention.

## Anti-goals (failure modes)

- Being trapped in VR with no way out (exit affordance reachable with mouse).
- Hall-of-mirrors feedback.
- Re-asking capture permission during a session.

## Constraints

- S21 Ultra: Android 13/14 (One UI 5/6). Foreground service of type
  `mediaProjection` and `FOREGROUND_SERVICE_MEDIA_PROJECTION` permission
  required when targeting API 34+; code stays version-guarded. minSdk 30ish;
  final call by builder.
- MediaProjection consent dialog: one tap per session, unavoidable.
- DRM/FLAG_SECURE apps (Netflix etc.) capture as black — document as a known
  limitation.
- Phone screen resolution is user-settable (Samsung defaults FHD+); always
  query `Display.getRealSize()` at runtime.
- In Pop-up mode the user must place the target app in pop-up view manually in
  v1 (one drag from Recents — instructions in-app). Automating the drag via an
  AccessibilityService is an explicit follow-up, not v1.
- Mouse in Pop-up mode: the pop-up window receives the mouse when above our
  activity. Caveat accepted: our own view can't also receive mouse at the same
  moment; in-VR exit for pop-up mode is therefore the stop-notification action
  and volume-key long-press (phone edge is reachable in most boxes).

## Approaches considered

- *Plain whole-phone mirror (v1 idea)* — rejected on the physical constraint
  above.
- *Cardboard SDK / Unity* — rejected: no head tracking wanted, two textured
  quads need nothing they provide.
- *VR Screen only* — simplest, but loses "any app" (the user chose Both).
- *Pop-up magnifier only* — covers browsing/video apps but not local files
  cleanly; weaker as a daily viewer. (Chosen: Both modes, sharing one GL
  stereo engine.)

## Architecture (builder-level calls stated)

- `GLSurfaceView` + GLES 3.0 fragment shader does per-eye warp; one shared
  renderer, two content sources: a decoded media `SurfaceTexture`, or a
  MediaProjection-fed `ImageReader` texture cropped to the pop-up region.
- Pop-up region discovery: v1 = user draws/adjusts a rectangle on the phone
  screen before entering VR (a calibration overlay); the captured texture is
  cropped there. Auto-detection of pop-up windows is a follow-up candidate.
- Settings: SharedPreferences persisted sliders (IPD offset, zoom, distortion
  k1/k2 presets).
- Exit: notification "Stop VR" action; volume-up long-press listener as
  backup; in VR Screen mode, also mouse-driven on-screen exit button in our UI.
- Lifecycle: `MainActivity` (mode picker + settings) → consent (Pop-up mode) →
  `CaptureService` (FGS, mediaProjection type) → `VRActivity` (secure,
  immersive). Clean teardown both ways.

## Parts left to the builder

- Shader math, distortion parameterization, defaults suited to a cheap box.
- Popup-region calibration UX.
- Everything lifecycle; version guards; README build/sign instructions.

## Known limitations (documented in README)

- DRM apps (Netflix, etc.) appear black in Pop-up mode.
- One consent tap per Pop-up session.
- Pop-up view support depends on the target app (most Samsung apps fine).
- Screen off/lock ends mirroring.

## Repository

GitHub CLI authenticated as `BW404`. Repo `BW404/android-screen-vr`,
**public** (user's choice). Push after implementation.
