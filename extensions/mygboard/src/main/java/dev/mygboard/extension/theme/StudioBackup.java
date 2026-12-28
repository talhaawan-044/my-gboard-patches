package dev.mygboard.extension.theme;

import android.content.SharedPreferences;

import org.json.JSONException;
import org.json.JSONObject;
import org.json.JSONTokener;

import java.util.Locale;
import java.util.function.Function;

import static dev.mygboard.extension.theme.StudioPrefs.*;

/** A single list maps the portable names to typed settings in both directions. */
final class StudioBackup {
    private StudioBackup() {}

    private static final class Field {
        final String name, key;
        final Function<Config, Object> read;
        final int min, max;

        Field(String name, String key, Function<Config, Object> read) {
            this(name, key, read, 0, 0);
        }

        Field(String name, String key, Function<Config, Object> read, int min, int max) {
            this.name = name;
            this.key = key;
            this.read = read;
            this.min = min;
            this.max = max;
        }

        void stage(SharedPreferences.Editor editor, Object value) {
            Object example = read.apply(Config.DEFAULTS);
            if (key.equals(KEY_SPACEBAR_TEXT) && value instanceof String label) {
                String clean = label.trim();
                editor.putString(key, clean.length() > 24 ? clean.substring(0, 24) : clean);
            } else if (example instanceof String && value instanceof String id) {
                editor.putString(key, preset(id));
            } else if (example instanceof Boolean && value instanceof Boolean flag) {
                editor.putBoolean(key, flag);
            } else if (key.equals(KEY_ENTER_CUSTOM_COLOR) && value instanceof String hex
                    && hex.trim().matches("#?[a-fA-F0-9]{6}")) {
                editor.putInt(key, 0xFF000000 | Integer.parseInt(hex.trim().replace("#", ""), 16));
            } else if (min == -1 && max == 1 && value instanceof Boolean flag) {
                editor.putInt(key, flag ? 1 : 0);
            } else if (max > min && value instanceof Number number
                    && number.doubleValue() == number.intValue()
                    && number.intValue() >= min && number.intValue() <= max) {
                editor.putInt(key, number.intValue());
            } else {
                throw new IllegalArgumentException(name);
            }
        }
    }

