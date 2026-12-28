# My Gboard Patches

Customize Gboard with a Morphe patch for `18.8.3.1022711984-release-arm64-v8a`. The optional package rename lets you keep stock Gboard alongside **My Gboard**.

<p>
  <img src="assets/screenshots/studio-light.png" width="320" alt="Warm Paper in Studio’s light preset gallery">
  <img src="assets/screenshots/studio-dark.png" width="320" alt="Cyber Neon and the Enter color controls in dark mode">
</p>

These are Android test renders of the Studio editor. The miniature keyboard simulates the backdrop. Actual blur, fonts and key layouts depend on the device and Gboard.

## Try a theme

Open **Gboard Settings → My Gboard Studio**. Select My Gboard as your current keyboard to test changes in the typing field. The keyboard button beside the field switches between typing and the compact preview on taller screens.

1. In **Presets**, choose Auto to follow Android or force Light or Dark. Tap a tile to assign it. Use **Edit dark** or **Edit light** to change the other assignment without switching modes.
2. In **Shape**, adjust corners, spacing, borders, opacity, blur and type. Sliders start at the effective value. **Reset** returns a slider to its preset or Studio default.
3. In **Color**, choose an Enter style and accent. **Accent tint** carries the color into the keyboard surfaces. Material Soft starts at 65%. Choose Match to give Enter the same styling as letter keys.
4. In **Effects**, choose Full, Balanced or Solid. Balanced skips touch lighting. Solid also turns off blur and rims and makes the panel opaque. Spring motion has a separate switch.
5. In **Backup**, copy the settings as JSON or paste a saved setup. Partial imports leave omitted settings alone. Undo restores the setup from before the last import or reset while the editor remains open.

The gallery shows the original designs. Overrides apply to both light and dark modes and stay in place when you switch presets. **Backup → Reset overrides** keeps the two preset assignments, theme mode and Studio switch.

## Add to Morphe Manager

For published releases, open this link on your phone.

```
https://morphe.software/add-source?github=talhaawan-044/my-gboard-patches
```

You can also enter the repository name in **Morphe Manager → Patches → Add Source**.

```
talhaawan-044/my-gboard-patches
```

## Included Patches

1. **My Gboard UI Studio** *(enabled by default)*
   - **Ten built-in presets**
     - **Liquid Glass** — live frosted blur, top/bottom specular rim glow, floating keys
     - **Obsidian** — pure AMOLED black/white borderless flat with high-contrast Enter pill
     - **Nothing Mono** — matte monochrome, dot-matrix panel texture, pill outlines, red Enter
     - **Tactile Keycap** — sculpted 3D bevel keycaps with recessed bottom lip
     - **Material Soft** — Monet wallpaper-toned surfaces and soft pill geometry
     - **Brutalist** — zero-radius grid, crisp 1.5dp outlines, hard offset shadows
     - **Cupertino Air** — airy iOS-inspired neutral keycaps with blue action key
     - **Cyber Neon** — midnight glass shell, cyan hairline borders, scanlines, monospace
     - **Warm Paper** — low-glare parchment & espresso palette with editorial serif glyphs
     - **Retro CRT** — phosphor green terminal frame with scanlines and monospace labels

2. **Package Rename** *(enabled by default)*
   - Renames Gboard's display name to **`My Gboard`** and package name to **`com.mygboard.inputmethod.latin`** so it installs cleanly alongside stock Gboard without root.
   - Both options are editable in Morphe Manager.

## Compatibility

| Requirement | Support |
| --- | --- |
| **Gboard** | `18.8.3.1022711984-release-arm64-v8a` (XAPK recommended); other versions experimental |
| **Live Blur** | Android 12+ with cross-window blur enabled (solid fallback otherwise) |
| **Contour / Spotlight Shaders** | Android 13+ AGSL (software fallback on older versions) |
| **O-Haptics** | OPPO / OnePlus devices with linear motor (optional, off by default) |

## Build Locally

Use JDK 21 and an Android SDK. Set `ANDROID_HOME` or configure `sdk.dir` in `local.properties`. The first build needs network access for Gradle, Android tools and test dependencies.

```bash
sh gradlew :extensions:mygboard:testDebugUnitTest :patches:buildAndroid :patches:generatePatchesList
```

Use `patches/build/libs/patches-<version>.mpp` with Morphe. The files ending in `-sources.mpp` and `-javadoc.mpp` are auxiliary archives. A local build does not update the published source.

### Device checks

Robolectric exercises the editor, palette resolution, preference backups and simulated keyboard views. Before publishing a release, check the target Gboard build on a phone.

- With the keyboard open, change presets and drag a slider. Check that the test field keeps focus and the bottom controls remain reachable.
- Switch between letters, symbols, emoji and clipboard. Check Shift, the language label, Enter and long-press popups.
- Compare Full and Solid, then toggle battery saver. Check the panel and navigation strip against light and dark apps.
- Disable Studio and reopen the keyboard. Confirm the original labels, icons, backgrounds and spacing return.

## License & Credits

Licensed under the [GPLv3](LICENSE). See [NOTICE](NOTICE) for full attributions.
- [Morphe](https://morphe.software/)
- [`lunar-os/coloros17-gboard-patches`](https://github.com/lunar-os/coloros17-gboard-patches)
