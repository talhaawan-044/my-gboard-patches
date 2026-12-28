package dev.mygboard.extension.theme;

/**
 * Defines all 10 built-in My Gboard UI Studio presets with matching dark and light palettes
 * plus default geometry, typography, texture, and visual effect settings.
 */
public final class StylePreset {
    public static final String ID_LIQUID_GLASS = "liquid_glass";
    public static final String ID_OBSIDIAN = "obsidian";
    public static final String ID_NOTHING_MONO = "nothing_mono";
    public static final String ID_TACTILE_KEYCAP = "tactile_keycap";
    public static final String ID_MATERIAL_SOFT = "material_soft";
    public static final String ID_BRUTALIST = "brutalist";
    public static final String ID_CUPERTINO_AIR = "cupertino_air";
    public static final String ID_CYBER_NEON = "cyber_neon";
    public static final String ID_WARM_PAPER = "warm_paper";
    public static final String ID_RETRO_CRT = "retro_crt";

    public static final int FONT_SANS = 0;
    public static final int FONT_GEOMETRIC = 1;
    public static final int FONT_MONO = 2;
    public static final int FONT_SERIF = 3;
    public static final int FONT_CUSTOM = 4;

    public static final int TEXTURE_NONE = 0;
    public static final int TEXTURE_DOTS = 1;
    public static final int TEXTURE_SCANLINES = 2;

    public static final int ENTER_SOLID = 0;
    public static final int ENTER_PILL = 1;
    public static final int ENTER_OUTLINE = 2;
    public static final int ENTER_MATCH = 3;

    public static final class ModePalette {
        public final int panelRgb;
        public final int letterRgb;
        public final int modifierRgb;
        public final int modifierActiveRgb;
        public final int spaceRgb;
        public final int pillRgb;
        public final int chipRgb;
        public final int popupRgb;
        public final int primaryText;
        public final int secondaryText;
        public final int borderRgb;
        public final float borderAlpha;
        public final int enterAccent;
        public final int enterForeground;
        public final int shadowColor;
        public final int textureTint;

        public ModePalette(
                int panelRgb,
                int letterRgb,
                int modifierRgb,
                int modifierActiveRgb,
                int spaceRgb,
                int pillRgb,
                int chipRgb,
                int popupRgb,
                int primaryText,
                int secondaryText,
                int borderRgb,
                float borderAlpha,
                int enterAccent,
                int enterForeground,
                int shadowColor,
                int textureTint) {
            this.panelRgb = panelRgb;
            this.letterRgb = letterRgb;
            this.modifierRgb = modifierRgb;
            this.modifierActiveRgb = modifierActiveRgb;
            this.spaceRgb = spaceRgb;
            this.pillRgb = pillRgb;
            this.chipRgb = chipRgb;
            this.popupRgb = popupRgb;
            this.primaryText = 0xFF000000 | primaryText;
            this.secondaryText = 0xFF000000 | secondaryText;
            this.borderRgb = borderRgb;
            this.borderAlpha = borderAlpha;
            this.enterAccent = enterAccent;
            this.enterForeground = enterForeground;
            this.shadowColor = shadowColor;
            this.textureTint = textureTint;
        }
    }

    public final String id;
    public final String displayName;
    public final String badge;
    public final int keyCornerDp;
    public final int panelCornerDp;
    public final int blurRadiusPx;
    public final int panelOpacityPct;
    public final int keyOpacityPct;
    public final float borderWidthDp;
    public final int enterStyle;
    public final int fontFamily;
    public final int textureMode;
    public final boolean rimGlow;
    public final boolean bevelLip;
    public final boolean hardShadow;
    public final boolean boldLabels;
    public final boolean uppercaseKeys;
    public final boolean monetByDefault;
    public final int swatchColor;
    public final ModePalette dark;
    public final ModePalette light;

