package dev.mygboard.extension.theme;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.PowerManager;
import android.os.UserManager;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * Thread-safe, direct-boot-aware preferences for My Gboard Studio.
 * Stores active dark/light presets plus granular per-setting overrides and supports JSON import/export.
 */
public final class StudioPrefs {
    public static final String PREFS_NAME = "mygboard_studio_prefs";

    public static final int TIER_FULL = 0;
    public static final int TIER_BALANCED = 1;
    public static final int TIER_SOLID = 2;

    public static final int THEME_AUTO = 0;
    public static final int THEME_DARK = 1;
    public static final int THEME_LIGHT = 2;

    public static final int ACCENT_PRESET = -1;
    public static final int ACCENT_MONET = 0;
    public static final int ACCENT_BLUE = 1;
    public static final int ACCENT_RED = 2;
    public static final int ACCENT_EMERALD = 3;
    public static final int ACCENT_AMBER = 4;
    public static final int ACCENT_VIOLET = 5;
    public static final int ACCENT_CYAN = 6;
    public static final int ACCENT_CUSTOM = 7;
    public static final int ACCENT_MATCH_KEYS = 8;

    public static final int SPRING_SUBTLE = 0;
    public static final int SPRING_NORMAL = 1;
    public static final int SPRING_BOUNCY = 2;

    public static final int POPUP_GLASS = 0;
    public static final int POPUP_STOCK = 1;

    public static final int HAPTIC_STOCK = 0;
    public static final int HAPTIC_SUBTLE = 1;
    public static final int HAPTIC_CRISP = 2;
    public static final int HAPTIC_OPLUS = 3;

    public static final int OVERRIDE_AUTO = -1;

    public static final String KEY_ENABLED = "enabled";
    public static final String KEY_DARK_PRESET = "dark_preset";
    public static final String KEY_LIGHT_PRESET = "light_preset";
    public static final String KEY_VISUAL_TIER = "visual_tier";
    public static final String KEY_THEME_MODE = "theme_mode";
    public static final String KEY_BLUR_RADIUS = "blur_radius_px";
    public static final String KEY_SURFACE_TINT = "surface_tint_pct";
    public static final String KEY_PANEL_OPACITY = "panel_opacity";
    public static final String KEY_KEY_OPACITY = "key_opacity";
    public static final String KEY_PANEL_CORNER_DP = "panel_corner_dp";
    public static final String KEY_KEY_CORNER_DP = "key_corner_dp";
    public static final String KEY_BORDER_WIDTH_TENTHS = "border_width_tenths";
    public static final String KEY_CONTOUR_ENABLED = "contour_enabled";
    public static final String KEY_CONTOUR_INTENSITY = "contour_intensity";
    public static final String KEY_PANEL_TOP_GLOW = "panel_top_glow";
    public static final String KEY_KEY_CONTOUR = "key_contour";
    public static final String KEY_ENTER_ACCENT_MODE = "enter_accent_mode";
    public static final String KEY_ENTER_STYLE = "enter_style";
    public static final String KEY_ENTER_CUSTOM_COLOR = "enter_custom_color";
    public static final String KEY_ENTER_MONET_BOOST = "enter_monet_boost";
    public static final String KEY_FONT_FAMILY = "font_family";
    public static final String KEY_TEXTURE_MODE = "texture_mode";
    public static final String KEY_BEVEL_MODE = "bevel_mode";
    public static final String KEY_HARD_SHADOW_MODE = "hard_shadow_mode";
    public static final String KEY_BOLD_LABELS_MODE = "bold_labels_mode";
    public static final String KEY_UPPERCASE_MODE = "uppercase_mode";
    public static final String KEY_RIM_GLOW_MODE = "rim_glow_mode";
    public static final String KEY_SPRING_PRESS = "spring_press_enabled";
    public static final String KEY_SPRING_STRENGTH = "spring_strength";
    public static final String KEY_SPOTLIGHT = "spotlight_enabled";
    public static final String KEY_NEIGHBOR_GLOW = "neighbor_glow_enabled";
    public static final String KEY_POPUP_MODE = "popup_mode";
    public static final String KEY_SEAMLESS_NAV = "seamless_nav_bar";
    public static final String KEY_OPLUS_HAPTICS = "oplus_haptics_enabled";
    public static final String KEY_HAPTIC_MODE = "haptic_mode";
    public static final String KEY_SPACEBAR_TEXT = "spacebar_text";
    public static final String KEY_PANEL_GRADIENT_PCT = "panel_gradient_pct";
    public static final String KEY_BG_BLUR_PCT = "bg_blur_pct";
    public static final String KEY_RESPECT_POWER_MODE = "respect_power_mode";
    public static final String KEY_HIDE_SUB_LABELS = "hide_sub_labels";
    public static final String KEY_OPPO_ICONS = "oppo_icons_enabled";
    public static final String KEY_SPACEBAR_WAVEFORM = "spacebar_waveform_enabled";
    public static final String KEY_OPPO_FONT = "oppo_font_enabled";
    public static final String KEY_RIGHT_ALIGN_TOOLBAR = "right_align_toolbar";
    public static final String KEY_SIDE_PADDING_DP = "side_padding_dp";
    public static final String KEY_FONT_SCALE_PCT = "key_font_scale_pct";
    public static final String KEY_WRITING_TOOLS_GRADIENT = "writing_tools_gradient_enabled";