    private static final Field[] FIELDS = {
            new Field("enabled", KEY_ENABLED, c -> c.enabled),
            new Field("darkPreset", KEY_DARK_PRESET, c -> c.darkPresetId),
            new Field("lightPreset", KEY_LIGHT_PRESET, c -> c.lightPresetId),
            new Field("visualTier", KEY_VISUAL_TIER, c -> c.visualTier, TIER_FULL, TIER_SOLID),
            new Field("themeMode", KEY_THEME_MODE, c -> c.themeMode, THEME_AUTO, THEME_LIGHT),
            new Field("blur", KEY_BLUR_RADIUS, c -> c.blurRadiusPx, OVERRIDE_AUTO, 100),
            new Field("surfaceTint", KEY_SURFACE_TINT, c -> c.surfaceTint, OVERRIDE_AUTO, 100),
            new Field("panelOpacity", KEY_PANEL_OPACITY, c -> c.panelOpacity, OVERRIDE_AUTO, 100),
            new Field("keyOpacity", KEY_KEY_OPACITY, c -> c.keyOpacity, OVERRIDE_AUTO, 100),
            new Field("panelRadius", KEY_PANEL_CORNER_DP, c -> c.panelCornerDp, OVERRIDE_AUTO, 34),
            new Field("keyRadius", KEY_KEY_CORNER_DP, c -> c.keyCornerDp, OVERRIDE_AUTO, 24),
            new Field("borderWidthTenths", KEY_BORDER_WIDTH_TENTHS, c -> c.borderWidthTenths, OVERRIDE_AUTO, 25),
            new Field("contourEnabled", KEY_CONTOUR_ENABLED, c -> c.contourEnabled),
            new Field("contourIntensity", KEY_CONTOUR_INTENSITY, c -> c.contourIntensity, 0, 100),
            new Field("panelTopGlow", KEY_PANEL_TOP_GLOW, c -> c.panelTopGlow),
            new Field("keyContour", KEY_KEY_CONTOUR, c -> c.keyContour),
            new Field("enterAccentMode", KEY_ENTER_ACCENT_MODE, c -> c.enterAccentMode, ACCENT_PRESET, ACCENT_MATCH_KEYS),
            new Field("enterStyle", KEY_ENTER_STYLE, c -> c.enterStyle, OVERRIDE_AUTO, StylePreset.ENTER_MATCH),
            new Field("accent", KEY_ENTER_CUSTOM_COLOR, c -> c.enterCustomColor),
            new Field("enterMonetBoost", KEY_ENTER_MONET_BOOST, c -> c.enterMonetBoost, 70, 140),
            new Field("fontFamily", KEY_FONT_FAMILY, c -> c.fontFamily, OVERRIDE_AUTO, StylePreset.FONT_CUSTOM),
            new Field("textureMode", KEY_TEXTURE_MODE, c -> c.textureMode, OVERRIDE_AUTO, StylePreset.TEXTURE_SCANLINES),
            new Field("bevel", KEY_BEVEL_MODE, c -> c.bevelMode, OVERRIDE_AUTO, 1),
            new Field("hardShadow", KEY_HARD_SHADOW_MODE, c -> c.hardShadowMode, OVERRIDE_AUTO, 1),
            new Field("boldLabels", KEY_BOLD_LABELS_MODE, c -> c.boldLabelsMode, OVERRIDE_AUTO, 1),
            new Field("uppercase", KEY_UPPERCASE_MODE, c -> c.uppercaseMode, OVERRIDE_AUTO, 1),
            new Field("rimGlow", KEY_RIM_GLOW_MODE, c -> c.rimGlowMode, OVERRIDE_AUTO, 1),
            new Field("springPress", KEY_SPRING_PRESS, c -> c.springPressEnabled),
            new Field("springStrength", KEY_SPRING_STRENGTH, c -> c.springStrength, SPRING_SUBTLE, SPRING_BOUNCY),
            new Field("spotlight", KEY_SPOTLIGHT, c -> c.spotlightEnabled),
            new Field("neighborGlow", KEY_NEIGHBOR_GLOW, c -> c.neighborGlowEnabled),
            new Field("popupMode", KEY_POPUP_MODE, c -> c.popupMode, POPUP_GLASS, POPUP_STOCK),
            new Field("seamlessNav", KEY_SEAMLESS_NAV, c -> c.seamlessNavBar),
            new Field("oplusHaptics", KEY_OPLUS_HAPTICS, c -> c.oplusHapticsEnabled),
            new Field("hapticMode", KEY_HAPTIC_MODE, c -> c.hapticMode, HAPTIC_STOCK, HAPTIC_OPLUS),
            new Field("spacebarText", KEY_SPACEBAR_TEXT, c -> c.spacebarText),
            new Field("panelGradientPct", KEY_PANEL_GRADIENT_PCT, c -> c.panelGradientPct, 0, 100),
            new Field("bgBlurPct", KEY_BG_BLUR_PCT, c -> c.bgBlurPct, 0, 100),
            new Field("respectPowerMode", KEY_RESPECT_POWER_MODE, c -> c.respectPowerMode),
            new Field("hideSubLabels", KEY_HIDE_SUB_LABELS, c -> c.hideSubLabels),
            new Field("oppoIconsEnabled", KEY_OPPO_ICONS, c -> c.oppoIconsEnabled),
            new Field("spacebarWaveformEnabled", KEY_SPACEBAR_WAVEFORM, c -> c.spacebarWaveformEnabled),
            new Field("oppoFontEnabled", KEY_OPPO_FONT, c -> c.oppoFontEnabled),
            new Field("rightAlignToolbar", KEY_RIGHT_ALIGN_TOOLBAR, c -> c.rightAlignToolbar),
            new Field("sidePaddingDp", KEY_SIDE_PADDING_DP, c -> c.sidePaddingDp, 0, 16),
            new Field("fontScale", KEY_FONT_SCALE_PCT, c -> c.fontScalePct, 75, 130),
            new Field("writingToolsGradientEnabled", KEY_WRITING_TOOLS_GRADIENT, c -> c.writingToolsGradientEnabled),
    };