    private StylePreset(
            String id,
            String displayName,
            String badge,
            int keyCornerDp,
            int panelCornerDp,
            int blurRadiusPx,
            int panelOpacityPct,
            int keyOpacityPct,
            float borderWidthDp,
            int enterStyle,
            int fontFamily,
            int textureMode,
            boolean rimGlow,
            boolean bevelLip,
            boolean hardShadow,
            boolean boldLabels,
            boolean uppercaseKeys,
            boolean monetByDefault,
            int swatchColor,
            ModePalette dark,
            ModePalette light) {
        this.id = id;
        this.displayName = displayName;
        this.badge = badge;
        this.keyCornerDp = keyCornerDp;
        this.panelCornerDp = panelCornerDp;
        this.blurRadiusPx = blurRadiusPx;
        this.panelOpacityPct = panelOpacityPct;
        this.keyOpacityPct = keyOpacityPct;
        this.borderWidthDp = borderWidthDp;
        this.enterStyle = enterStyle;
        this.fontFamily = fontFamily;
        this.textureMode = textureMode;
        this.rimGlow = rimGlow;
        this.bevelLip = bevelLip;
        this.hardShadow = hardShadow;
        this.boldLabels = boldLabels;
        this.uppercaseKeys = uppercaseKeys;
        this.monetByDefault = monetByDefault;
        this.swatchColor = swatchColor;
        this.dark = dark;
        this.light = light;
    }