    public static final int DEFAULT_BLUR_RADIUS = -1; // auto from preset
    public static final int DEFAULT_PANEL_OPACITY_AUTO = -1;
    public static final int DEFAULT_KEY_OPACITY_AUTO = -1;
    public static final int DEFAULT_PANEL_CORNER_DP = -1;
    public static final int DEFAULT_KEY_CORNER_DP = -1;
    public static final int DEFAULT_CONTOUR_INTENSITY = 80;
    public static final int DEFAULT_CUSTOM_ENTER_COLOR = 0xFF60A5FA;
    public static final int DEFAULT_SIDE_PADDING_DP = 5;
    public static final int DEFAULT_FONT_SCALE_PCT = 100;

    private static final AtomicInteger REVISION = new AtomicInteger(1);
    private static volatile Config cachedConfig;
    // Android keeps only a weak reference to registered listeners.
    private static final SharedPreferences.OnSharedPreferenceChangeListener LISTENER = (sp, key) -> invalidate();
    private static volatile SharedPreferences observed;

    private StudioPrefs() {
    }

    public static boolean isUserUnlocked(Context context) {
        if (context == null) return false;
        try {
            UserManager um = context.getSystemService(UserManager.class);
            return um == null || um.isUserUnlocked();
        } catch (Throwable ignored) {
            return true;
        }
    }

    public static SharedPreferences get(Context context) {
        Context app = context.getApplicationContext();
        if (app == null) app = context;
        SharedPreferences prefs = app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        if (observed != prefs) {
            synchronized (StudioPrefs.class) {
                if (observed != prefs) {
                    if (observed != null) observed.unregisterOnSharedPreferenceChangeListener(LISTENER);
                    prefs.registerOnSharedPreferenceChangeListener(LISTENER);
                    observed = prefs;
                }
            }
        }
        return prefs;
    }

    /** Listener delivery can be deferred. Publish the edit before a caller reads the next snapshot. */
    public static void save(SharedPreferences.Editor editor) {
        int before = revision();
        editor.apply();
        REVISION.compareAndSet(before, before + 1);
    }

    public static void invalidate() {
        REVISION.incrementAndGet();
    }

    public static int revision() {
        return REVISION.get();
    }

    public static Config snapshot(Context context) {
        if (!isUserUnlocked(context)) {
            return Config.DEFAULTS;
        }
        int rev = REVISION.get();
        Config local = cachedConfig;
        if (local != null && local.version == rev) {
            return local;
        }
        synchronized (StudioPrefs.class) {
            rev = REVISION.get();
            if (cachedConfig != null && cachedConfig.version == rev) {
                return cachedConfig;
            }
            SharedPreferences sp = get(context);
            Config built = Config.from(sp, rev);
            cachedConfig = built;
            return built;
        }
    }

    public static void resetPresetOverrides(Context context) {
        SharedPreferences sp = get(context);
        Config cfg = snapshot(context);
        String savedPresets = sp.getString(StudioPresetLibrary.KEY_SAVED_PRESETS, null);
        SharedPreferences.Editor ed = sp.edit().clear()
                .putBoolean(KEY_ENABLED, cfg.enabled)
                .putString(KEY_DARK_PRESET, cfg.darkPresetId)
                .putString(KEY_LIGHT_PRESET, cfg.lightPresetId)
                .putInt(KEY_THEME_MODE, cfg.themeMode);
        if (savedPresets != null && !savedPresets.isEmpty()) {
            ed.putString(StudioPresetLibrary.KEY_SAVED_PRESETS, savedPresets);
        }
        save(ed);
    }

    public static String exportJson(Context context) {
        return StudioBackup.encode(snapshot(context));
    }

