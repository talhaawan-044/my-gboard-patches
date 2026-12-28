package dev.mygboard.extension.theme;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.PowerManager;
import android.os.UserManager;

import org.json.JSONObject;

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

    public static final int OVERRIDE_AUTO = -1;

    public static final String KEY_ENABLED = "enabled";
    public static final String KEY_DARK_PRESET = "dark_preset";
    public static final String KEY_LIGHT_PRESET = "light_preset";
    public static final String KEY_VISUAL_TIER = "visual_tier";
    public static final String KEY_THEME_MODE = "theme_mode";
    public static final String KEY_BLUR_RADIUS = "blur_radius_px";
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
    private static volatile int cachedRevision = -1;
    private static volatile boolean listenerRegistered;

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
        if (!listenerRegistered) {
            synchronized (StudioPrefs.class) {
                if (!listenerRegistered) {
                    prefs.registerOnSharedPreferenceChangeListener((sp, key) -> invalidate());
                    listenerRegistered = true;
                }
            }
        }
        return prefs;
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
        if (local != null && cachedRevision == rev) {
            return local;
        }
        synchronized (StudioPrefs.class) {
            rev = REVISION.get();
            if (cachedConfig != null && cachedRevision == rev) {
                return cachedConfig;
            }
            SharedPreferences sp = get(context);
            Config built = Config.from(sp, rev);
            cachedConfig = built;
            cachedRevision = rev;
            return built;
        }
    }

    public static void resetPresetOverrides(Context context) {
        get(context).edit()
                .putInt(KEY_BLUR_RADIUS, OVERRIDE_AUTO)
                .putInt(KEY_PANEL_OPACITY, OVERRIDE_AUTO)
                .putInt(KEY_KEY_OPACITY, OVERRIDE_AUTO)
                .putInt(KEY_PANEL_CORNER_DP, OVERRIDE_AUTO)
                .putInt(KEY_KEY_CORNER_DP, OVERRIDE_AUTO)
                .putInt(KEY_BORDER_WIDTH_TENTHS, OVERRIDE_AUTO)
                .putInt(KEY_ENTER_ACCENT_MODE, ACCENT_PRESET)
                .putInt(KEY_ENTER_STYLE, OVERRIDE_AUTO)
                .putInt(KEY_FONT_FAMILY, OVERRIDE_AUTO)
                .putInt(KEY_TEXTURE_MODE, OVERRIDE_AUTO)
                .putInt(KEY_BEVEL_MODE, OVERRIDE_AUTO)
                .putInt(KEY_HARD_SHADOW_MODE, OVERRIDE_AUTO)
                .putInt(KEY_BOLD_LABELS_MODE, OVERRIDE_AUTO)
                .putInt(KEY_UPPERCASE_MODE, OVERRIDE_AUTO)
                .putInt(KEY_RIM_GLOW_MODE, OVERRIDE_AUTO)
                .putInt(KEY_FONT_SCALE_PCT, DEFAULT_FONT_SCALE_PCT)
                .apply();
        invalidate();
    }

    public static String exportJson(Context context) {
        Config c = snapshot(context);
        try {
            JSONObject obj = new JSONObject();
            obj.put("darkPreset", c.darkPresetId);
            obj.put("lightPreset", c.lightPresetId);
            obj.put("themeMode", c.themeMode);
            obj.put("keyRadius", c.keyCornerDp);
            obj.put("panelRadius", c.panelCornerDp);
            obj.put("blur", c.blurRadiusPx);
            obj.put("panelOpacity", c.panelOpacity);
            obj.put("keyOpacity", c.keyOpacity);
            obj.put("borderWidthTenths", c.borderWidthTenths);
            obj.put("enterAccentMode", c.enterAccentMode);
            obj.put("enterStyle", c.enterStyle);
            obj.put("accent", String.format("#%06X", (c.enterCustomColor & 0xFFFFFF)));
            obj.put("fontFamily", c.fontFamily);
            obj.put("textureMode", c.textureMode);
            obj.put("rimGlow", c.rimGlowMode);
            obj.put("bevel", c.bevelMode);
            obj.put("hardShadow", c.hardShadowMode);
            obj.put("boldLabels", c.boldLabelsMode);
            obj.put("uppercase", c.uppercaseMode);
            obj.put("fontScale", c.fontScalePct);
            obj.put("springPress", c.springPressEnabled);
            obj.put("springStrength", c.springStrength);
            obj.put("spotlight", c.spotlightEnabled);
            obj.put("neighborGlow", c.neighborGlowEnabled);
            obj.put("popupMode", c.popupMode);
            obj.put("seamlessNav", c.seamlessNavBar);
            obj.put("oplusHaptics", c.oplusHapticsEnabled);
            return obj.toString(2);
        } catch (Throwable ignored) {
            return "{}";
        }
    }

    public static boolean importJson(Context context, String rawJson) {
        if (rawJson == null || rawJson.trim().isEmpty()) return false;
        try {
            JSONObject obj = new JSONObject(rawJson.trim());
            SharedPreferences.Editor ed = get(context).edit();
            if (obj.has("preset")) {
                String p = normalizePresetId(obj.optString("preset", StylePreset.ID_LIQUID_GLASS));
                ed.putString(KEY_DARK_PRESET, p).putString(KEY_LIGHT_PRESET, p);
            }
            if (obj.has("darkPreset")) {
                ed.putString(KEY_DARK_PRESET, normalizePresetId(obj.optString("darkPreset")));
            }
            if (obj.has("lightPreset")) {
                ed.putString(KEY_LIGHT_PRESET, normalizePresetId(obj.optString("lightPreset")));
            }
            if (obj.has("themeMode")) ed.putInt(KEY_THEME_MODE, clamp(obj.optInt("themeMode"), 0, 2));
            if (obj.has("keyRadius")) ed.putInt(KEY_KEY_CORNER_DP, clamp(obj.optInt("keyRadius"), -1, 24));
            if (obj.has("panelRadius")) ed.putInt(KEY_PANEL_CORNER_DP, clamp(obj.optInt("panelRadius"), -1, 34));
            if (obj.has("blur")) ed.putInt(KEY_BLUR_RADIUS, clamp(obj.optInt("blur"), -1, 100));
            if (obj.has("panelOpacity")) ed.putInt(KEY_PANEL_OPACITY, clamp(obj.optInt("panelOpacity"), -1, 100));
            if (obj.has("keyOpacity")) ed.putInt(KEY_KEY_OPACITY, clamp(obj.optInt("keyOpacity"), -1, 100));
            if (obj.has("borderWidthTenths")) {
                ed.putInt(KEY_BORDER_WIDTH_TENTHS, clamp(obj.optInt("borderWidthTenths"), -1, 25));
            } else if (obj.has("borderWidth")) {
                ed.putInt(KEY_BORDER_WIDTH_TENTHS, clamp(Math.round((float) obj.optDouble("borderWidth") * 10f), 0, 25));
            }
            if (obj.has("accent")) {
                String hex = obj.optString("accent", "").trim();
                if (hex.startsWith("#")) hex = hex.substring(1);
                if (hex.length() == 6) {
                    ed.putInt(KEY_ENTER_CUSTOM_COLOR, 0xFF000000 | Integer.parseInt(hex, 16));
                    ed.putInt(KEY_ENTER_ACCENT_MODE, ACCENT_CUSTOM);
                }
            }
            if (obj.has("enterAccentMode")) {
                ed.putInt(KEY_ENTER_ACCENT_MODE, clamp(obj.optInt("enterAccentMode"), -1, 8));
            }
            if (obj.has("enterStyle")) {
                Object es = obj.opt("enterStyle");
                if (es instanceof String s) {
                    switch (s) {
                        case "accent": ed.putInt(KEY_ENTER_STYLE, StylePreset.ENTER_SOLID); break;
                        case "pill": ed.putInt(KEY_ENTER_STYLE, StylePreset.ENTER_PILL); break;
                        case "outline": ed.putInt(KEY_ENTER_STYLE, StylePreset.ENTER_OUTLINE); break;
                        case "match": ed.putInt(KEY_ENTER_STYLE, StylePreset.ENTER_MATCH); break;
                        default: ed.putInt(KEY_ENTER_STYLE, OVERRIDE_AUTO); break;
                    }
                } else {
                    ed.putInt(KEY_ENTER_STYLE, clamp(obj.optInt("enterStyle"), -1, 3));
                }
            }
            if (obj.has("fontFamily")) ed.putInt(KEY_FONT_FAMILY, clamp(obj.optInt("fontFamily"), -1, 3));
            else if (obj.has("font")) {
                switch (obj.optString("font")) {
                    case "sans": ed.putInt(KEY_FONT_FAMILY, StylePreset.FONT_SANS); break;
                    case "geo": ed.putInt(KEY_FONT_FAMILY, StylePreset.FONT_GEOMETRIC); break;
                    case "mono": ed.putInt(KEY_FONT_FAMILY, StylePreset.FONT_MONO); break;
                    case "serif": ed.putInt(KEY_FONT_FAMILY, StylePreset.FONT_SERIF); break;
                    default: break;
                }
            }
            if (obj.has("textureMode")) ed.putInt(KEY_TEXTURE_MODE, clamp(obj.optInt("textureMode"), -1, 2));
            else if (obj.has("texture")) {
                switch (obj.optString("texture")) {
                    case "none": ed.putInt(KEY_TEXTURE_MODE, StylePreset.TEXTURE_NONE); break;
                    case "dots": ed.putInt(KEY_TEXTURE_MODE, StylePreset.TEXTURE_DOTS); break;
                    case "scan": ed.putInt(KEY_TEXTURE_MODE, StylePreset.TEXTURE_SCANLINES); break;
                    default: break;
                }
            }
            applyTriState(ed, obj, "rimGlow", KEY_RIM_GLOW_MODE);
            applyTriState(ed, obj, "bevel", KEY_BEVEL_MODE);
            applyTriState(ed, obj, "hardShadow", KEY_HARD_SHADOW_MODE);
            applyTriState(ed, obj, "boldLabels", KEY_BOLD_LABELS_MODE);
            applyTriState(ed, obj, "uppercase", KEY_UPPERCASE_MODE);
            if (obj.has("fontScale")) ed.putInt(KEY_FONT_SCALE_PCT, clamp(obj.optInt("fontScale"), 75, 130));
            if (obj.has("springPress")) ed.putBoolean(KEY_SPRING_PRESS, obj.optBoolean("springPress", true));
            if (obj.has("springStrength")) ed.putInt(KEY_SPRING_STRENGTH, clamp(obj.optInt("springStrength"), 0, 2));
            if (obj.has("spotlight")) ed.putBoolean(KEY_SPOTLIGHT, obj.optBoolean("spotlight", true));
            if (obj.has("neighborGlow")) ed.putBoolean(KEY_NEIGHBOR_GLOW, obj.optBoolean("neighborGlow", true));
            if (obj.has("popupMode")) ed.putInt(KEY_POPUP_MODE, clamp(obj.optInt("popupMode"), 0, 1));
            if (obj.has("seamlessNav")) ed.putBoolean(KEY_SEAMLESS_NAV, obj.optBoolean("seamlessNav", true));
            if (obj.has("oplusHaptics")) ed.putBoolean(KEY_OPLUS_HAPTICS, obj.optBoolean("oplusHaptics", false));
            ed.apply();
            invalidate();
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static void applyTriState(SharedPreferences.Editor ed, JSONObject obj, String jsonKey, String prefKey) {
        if (!obj.has(jsonKey)) return;
        Object val = obj.opt(jsonKey);
        if (val instanceof Boolean b) {
            ed.putInt(prefKey, b ? 1 : 0);
        } else {
            ed.putInt(prefKey, clamp(obj.optInt(jsonKey, OVERRIDE_AUTO), -1, 1));
        }
    }

    private static String normalizePresetId(String raw) {
        if ("glass".equals(raw)) return StylePreset.ID_LIQUID_GLASS;
        if ("nothing".equals(raw)) return StylePreset.ID_NOTHING_MONO;
        if ("tactile".equals(raw)) return StylePreset.ID_TACTILE_KEYCAP;
        if ("material".equals(raw)) return StylePreset.ID_MATERIAL_SOFT;
        if ("cupertino".equals(raw)) return StylePreset.ID_CUPERTINO_AIR;
        if ("cyber".equals(raw)) return StylePreset.ID_CYBER_NEON;
        if ("paper".equals(raw)) return StylePreset.ID_WARM_PAPER;
        if ("terminal".equals(raw)) return StylePreset.ID_RETRO_CRT;
        return StylePreset.byId(raw).id;
    }

    public static final class Config {
        public static final Config DEFAULTS = new Config(
                0, true,
                StylePreset.ID_LIQUID_GLASS, StylePreset.ID_LIQUID_GLASS,
                TIER_FULL, THEME_AUTO,
                OVERRIDE_AUTO, OVERRIDE_AUTO, OVERRIDE_AUTO,
                OVERRIDE_AUTO, OVERRIDE_AUTO, OVERRIDE_AUTO,
                true, DEFAULT_CONTOUR_INTENSITY, true, true,
                ACCENT_PRESET, OVERRIDE_AUTO, DEFAULT_CUSTOM_ENTER_COLOR, 110,
                OVERRIDE_AUTO, OVERRIDE_AUTO,
                OVERRIDE_AUTO, OVERRIDE_AUTO, OVERRIDE_AUTO, OVERRIDE_AUTO, OVERRIDE_AUTO,
                true, SPRING_NORMAL, true, true,
                POPUP_GLASS, true, false, true, false,
                true, true, true, true, DEFAULT_SIDE_PADDING_DP, DEFAULT_FONT_SCALE_PCT, false
        );

        public final int version;
        public final boolean enabled;
        public final String darkPresetId;
        public final String lightPresetId;
        public final int visualTier;
        public final int themeMode;
        public final int blurRadiusPx;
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
        public final boolean respectPowerMode;
        public final boolean hideSubLabels;
        public final boolean oppoIconsEnabled;
        public final boolean spacebarWaveformEnabled;
        public final boolean oppoFontEnabled;
        public final boolean rightAlignToolbar;
        public final int sidePaddingDp;
        public final int fontScalePct;
        public final boolean writingToolsGradientEnabled;

        Config(
                int version,
                boolean enabled,
                String darkPresetId,
                String lightPresetId,
                int visualTier,
                int themeMode,
                int blurRadiusPx,
                int panelOpacity,
                int keyOpacity,
                int panelCornerDp,
                int keyCornerDp,
                int borderWidthTenths,
                boolean contourEnabled,
                int contourIntensity,
                boolean panelTopGlow,
                boolean keyContour,
                int enterAccentMode,
                int enterStyle,
                int enterCustomColor,
                int enterMonetBoost,
                int fontFamily,
                int textureMode,
                int bevelMode,
                int hardShadowMode,
                int boldLabelsMode,
                int uppercaseMode,
                int rimGlowMode,
                boolean springPressEnabled,
                int springStrength,
                boolean spotlightEnabled,
                boolean neighborGlowEnabled,
                int popupMode,
                boolean seamlessNavBar,
                boolean oplusHapticsEnabled,
                boolean respectPowerMode,
                boolean hideSubLabels,
                boolean oppoIconsEnabled,
                boolean spacebarWaveformEnabled,
                boolean oppoFontEnabled,
                boolean rightAlignToolbar,
                int sidePaddingDp,
                int fontScalePct,
                boolean writingToolsGradientEnabled) {
            this.version = version;
            this.enabled = enabled;
            this.darkPresetId = darkPresetId;
            this.lightPresetId = lightPresetId;
            this.visualTier = visualTier;
            this.themeMode = themeMode;
            this.blurRadiusPx = blurRadiusPx;
            this.panelOpacity = panelOpacity;
            this.keyOpacity = keyOpacity;
            this.panelCornerDp = panelCornerDp;
            this.keyCornerDp = keyCornerDp;
            this.borderWidthTenths = borderWidthTenths;
            this.contourEnabled = contourEnabled;
            this.contourIntensity = contourIntensity;
            this.panelTopGlow = panelTopGlow;
            this.keyContour = keyContour;
            this.enterAccentMode = enterAccentMode;
            this.enterStyle = enterStyle;
            this.enterCustomColor = enterCustomColor;
            this.enterMonetBoost = enterMonetBoost;
            this.fontFamily = fontFamily;
            this.textureMode = textureMode;
            this.bevelMode = bevelMode;
            this.hardShadowMode = hardShadowMode;
            this.boldLabelsMode = boldLabelsMode;
            this.uppercaseMode = uppercaseMode;
            this.rimGlowMode = rimGlowMode;
            this.springPressEnabled = springPressEnabled;
            this.springStrength = springStrength;
            this.spotlightEnabled = spotlightEnabled;
            this.neighborGlowEnabled = neighborGlowEnabled;
            this.popupMode = popupMode;
            this.seamlessNavBar = seamlessNavBar;
            this.oplusHapticsEnabled = oplusHapticsEnabled;
            this.respectPowerMode = respectPowerMode;
            this.hideSubLabels = hideSubLabels;
            this.oppoIconsEnabled = oppoIconsEnabled;
            this.spacebarWaveformEnabled = spacebarWaveformEnabled;
            this.oppoFontEnabled = oppoFontEnabled;
            this.rightAlignToolbar = rightAlignToolbar;
            this.sidePaddingDp = sidePaddingDp;
            this.fontScalePct = fontScalePct;
            this.writingToolsGradientEnabled = writingToolsGradientEnabled;
        }

        static Config from(SharedPreferences sp, int version) {
            return new Config(
                    version,
                    sp.getBoolean(KEY_ENABLED, true),
                    sp.getString(KEY_DARK_PRESET, StylePreset.ID_LIQUID_GLASS),
                    sp.getString(KEY_LIGHT_PRESET, StylePreset.ID_LIQUID_GLASS),
                    clamp(sp.getInt(KEY_VISUAL_TIER, TIER_FULL), TIER_FULL, TIER_SOLID),
                    clamp(sp.getInt(KEY_THEME_MODE, THEME_AUTO), THEME_AUTO, THEME_LIGHT),
                    clamp(sp.getInt(KEY_BLUR_RADIUS, OVERRIDE_AUTO), OVERRIDE_AUTO, 100),
                    clamp(sp.getInt(KEY_PANEL_OPACITY, OVERRIDE_AUTO), OVERRIDE_AUTO, 100),
                    clamp(sp.getInt(KEY_KEY_OPACITY, OVERRIDE_AUTO), OVERRIDE_AUTO, 100),
                    clamp(sp.getInt(KEY_PANEL_CORNER_DP, OVERRIDE_AUTO), OVERRIDE_AUTO, 34),
                    clamp(sp.getInt(KEY_KEY_CORNER_DP, OVERRIDE_AUTO), OVERRIDE_AUTO, 24),
                    clamp(sp.getInt(KEY_BORDER_WIDTH_TENTHS, OVERRIDE_AUTO), OVERRIDE_AUTO, 25),
                    sp.getBoolean(KEY_CONTOUR_ENABLED, true),
                    clamp(sp.getInt(KEY_CONTOUR_INTENSITY, DEFAULT_CONTOUR_INTENSITY), 0, 100),
                    sp.getBoolean(KEY_PANEL_TOP_GLOW, true),
                    sp.getBoolean(KEY_KEY_CONTOUR, true),
                    clamp(sp.getInt(KEY_ENTER_ACCENT_MODE, ACCENT_PRESET), ACCENT_PRESET, ACCENT_MATCH_KEYS),
                    clamp(sp.getInt(KEY_ENTER_STYLE, OVERRIDE_AUTO), OVERRIDE_AUTO, StylePreset.ENTER_MATCH),
                    sp.getInt(KEY_ENTER_CUSTOM_COLOR, DEFAULT_CUSTOM_ENTER_COLOR),
                    clamp(sp.getInt(KEY_ENTER_MONET_BOOST, 110), 70, 140),
                    clamp(sp.getInt(KEY_FONT_FAMILY, OVERRIDE_AUTO), OVERRIDE_AUTO, StylePreset.FONT_SERIF),
                    clamp(sp.getInt(KEY_TEXTURE_MODE, OVERRIDE_AUTO), OVERRIDE_AUTO, StylePreset.TEXTURE_SCANLINES),
                    clamp(sp.getInt(KEY_BEVEL_MODE, OVERRIDE_AUTO), OVERRIDE_AUTO, 1),
                    clamp(sp.getInt(KEY_HARD_SHADOW_MODE, OVERRIDE_AUTO), OVERRIDE_AUTO, 1),
                    clamp(sp.getInt(KEY_BOLD_LABELS_MODE, OVERRIDE_AUTO), OVERRIDE_AUTO, 1),
                    clamp(sp.getInt(KEY_UPPERCASE_MODE, OVERRIDE_AUTO), OVERRIDE_AUTO, 1),
                    clamp(sp.getInt(KEY_RIM_GLOW_MODE, OVERRIDE_AUTO), OVERRIDE_AUTO, 1),
                    sp.getBoolean(KEY_SPRING_PRESS, true),
                    clamp(sp.getInt(KEY_SPRING_STRENGTH, SPRING_NORMAL), SPRING_SUBTLE, SPRING_BOUNCY),
                    sp.getBoolean(KEY_SPOTLIGHT, true),
                    sp.getBoolean(KEY_NEIGHBOR_GLOW, true),
                    clamp(sp.getInt(KEY_POPUP_MODE, POPUP_GLASS), POPUP_GLASS, POPUP_STOCK),
                    sp.getBoolean(KEY_SEAMLESS_NAV, true),
                    sp.getBoolean(KEY_OPLUS_HAPTICS, false),
                    sp.getBoolean(KEY_RESPECT_POWER_MODE, true),
                    sp.getBoolean(KEY_HIDE_SUB_LABELS, false),
                    sp.getBoolean(KEY_OPPO_ICONS, true),
                    sp.getBoolean(KEY_SPACEBAR_WAVEFORM, true),
                    sp.getBoolean(KEY_OPPO_FONT, true),
                    sp.getBoolean(KEY_RIGHT_ALIGN_TOOLBAR, false),
                    clamp(sp.getInt(KEY_SIDE_PADDING_DP, DEFAULT_SIDE_PADDING_DP), 0, 16),
                    clamp(sp.getInt(KEY_FONT_SCALE_PCT, DEFAULT_FONT_SCALE_PCT), 75, 130),
                    sp.getBoolean(KEY_WRITING_TOOLS_GRADIENT, false)
            );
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
            return springPressEnabled && !isPowerSaveActive(context);
        }
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
