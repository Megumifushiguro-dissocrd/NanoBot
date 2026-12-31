# /img — brand assets

`logo.png` is the Nano Bot logo (source of truth, 2048×2048 PNG).

It is bundled into the app at `app/src/main/assets/logo.png` and shown on the
auth screens (floating entrance animation above the "Nano Bot" wordmark).

## Replace the logo

1. Put your new PNG here as `img/logo.png` (keep the exact filename).
2. Copy it to `app/src/main/assets/logo.png` (overwrite).
3. Rebuild (`./gradlew assembleDebug`) and the new logo appears everywhere
   the in-app logo is used.

Tip: square PNGs with transparency work best. The launcher icon
(`app/src/main/res/`) is a separate vector — replace it via
Android Studio → right-click `res` → New → Image Asset if you want the
home-screen icon changed too.