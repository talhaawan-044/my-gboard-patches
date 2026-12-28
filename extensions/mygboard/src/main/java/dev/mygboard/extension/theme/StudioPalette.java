package dev.mygboard.extension.theme;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Color;
import android.os.Build;

/**
 * Resolves the active My Gboard Studio palette from the selected Dark/Light preset,
 * user customization overrides, system dark mode, and Android 12+ Monet wallpaper colors.
 */
public final class StudioPalette {
    public final boolean dark;
    public final int tier;
    public final String presetId;
    public final int panelFill;
    public final int letterKeyFill;
    public final int modifierKeyFill;
    public final int modifierActivatedFill;
    public final int spaceKeyFill;
    public final int circlePillFill;
    public final int chipFill;
    public final int popupFill;
    public final int enterAccent;
    public final int enterForeground;
    public final int enterStyle;
    public final int primaryText;
    public final int secondaryText;
    public final int borderColor;
    public final float borderWidthDp;
    public final float panelContourLineAlpha;
    public final float panelInnerGlowAlpha;
    public final float keyContourLineAlpha;
    public final float keyInnerGlowAlpha;
    public final float circleContourLineAlpha;
    public final float circleInnerGlowAlpha;
    public final float actionContourLineAlpha;
    public final int keyShadowColor;
    public final int textureMode;
    public final int textureTint;
    public final int fontFamily;
    public final boolean rimGlow;
    public final boolean bevelLip;
    public final boolean hardShadow;
    public final boolean boldLabels;
    public final boolean uppercaseKeys;
    public final int configVersion;

    private StudioPalette(
            boolean dark,
            int tier,
            String presetId,
            int panelFill,
            int letterKeyFill,
            int modifierKeyFill,
            int modifierActivatedFill,
            int spaceKeyFill,
            int circlePillFill,
            int chipFill,
            int popupFill,
            int enterAccent,
            int enterForeground,
            int enterStyle,
            int primaryText,
            int secondaryText,
            int borderColor,
            float borderWidthDp,
            float panelContourLineAlpha,
            float panelInnerGlowAlpha,
            float keyContourLineAlpha,
            float keyInnerGlowAlpha,
            float circleContourLineAlpha,
            float circleInnerGlowAlpha,
            float actionContourLineAlpha,
            int keyShadowColor,
            int textureMode,
            int textureTint,
            int fontFamily,
            boolean rimGlow,
            boolean bevelLip,
            boolean hardShadow,
            boolean boldLabels,
            boolean uppercaseKeys,
            int configVersion) {
        this.dark = dark;
        this.tier = tier;
        this.presetId = presetId;
        this.panelFill = panelFill;
        this.letterKeyFill = letterKeyFill;
        this.modifierKeyFill = modifierKeyFill;
        this.modifierActivatedFill = modifierActivatedFill;
        this.spaceKeyFill = spaceKeyFill;
        this.circlePillFill = circlePillFill;
        this.chipFill = chipFill;
        this.popupFill = popupFill;
        this.enterAccent = enterAccent;
        this.enterForeground = enterForeground;
        this.enterStyle = enterStyle;
        this.primaryText = primaryText;
        this.secondaryText = secondaryText;
        this.borderColor = borderColor;
        this.borderWidthDp = borderWidthDp;
        this.panelContourLineAlpha = panelContourLineAlpha;
        this.panelInnerGlowAlpha = panelInnerGlowAlpha;
        this.keyContourLineAlpha = keyContourLineAlpha;
        this.keyInnerGlowAlpha = keyInnerGlowAlpha;
        this.circleContourLineAlpha = circleContourLineAlpha;
        this.circleInnerGlowAlpha = circleInnerGlowAlpha;
        this.actionContourLineAlpha = actionContourLineAlpha;
        this.keyShadowColor = keyShadowColor;
        this.textureMode = textureMode;
        this.textureTint = textureTint;
        this.fontFamily = fontFamily;
        this.rimGlow = rimGlow;
        this.bevelLip = bevelLip;
        this.hardShadow = hardShadow;
        this.boldLabels = boldLabels;
        this.uppercaseKeys = uppercaseKeys;
        this.configVersion = configVersion;
    }

    public static boolean resolveDarkMode(Context context, StudioPrefs.Config cfg) {
        if (cfg.themeMode == StudioPrefs.THEME_DARK) return true;
        if (cfg.themeMode == StudioPrefs.THEME_LIGHT) return false;
        if (context == null) return true;
        int mask = context.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return mask == Configuration.UI_MODE_NIGHT_YES;
    }

