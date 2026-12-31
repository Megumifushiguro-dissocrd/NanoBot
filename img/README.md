# /img — brand assets

`logo.png` is the Nano Bot logo (source of truth, 2048×2048 PNG).

It is used in two places:

1. **Launcher icon** — the white mark on the black background is built into
   every density under `app/src/main/res/` (`mipmap-mdpi` … `mipmap-xxxhdpi`
   legacy square + round icons, `drawable-xxxhdpi/ic_launcher_foreground.png`
   for the adaptive icon and `ic_launcher_monochrome.png` for themed icons).
2. **In-app logo** — bundled as `app/src/main/assets/logo.png` (512×512) and
   shown on the auth screens with the floating entrance animation.

## Replace the logo

1. Put your new PNG here as `img/logo.png` (keep the exact filename).
2. Regenerate the launcher icons and the in-app copy:
   - either run `scripts/make_icons.py` (pure Python 3, no dependencies), or
   - resize by hand into the densities above and copy to
     `app/src/main/assets/logo.png`.
3. Rebuild (`./gradlew assembleDebug`) — the new mark appears on the home
   screen and on the auth screens.