    public static final StylePreset[] ALL = new StylePreset[]{
            new StylePreset(
                    ID_LIQUID_GLASS, "Liquid Glass", "Blur + Rim",
                    10, 24, 56, 78, 16, 0.6f, ENTER_SOLID, FONT_GEOMETRIC, TEXTURE_NONE,
                    true, false, false, false, false, true, 0xFF60A5FA,
                    new ModePalette(
                            0x0C1222, 0xE2EBFF, 0xB1C5F4, 0xB1C5F4, 0xE2EBFF, 0xB1C5F4, 0xB1C5F4, 0x1E2538,
                            0xFFFFFF, 0xE6EEFF, 0xFFFFFF, 0.22f, 0xFF60A5FA, 0xFF0B1020, 0x3A000000, 0x20FFFFFF),
                    new ModePalette(
                            0xE2E8F3, 0xFFFFFF, 0xBECCE2, 0xA6BCDD, 0xFFFFFF, 0xFFFFFF, 0xD4E0F2, 0xF8FAFC,
                            0x0F172A, 0x334155, 0xFFFFFF, 0.85f, 0xFF2563EB, 0xFFFFFFFF, 0x1C0F172A, 0x18000000)
            ),
            new StylePreset(
                    ID_OBSIDIAN, "Obsidian", "AMOLED Flat",
                    10, 18, 0, 100, 0, 0f, ENTER_PILL, FONT_SANS, TEXTURE_NONE,
                    false, false, false, false, false, false, 0xFFF5F5F5,
                    new ModePalette(
                            0x000000, 0x141414, 0x141414, 0x262626, 0x141414, 0x141414, 0x181818, 0x181818,
                            0xF5F5F5, 0x9CA3AF, 0x3C3C3C, 0.35f, 0xFFF5F5F5, 0xFF000000, 0x00000000, 0x00000000),
                    new ModePalette(
                            0xFFFFFF, 0xF2F2F2, 0xECECEC, 0xDCDCDC, 0xF2F2F2, 0xECECEC, 0xF0F0F0, 0xF4F4F4,
                            0x111111, 0x525252, 0xD4D4D4, 0.55f, 0xFF111111, 0xFFFFFFFF, 0x00000000, 0x00000000)
            ),
            new StylePreset(
                    ID_NOTHING_MONO, "Nothing Mono", "Dot + Red",
                    20, 22, 0, 100, 100, 1.0f, ENTER_PILL, FONT_MONO, TEXTURE_DOTS,
                    false, false, false, false, true, false, 0xFFD71921,
                    new ModePalette(
                            0x121214, 0x1A1A1D, 0x09090B, 0x27272A, 0x1A1A1D, 0x1A1A1D, 0x18181B, 0x1A1A1D,
                            0xFAFAFA, 0xA1A1AA, 0x38383E, 0.90f, 0xFFD71921, 0xFFFFFFFF, 0x00000000, 0x1EFFFFFF),
                    new ModePalette(
                            0xF4F4F5, 0xFFFFFF, 0xE4E4E7, 0xD4D4D8, 0xFFFFFF, 0xFFFFFF, 0xFFFFFF, 0xFFFFFF,
                            0x09090B, 0x52525B, 0xC8C8D0, 1.0f, 0xFFD71921, 0xFFFFFFFF, 0x00000000, 0x18000000)
            ),
            new StylePreset(
                    ID_TACTILE_KEYCAP, "Tactile Keycap", "3D Bevel",
                    8, 18, 0, 100, 100, 1.0f, ENTER_SOLID, FONT_GEOMETRIC, TEXTURE_NONE,
                    false, true, false, true, false, false, 0xFF10B981,
                    new ModePalette(
                            0x1D212A, 0x2E3442, 0x252A35, 0x3A4152, 0x2E3442, 0x262B36, 0x262B36, 0x2D3340,
                            0xF3F4F6, 0x9CA3AF, 0x444C5E, 0.95f, 0xFF10B981, 0xFF022C22, 0x900B0D12, 0x00000000),
                    new ModePalette(
                            0xDCE2EC, 0xFFFFFF, 0xC6CEDB, 0xB3BDCE, 0xFFFFFF, 0xEEF1F6, 0xEEF1F6, 0xFFFFFF,
                            0x1F2937, 0x4B5563, 0xFFFFFF, 0.92f, 0xFF059669, 0xFFFFFFFF, 0x4264748B, 0x00000000)
            ),
            new StylePreset(
                    ID_MATERIAL_SOFT, "Material Soft", "Monet Pill",
                    14, 28, 0, 100, 100, 0f, ENTER_PILL, FONT_SANS, TEXTURE_NONE,
                    false, false, false, false, false, true, 0xFF2E6F4E,
                    new ModePalette(
                            0x171F1A, 0x26332B, 0x32453A, 0x3E5748, 0x26332B, 0x32453A, 0x232E27, 0x26332B,
                            0xE1F0E6, 0xB5D6C1, 0x4C6355, 0.50f, 0xFF98D6B2, 0xFF0A2B1A, 0x00000000, 0x00000000),
                    new ModePalette(
                            0xE4EFE8, 0xF8FCF9, 0xC5DCD0, 0xB2CFC0, 0xF8FCF9, 0xC5DCD0, 0xFFFFFF, 0xF8FCF9,
                            0x14291D, 0x2C513C, 0xAAC8B6, 0.65f, 0xFF2E6F4E, 0xFFFFFFFF, 0x1614291D, 0x00000000)
            ),
            new StylePreset(
                    ID_BRUTALIST, "Brutalist", "Sharp Grid",
                    0, 0, 0, 100, 100, 1.5f, ENTER_SOLID, FONT_MONO, TEXTURE_NONE,
                    false, false, true, true, true, false, 0xFFFACC15,
                    new ModePalette(
                            0x111111, 0x1C1C1C, 0x282828, 0x3D3D3D, 0x1C1C1C, 0x282828, 0x1C1C1C, 0x1C1C1C,
                            0xFFFFFF, 0xE5E5E5, 0x6E6E6E, 1.0f, 0xFFFACC15, 0xFF000000, 0xFF000000, 0x00000000),
                    new ModePalette(
                            0xF4F4EE, 0xFFFFFF, 0xE2E2DA, 0xCFCFC4, 0xFFFFFF, 0xE2E2DA, 0xFFFFFF, 0xFFFFFF,
                            0x000000, 0x000000, 0x000000, 1.0f, 0xFFFACC15, 0xFF000000, 0xFF000000, 0x00000000)
            ),
            new StylePreset(
                    ID_CUPERTINO_AIR, "Cupertino Air", "Clean iOS",
                    6, 14, 24, 92, 98, 0f, ENTER_SOLID, FONT_SANS, TEXTURE_NONE,
                    false, true, false, false, false, false, 0xFF007AFF,
                    new ModePalette(
                            0x2C2C2E, 0x636366, 0x48484A, 0x8E8E93, 0x636366, 0x48484A, 0x3A3A3C, 0x636366,
                            0xFFFFFF, 0xE5E5EA, 0x8E8E93, 0.30f, 0xFF0A84FF, 0xFFFFFFFF, 0x66000000, 0x00000000),
                    new ModePalette(
                            0xD1D5DB, 0xFFFFFF, 0xABB3BD, 0x949DA8, 0xFFFFFF, 0xFFFFFF, 0xFFFFFF, 0xFFFFFF,
                            0x000000, 0x1C1C1E, 0xA0A8B2, 0.35f, 0xFF007AFF, 0xFFFFFFFF, 0x36000000, 0x00000000)
            ),
            new StylePreset(
                    ID_CYBER_NEON, "Cyber Neon", "Edge Glow",
                    8, 18, 40, 78, 52, 1.0f, ENTER_OUTLINE, FONT_MONO, TEXTURE_SCANLINES,
                    true, false, false, false, true, false, 0xFF00F5D4,
                    new ModePalette(
                            0x060C1A, 0x0F1C34, 0x0C1428, 0x163056, 0x0F1C34, 0x0C1428, 0x0F1C34, 0x0C1528,
                            0xE0FBFC, 0x7DD3FC, 0x00F5D4, 0.38f, 0xFF00F5D4, 0xFF020617, 0x55000000, 0x1400F5D4),
                    new ModePalette(
                            0xF0F9FF, 0xFFFFFF, 0xE0F2FE, 0xBAE6FD, 0xFFFFFF, 0xE0F2FE, 0xFFFFFF, 0xFFFFFF,
                            0x0F172A, 0x0369A1, 0x0EA5E9, 0.45f, 0xFF0284C7, 0xFFFFFFFF, 0x1A0284C7, 0x100284C7)
            ),
            new StylePreset(
                    ID_WARM_PAPER, "Warm Paper", "Editorial",
                    10, 20, 0, 100, 100, 1.0f, ENTER_SOLID, FONT_SERIF, TEXTURE_NONE,
                    false, false, false, false, false, false, 0xFFB45309,
                    new ModePalette(
                            0x211C17, 0x2E2720, 0x26201A, 0x3D3228, 0x2E2720, 0x29221C, 0x29221C, 0x312821,
                            0xF3EADC, 0xC4B49A, 0x483C30, 0.85f, 0xFFD97706, 0xFF1C1814, 0x00000000, 0x00000000),
                    new ModePalette(
                            0xEDE5D6, 0xFCF9F3, 0xE2D8C6, 0xD3C6AE, 0xFCF9F3, 0xF5EFE3, 0xFCF9F3, 0xFCF9F3,
                            0x2C2218, 0x6B5844, 0xCCBEA8, 0.90f, 0xFFB45309, 0xFFFFFBEB, 0x00000000, 0x00000000)
            ),
            new StylePreset(
                    ID_RETRO_CRT, "Retro CRT", "Phosphor",
                    2, 6, 0, 100, 92, 1.0f, ENTER_OUTLINE, FONT_MONO, TEXTURE_SCANLINES,
                    false, false, false, false, true, false, 0xFF22C55E,
                    new ModePalette(
                            0x050D08, 0x09160D, 0x060F09, 0x0F2B18, 0x09160D, 0x07140C, 0x07140C, 0x09160D,
                            0x4ADE80, 0x16A34A, 0x22C55E, 0.46f, 0xFF22C55E, 0xFF041208, 0x00000000, 0x1622C55E),
                    new ModePalette(
                            0xE0EEE0, 0xF4FAF4, 0xD0E4D0, 0xBBDFBB, 0xF4FAF4, 0xD8EAD8, 0xF4FAF4, 0xF4FAF4,
                            0x14532D, 0x15803D, 0x166534, 0.48f, 0xFF15803D, 0xFFFFFFFF, 0x00000000, 0x0F14532D)
            ),
    };

    public static StylePreset byId(String id) {
        if (id != null) {
            for (StylePreset preset : ALL) {
                if (preset.id.equals(id)) {
                    return preset;
                }
            }
        }
        return ALL[0];
    }

    public static int indexOf(String id) {
        if (id != null) {
            for (int i = 0; i < ALL.length; i++) {
                if (ALL[i].id.equals(id)) {
                    return i;
                }
            }
        }
        return 0;
    }
}