    public static int accentFor(Context context, StudioPrefs.Config cfg, int source, boolean dark) {
        StylePreset preset = cfg.activePreset(dark);
        StylePreset.ModePalette mode = dark ? preset.dark : preset.light;
        switch (source) {
            case StudioPrefs.ACCENT_BLUE: return dark ? 0xFF60A5FA : 0xFF2563EB;
            case StudioPrefs.ACCENT_RED: return 0xFFD71921;
            case StudioPrefs.ACCENT_EMERALD: return dark ? 0xFF10B981 : 0xFF059669;
            case StudioPrefs.ACCENT_AMBER: return dark ? 0xFFFACC15 : 0xFFB45309;
            case StudioPrefs.ACCENT_VIOLET: return dark ? 0xFFA78BFA : 0xFF7C3AED;
            case StudioPrefs.ACCENT_CYAN: return dark ? 0xFF00F5D4 : 0xFF0284C7;
            case StudioPrefs.ACCENT_CUSTOM: return 0xFF000000 | (cfg.enterCustomColor & 0xFFFFFF);
            case StudioPrefs.ACCENT_MATCH_KEYS:
                return withAlphaRgb(mode.letterRgb, cfg.resolvedKeyOpacity(dark) / 100f);
            case StudioPrefs.ACCENT_MONET:
                return resolveMonetAccent(context, cfg, dark, mode.enterAccent);
            case StudioPrefs.ACCENT_PRESET:
            default:
                if (preset.monetByDefault && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    return resolveMonetAccent(context, cfg, dark, mode.enterAccent);
                }
                return mode.enterAccent;
        }
    }