    public static boolean importJson(Context context, String rawJson) {
        return StudioBackup.apply(get(context), rawJson);
    }

    public static final class Config {
        public static final Config DEFAULTS = forPreset(StylePreset.ID_LIQUID_GLASS);

        public static Config forPreset(String id) {
            return new Config(null, 0, id);
        }

        public final int version;
        public final boolean enabled;
        public final String darkPresetId;
        public final String lightPresetId;
        public final int visualTier;
        public final int themeMode;
        public final int blurRadiusPx;
        public final int surfaceTint;
        public final int panelOpacity;
        public final int keyOpacity;
        public final int panelCornerDp;
        public final int keyCornerDp;
        public final int borderWidthTenths;
        public final boolean contourEnabled;
        public final int contourIntensity;
        public final boolean panelTopGlow;
        public final boolean keyContour;
        public final int enterAccentMode;
        public final int enterStyle;
        public final int enterCustomColor;
        public final int enterMonetBoost;
        public final int fontFamily;
        public final int textureMode;
        public final int bevelMode;
        public final int hardShadowMode;
        public final int boldLabelsMode;
        public final int uppercaseMode;
        public final int rimGlowMode;
        public final boolean springPressEnabled;
        public final int springStrength;
        public final boolean spotlightEnabled;
        public final boolean neighborGlowEnabled;
        public final int popupMode;
        public final boolean seamlessNavBar;
        public final boolean oplusHapticsEnabled;
        public final int hapticMode;
        public final String spacebarText;
        public final int panelGradientPct;
        public final int bgBlurPct;
        public final boolean respectPowerMode;
        public final boolean hideSubLabels;
        public final boolean oppoIconsEnabled;
        public final boolean spacebarWaveformEnabled;
        public final boolean oppoFontEnabled;
        public final boolean rightAlignToolbar;
        public final int sidePaddingDp;
        public final int fontScalePct;
        public final boolean writingToolsGradientEnabled;

        static Config from(SharedPreferences sp, int version) {
            return new Config(sp, version, StylePreset.ID_LIQUID_GLASS);
        }