    static String encode(Config cfg) {
        try {
            JSONObject json = new JSONObject();
            for (Field field : FIELDS) {
                Object value = field.read.apply(cfg);
                if (field.key.equals(KEY_ENTER_CUSTOM_COLOR)) {
                    value = String.format(Locale.ROOT, "#%06X", cfg.enterCustomColor & 0xFFFFFF);
                }
                json.put(field.name, value);
            }
            return json.toString(2);
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    static boolean apply(SharedPreferences prefs, String raw) {
        if (raw == null || raw.length() > 65536) return false;
        try {
            JSONTokener tokener = new JSONTokener(raw);
            if (!(tokener.nextValue() instanceof JSONObject obj) || tokener.nextClean() != 0) return false;
            expandAliases(obj);
            SharedPreferences.Editor editor = prefs.edit();
            boolean changed = false;
            for (Field field : FIELDS) {
                if (!obj.has(field.name)) continue;
                field.stage(editor, obj.get(field.name));
                changed = true;
            }
            if (changed) save(editor);
            return changed;
        } catch (JSONException | IllegalArgumentException | StackOverflowError invalid) {
            return false;
        }
    }

    private static void expandAliases(JSONObject obj) throws JSONException {
        if (obj.has("preset")) {
            if (!obj.has("lightPreset")) obj.put("lightPreset", obj.get("preset"));
            if (!obj.has("darkPreset")) obj.put("darkPreset", obj.get("preset"));
        }
        if (obj.has("accent") && !obj.has("enterAccentMode")) obj.put("enterAccentMode", ACCENT_CUSTOM);
        if (obj.has("borderWidth") && !obj.has("borderWidthTenths")) {
            if (!(obj.get("borderWidth") instanceof Number n) || !(n.doubleValue() >= 0 && n.doubleValue() <= 2.5)) {
                throw new IllegalArgumentException("borderWidth");
            }
            obj.put("borderWidthTenths", Math.round(n.doubleValue() * 10));
        }
        if (obj.opt("enterStyle") instanceof String style) {
            obj.put("enterStyle", index(style, "accent", "pill", "outline", "match"));
        }
        if (obj.has("font") && !obj.has("fontFamily")) {
            obj.put("fontFamily", index(obj.optString("font"), "sans", "geo", "mono", "serif", "custom"));
        }
        if (obj.has("texture") && !obj.has("textureMode")) {
            obj.put("textureMode", index(obj.optString("texture"), "none", "dots", "scan"));
        }
    }

    private static int index(String value, String... choices) {
        if ("auto".equals(value)) return OVERRIDE_AUTO;
        for (int i = 0; i < choices.length; i++) if (choices[i].equals(value)) return i;
        throw new IllegalArgumentException(value);
    }

    private static String preset(String raw) {
        String id = switch (raw) {
            case "glass" -> StylePreset.ID_LIQUID_GLASS;
            case "nothing" -> StylePreset.ID_NOTHING_MONO;
            case "tactile" -> StylePreset.ID_TACTILE_KEYCAP;
            case "material" -> StylePreset.ID_MATERIAL_SOFT;
            case "cupertino" -> StylePreset.ID_CUPERTINO_AIR;
            case "cyber" -> StylePreset.ID_CYBER_NEON;
            case "paper" -> StylePreset.ID_WARM_PAPER;
            case "terminal" -> StylePreset.ID_RETRO_CRT;
            default -> raw;
        };
        if (!StylePreset.byId(id).id.equals(id)) throw new IllegalArgumentException(raw);
        return id;
    }
}