    private static int resolveMonetAccent(Context context, StudioPrefs.Config cfg, boolean dark, int fallback) {
        if (context != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                int base = HctColorUtil.readSystemMonetAccent(context, dark);
                return cfg.enterMonetBoost >= 100
                        ? HctColorUtil.enhanceColorOsAccent(base, dark)
                        : base;
            } catch (Throwable ignored) {
            }
        }
        return fallback;
    }

    public static StudioPalette resolve(Context context, StudioPrefs.Config cfg) {
        return resolve(context, cfg, resolveDarkMode(context, cfg));
    }

    public static StudioPalette resolve(Context context, StudioPrefs.Config cfg, boolean dark) {
        int tier = cfg.effectiveTier(context);
        StylePreset preset = cfg.activePreset(dark);
        StylePreset.ModePalette mode = dark ? preset.dark : preset.light;

        float intensity = cfg.contourIntensity / 100f;
        boolean rim = tier != StudioPrefs.TIER_SOLID && cfg.resolvedRimGlow(dark);
        boolean bevel = cfg.resolvedBevelLip(dark);
        boolean hardShadow = cfg.resolvedHardShadow(dark);
        boolean bold = cfg.resolvedBoldLabels(dark);
        boolean upper = cfg.resolvedUppercaseKeys(dark);
        int font = cfg.resolvedFontFamily(dark);
        int texture = cfg.resolvedTextureMode(dark);
        int enterStyle = cfg.resolvedEnterStyle(dark);
        float borderWidthDp = cfg.resolvedBorderWidthDp(dark);

        int panelAlphaPct = cfg.resolvedPanelOpacity(dark);
        int keyAlphaPct = cfg.resolvedKeyOpacity(dark);
        float panelAlpha = clamp01(panelAlphaPct / 100f);
        if (tier == StudioPrefs.TIER_SOLID) {
            panelAlpha = 1f;
        }
        float keyAlpha = clamp01(keyAlphaPct / 100f);
        float fnAlpha = Math.max(keyAlpha, preset.id.equals(StylePreset.ID_OBSIDIAN) ? 0.85f : (dark ? 0.14f : 0.62f));
        if (preset.id.equals(StylePreset.ID_OBSIDIAN) && keyAlphaPct == 0) {
            keyAlpha = 0f;
            fnAlpha = dark ? 0.88f : 0.92f;
        }

        int panelFill = withAlphaRgb(mode.panelRgb, panelAlpha);
        int letterKeyFill = withAlphaRgb(mode.letterRgb, keyAlpha);
        int modifierKeyFill = withAlphaRgb(mode.modifierRgb, Math.min(1f, fnAlpha));
        int modifierActivatedFill = withAlphaRgb(mode.modifierActiveRgb, dark ? Math.min(1f, Math.max(fnAlpha, 0.35f)) : 0.96f);
        int spaceKeyFill = withAlphaRgb(mode.spaceRgb, keyAlpha);
        int circlePillFill = withAlphaRgb(mode.pillRgb, Math.max(keyAlpha, dark ? 0.22f : 0.72f));
        int chipFill = withAlphaRgb(mode.chipRgb, Math.max(keyAlpha, dark ? 0.28f : 0.82f));
        int popupFill = withAlphaRgb(mode.popupRgb, dark ? 0.94f : 0.97f);
        int borderColor = withAlphaRgb(mode.borderRgb, mode.borderAlpha);

        int enterAccent = accentFor(context, cfg, cfg.enterAccentMode, dark);
        float tint = cfg.resolvedSurfaceTint(dark) / 100f;
        if (tint > 0) {
            int seed = cfg.enterAccentMode == StudioPrefs.ACCENT_MATCH_KEYS ? mode.enterAccent : enterAccent;
            panelFill = tone(panelFill, seed, tint);
            letterKeyFill = tone(letterKeyFill, seed, tint);
            modifierKeyFill = tone(modifierKeyFill, seed, tint);
            modifierActivatedFill = tone(modifierActivatedFill, seed, tint);
            spaceKeyFill = tone(spaceKeyFill, seed, tint);
            circlePillFill = tone(circlePillFill, seed, tint);
            chipFill = tone(chipFill, seed, tint);
            popupFill = tone(popupFill, seed, tint);
            borderColor = tone(borderColor, seed, tint);
        }
        int enterFg;
        if (cfg.enterAccentMode == StudioPrefs.ACCENT_MATCH_KEYS || enterStyle == StylePreset.ENTER_MATCH) {
            enterStyle = StylePreset.ENTER_MATCH;
            enterAccent = letterKeyFill;
            enterFg = mode.primaryText;
        } else if (enterStyle == StylePreset.ENTER_OUTLINE) {
            // The glyph sits on the panel, not on the accent stroke.
            enterFg = HctColorUtil.contrast(enterAccent, panelFill) >= 4.5 ? enterAccent : mode.primaryText;
        } else {
            enterFg = cfg.enterAccentMode == StudioPrefs.ACCENT_PRESET
                    && HctColorUtil.contrast(mode.enterForeground, enterAccent) >= 4.5
                    ? mode.enterForeground : HctColorUtil.contrastForeground(enterAccent);
        }
        int textureTint = mode.textureTint;
        if (texture != StylePreset.TEXTURE_NONE && Color.alpha(textureTint) == 0) {
            textureTint = withAlphaRgb(mode.primaryText, texture == StylePreset.TEXTURE_DOTS ? 0.12f : 0.065f);
        }

        float pLine = rim ? (dark ? 0.50f : 0.72f) * intensity : 0f;
        float pGlow = rim ? (dark ? 0.14f : 0.22f) * intensity : 0f;
        float kLine = rim ? (dark ? 0.34f : 0.54f) * intensity : 0f;
        float kGlow = rim ? (dark ? 0.10f : 0.18f) * intensity : 0f;
        float cLine = rim ? (dark ? 0.38f : 0.58f) * intensity : 0f;
        float cGlow = rim ? (dark ? 0.12f : 0.18f) * intensity : 0f;
        float aLine = rim ? 0.42f * intensity : 0f;

        return new StudioPalette(
                dark,
                tier,
                preset.id,
                panelFill,
                letterKeyFill,
                modifierKeyFill,
                modifierActivatedFill,
                spaceKeyFill,
                circlePillFill,
                chipFill,
                popupFill,
                enterAccent,
                enterFg,
                enterStyle,
                mode.primaryText,
                mode.secondaryText,
                borderColor,
                borderWidthDp,
                pLine,
                pGlow,
                kLine,
                kGlow,
                cLine,
                cGlow,
                aLine,
                mode.shadowColor,
                texture,
                textureTint,
                font,
                rim,
                bevel,
                hardShadow,
                bold,
                upper,
                cfg.version
        );
    }

    // Preserve the preset's light/dark hierarchy while pulling each surface toward the accent hue.
    private static int tone(int surface, int accent, float amount) {
        float light = (0.21f * Color.red(surface) + 0.72f * Color.green(surface) + 0.07f * Color.blue(surface)) / 255f;
        float shade = 0.55f + 0.45f * light;
        float weight = Math.min(light, 1f - light) * 0.65f + 0.08f;
        float base = light * 255f * (1f - weight);
        return Color.argb(Color.alpha(surface),
                mix(Color.red(surface), base + weight * Color.red(accent) * shade, amount),
                mix(Color.green(surface), base + weight * Color.green(accent) * shade, amount),
                mix(Color.blue(surface), base + weight * Color.blue(accent) * shade, amount));
    }

    private static int mix(int from, float to, float amount) {
        return Math.round(from + (to - from) * amount);
    }

    private static int withAlphaRgb(int rgb, float alpha) {
        int a = Math.max(0, Math.min(255, Math.round(alpha * 255f)));
        return Color.argb(a, (rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF);
    }

    private static float clamp01(float v) {
        return Math.max(0f, Math.min(1f, v));
    }
}
