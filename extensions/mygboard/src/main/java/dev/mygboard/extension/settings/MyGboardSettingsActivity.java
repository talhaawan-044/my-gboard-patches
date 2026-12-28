package dev.mygboard.extension.settings;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.EditText;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import dev.mygboard.extension.blur.StudioBlurController;
import dev.mygboard.extension.motion.OplusHaptics;
import dev.mygboard.extension.theme.StudioPalette;
import dev.mygboard.extension.theme.StudioPrefs;
import dev.mygboard.extension.theme.StudioTypefaceLoader;
import dev.mygboard.extension.theme.StylePreset;

/**
 * Full-featured My Gboard Studio settings activity with a live mini-keyboard preview,
 * all 10 Dark/Light theme presets, granular customization controls, and JSON import/export.
 */
public final class MyGboardSettingsActivity extends Activity {
    private boolean uiDark;
    private float density;
    private LinearLayout rootContent;
    private MiniKeyboardPreview previewView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        density = getResources().getDisplayMetrics().density;
        rebuildUi();
    }

    private void rebuildUi() {
        StudioPrefs.Config cfg = StudioPrefs.snapshot(this);
        uiDark = StudioPalette.resolveDarkMode(this, cfg);

        int bg = uiDark ? 0xFF0A0D14 : 0xFFF3F5FA;
        int cardBg = uiDark ? 0xFF141925 : 0xFFFFFFFF;
        int cardBorder = uiDark ? 0xFF232B3D : 0xFFE2E8F0;
        int textPrimary = uiDark ? 0xFFF8FAFC : 0xFF0F172A;
        int textSecondary = uiDark ? 0xFF94A3B8 : 0xFF475569;
        StudioPalette activePalette = StudioPalette.resolve(this, cfg);
        int accent = activePalette.enterAccent;
        if ((accent >>> 24) < 0x80 || accent == 0xFF000000 && uiDark || accent == 0xFFFFFFFF && !uiDark) {
            accent = uiDark ? 0xFF60A5FA : 0xFF2563EB;
        }

        Window window = getWindow();
        if (window != null) {
            window.setStatusBarColor(bg);
            window.setNavigationBarColor(bg);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                int flags = window.getDecorView().getSystemUiVisibility();
                if (!uiDark) {
                    flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                } else {
                    flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    if (!uiDark) {
                        flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                    } else {
                        flags &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                    }
                }
                window.getDecorView().setSystemUiVisibility(flags);
            }
        }

        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackgroundColor(bg);

        // Top Bar
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(dp(16), dp(14), dp(16), dp(10));

        TextView backBtn = new TextView(this);
        backBtn.setText("←");
        backBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        backBtn.setTextColor(textPrimary);
        backBtn.setPadding(dp(4), dp(4), dp(14), dp(4));
        backBtn.setOnClickListener(v -> finish());
        topBar.addView(backBtn);

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        TextView title = new TextView(this);
        title.setText("My Gboard Studio");
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(textPrimary);
        titleCol.addView(title);

        TextView subtitle = new TextView(this);
        boolean blurOk = StudioBlurController.isCrossWindowBlurSupported(this);
        subtitle.setText("10 presets · Blur: " + (blurOk ? "Ready" : "Solid fallback") + " · API " + Build.VERSION.SDK_INT);
        subtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        subtitle.setTextColor(textSecondary);
        titleCol.addView(subtitle);
        topBar.addView(titleCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        outer.addView(topBar);

        // Pinned live mini-keyboard preview
        LinearLayout previewWrap = new LinearLayout(this);
        previewWrap.setPadding(dp(16), 0, dp(16), dp(10));
        previewView = new MiniKeyboardPreview(this);
        previewView.update(cfg, activePalette, density);
        previewWrap.addView(previewView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(116)));
        outer.addView(previewWrap);

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        rootContent = new LinearLayout(this);
        rootContent.setOrientation(LinearLayout.VERTICAL);
        rootContent.setPadding(dp(16), dp(2), dp(16), dp(36));

        SharedPreferences sp = StudioPrefs.get(this);

        // 1. Master & Mode
        LinearLayout masterCard = makeCard(cardBg, cardBorder);
        addSwitchRow(masterCard, "Enable My Gboard Studio", "Apply custom presets and styling across Gboard",
                cfg.enabled, textPrimary, textSecondary, accent, val -> {
                    sp.edit().putBoolean(StudioPrefs.KEY_ENABLED, val).apply();
                    StudioPrefs.invalidate();
                    refreshPreview();
                });
        addDivider(masterCard, cardBorder);
        addChoiceRow(masterCard, "Theme Mode",
                new String[]{"Auto", "Dark", "Light"},
                cfg.themeMode, textPrimary, textSecondary, accent, idx -> {
                    sp.edit().putInt(StudioPrefs.KEY_THEME_MODE, idx).apply();
                    StudioPrefs.invalidate();
                    rebuildUi();
                });
        addDivider(masterCard, cardBorder);
        addChoiceRow(masterCard, "Visual Tier",
                new String[]{"Full (Blur + FX)", "Balanced", "Solid (Battery)"},
                cfg.visualTier, textPrimary, textSecondary, accent, idx -> {
                    sp.edit().putInt(StudioPrefs.KEY_VISUAL_TIER, idx).apply();
                    StudioPrefs.invalidate();
                    refreshPreview();
                });
        rootContent.addView(masterCard);

        // 2. Dark Preset Grid (10 presets)
        addSectionHeader("Dark Mode Preset", textSecondary);
        rootContent.addView(makePresetGrid(StudioPrefs.KEY_DARK_PRESET, cfg.darkPresetId, cardBg, cardBorder, textPrimary, textSecondary, accent, sp));

        // 3. Light Preset Grid (10 presets)
        addSectionHeader("Light Mode Preset", textSecondary);
        rootContent.addView(makePresetGrid(StudioPrefs.KEY_LIGHT_PRESET, cfg.lightPresetId, cardBg, cardBorder, textPrimary, textSecondary, accent, sp));

        // 4. Geometry & Glass Sliders
        addSectionHeader("Geometry & Glass", textSecondary);
        LinearLayout geoCard = makeCard(cardBg, cardBorder);
        addSliderRow(geoCard, "Key Corner Radius", cfg.keyCornerDp, -1, 24,
                v -> v < 0 ? "Auto (" + activePalette.presetId.replace('_', ' ') + ")" : v + " dp",
                textPrimary, textSecondary, accent, v -> {
                    sp.edit().putInt(StudioPrefs.KEY_KEY_CORNER_DP, v).apply();
                    StudioPrefs.invalidate();
                    refreshPreview();
                });
        addDivider(geoCard, cardBorder);
        addSliderRow(geoCard, "Panel Top Radius", cfg.panelCornerDp, -1, 34,
                v -> v < 0 ? "Auto" : v + " dp",
                textPrimary, textSecondary, accent, v -> {
                    sp.edit().putInt(StudioPrefs.KEY_PANEL_CORNER_DP, v).apply();
                    StudioPrefs.invalidate();
                    refreshPreview();
                });
        addDivider(geoCard, cardBorder);
        addSliderRow(geoCard, "Background Blur (Android 12+)", cfg.blurRadiusPx, -1, 100,
                v -> v < 0 ? "Auto" : (v == 0 ? "Off" : v + " px"),
                textPrimary, textSecondary, accent, v -> {
                    sp.edit().putInt(StudioPrefs.KEY_BLUR_RADIUS, v).apply();
                    StudioPrefs.invalidate();
                    refreshPreview();
                });
        addDivider(geoCard, cardBorder);
        addSliderRow(geoCard, "Panel Opacity", cfg.panelOpacity, -1, 100,
                v -> v < 0 ? "Auto" : v + "%",
                textPrimary, textSecondary, accent, v -> {
                    sp.edit().putInt(StudioPrefs.KEY_PANEL_OPACITY, v).apply();
                    StudioPrefs.invalidate();
                    refreshPreview();
                });
        addDivider(geoCard, cardBorder);
        addSliderRow(geoCard, "Key Opacity", cfg.keyOpacity, -1, 100,
                v -> v < 0 ? "Auto" : v + "%",
                textPrimary, textSecondary, accent, v -> {
                    sp.edit().putInt(StudioPrefs.KEY_KEY_OPACITY, v).apply();
                    StudioPrefs.invalidate();
                    refreshPreview();
                });
        addDivider(geoCard, cardBorder);
        addSliderRow(geoCard, "Key Border Width", cfg.borderWidthTenths, -1, 25,
                v -> v < 0 ? "Auto" : String.format("%.1f dp", v / 10f),
                textPrimary, textSecondary, accent, v -> {
                    sp.edit().putInt(StudioPrefs.KEY_BORDER_WIDTH_TENTHS, v).apply();
                    StudioPrefs.invalidate();
                    refreshPreview();
                });
        addDivider(geoCard, cardBorder);
        addSliderRow(geoCard, "Side Padding", cfg.sidePaddingDp, 0, 16,
                v -> v + " dp",
                textPrimary, textSecondary, accent, v -> {
                    sp.edit().putInt(StudioPrefs.KEY_SIDE_PADDING_DP, v).apply();
                    StudioPrefs.invalidate();
                    refreshPreview();
                });
        addDivider(geoCard, cardBorder);
        addSliderRow(geoCard, "Key Font Size", cfg.fontScalePct, 75, 130,
                v -> v + "%",
                textPrimary, textSecondary, accent, v -> {
                    sp.edit().putInt(StudioPrefs.KEY_FONT_SCALE_PCT, v).apply();
                    StudioPrefs.invalidate();
                    refreshPreview();
                });
        rootContent.addView(geoCard);

        // 5. Accent & Enter Button
        addSectionHeader("Accent & Enter Key", textSecondary);
        LinearLayout accentCard = makeCard(cardBg, cardBorder);
        addChoiceRow(accentCard, "Accent Color Source",
                new String[]{"Preset", "Monet", "Blue", "Red", "Emerald", "Amber", "Violet", "Cyan", "Custom", "Match Keys"},
                cfg.enterAccentMode + 1, textPrimary, textSecondary, accent, idx -> {
                    int mode = idx - 1;
                    if (mode == StudioPrefs.ACCENT_CUSTOM) {
                        showCustomHexDialog(sp, cfg.enterCustomColor);
                    } else {
                        sp.edit().putInt(StudioPrefs.KEY_ENTER_ACCENT_MODE, mode).apply();
                        StudioPrefs.invalidate();
                        rebuildUi();
                    }
                });
        addDivider(accentCard, cardBorder);
        addChoiceRow(accentCard, "Enter Button Style",
                new String[]{"Preset Default", "Solid Accent", "Pill Accent", "Accent Outline", "Match Keys"},
                cfg.enterStyle + 1, textPrimary, textSecondary, accent, idx -> {
                    sp.edit().putInt(StudioPrefs.KEY_ENTER_STYLE, idx - 1).apply();
                    StudioPrefs.invalidate();
                    refreshPreview();
                });
        rootContent.addView(accentCard);

        // 6. Typography, Texture & Surface FX
        addSectionHeader("Typography & Surface FX", textSecondary);
        LinearLayout fxCard = makeCard(cardBg, cardBorder);
        addChoiceRow(fxCard, "Key Font Family",
                new String[]{"Preset Default", "System Sans", "Geometric", "Monospace", "Editorial Serif"},
                cfg.fontFamily + 1, textPrimary, textSecondary, accent, idx -> {
                    sp.edit().putInt(StudioPrefs.KEY_FONT_FAMILY, idx - 1).apply();
                    StudioPrefs.invalidate();
                    refreshPreview();
                });
        addDivider(fxCard, cardBorder);
        addChoiceRow(fxCard, "Panel Texture",
                new String[]{"Preset Default", "Clean", "Dot Matrix", "Scanlines"},
                cfg.textureMode + 1, textPrimary, textSecondary, accent, idx -> {
                    sp.edit().putInt(StudioPrefs.KEY_TEXTURE_MODE, idx - 1).apply();
                    StudioPrefs.invalidate();
                    refreshPreview();
                });
        addDivider(fxCard, cardBorder);
        addChoiceRow(fxCard, "Specular Rim Glow",
                new String[]{"Auto", "Off", "On"},
                cfg.rimGlowMode + 1, textPrimary, textSecondary, accent, idx -> {
                    sp.edit().putInt(StudioPrefs.KEY_RIM_GLOW_MODE, idx - 1).apply();
                    StudioPrefs.invalidate();
                    refreshPreview();
                });
        addDivider(fxCard, cardBorder);
        addChoiceRow(fxCard, "3D Keycap Bevel Lip",
                new String[]{"Auto", "Off", "On"},
                cfg.bevelMode + 1, textPrimary, textSecondary, accent, idx -> {
                    sp.edit().putInt(StudioPrefs.KEY_BEVEL_MODE, idx - 1).apply();
                    StudioPrefs.invalidate();
                    refreshPreview();
                });
        addDivider(fxCard, cardBorder);
        addChoiceRow(fxCard, "Hard Offset Shadow",
                new String[]{"Auto", "Off", "On"},
                cfg.hardShadowMode + 1, textPrimary, textSecondary, accent, idx -> {
                    sp.edit().putInt(StudioPrefs.KEY_HARD_SHADOW_MODE, idx - 1).apply();
                    StudioPrefs.invalidate();
                    refreshPreview();
                });
        addDivider(fxCard, cardBorder);
        addChoiceRow(fxCard, "Bold Labels",
                new String[]{"Auto", "Off", "On"},
                cfg.boldLabelsMode + 1, textPrimary, textSecondary, accent, idx -> {
                    sp.edit().putInt(StudioPrefs.KEY_BOLD_LABELS_MODE, idx - 1).apply();
                    StudioPrefs.invalidate();
                    refreshPreview();
                });
        addDivider(fxCard, cardBorder);
        addChoiceRow(fxCard, "Uppercase Key Labels",
                new String[]{"Auto", "Off", "On"},
                cfg.uppercaseMode + 1, textPrimary, textSecondary, accent, idx -> {
                    sp.edit().putInt(StudioPrefs.KEY_UPPERCASE_MODE, idx - 1).apply();
                    StudioPrefs.invalidate();
                    refreshPreview();
                });
        rootContent.addView(fxCard);

        // 7. Motion, Popups & System
        addSectionHeader("Motion, Popups & Details", textSecondary);
        LinearLayout motionCard = makeCard(cardBg, cardBorder);
        addSwitchRow(motionCard, "Spring Key Press", "Smooth damped scale feedback on tap",
                cfg.springPressEnabled, textPrimary, textSecondary, accent, val -> {
                    sp.edit().putBoolean(StudioPrefs.KEY_SPRING_PRESS, val).apply();
                    StudioPrefs.invalidate();
                });
        addDivider(motionCard, cardBorder);
        addChoiceRow(motionCard, "Spring Strength",
                new String[]{"Subtle", "Normal", "Bouncy"},
                cfg.springStrength, textPrimary, textSecondary, accent, idx -> {
                    sp.edit().putInt(StudioPrefs.KEY_SPRING_STRENGTH, idx).apply();
                    StudioPrefs.invalidate();
                });
        addDivider(motionCard, cardBorder);
        addSwitchRow(motionCard, "Fingertip Spotlight Glow", "Subtle touch-point light inside pressed key",
                cfg.spotlightEnabled, textPrimary, textSecondary, accent, val -> {
                    sp.edit().putBoolean(StudioPrefs.KEY_SPOTLIGHT, val).apply();
                    StudioPrefs.invalidate();
                });
        addDivider(motionCard, cardBorder);
        addSwitchRow(motionCard, "Neighbor Key Glow", "Soft rim reflection on adjacent keys",
                cfg.neighborGlowEnabled, textPrimary, textSecondary, accent, val -> {
                    sp.edit().putBoolean(StudioPrefs.KEY_NEIGHBOR_GLOW, val).apply();
                    StudioPrefs.invalidate();
                });
        addDivider(motionCard, cardBorder);
        addChoiceRow(motionCard, "Key Popup Style",
                new String[]{"Themed Minimal", "Stock Gboard"},
                cfg.popupMode, textPrimary, textSecondary, accent, idx -> {
                    sp.edit().putInt(StudioPrefs.KEY_POPUP_MODE, idx).apply();
                    StudioPrefs.invalidate();
                });
        addDivider(motionCard, cardBorder);
        addSwitchRow(motionCard, "Seamless Gesture Bar", "Match bottom nav strip with keyboard panel",
                cfg.seamlessNavBar, textPrimary, textSecondary, accent, val -> {
                    sp.edit().putBoolean(StudioPrefs.KEY_SEAMLESS_NAV, val).apply();
                    StudioPrefs.invalidate();
                });
        addDivider(motionCard, cardBorder);
        addSwitchRow(motionCard, "Clean Outline Icons", "Minimal geometric icons in toolbar and action keys",
                cfg.oppoIconsEnabled, textPrimary, textSecondary, accent, val -> {
                    sp.edit().putBoolean(StudioPrefs.KEY_OPPO_ICONS, val).apply();
                    StudioPrefs.invalidate();
                });
        addDivider(motionCard, cardBorder);
        addSwitchRow(motionCard, "Spacebar Waveform", "Subtle minimal bar on the spacebar",
                cfg.spacebarWaveformEnabled, textPrimary, textSecondary, accent, val -> {
                    sp.edit().putBoolean(StudioPrefs.KEY_SPACEBAR_WAVEFORM, val).apply();
                    StudioPrefs.invalidate();
                });
        addDivider(motionCard, cardBorder);
        addSwitchRow(motionCard, "Right-Align Toolbar", "Push toolbar icons closer to the thumb side",
                cfg.rightAlignToolbar, textPrimary, textSecondary, accent, val -> {
                    sp.edit().putBoolean(StudioPrefs.KEY_RIGHT_ALIGN_TOOLBAR, val).apply();
                    StudioPrefs.invalidate();
                });
        addDivider(motionCard, cardBorder);
        addSwitchRow(motionCard, "Hide Key Sub-Labels", "Cleaner minimalist letter keys",
                cfg.hideSubLabels, textPrimary, textSecondary, accent, val -> {
                    sp.edit().putBoolean(StudioPrefs.KEY_HIDE_SUB_LABELS, val).apply();
                    StudioPrefs.invalidate();
                });
        addDivider(motionCard, cardBorder);
        addSwitchRow(motionCard, "O-Haptics",
                OplusHaptics.isSupported(this) ? "OPPO/OnePlus linear motor crisp tap" : "Not detected on this device",
                cfg.oplusHapticsEnabled, textPrimary, textSecondary, accent, val -> {
                    sp.edit().putBoolean(StudioPrefs.KEY_OPLUS_HAPTICS, val).apply();
                    StudioPrefs.invalidate();
                });
        addDivider(motionCard, cardBorder);
        addSwitchRow(motionCard, "Respect Battery Saver", "Auto-disable blur and shaders in Power Save mode",
                cfg.respectPowerMode, textPrimary, textSecondary, accent, val -> {
                    sp.edit().putBoolean(StudioPrefs.KEY_RESPECT_POWER_MODE, val).apply();
                    StudioPrefs.invalidate();
                });
        rootContent.addView(motionCard);

        // 8. Export / Import / Reset Actions
        addSectionHeader("Preset Backup & Tools", textSecondary);
        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);

        Button exportBtn = makeActionBtn("Export JSON", accent, 0xFFFFFFFF);
        exportBtn.setOnClickListener(v -> {
            String json = StudioPrefs.exportJson(this);
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("My Gboard Preset", json));
                Toast.makeText(this, "Preset JSON copied to clipboard!", Toast.LENGTH_SHORT).show();
            }
        });
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, dp(42), 1f);
        lp1.rightMargin = dp(8);
        actions.addView(exportBtn, lp1);

        Button importBtn = makeActionBtn("Import JSON", cardBg, textPrimary);
        importBtn.setOnClickListener(v -> showImportJsonDialog());
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(0, dp(42), 1f);
        lp2.rightMargin = dp(8);
        actions.addView(importBtn, lp2);

        Button resetBtn = makeActionBtn("Reset", cardBg, 0xFFEF4444);
        resetBtn.setOnClickListener(v -> {
            StudioPrefs.resetPresetOverrides(this);
            Toast.makeText(this, "Overrides reset to preset defaults", Toast.LENGTH_SHORT).show();
            rebuildUi();
        });
        actions.addView(resetBtn, new LinearLayout.LayoutParams(0, dp(42), 0.75f));
        rootContent.addView(actions);

        scroll.addView(rootContent);
        outer.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(outer);
    }

    private void refreshPreview() {
        if (previewView != null) {
            StudioPrefs.Config cfg = StudioPrefs.snapshot(this);
            StudioPalette pal = StudioPalette.resolve(this, cfg);
            previewView.update(cfg, pal, density);
        }
    }

    private View makePresetGrid(
            String prefKey,
            String selectedId,
            int cardBg,
            int cardBorder,
            int textPrimary,
            int textSecondary,
            int accent,
            SharedPreferences sp) {
        GridLayout grid = new GridLayout(this);
        grid.setColumnCount(2);
        grid.setUseDefaultMargins(false);

        for (int i = 0; i < StylePreset.ALL.length; i++) {
            StylePreset preset = StylePreset.ALL[i];
            boolean selected = preset.id.equals(selectedId);

            LinearLayout tile = new LinearLayout(this);
            tile.setOrientation(LinearLayout.VERTICAL);
            tile.setPadding(dp(12), dp(10), dp(12), dp(10));
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(cardBg);
            bg.setCornerRadius(dp(14));
            bg.setStroke(dp(selected ? 2 : 1), selected ? accent : cardBorder);
            tile.setBackground(bg);

            LinearLayout top = new LinearLayout(this);
            top.setOrientation(LinearLayout.HORIZONTAL);
            top.setGravity(Gravity.CENTER_VERTICAL);

            View dot = new View(this);
            GradientDrawable dotBg = new GradientDrawable();
            dotBg.setShape(GradientDrawable.OVAL);
            dotBg.setColor(preset.swatchColor);
            dotBg.setStroke(dp(1), 0x33FFFFFF);
            dot.setBackground(dotBg);
            LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(dp(12), dp(12));
            dotLp.rightMargin = dp(8);
            top.addView(dot, dotLp);

            TextView badge = new TextView(this);
            badge.setText(preset.badge);
            badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
            badge.setTextColor(selected ? accent : textSecondary);
            top.addView(badge);
            tile.addView(top);

            TextView name = new TextView(this);
            name.setText(preset.displayName);
            name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            name.setTypeface(selected ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            name.setTextColor(textPrimary);
            name.setPadding(0, dp(4), 0, 0);
            tile.addView(name);

            tile.setOnClickListener(v -> {
                sp.edit().putString(prefKey, preset.id).apply();
                StudioPrefs.invalidate();
                rebuildUi();
            });

            GridLayout.LayoutParams glp = new GridLayout.LayoutParams();
            glp.width = 0;
            glp.columnSpec = GridLayout.spec(i % 2, 1f);
            glp.setMargins(i % 2 == 0 ? 0 : dp(4), 0, i % 2 == 0 ? dp(4) : 0, dp(8));
            grid.addView(tile, glp);
        }
        return grid;
    }

    private void showCustomHexDialog(SharedPreferences sp, int currentColor) {
        EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        input.setHint("#60A5FA");
        input.setText(String.format("#%06X", currentColor & 0xFFFFFF));
        int p = dp(18);
        LinearLayout wrap = new LinearLayout(this);
        wrap.setPadding(p, dp(8), p, 0);
        wrap.addView(input, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        new AlertDialog.Builder(this)
                .setTitle("Custom Accent Hex")
                .setView(wrap)
                .setPositiveButton("Apply", (d, w) -> {
                    String raw = input.getText().toString().trim();
                    if (raw.startsWith("#")) raw = raw.substring(1);
                    if (raw.length() == 6) {
                        try {
                            int parsed = 0xFF000000 | Integer.parseInt(raw, 16);
                            sp.edit()
                                    .putInt(StudioPrefs.KEY_ENTER_CUSTOM_COLOR, parsed)
                                    .putInt(StudioPrefs.KEY_ENTER_ACCENT_MODE, StudioPrefs.ACCENT_CUSTOM)
                                    .apply();
                            StudioPrefs.invalidate();
                            rebuildUi();
                            return;
                        } catch (Throwable ignored) {
                        }
                    }
                    Toast.makeText(this, "Enter a valid 6-digit hex color (e.g. #60A5FA)", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showImportJsonDialog() {
        EditText input = new EditText(this);
        input.setHint("Paste JSON exported from UI Studio or My Gboard...");
        input.setMinLines(4);
        int p = dp(18);
        LinearLayout wrap = new LinearLayout(this);
        wrap.setPadding(p, dp(8), p, 0);
        wrap.addView(input, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        new AlertDialog.Builder(this)
                .setTitle("Import Preset JSON")
                .setView(wrap)
                .setPositiveButton("Import", (d, w) -> {
                    boolean ok = StudioPrefs.importJson(this, input.getText().toString());
                    Toast.makeText(this, ok ? "Preset imported!" : "Invalid preset JSON", Toast.LENGTH_SHORT).show();
                    if (ok) rebuildUi();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private LinearLayout makeCard(int bgColor, int strokeColor) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(bgColor);
        gd.setCornerRadius(dp(16));
        gd.setStroke(dp(1), strokeColor);
        card.setBackground(gd);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(4);
        card.setLayoutParams(lp);
        return card;
    }

    private void addSectionHeader(String label, int color) {
        TextView tv = new TextView(this);
        tv.setText(label.toUpperCase());
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setLetterSpacing(0.06f);
        tv.setTextColor(color);
        tv.setPadding(dp(4), dp(14), dp(4), dp(6));
        rootContent.addView(tv);
    }

    private void addDivider(LinearLayout parent, int color) {
        View v = new View(this);
        v.setBackgroundColor(color);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1);
        lp.leftMargin = dp(14);
        lp.rightMargin = dp(14);
        parent.addView(v, lp);
    }

    private Button makeActionBtn(String text, int bgColor, int textColor) {
        Button btn = new Button(this);
        btn.setText(text);
        btn.setAllCaps(false);
        btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        btn.setTextColor(textColor);
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(bgColor);
        gd.setCornerRadius(dp(12));
        btn.setBackground(gd);
        return btn;
    }

    private interface BoolCallback { void onChanged(boolean value); }
    private interface IntCallback { void onChanged(int value); }
    private interface Formatter { String format(int value); }

    private void addSwitchRow(
            LinearLayout parent,
            String title,
            String subtitle,
            boolean checked,
            int textPrimary,
            int textSecondary,
            int accent,
            BoolCallback callback) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(14), dp(11), dp(14), dp(11));

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        TextView tvTitle = new TextView(this);
        tvTitle.setText(title);
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        tvTitle.setTextColor(textPrimary);
        col.addView(tvTitle);
        if (subtitle != null && !subtitle.isEmpty()) {
            TextView tvSub = new TextView(this);
            tvSub.setText(subtitle);
            tvSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            tvSub.setTextColor(textSecondary);
            col.addView(tvSub);
        }
        row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Switch sw = new Switch(this);
        sw.setChecked(checked);
        sw.setThumbTintList(ColorStateList.valueOf(checked ? accent : (uiDark ? 0xFFCBD5E1 : 0xFF64748B)));
        sw.setOnCheckedChangeListener((buttonView, isChecked) -> {
            sw.setThumbTintList(ColorStateList.valueOf(isChecked ? accent : (uiDark ? 0xFFCBD5E1 : 0xFF64748B)));
            callback.onChanged(isChecked);
        });
        row.addView(sw);
        row.setOnClickListener(v -> sw.toggle());
        parent.addView(row);
    }

    private void addChoiceRow(
            LinearLayout parent,
            String title,
            String[] options,
            int selectedIdx,
            int textPrimary,
            int textSecondary,
            int accent,
            IntCallback callback) {
        int safeIdx = Math.max(0, Math.min(options.length - 1, selectedIdx));
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(14), dp(12), dp(14), dp(12));

        TextView tvTitle = new TextView(this);
        tvTitle.setText(title);
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        tvTitle.setTextColor(textPrimary);
        row.addView(tvTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView tvVal = new TextView(this);
        tvVal.setText(options[safeIdx] + "  ›");
        tvVal.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tvVal.setTextColor(accent);
        row.addView(tvVal);

        row.setOnClickListener(v -> {
            new AlertDialog.Builder(this)
                    .setTitle(title)
                    .setSingleChoiceItems(options, safeIdx, (dialog, which) -> {
                        dialog.dismiss();
                        tvVal.setText(options[which] + "  ›");
                        callback.onChanged(which);
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
        });
        parent.addView(row);
    }

    private void addSliderRow(
            LinearLayout parent,
            String title,
            int currentValue,
            int min,
            int max,
            Formatter formatter,
            int textPrimary,
            int textSecondary,
            int accent,
            IntCallback callback) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(14), dp(10), dp(14), dp(8));

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        TextView tvTitle = new TextView(this);
        tvTitle.setText(title);
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tvTitle.setTextColor(textPrimary);
        header.addView(tvTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView tvVal = new TextView(this);
        tvVal.setText(formatter.format(currentValue));
        tvVal.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tvVal.setTypeface(Typeface.MONOSPACE);
        tvVal.setTextColor(textSecondary);
        header.addView(tvVal);
        col.addView(header);

        SeekBar sb = new SeekBar(this);
        sb.setMax(max - min);
        sb.setProgress(Math.max(0, Math.min(max - min, currentValue - min)));
        sb.setProgressTintList(ColorStateList.valueOf(accent));
        sb.setThumbTintList(ColorStateList.valueOf(accent));
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                int v = min + progress;
                tvVal.setText(formatter.format(v));
                if (fromUser) callback.onChanged(v);
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        col.addView(sb);
        parent.addView(col);
    }

    private int dp(int value) {
        return Math.round(value * density);
    }

    /**
     * Compact live mini-keyboard rendered directly on Canvas so preset & slider changes
     * are instantly visible inside My Gboard Studio settings.
     */
    private static final class MiniKeyboardPreview extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private StudioPrefs.Config cfg = StudioPrefs.Config.DEFAULTS;
        private StudioPalette pal;
        private float d = 2.75f;

        MiniKeyboardPreview(Context context) {
            super(context);
            textPaint.setTextAlign(Paint.Align.CENTER);
        }

        void update(StudioPrefs.Config cfg, StudioPalette pal, float density) {
            this.cfg = cfg;
            this.pal = pal;
            this.d = density;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            if (pal == null) return;
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) return;

            // Backdrop gradient so glass presets visibly feel translucent
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(pal.dark ? 0xFF1A2138 : 0xFFC7D2FE);
            rect.set(0, 0, w, h);
            float panelR = Math.min(cfg.resolvedPanelCornerDp(pal.dark) * d * 0.65f, h * 0.35f);
            canvas.drawRoundRect(rect, panelR, panelR, paint);

            // Panel fill
            paint.setColor(pal.panelFill);
            canvas.drawRoundRect(rect, panelR, panelR, paint);

            // Optional texture preview
            if (pal.textureMode == StylePreset.TEXTURE_DOTS && (pal.textureTint >>> 24) > 0) {
                paint.setColor(pal.textureTint);
                float step = 7f * d;
                for (float y = step * 0.5f; y < h; y += step) {
                    for (float x = step * 0.5f; x < w; x += step) {
                        canvas.drawCircle(x, y, 0.85f * d, paint);
                    }
                }
            } else if (pal.textureMode == StylePreset.TEXTURE_SCANLINES && (pal.textureTint >>> 24) > 0) {
                paint.setColor(pal.textureTint);
                float step = 3f * d;
                for (float y = 0; y < h; y += step) {
                    canvas.drawRect(0, y, w, y + 0.8f * d, paint);
                }
            }

            // Panel contour rim
            if (pal.rimGlow) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(1.2f * d);
                paint.setColor(pal.dark ? 0x55FFFFFF : 0xCCFFFFFF);
                rect.set(0.6f * d, 0.6f * d, w - 0.6f * d, h - 0.6f * d);
                canvas.drawRoundRect(rect, panelR, panelR, paint);
            }

            // Mini keys
            String[][] rows = new String[][]{
                    {"q", "w", "e", "r", "t", "y", "u", "i", "o", "p"},
                    {"a", "s", "d", "f", "g", "h", "j", "k", "l"},
                    {"⇧", "z", "x", "c", "v", "b", "n", "m", "⌫"},
                    {"?123", "SPACE", "↵"}
            };
            float padX = 8f * d;
            float padY = 8f * d;
            float gap = 3.5f * d;
            float rowH = (h - padY * 2f - gap * (rows.length - 1)) / rows.length;
            float keyR = Math.min(cfg.resolvedKeyCornerDp(pal.dark) * d * 0.7f, rowH * 0.5f);
            float bw = pal.borderWidthDp * d * 0.85f;
            Typeface tf = StudioTypefaceLoader.getTypeface(pal.fontFamily, pal.boldLabels);
            textPaint.setTypeface(tf);
            textPaint.setTextSize(10.5f * d * (cfg.fontScalePct / 100f));

            for (int r = 0; r < rows.length; r++) {
                String[] row = rows[r];
                float y = padY + r * (rowH + gap);
                float side = r == 1 ? padX + 10f * d : padX;
                float availW = w - side * 2f - gap * (row.length - 1);
                float totalFlex = 0f;
                for (String k : row) totalFlex += flex(k);

                float x = side;
                for (String k : row) {
                    float kw = availW * (flex(k) / totalFlex);
                    boolean isEnter = "↵".equals(k);
                    boolean isFn = "⇧".equals(k) || "⌫".equals(k) || "?123".equals(k);
                    float effR = (isEnter && pal.enterStyle == StylePreset.ENTER_PILL) ? rowH * 0.5f : keyR;

                    if (pal.hardShadow && !(isEnter && pal.enterStyle == StylePreset.ENTER_OUTLINE)) {
                        paint.setStyle(Paint.Style.FILL);
                        paint.setColor(0xFF000000);
                        rect.set(x + 1.5f * d, y + 1.5f * d, x + kw + 1.5f * d, y + rowH + 1.5f * d);
                        canvas.drawRoundRect(rect, effR, effR, paint);
                    }
                    if (pal.bevelLip && !isEnter) {
                        paint.setStyle(Paint.Style.FILL);
                        paint.setColor(pal.dark ? 0x88080A0F : 0x44475569);
                        rect.set(x, y + 1.4f * d, x + kw, y + rowH + 1.4f * d);
                        canvas.drawRoundRect(rect, effR, effR, paint);
                    }

                    rect.set(x, y, x + kw, y + rowH);
                    if (isEnter && pal.enterStyle == StylePreset.ENTER_OUTLINE) {
                        paint.setStyle(Paint.Style.STROKE);
                        paint.setStrokeWidth(Math.max(bw, 1.3f * d));
                        paint.setColor(pal.enterAccent);
                        canvas.drawRoundRect(rect, effR, effR, paint);
                    } else {
                        paint.setStyle(Paint.Style.FILL);
                        paint.setColor(isEnter ? pal.enterAccent : (isFn ? pal.modifierKeyFill : pal.letterKeyFill));
                        canvas.drawRoundRect(rect, effR, effR, paint);
                        if (bw > 0.1f && !isEnter && (pal.borderColor >>> 24) > 0) {
                            paint.setStyle(Paint.Style.STROKE);
                            paint.setStrokeWidth(bw);
                            paint.setColor(pal.borderColor);
                            canvas.drawRoundRect(rect, effR, effR, paint);
                        }
                    }

                    String label = "SPACE".equals(k)
                            ? StylePreset.byId(pal.presetId).displayName
                            : (k.length() == 1 && pal.uppercaseKeys ? k.toUpperCase() : k);
                    textPaint.setColor(isEnter ? pal.enterForeground : (isFn ? pal.secondaryText : pal.primaryText));
                    float textY = y + rowH * 0.5f - (textPaint.descent() + textPaint.ascent()) * 0.5f;
                    canvas.drawText(label, x + kw * 0.5f, textY, textPaint);
                    x += kw + gap;
                }
            }
        }

        private float flex(String k) {
            if ("SPACE".equals(k)) return 4.2f;
            if ("↵".equals(k)) return 1.6f;
            if ("⇧".equals(k) || "⌫".equals(k) || "?123".equals(k)) return 1.4f;
            return 1f;
        }
    }
}
