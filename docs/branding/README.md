# Data Manager branding

- [Original full-color logo SVG](../assets/data-manager-logo.svg) · [512 × 512 Play icon PNG](play-icon.png)
- [Feature graphic master](DataManager-Feature.svg) · [1024 × 500 Play feature PNG](play-feature.png)
- [Identity sheet](DataManager-Identity.svg) · [Figma masters](Figma-Masters.svg)
- Adaptive icon masters: [foreground](ic_dm_foreground.svg), [background](ic_dm_background.svg), [monochrome](ic_dm_monochrome.svg).

The APK and AAB use Android vector resources rather than embedding the SVG masters or Play listing exports. Android 8+ launchers apply their own adaptive icon mask. On Android 13+ with a supporting launcher and Themed icons enabled, Android tints the monochrome layer. Otherwise the icon uses the original indigo and multicolor artwork. The Settings logo independently uses the app’s Material color scheme.

To regenerate the listing PNGs from this directory using librsvg and ImageMagick:

```sh
rsvg-convert ../assets/data-manager-logo.svg | magick png:- -strip -define png:compression-level=9 PNG32:play-icon.png
rsvg-convert DataManager-Feature.svg | magick png:- -strip -define png:compression-level=9 PNG24:play-feature.png
```