        private Config(SharedPreferences sp, int version, String preset) {
            this.version = version;
            enabled = sp == null || sp.getBoolean(KEY_ENABLED, true);
            darkPresetId = sp == null ? preset : sp.getString(KEY_DARK_PRESET, preset);
            lightPresetId = sp == null ? preset : sp.getString(KEY_LIGHT_PRESET, preset);
            visualTier = number(sp, KEY_VISUAL_TIER, TIER_FULL, TIER_FULL, TIER_SOLID);
            themeMode = number(sp, KEY_THEME_MODE, THEME_AUTO, THEME_AUTO, THEME_LIGHT);
            blurRadiusPx = number(sp, KEY_BLUR_RADIUS, OVERRIDE_AUTO, OVERRIDE_AUTO, 100);
            surfaceTint = number(sp, KEY_SURFACE_TINT, OVERRIDE_AUTO, OVERRIDE_AUTO, 100);
            panelOpacity = number(sp, KEY_PANEL_OPACITY, OVERRIDE_AUTO, OVERRIDE_AUTO, 100);
            keyOpacity = number(sp, KEY_KEY_OPACITY, OVERRIDE_AUTO, OVERRIDE_AUTO, 100);
            panelCornerDp = number(sp, KEY_PANEL_CORNER_DP, OVERRIDE_AUTO, OVERRIDE_AUTO, 34);
            keyCornerDp = number(sp, KEY_KEY_CORNER_DP, OVERRIDE_AUTO, OVERRIDE_AUTO, 24);
            borderWidthTenths = number(sp, KEY_BORDER_WIDTH_TENTHS, OVERRIDE_AUTO, OVERRIDE_AUTO, 25);
            contourEnabled = sp == null || sp.getBoolean(KEY_CONTOUR_ENABLED, true);
            contourIntensity = number(sp, KEY_CONTOUR_INTENSITY, DEFAULT_CONTOUR_INTENSITY, 0, 100);
            panelTopGlow = sp == null || sp.getBoolean(KEY_PANEL_TOP_GLOW, true);
            keyContour = sp == null || sp.getBoolean(KEY_KEY_CONTOUR, true);
            enterAccentMode = number(sp, KEY_ENTER_ACCENT_MODE, ACCENT_PRESET, ACCENT_PRESET, ACCENT_MATCH_KEYS);
            enterStyle = number(sp, KEY_ENTER_STYLE, OVERRIDE_AUTO, OVERRIDE_AUTO, StylePreset.ENTER_MATCH);
            enterCustomColor = sp == null ? DEFAULT_CUSTOM_ENTER_COLOR : sp.getInt(KEY_ENTER_CUSTOM_COLOR, DEFAULT_CUSTOM_ENTER_COLOR);
            enterMonetBoost = number(sp, KEY_ENTER_MONET_BOOST, 110, 70, 140);
            fontFamily = number(sp, KEY_FONT_FAMILY, OVERRIDE_AUTO, OVERRIDE_AUTO, StylePreset.FONT_CUSTOM);
            textureMode = number(sp, KEY_TEXTURE_MODE, OVERRIDE_AUTO, OVERRIDE_AUTO, StylePreset.TEXTURE_SCANLINES);
            bevelMode = number(sp, KEY_BEVEL_MODE, OVERRIDE_AUTO, OVERRIDE_AUTO, 1);
            hardShadowMode = number(sp, KEY_HARD_SHADOW_MODE, OVERRIDE_AUTO, OVERRIDE_AUTO, 1);
            boldLabelsMode = number(sp, KEY_BOLD_LABELS_MODE, OVERRIDE_AUTO, OVERRIDE_AUTO, 1);
            uppercaseMode = number(sp, KEY_UPPERCASE_MODE, OVERRIDE_AUTO, OVERRIDE_AUTO, 1);
            rimGlowMode = number(sp, KEY_RIM_GLOW_MODE, OVERRIDE_AUTO, OVERRIDE_AUTO, 1);
            springPressEnabled = sp == null || sp.getBoolean(KEY_SPRING_PRESS, true);
            springStrength = number(sp, KEY_SPRING_STRENGTH, SPRING_NORMAL, SPRING_SUBTLE, SPRING_BOUNCY);
            spotlightEnabled = sp == null || sp.getBoolean(KEY_SPOTLIGHT, true);
            neighborGlowEnabled = sp == null || sp.getBoolean(KEY_NEIGHBOR_GLOW, true);
            popupMode = number(sp, KEY_POPUP_MODE, POPUP_GLASS, POPUP_GLASS, POPUP_STOCK);
            seamlessNavBar = sp == null || sp.getBoolean(KEY_SEAMLESS_NAV, true);
            oplusHapticsEnabled = sp != null && sp.getBoolean(KEY_OPLUS_HAPTICS, false);
            int defaultHaptic = oplusHapticsEnabled ? HAPTIC_OPLUS : HAPTIC_STOCK;
            hapticMode = number(sp, KEY_HAPTIC_MODE, defaultHaptic, HAPTIC_STOCK, HAPTIC_OPLUS);
            String rawSpace = sp == null ? "" : sp.getString(KEY_SPACEBAR_TEXT, "");
            spacebarText = rawSpace == null ? "" : (rawSpace.length() > 24 ? rawSpace.substring(0, 24) : rawSpace);
            panelGradientPct = number(sp, KEY_PANEL_GRADIENT_PCT, 0, 0, 100);
            bgBlurPct = number(sp, KEY_BG_BLUR_PCT, 25, 0, 100);
            respectPowerMode = sp == null || sp.getBoolean(KEY_RESPECT_POWER_MODE, true);
            hideSubLabels = sp != null && sp.getBoolean(KEY_HIDE_SUB_LABELS, false);
            oppoIconsEnabled = sp == null || sp.getBoolean(KEY_OPPO_ICONS, true);
            spacebarWaveformEnabled = sp == null || sp.getBoolean(KEY_SPACEBAR_WAVEFORM, true);
            oppoFontEnabled = sp == null || sp.getBoolean(KEY_OPPO_FONT, true);
            rightAlignToolbar = sp != null && sp.getBoolean(KEY_RIGHT_ALIGN_TOOLBAR, false);
            sidePaddingDp = number(sp, KEY_SIDE_PADDING_DP, DEFAULT_SIDE_PADDING_DP, 0, 16);
            fontScalePct = number(sp, KEY_FONT_SCALE_PCT, DEFAULT_FONT_SCALE_PCT, 75, 130);
            writingToolsGradientEnabled = sp != null && sp.getBoolean(KEY_WRITING_TOOLS_GRADIENT, false);
        }

        public StylePreset activePreset(boolean dark) {
            return StylePreset.byId(dark ? darkPresetId : lightPresetId);
        }

        public int resolvedBlurRadius(boolean dark) {
            StylePreset p = activePreset(dark);
            return blurRadiusPx >= 0 ? blurRadiusPx : p.blurRadiusPx;
        }

