# android-screen-vr

Turns an Android phone into a display for a cheap (Cardboard-style) VR box,
controlled with a wireless mouse. No head tracking, no external SDKs.

Built for a Samsung Galaxy S21 Ultra in a ~$10 plastic viewer, but should work
on any phone with Android 11+.

## What it does

Two VR modes:

- **VR Screen** — plays a local video or shows a photo, stereo and
  lens-corrected, once per eye. The wireless mouse controls our exit button.
- **Pop-up magnifier** — mirrors the screen through MediaProjection and
  stereo-magnifies one *Samsung pop-up window* (freeform window). Chrome,
  YouTube, most apps work in pop-up view; the mouse drives the pop-up app
  itself while you're in the headset, because the pop-up window can receive
  input directly. Our own magnifier window is `FLAG_SECURE`, so the capture
  feed can never contain the magnifier — no hall-of-mirrors.

**Why not mirror everything?** A phone screen shows one app at a time; a
fullscreen stereoscopic renderer *is* that app, so there'd be nothing left to
mirror. The pop-up window is the one legitimate escape hatch on Android.

## Using it

1. **Calibrate once**: put any app into pop-up view (in Recents, long-press
   the app tile and drag it to "Open in pop-up view"), then in Screen VR tap
   *Calibrate pop-up area* and drag the corner dots over the pop-up window.
2. **Enter VR**: tap *Magnify pop-up window (VR)*, accept the one system
   capture-consent dialog, drop the phone in the box.
3. Or tap *Watch video / View photo / Resume last media* — no capture needed.
4. **Leave VR**: the notification's *Stop VR* action, press the Exit VR
   button (mouse, VR Screen mode), or double-press volume-down.

Lens sliders (distortion k1/k2, eye separation, zoom) live on the main screen.

## Known limitations

- DRM apps (Netflix etc.) capture as black — Android rule, cannot be fixed.
- One consent tap per pop-up session (Android requirement).
- Screen off/lock ends mirroring.
- Calibration coordinates assume landscape; the calibrator forces landscape.
- Mouse support in pop-up mode depends on One UI delivering mouse input to
  freeform windows (it does on One UI 5/6).

## Building

Windows with JDK 17 + Android SDK (platform 34). This repo carries a
`.toolchain/env.ps1` helper; set `JAVA_HOME`/`ANDROID_HOME` yourself on
other systems.

```pwsh
.\gradlew.bat :app:assembleDebug   # app\build\outputs\apk\debug\app-debug.apk
.\gradlew.bat :app:testDebugUnitTest
```

Install by hand: `adb install app-debug.apk` (or enable unknown sources and
open the APK on the phone). Prebuilt APKs ship as GitHub releases.

## Design docs

See `docs/superpowers/specs/2026-12-04-screen-vr-design.md` (design decisions,
including why whole-phone mirroring is physically impossible without root) and
`docs/superpowers/plans/2026-12-04-screen-vr.md` (implementation plan).
