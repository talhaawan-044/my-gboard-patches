# My Gboard Patches

Custom Morphe patch suite for **Gboard** (`18.8.3.1022711984-release-arm64-v8a`) with a unified **10-preset UI Studio**, deep live customization inside Gboard Settings, and side-by-side installation as **My Gboard**—with zero unnecessary bloat or background servers.

## Add to Morphe Manager

Open on your phone:

```
https://morphe.software/add-source?github=talhaawan-044/my-gboard-patches
```

Or in **Morphe Manager → Patches → Add Source**, enter:

```
talhaawan-044/my-gboard-patches
```

## Included Patches

1. **My Gboard UI Studio** *(enabled by default)*
   - **10 Built-in Presets** (assign separate Dark & Light presets!):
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
   - **Live Settings Studio** (`Gboard Settings → My Gboard Studio`):
     - Live interactive mini-keyboard preview
     - Theme Mode (`Auto` / `Dark` / `Light`) and Visual Tier (`Full` / `Balanced` / `Solid`)
     - Key corner radius, panel top radius, blur radius, panel/key opacity, border width, side padding, font scale
     - Accent color source (`Preset`, `Monet`, swatches, custom `#RRGGBB`, `Match Keys`)
     - Enter button style (`Solid Accent`, `Pill Accent`, `Accent Outline`, `Match Keys`)
     - Font family (`Sans`, `Geometric`, `Monospace`, `Editorial Serif`), bold & uppercase toggles
     - Panel texture (`Clean`, `Dot Matrix`, `Scanlines`)
     - Specular rim glow, 3D keycap bevel lip, hard offset shadow, spring press animation, neighbor glow, minimal popups, seamless nav bar, optional O-Haptics
     - **Export / Import JSON** presets & one-tap override reset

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

```bash
./gradlew :patches:buildAndroid :patches:generatePatchesList
```

## License & Credits

Licensed under the [GPLv3](LICENSE). See [NOTICE](NOTICE) for full attributions.
- [Morphe](https://morphe.software/)
- [`lunar-os/coloros17-gboard-patches`](https://github.com/lunar-os/coloros17-gboard-patches)