        public int resolvedPanelCornerDp(boolean dark) {
            StylePreset p = activePreset(dark);
            return panelCornerDp >= 0 ? panelCornerDp : p.panelCornerDp;
        }

        public int resolvedKeyCornerDp(boolean dark) {
            StylePreset p = activePreset(dark);
            return keyCornerDp >= 0 ? keyCornerDp : p.keyCornerDp;
        }

        public int resolvedSurfaceTint(boolean dark) {
            if (surfaceTint >= 0) return surfaceTint;
            return StylePreset.ID_MATERIAL_SOFT.equals(activePreset(dark).id) ? 65 : 0;
        }

        public int resolvedPanelOpacity(boolean dark) {
            StylePreset p = activePreset(dark);
            return panelOpacity >= 0 ? panelOpacity : p.panelOpacityPct;
        }

        public int resolvedKeyOpacity(boolean dark) {
            StylePreset p = activePreset(dark);
            return keyOpacity >= 0 ? keyOpacity : p.keyOpacityPct;
        }

        public float resolvedBorderWidthDp(boolean dark) {
            StylePreset p = activePreset(dark);
            return borderWidthTenths >= 0 ? (borderWidthTenths / 10f) : p.borderWidthDp;
        }

        public int resolvedEnterStyle(boolean dark) {
            StylePreset p = activePreset(dark);
            return enterStyle >= 0 ? enterStyle : p.enterStyle;
        }

        public int resolvedFontFamily(boolean dark) {
            StylePreset p = activePreset(dark);
            return fontFamily >= 0 ? fontFamily : p.fontFamily;
        }

        public int resolvedTextureMode(boolean dark) {
            StylePreset p = activePreset(dark);
            return textureMode >= 0 ? textureMode : p.textureMode;
        }

        public boolean resolvedRimGlow(boolean dark) {
            if (!contourEnabled) return false;
            return rimGlowMode >= 0 ? (rimGlowMode == 1) : activePreset(dark).rimGlow;
        }

        public boolean resolvedBevelLip(boolean dark) {
            return bevelMode >= 0 ? (bevelMode == 1) : activePreset(dark).bevelLip;
        }

        public boolean resolvedHardShadow(boolean dark) {
            return hardShadowMode >= 0 ? (hardShadowMode == 1) : activePreset(dark).hardShadow;
        }

        public boolean resolvedBoldLabels(boolean dark) {
            return boldLabelsMode >= 0 ? (boldLabelsMode == 1) : activePreset(dark).boldLabels;
        }

        public boolean resolvedUppercaseKeys(boolean dark) {
            return uppercaseMode >= 0 ? (uppercaseMode == 1) : activePreset(dark).uppercaseKeys;
        }

        public boolean isPowerSaveActive(Context context) {
            if (!respectPowerMode || context == null) return false;
            try {
                PowerManager pm = context.getSystemService(PowerManager.class);
                return pm != null && pm.isPowerSaveMode();
            } catch (Throwable ignored) {
                return false;
            }
        }

        public int effectiveTier(Context context) {
            if (isPowerSaveActive(context)) {
                return TIER_SOLID;
            }
            return visualTier;
        }

        public boolean effectiveBlur(Context context, boolean dark) {
            return effectiveTier(context) != TIER_SOLID && resolvedBlurRadius(dark) > 0;
        }

        public boolean effectiveContour(Context context, boolean dark) {
            return contourEnabled && effectiveTier(context) != TIER_SOLID && resolvedRimGlow(dark);
        }

        public boolean effectivePanelTopGlow(Context context, boolean dark) {
            return effectiveContour(context, dark) && panelTopGlow;
        }

        public boolean effectiveKeyContour(Context context, boolean dark) {
            return effectiveContour(context, dark) && keyContour;
        }

        public boolean effectiveSpotlight(Context context) {
            return spotlightEnabled && effectiveTier(context) == TIER_FULL;
        }

        public boolean effectiveNeighborGlow(Context context) {
            return neighborGlowEnabled && effectiveTier(context) == TIER_FULL;
        }

        public boolean effectiveSpring(Context context) {
            return springPressEnabled && android.animation.ValueAnimator.areAnimatorsEnabled() && !isPowerSaveActive(context);
        }
    }

    private static int number(SharedPreferences sp, String key, int fallback, int min, int max) {
        int value = sp == null ? fallback : sp.getInt(key, fallback);
        return Math.max(min, Math.min(max, value));
    }
}
