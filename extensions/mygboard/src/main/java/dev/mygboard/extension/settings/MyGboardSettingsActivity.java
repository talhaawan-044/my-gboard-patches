package dev.mygboard.extension.settings;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;

import java.util.Locale;

import dev.mygboard.extension.blur.StudioBlurController;
import dev.mygboard.extension.motion.OplusHaptics;
import dev.mygboard.extension.runtime.StudioKeyboardRuntime;
import dev.mygboard.extension.theme.HctColorUtil;
import dev.mygboard.extension.theme.StudioBackgroundManager;
import dev.mygboard.extension.theme.StudioPalette;
import dev.mygboard.extension.theme.StudioPrefs;
import dev.mygboard.extension.theme.StudioPresetLibrary;
import dev.mygboard.extension.theme.StudioTypefaceLoader;
import dev.mygboard.extension.theme.StylePreset;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;
import static dev.mygboard.extension.theme.StudioPrefs.*;

/** Only the options pane is replaced while editing. The input connection stays alive. */
public final class MyGboardSettingsActivity extends Activity {
    private static final int REQ_PICK_FONT = 4101;
    private static final int REQ_PICK_BG = 4102;
    private static final String[] TABS = {"Presets", "Shape", "Color", "Effects", "Backup"};
    private static final String[] ACCENTS = {"Preset", "Monet", "Blue", "Red", "Green", "Amber", "Violet", "Cyan"};
    private final int[] positions = new int[TABS.length];
    private int tab;
    private boolean imeOpen;
    private boolean compact;
    private boolean night;
    private boolean editDark;
    private int surface, background, muted, line, ink, secondary, accent;
    private float density;
    private SharedPreferences prefs;
    private Config cfg;
    private StudioPalette palette;
    private LinearLayout root, tabs, content, testBar;
    private ScrollView scroll;
    private TextView title, subtitle, back, keyboard, clear;
    private Switch enabled;
    private EditText input;
    private KeyboardPreview preview;
    private String undo;
    private int renderGeneration;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        density = getResources().getDisplayMetrics().density;
        prefs = StudioPrefs.get(this);
        StudioTypefaceLoader.ensureLoaded(this);
        StudioBackgroundManager.ensureLoaded(this);
        compact = getResources().getConfiguration().screenHeightDp < 510;
        boolean show = state == null ? !compact : state.getBoolean("ime");
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                | (show ? WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE
                        : WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN));
        if (Build.VERSION.SDK_INT >= 30) getWindow().setDecorFitsSystemWindows(false);
        readTheme();
        editDark = night;
        if (state != null) {
            tab = state.getInt("tab");
            editDark = state.getBoolean("editDark", night);
            undo = state.getString("undo");
            int[] saved = state.getIntArray("positions");
            if (saved != null) System.arraycopy(saved, 0, positions, 0, Math.min(saved.length, TABS.length));
        }
        buildShell();
        render();
        if (show) input.post(() -> showKeyboard(true));
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        positions[tab] = scroll.getScrollY();
        state.putInt("tab", tab);
        state.putIntArray("positions", positions);
        state.putBoolean("editDark", editDark);
        state.putBoolean("ime", imeOpen);
        state.putString("undo", undo);
        super.onSaveInstanceState(state);
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_PICK_FONT && resultCode == RESULT_OK && data != null && data.getData() != null) {
            boolean ok = StudioTypefaceLoader.importCustomFont(this, data.getData());
            if (ok) {
                StudioPrefs.save(prefs.edit().putInt(KEY_FONT_FAMILY, StylePreset.FONT_CUSTOM));
                refresh();
                Toast.makeText(this, "Custom font imported", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, "Could not load font (.ttf or .otf, max 16 MB)", Toast.LENGTH_SHORT).show();
            }
        } else if (requestCode == REQ_PICK_BG && resultCode == RESULT_OK && data != null && data.getData() != null) {
            boolean ok = StudioBackgroundManager.importBackground(this, data.getData());
            if (ok) {
                refresh();
                Toast.makeText(this, "Background photo updated", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, "Could not load image (max 16 MB)", Toast.LENGTH_SHORT).show();
            }
        }
    }

    @Override protected void onResume() {
        super.onResume();
        if (cfg != null && (cfg.version != StudioPrefs.revision()
                || palette.tier != cfg.effectiveTier(this)
                || night != StudioPalette.resolveDarkMode(this, cfg))) {
            refresh();
        }
    }

    private void readTheme() {
        cfg = snapshot(this);
        palette = StudioPalette.resolve(this, cfg);
        night = palette.dark;
        background = night ? 0xFF101115 : 0xFFF4F5F8;
        surface = night ? 0xFF1C1E24 : Color.WHITE;
        muted = night ? 0xFF292C34 : 0xFFEAEDF3;
        line = night ? 0xFF33363F : 0xFFE1E4EB;
        ink = night ? 0xFFF6F7FA : 0xFF171921;
        secondary = night ? 0xFFB4BAC9 : 0xFF555D70;
        accent = palette.enterAccent;
        // Small white text on a mid-tone accent needs a darker surface.
        if (Color.alpha(accent) == 255 && !night && HctColorUtil.contrast(accent, Color.WHITE) < 4.5
                && HctColorUtil.contrast(accent, Color.WHITE) > 3.0) {
            accent = HctColorUtil.darken(accent, 0.16f);
        }
        if (Color.alpha(accent) < 255 || HctColorUtil.contrast(accent, surface) < 3.0
                || HctColorUtil.contrast(accent, muted) < 3.0) {
            accent = night ? 0xFFA9BAFF : 0xFF4053B6;
        }
    }

    private void buildShell() {
        root = column();
        LinearLayout bar = row();
        bar.setPadding(dp(4), dp(5), dp(18), dp(5));
        back = text("←", 24, ink);
        back.setContentDescription("Back");
        back.setGravity(Gravity.CENTER);
        back.setOnClickListener(v -> finish());
        bar.addView(back, size(dp(48), dp(48)));
        LinearLayout heading = column();
        title = bold("My Gboard Studio", 19, ink);
        heading.addView(title);
        subtitle = text("", 12, secondary);
        heading.addView(subtitle);
        bar.addView(heading, weight());
        enabled = new Switch(this);
        enabled.setContentDescription("Enable My Gboard Studio");
        enabled.setMinHeight(dp(48));
        enabled.setOnClickListener(v -> {
            StudioPrefs.save(prefs.edit().putBoolean(KEY_ENABLED, enabled.isChecked()));
            refresh();
        });
        bar.addView(enabled);
        root.addView(bar);

        preview = new KeyboardPreview(this, false);
        LinearLayout.LayoutParams previewSize = size(MATCH_PARENT, dp(152));
        previewSize.setMargins(dp(16), dp(4), dp(16), dp(8));
        root.addView(preview, previewSize);
        HorizontalScrollView strip = new HorizontalScrollView(this);
        strip.setHorizontalScrollBarEnabled(false);
        strip.setFillViewport(true);
        tabs = row();
        tabs.setPadding(dp(10), 0, dp(10), 0);
        strip.addView(tabs);
        root.addView(strip);
        scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        content = column();
        content.setPadding(dp(16), dp(6), dp(16), dp(22));
        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f));

        testBar = row();
        keyboard = text("⌨", 20, ink);
        keyboard.setGravity(Gravity.CENTER);
        keyboard.setOnClickListener(v -> showKeyboard(!imeOpen));
        testBar.addView(keyboard, size(dp(48), dp(48)));
        input = new EditText(this);
        input.setBackground(null);
        input.setSingleLine(true);
        input.setHint("Try your keyboard");
        input.setTextSize(15);
        input.setPadding(dp(4), dp(6), dp(4), dp(6));
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setImeOptions(EditorInfo.IME_ACTION_DONE | EditorInfo.IME_FLAG_NO_EXTRACT_UI
                | EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        input.setOnEditorActionListener((v, action, event) -> true);
        testBar.addView(input, weight());
        clear = text("×", 22, secondary);
        clear.setGravity(Gravity.CENTER);
        clear.setContentDescription("Clear test text");
        clear.setOnClickListener(v -> input.setText(""));
        testBar.addView(clear, size(dp(48), dp(48)));
        LinearLayout.LayoutParams testSize = size(MATCH_PARENT, WRAP_CONTENT);
        testSize.setMargins(dp(12), dp(6), dp(12), dp(8));
        root.addView(testBar, testSize);

        if (Build.VERSION.SDK_INT >= 30) {
            root.setOnApplyWindowInsetsListener((v, insets) -> {
                Insets safe = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                Insets ime = insets.getInsets(WindowInsets.Type.ime());
                root.setPadding(safe.left, safe.top, safe.right, Math.max(safe.bottom, ime.bottom));
                imeOpen = insets.isVisible(WindowInsets.Type.ime());
                bar.setVisibility(imeOpen && compact ? View.GONE : View.VISIBLE);
                updatePreview();
                return insets;
            });
        } else {
            // The decor already resizes for the IME on these releases.
            root.getViewTreeObserver().addOnGlobalLayoutListener(() -> {
                android.graphics.Rect frame = new android.graphics.Rect();
                root.getWindowVisibleDisplayFrame(frame);
                boolean visible = root.getRootView().getHeight() - frame.bottom > dp(100);
                if (visible != imeOpen) {
                    imeOpen = visible;
                    updatePreview();
                }
            });
        }
        setContentView(root);
    }

    private void showKeyboard(boolean show) {
        if (isFinishing() || isDestroyed()) return;
        InputMethodManager manager = getSystemService(InputMethodManager.class);
        if (manager == null) return;
        if (show) {
            input.requestFocus();
            manager.showSoftInput(input, InputMethodManager.SHOW_IMPLICIT);
        } else {
            manager.hideSoftInputFromWindow(input.getWindowToken(), 0);
        }
    }

    private void updatePreview() {
        preview.setVisibility(!imeOpen && !compact && tab != 4 ? View.VISIBLE : View.GONE);
        keyboard.setContentDescription(imeOpen ? "Hide keyboard" : "Show keyboard");
        keyboard.setTextColor(imeOpen ? accent : secondary);
        subtitle.setText(!cfg.enabled ? "Studio is off" : cfg.activePreset(night).displayName
                + (night ? "   ·   Dark" : "   ·   Light"));
    }

    private void refresh() {
        positions[tab] = scroll.getScrollY();
        boolean oldNight = night;
        readTheme();
        if (oldNight != night) editDark = night;
        StudioKeyboardRuntime.requestLiveRefresh();
        render();
    }

    private void render() {
        root.setBackgroundColor(background);
        getWindow().setStatusBarColor(background);
        getWindow().setNavigationBarColor(background);
        getWindow().getDecorView().setSystemUiVisibility(night ? 0 :
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        title.setTextColor(ink);
        subtitle.setTextColor(secondary);
        back.setTextColor(ink);
        tintSwitch(enabled, cfg.enabled);
        testBar.setBackground(shape(surface, 24, line));
        input.setTextColor(ink);
        input.setHintTextColor(secondary);
        clear.setTextColor(secondary);
        preview.update(cfg, palette);
        updatePreview();

        tabs.removeAllViews();
        for (int i = 0; i < TABS.length; i++) {
            int index = i;
            boolean current = tab == index;
            TextView button = bold(TABS[i], 13, current ? ink : secondary);
            button.setPadding(dp(10), dp(10), dp(10), dp(10));
            button.setGravity(Gravity.CENTER);
            button.setSelected(current);
            button.setMinHeight(dp(44));
            button.setBackground(clickable(current ? surface : Color.TRANSPARENT, 14, current ? line : 0));
            button.setOnClickListener(v -> {
                if (tab == index) return;
                positions[tab] = scroll.getScrollY();
                tab = index;
                render();
            });
            tabs.addView(button, new LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, 1f));
            if (current) button.post(() -> button.requestRectangleOnScreen(
                    new android.graphics.Rect(0, 0, button.getWidth(), button.getHeight()), true));
        }

        content.removeAllViews();
        if (!cfg.enabled && tab != 4) note("Changes are saved. Turn Studio on to apply them to Gboard.");
        switch (tab) {
            case 0 -> presets();
            case 1 -> shapeOptions();
            case 2 -> colorOptions();
            case 3 -> effects();
            case 4 -> backup();
        }
        int generation = ++renderGeneration;
        scroll.post(() -> {
            if (generation == renderGeneration) scroll.scrollTo(0, positions[tab]);
        });
    }

    private void presets() {
        LinearLayout mode = card();
        segments(mode, null, new String[]{"Auto", "Dark", "Light"}, cfg.themeMode, value -> {
            StudioPrefs.save(prefs.edit().putInt(KEY_THEME_MODE, value));
            editDark = StudioPalette.resolveDarkMode(this, snapshot(this));
            refresh();
        });
        LinearLayout heading = row();
        heading.addView(bold((editDark ? "Dark" : "Light") + " preset", 17, ink), weight());
        TextView change = button(editDark ? "Edit light" : "Edit dark", muted, ink);
        change.setOnClickListener(v -> {
            editDark = !editDark;
            positions[0] = 0;
            render();
        });
        heading.addView(change);
        heading.setPadding(0, dp(8), 0, dp(10));
        content.addView(heading);
        if (editDark != night) note("Editing the inactive preset. The preview follows your theme mode.");
        String key = editDark ? KEY_DARK_PRESET : KEY_LIGHT_PRESET;
        String selected = cfg.activePreset(editDark).id;
        LinearLayout pair = null;
        for (int i = 0; i < StylePreset.ALL.length; i++) {
            StylePreset preset = StylePreset.ALL[i];
            if (i % 2 == 0) {
                pair = row();
                pair.setBaselineAligned(false);
                pair.setGravity(Gravity.TOP);
                pair.setPadding(0, 0, 0, dp(10));
                content.addView(pair);
            }
            boolean active = preset.id.equals(selected);
            LinearLayout tile = column();
            tile.setSelected(active);
            tile.setContentDescription(preset.displayName + ", " + preset.badge);
            tile.setPadding(dp(9), dp(9), dp(9), dp(8));
            GradientDrawable frame = shape(surface, 18, line);
            if (active) frame.setStroke(dp(2), accent);
            tile.setBackground(ripple(frame));
            KeyboardPreview sample = new KeyboardPreview(this, true);
            Config defaults = Config.forPreset(preset.id);
            sample.update(defaults, StudioPalette.resolve(this, defaults, editDark));
            tile.addView(sample, size(MATCH_PARENT, dp(68)));
            LinearLayout label = row();
            label.setPadding(dp(3), dp(7), dp(3), 0);
            label.addView(bold(preset.displayName, 13, ink), weight());
            if (active) label.addView(bold("✓", 13, accent));
            tile.addView(label);
            tile.setOnClickListener(v -> {
                StudioPrefs.save(prefs.edit().putString(key, preset.id));
                refresh();
            });
            LinearLayout.LayoutParams lp = weight();
            if (i % 2 == 0) lp.setMarginEnd(dp(5)); else lp.setMarginStart(dp(5));
            pair.addView(tile, lp);
        }
        note("Tiles show preset defaults. Shape, color and effect overrides apply to both modes.");
        section("Saved themes");
        LinearLayout library = card();
        action(library, "Save current theme", true, this::promptSaveTheme);
        java.util.List<StudioPresetLibrary.SavedTheme> saved = StudioPresetLibrary.list(this);
        if (saved.isEmpty()) {
            library.addView(text("Save your tuned setup under a custom name to switch back in one tap.", 12, secondary));
        } else {
            for (StudioPresetLibrary.SavedTheme item : saved) {
                LinearLayout entry = row();
                entry.setPadding(0, dp(6), 0, dp(4));
                TextView name = bold(item.name, 14, ink);
                name.setPadding(dp(4), dp(8), dp(8), dp(8));
                name.setOnClickListener(v -> {
                    undo = exportJson(this);
                    if (StudioPresetLibrary.apply(this, item)) {
                        refresh();
                        Toast.makeText(this, "Applied " + item.name, Toast.LENGTH_SHORT).show();
                    }
                });
                entry.addView(name, weight());
                TextView applyBtn = button("Apply", muted, ink);
                applyBtn.setOnClickListener(v -> {
                    undo = exportJson(this);
                    if (StudioPresetLibrary.apply(this, item)) {
                        refresh();
                        Toast.makeText(this, "Applied " + item.name, Toast.LENGTH_SHORT).show();
                    }
                });
                entry.addView(applyBtn);
                TextView delBtn = text("×", 22, secondary);
                delBtn.setGravity(Gravity.CENTER);
                delBtn.setContentDescription("Delete " + item.name);
                delBtn.setOnClickListener(v -> {
                    StudioPresetLibrary.delete(this, item.name);
                    render();
                });
                entry.addView(delBtn, size(dp(40), dp(40)));
                library.addView(entry);
            }
        }
    }

    private void shapeOptions() {
        section("Corners & spacing");
        LinearLayout shape = card();
        slider(shape, "Key corners", KEY_KEY_CORNER_DP, cfg.keyCornerDp, cfg.resolvedKeyCornerDp(night), -1, 0, 24, " dp");
        slider(shape, "Panel corners", KEY_PANEL_CORNER_DP, cfg.panelCornerDp, cfg.resolvedPanelCornerDp(night), -1, 0, 34, " dp");
        slider(shape, "Border width", KEY_BORDER_WIDTH_TENTHS, cfg.borderWidthTenths,
                Math.round(cfg.resolvedBorderWidthDp(night) * 10), -1, 0, 25, " dp");
        slider(shape, "Side padding", KEY_SIDE_PADDING_DP, cfg.sidePaddingDp, cfg.sidePaddingDp,
                DEFAULT_SIDE_PADDING_DP, 0, 16, " dp");
        section("Surfaces");
        LinearLayout glass = card();
        slider(glass, "Panel opacity", KEY_PANEL_OPACITY, cfg.panelOpacity, cfg.resolvedPanelOpacity(night), -1, 0, 100, "%");
        slider(glass, "Key opacity", KEY_KEY_OPACITY, cfg.keyOpacity, cfg.resolvedKeyOpacity(night), -1, 0, 100, "%");
        slider(glass, "Background blur", KEY_BLUR_RADIUS, cfg.blurRadiusPx, cfg.resolvedBlurRadius(night), -1, 0, 100, " px");
        if (palette.tier == TIER_SOLID) note("Solid mode keeps the panel opaque and turns off blur.");
        else if (!StudioBlurController.isCrossWindowBlurSupported(this)) {
            note("System blur is unavailable. The keyboard uses a solid panel when blur is requested.");
        }
        section("Typography");
        LinearLayout type = card();
        slider(type, "Label size", KEY_FONT_SCALE_PCT, cfg.fontScalePct, cfg.fontScalePct,
                DEFAULT_FONT_SCALE_PCT, 75, 130, "%");
        choice(type, "Typeface", KEY_FONT_FAMILY, cfg.fontFamily, -1, "Auto", "Sans", "Geo", "Mono", "Serif", "Custom");
        boolean hasFont = StudioTypefaceLoader.hasCustomFont(this);
        action(type, hasFont ? "Replace custom font (.ttf / .otf)" : "Import custom font (.ttf / .otf)", false, this::launchFontPicker);
        if (hasFont) {
            long kb = Math.max(1L, StudioTypefaceLoader.customFontSizeBytes(this) / 1024L);
            type.addView(text("Custom font loaded (" + kb + " KB).", 12, secondary));
            action(type, "Remove custom font", false, () -> {
                StudioTypefaceLoader.removeCustomFont(this);
                if (cfg.fontFamily == StylePreset.FONT_CUSTOM) {
                    StudioPrefs.save(prefs.edit().putInt(KEY_FONT_FAMILY, OVERRIDE_AUTO));
                }
                refresh();
            });
        }
        tri(type, "Bold labels", KEY_BOLD_LABELS_MODE, cfg.boldLabelsMode);
        toggle(type, "Hide secondary labels", null, KEY_HIDE_SUB_LABELS, cfg.hideSubLabels);
    }

    private void colorOptions() {
        section("Accent & Enter key");
        LinearLayout colors = card();
        choice(colors, "Style", KEY_ENTER_STYLE, cfg.enterAccentMode == ACCENT_MATCH_KEYS ? StylePreset.ENTER_MATCH : cfg.enterStyle, -1, "Auto", "Solid", "Pill", "Outline", "Match");
        if (cfg.enterStyle == StylePreset.ENTER_MATCH || cfg.enterAccentMode == ACCENT_MATCH_KEYS) {
            colors.addView(text("Match uses the letter key surface. Choose a style and color to give Enter its own accent.", 13, secondary));
        }
        for (int i = 0; i < ACCENTS.length; i += 4) {
            LinearLayout swatches = row();
            swatches.setPadding(0, dp(9), 0, dp(6));
            for (int j = i; j < i + 4; j++) {
                int source = j - 1;
                boolean active = source == cfg.enterAccentMode;
                int color = StudioPalette.accentFor(this, cfg, source, night);
                LinearLayout item = column();
                item.setGravity(Gravity.CENTER_HORIZONTAL);
                item.setSelected(active);
                item.setContentDescription(ACCENTS[j]);
                TextView dot = bold(active ? "✓" : "", 19, HctColorUtil.contrastForeground(color));
                dot.setGravity(Gravity.CENTER);
                dot.setBackground(shape(color, 20, line));
                item.addView(dot, size(dp(38), dp(38)));
                TextView caption = text(ACCENTS[j], 12, active ? ink : secondary);
                caption.setGravity(Gravity.CENTER);
                caption.setPadding(0, dp(4), 0, 0);
                item.addView(caption);
                item.setOnClickListener(v -> {
                    SharedPreferences.Editor editor = prefs.edit().putInt(KEY_ENTER_ACCENT_MODE, source);
                    if (cfg.enterStyle == StylePreset.ENTER_MATCH) editor.remove(KEY_ENTER_STYLE);
                    StudioPrefs.save(editor);
                    refresh();
                });
                swatches.addView(item, weight());
            }
            colors.addView(swatches);
        }
        boolean custom = cfg.enterAccentMode == ACCENT_CUSTOM;
        TextView hex = button("Custom color   " + hex(cfg.enterCustomColor),
                custom ? cfg.enterCustomColor : muted, custom ? HctColorUtil.contrastForeground(cfg.enterCustomColor) : ink);
        hex.setOnClickListener(v -> editValue(false));
        colors.addView(hex, size(MATCH_PARENT, WRAP_CONTENT));
        section("Keyboard surfaces");
        LinearLayout surfaces = card();
        slider(surfaces, "Accent tint", KEY_SURFACE_TINT, cfg.surfaceTint, cfg.resolvedSurfaceTint(night),
                -1, 0, 100, "%");
        choice(surfaces, "Texture", KEY_TEXTURE_MODE, cfg.textureMode, -1, "Auto", "Clean", "Dots", "Scanlines");
        slider(surfaces, "Gradient sheen", KEY_PANEL_GRADIENT_PCT, cfg.panelGradientPct, cfg.panelGradientPct,
                0, 0, 100, "%");
        boolean hasBg = StudioBackgroundManager.hasBackground(this);
        action(surfaces, hasBg ? "Replace background photo" : "Import background photo", false, this::launchBgPicker);
        if (hasBg) {
            long kb = Math.max(1L, StudioBackgroundManager.backgroundSizeBytes(this) / 1024L);
            surfaces.addView(text("Photo loaded (" + kb + " KB). Adjust Panel opacity above to dim it.", 12, secondary));
            slider(surfaces, "Photo blur", KEY_BG_BLUR_PCT, cfg.bgBlurPct, cfg.bgBlurPct,
                    25, 0, 100, "%");
            action(surfaces, "Remove background photo", false, () -> {
                StudioBackgroundManager.removeBackground(this);
                refresh();
            });
        }
    }

    private void effects() {
        section("Rendering");
        LinearLayout quality = card();
        choice(quality, "Visual effects", KEY_VISUAL_TIER, cfg.visualTier, 0, "Full", "Balanced", "Solid");
        toggle(quality, "Respect battery saver", "Switch to Solid and pause springs when saving power.",
                KEY_RESPECT_POWER_MODE, cfg.respectPowerMode);
        if (palette.tier != TIER_FULL) note(palette.tier == TIER_SOLID
                ? "Solid disables blur, rim lighting and touch lighting."
                : "Balanced keeps blur and rims but disables touch lighting.");
        section("Lighting & depth");
        LinearLayout light = card();
        tri(light, "Rim lighting", KEY_RIM_GLOW_MODE, cfg.rimGlowMode);
        slider(light, "Light intensity", KEY_CONTOUR_INTENSITY, cfg.contourIntensity, cfg.contourIntensity,
                DEFAULT_CONTOUR_INTENSITY, 0, 100, "%");
        tri(light, "Beveled edges", KEY_BEVEL_MODE, cfg.bevelMode);
        tri(light, "Hard shadow", KEY_HARD_SHADOW_MODE, cfg.hardShadowMode);
        section("Touch feedback");
        LinearLayout touch = card();
        toggle(touch, "Spring on press", null, KEY_SPRING_PRESS, cfg.springPressEnabled);
        choice(touch, "Spring strength", KEY_SPRING_STRENGTH, cfg.springStrength, 0, "Subtle", "Normal", "Bouncy");
        toggle(touch, "Fingertip spotlight", null, KEY_SPOTLIGHT, cfg.spotlightEnabled);
        toggle(touch, "Neighbor glow", null, KEY_NEIGHBOR_GLOW, cfg.neighborGlowEnabled);
        choice(touch, "Key tap haptics", KEY_HAPTIC_MODE, cfg.hapticMode, HAPTIC_STOCK, "Stock", "Subtle", "Crisp", "O-Haptics");
        if (cfg.hapticMode == HAPTIC_OPLUS && !OplusHaptics.isSupported(this)) {
            touch.addView(text("O-Haptics motor not detected on this device; choose Subtle or Crisp instead.", 12, secondary));
        }
        section("Keyboard details");
        LinearLayout details = card();
        choice(details, "Key popups", KEY_POPUP_MODE, cfg.popupMode, 0, "Themed", "Gboard");
        toggle(details, "Match navigation bar", null, KEY_SEAMLESS_NAV, cfg.seamlessNavBar);
        toggle(details, "Outline icons", null, KEY_OPPO_ICONS, cfg.oppoIconsEnabled);
        toggle(details, "Spacebar waveform", "Replace the language label.", KEY_SPACEBAR_WAVEFORM, cfg.spacebarWaveformEnabled);
        if (!cfg.spacebarWaveformEnabled) {
            String spacePreview = cfg.spacebarText.isEmpty() ? "Default language" : cfg.spacebarText;
            action(details, "Spacebar text: " + spacePreview, false, this::promptSpacebarText);
        }
        toggle(details, "Right-align toolbar", null, KEY_RIGHT_ALIGN_TOOLBAR, cfg.rightAlignToolbar);
    }

    private void backup() {
        section("Save your setup");
        note("Copy both presets and all Studio settings to the clipboard. Paste the JSON into a note to keep it.");
        LinearLayout actions = card();
        action(actions, "Copy settings as JSON", true, () -> {
            ClipboardManager clipboard = getSystemService(ClipboardManager.class);
            if (clipboard == null) return;
            clipboard.setPrimaryClip(ClipData.newPlainText("My Gboard Studio", exportJson(this)));
            if (Build.VERSION.SDK_INT < 33) Toast.makeText(this, "Settings copied", Toast.LENGTH_SHORT).show();
        });
        action(actions, "Import JSON", false, () -> editValue(true));
        if (!StudioPresetLibrary.list(this).isEmpty()) {
            action(actions, "Copy all saved themes JSON", false, () -> {
                ClipboardManager clipboard = getSystemService(ClipboardManager.class);
                if (clipboard == null) return;
                clipboard.setPrimaryClip(ClipData.newPlainText("My Gboard Saved Themes", StudioPresetLibrary.exportAllJson(this)));
                if (Build.VERSION.SDK_INT < 33) Toast.makeText(this, "Saved themes copied", Toast.LENGTH_SHORT).show();
            });
        }
        action(actions, "Import saved themes JSON", false, this::promptImportLibrary);
        section("Restore defaults");
        note("Keep your light and dark presets, theme mode and Studio switch. Reset all other settings.");
        LinearLayout reset = card();
        action(reset, "Reset overrides", false, () -> {
            undo = exportJson(this);
            resetPresetOverrides(this);
            refresh();
        });
        if (undo != null) action(reset, "Undo last import or reset", true, () -> {
            if (importJson(this, undo)) {
                undo = null;
                refresh();
            }
        });
        section("Diagnostics");
        LinearLayout diagCard = card();
        String diagText = buildDiagnostics();
        TextView diagView = text(diagText, 12, secondary);
        diagView.setTypeface(Typeface.MONOSPACE);
        diagView.setTextIsSelectable(true);
        diagCard.addView(diagView);
        action(diagCard, "Copy diagnostics", false, () -> {
            ClipboardManager clipboard = getSystemService(ClipboardManager.class);
            if (clipboard == null) return;
            clipboard.setPrimaryClip(ClipData.newPlainText("My Gboard Diagnostics", diagText));
            if (Build.VERSION.SDK_INT < 33) Toast.makeText(this, "Diagnostics copied", Toast.LENGTH_SHORT).show();
        });
        section("Current settings");
        TextView json = text(exportJson(this), 12, secondary);
        json.setTypeface(Typeface.MONOSPACE);
        json.setTextIsSelectable(true);
        card().addView(json);
    }

    private void launchBgPicker() {
        try {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("image/*");
            startActivityForResult(intent, REQ_PICK_BG);
        } catch (Throwable ignored) {
            Toast.makeText(this, "No image picker available", Toast.LENGTH_SHORT).show();
        }
    }

    private void promptImportLibrary() {
        boolean restoreKeyboard = imeOpen;
        EditText field = new EditText(this);
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        field.setTypeface(Typeface.MONOSPACE);
        field.setTextSize(13);
        field.setHint("Paste exported saved themes bundle JSON");
        field.setMinLines(4);
        field.setMaxLines(9);
        LinearLayout wrapper = column();
        wrapper.setPadding(dp(20), dp(8), dp(20), 0);
        wrapper.addView(field);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Import saved themes")
                .setView(wrapper)
                .setPositiveButton("Import", (d, w) -> {
                    int count = StudioPresetLibrary.importAllJson(this, field.getText().toString());
                    Toast.makeText(this, count > 0 ? "Imported " + count + " theme(s)" : "Invalid theme bundle JSON", Toast.LENGTH_SHORT).show();
                    if (count > 0) render();
                })
                .setNegativeButton("Cancel", null)
                .create();
        if (restoreKeyboard) dialog.setOnDismissListener(d -> input.postDelayed(() -> showKeyboard(true), 120));
        dialog.show();
    }

    private void launchFontPicker() {
        try {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("*/*");
            intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{
                    "font/ttf", "font/otf", "application/x-font-ttf", "application/x-font-otf", "application/octet-stream"
            });
            startActivityForResult(intent, REQ_PICK_FONT);
        } catch (Throwable ignored) {
            Toast.makeText(this, "No file picker available", Toast.LENGTH_SHORT).show();
        }
    }

    private void promptSaveTheme() {
        boolean restoreKeyboard = imeOpen;
        EditText field = new EditText(this);
        field.setSingleLine(true);
        field.setHint("e.g. OLED Night");
        LinearLayout wrapper = column();
        wrapper.setPadding(dp(20), dp(8), dp(20), 0);
        wrapper.addView(field);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Save current theme")
                .setView(wrapper)
                .setPositiveButton("Save", (d, w) -> {
                    String name = field.getText().toString().trim();
                    if (StudioPresetLibrary.saveCurrent(this, name)) {
                        render();
                        Toast.makeText(this, "Saved " + name, Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(this, "Enter a theme name", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .create();
        if (restoreKeyboard) dialog.setOnDismissListener(d -> input.postDelayed(() -> showKeyboard(true), 120));
        dialog.show();
    }

    private void promptSpacebarText() {
        boolean restoreKeyboard = imeOpen;
        EditText field = new EditText(this);
        field.setSingleLine(true);
        field.setHint("Leave empty for default language");
        field.setText(cfg.spacebarText);
        field.selectAll();
        LinearLayout wrapper = column();
        wrapper.setPadding(dp(20), dp(8), dp(20), 0);
        wrapper.addView(field);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Spacebar text")
                .setView(wrapper)
                .setPositiveButton("Apply", (d, w) -> {
                    String text = field.getText().toString().trim();
                    if (text.length() > 24) text = text.substring(0, 24);
                    StudioPrefs.save(prefs.edit().putString(KEY_SPACEBAR_TEXT, text));
                    refresh();
                })
                .setNegativeButton("Cancel", null)
                .create();
        if (restoreKeyboard) dialog.setOnDismissListener(d -> input.postDelayed(() -> showKeyboard(true), 120));
        dialog.show();
    }

    private String buildDiagnostics() {
        String pkg = getPackageName();
        String ver = "unknown";
        try {
            PackageInfo info = getPackageManager().getPackageInfo(pkg, 0);
            if (info != null && info.versionName != null) ver = info.versionName;
        } catch (Throwable ignored) {
        }
        boolean blurOk = StudioBlurController.isCrossWindowBlurSupported(this);
        boolean agslOk = Build.VERSION.SDK_INT >= 33;
        boolean oplusOk = OplusHaptics.isSupported(this);
        boolean customFont = StudioTypefaceLoader.hasCustomFont(this);
        int savedCount = StudioPresetLibrary.list(this).size();
        boolean hooked = StudioKeyboardRuntime.isInputViewAttached();
        return "Package: " + pkg
                + "\nVersion: " + ver
                + "\nAndroid API: " + Build.VERSION.SDK_INT
                + "\nPreset (D/L): " + cfg.darkPresetId + " / " + cfg.lightPresetId
                + "\nCross-window blur: " + (blurOk ? "Enabled" : "Fallback (solid)")
                + "\nAGSL shaders: " + (agslOk ? "Available (API 33+)" : "Canvas fallback")
                + "\nO-Haptics motor: " + (oplusOk ? "Detected" : "Standard haptics")
                + "\nCustom font: " + (customFont ? (StudioTypefaceLoader.customFontSizeBytes(this) / 1024L) + " KB" : "None")
                + "\nBackground photo: " + (StudioBackgroundManager.hasBackground(this) ? Math.max(1L, StudioBackgroundManager.backgroundSizeBytes(this) / 1024L) + " KB" : "None")
                + "\nSaved themes: " + savedCount
                + "\nKeyboard hook: " + (hooked ? "Attached" : "Standby");
    }

    private void editValue(boolean importing) {
        boolean restoreKeyboard = imeOpen;
        EditText field = new EditText(this);
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                | (importing ? InputType.TYPE_TEXT_FLAG_MULTI_LINE : InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS));
        field.setTypeface(Typeface.MONOSPACE);
        field.setTextSize(14);
        field.setHint(importing ? "Paste your settings here" : "#60A5FA");
        if (importing) {
            field.setMinLines(4);
            field.setMaxLines(9);
        } else {
            field.setText(hex(cfg.enterCustomColor));
            field.selectAll();
        }
        LinearLayout wrapper = column();
        wrapper.setPadding(dp(20), dp(8), dp(20), 0);
        wrapper.addView(field);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(importing ? "Import settings" : "Custom Enter color")
                .setView(wrapper).setNegativeButton("Cancel", null)
                .setPositiveButton(importing ? "Import" : "Apply", null).create();
        dialog.setOnDismissListener(d -> {
            if (restoreKeyboard) input.post(() -> showKeyboard(true));
        });
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String raw = field.getText().toString().trim();
            if (importing) {
                String previous = exportJson(this);
                if (!importJson(this, raw)) {
                    field.setError("Check the JSON, preset names and setting values.");
                    return;
                }
                undo = previous;
            } else {
                if (!raw.matches("#?[0-9a-fA-F]{6}")) {
                    field.setError("Use six hex digits, such as #60A5FA");
                    return;
                }
                SharedPreferences.Editor editor = prefs.edit()
                        .putInt(KEY_ENTER_CUSTOM_COLOR, Color.parseColor(raw.startsWith("#") ? raw : "#" + raw))
                        .putInt(KEY_ENTER_ACCENT_MODE, ACCENT_CUSTOM);
                if (cfg.enterStyle == StylePreset.ENTER_MATCH) editor.remove(KEY_ENTER_STYLE);
                StudioPrefs.save(editor);
            }
            refresh();
            dialog.dismiss();
        });
    }

    private void action(LinearLayout card, String label, boolean primary, Runnable run) {
        TextView view = button(label, primary ? accent : muted, primary ? HctColorUtil.contrastForeground(accent) : ink);
        view.setOnClickListener(v -> run.run());
        LinearLayout.LayoutParams lp = size(MATCH_PARENT, WRAP_CONTENT);
        lp.setMargins(0, dp(4), 0, dp(4));
        card.addView(view, lp);
    }

    private void toggle(LinearLayout card, String title, String hint, String key, boolean checked) {
        LinearLayout line = row();
        line.setMinimumHeight(dp(54));
        LinearLayout labels = column();
        labels.setPadding(0, dp(8), dp(10), dp(8));
        labels.addView(text(title, 15, ink));
        if (hint != null) labels.addView(text(hint, 13, secondary));
        line.addView(labels, weight());
        Switch toggle = new Switch(this);
        toggle.setContentDescription(title);
        tintSwitch(toggle, checked);
        toggle.setOnCheckedChangeListener((button, value) -> {
            StudioPrefs.save(prefs.edit().putBoolean(key, value));
            refresh();
        });
        line.addView(toggle);
        line.setOnClickListener(v -> toggle.toggle());
        card.addView(line);
    }

    private void tintSwitch(Switch toggle, boolean checked) {
        toggle.setChecked(checked);
        toggle.setThumbTintList(ColorStateList.valueOf(checked ? accent : secondary));
        toggle.setTrackTintList(ColorStateList.valueOf(checked ? (0x66000000 | accent & 0xFFFFFF) : muted));
    }

    private void tri(LinearLayout card, String title, String key, int current) {
        choice(card, title, key, current, -1, "Auto", "Off", "On");
    }

    private void choice(LinearLayout card, String title, String key, int current, int first, String... choices) {
        segments(card, title, choices, current - first, index -> {
            SharedPreferences.Editor editor = prefs.edit().putInt(key, first + index);
            if (KEY_ENTER_STYLE.equals(key) && cfg.enterAccentMode == ACCENT_MATCH_KEYS) {
                editor.remove(KEY_ENTER_ACCENT_MODE);
            }
            StudioPrefs.save(editor);
            refresh();
        });
    }

    private void segments(LinearLayout card, String title, String[] values, int selected,
                          java.util.function.IntConsumer apply) {
        if (title != null) {
            TextView heading = text(title, 15, ink);
            heading.setPadding(0, dp(12), 0, dp(8));
            card.addView(heading);
        }
        LinearLayout group = row();
        group.setBaselineAligned(false);
        group.setBackground(shape(muted, 14, 0));
        group.setPadding(dp(3), dp(3), dp(3), dp(3));
        for (int i = 0; i < values.length; i++) {
            boolean active = i == selected;
            TextView segment = button(values[i], active ? accent : Color.TRANSPARENT,
                    active ? HctColorUtil.contrastForeground(accent) : secondary);
            segment.setTextSize(values.length > 3 ? 12 : 14);
            segment.setMinHeight(dp(40));
            segment.setPadding(dp(2), dp(5), dp(2), dp(5));
            segment.setSelected(active);
            segment.setContentDescription((title == null ? "Theme" : title) + ", " + values[i]);
            int index = i;
            segment.setOnClickListener(v -> apply.accept(index));
            group.addView(segment, weight());
        }
        LinearLayout.LayoutParams lp = size(MATCH_PARENT, WRAP_CONTENT);
        lp.bottomMargin = title == null ? 0 : dp(6);
        card.addView(group, lp);
    }

    private void slider(LinearLayout card, String title, String key, int current, int effective,
                        int defaultValue, int min, int max, String suffix) {
        LinearLayout heading = row();
        heading.addView(text(title, 15, ink), weight());
        TextView reset = button("Reset", Color.TRANSPARENT, secondary);
        reset.setVisibility(current == defaultValue ? View.INVISIBLE : View.VISIBLE);
        reset.setContentDescription("Reset " + title);
        reset.setOnClickListener(v -> {
            StudioPrefs.save(prefs.edit().remove(key));
            refresh();
        });
        heading.addView(reset);
        TextView value = bold("", 13, ink);
        value.setGravity(Gravity.CENTER);
        value.setBackground(shape(muted, 10, 0));
        value.setPadding(dp(9), dp(6), dp(9), dp(6));
        java.util.function.IntConsumer display = n -> value.setText((KEY_BORDER_WIDTH_TENTHS.equals(key)
                ? String.format(Locale.ROOT, "%.1f", n / 10f) : String.valueOf(n)) + suffix);
        display.accept(effective);
        heading.addView(value);
        card.addView(heading);
        SeekBar slider = new SeekBar(this);
        slider.setContentDescription("Adjust " + title);
        slider.setMax(max - min);
        slider.setProgress(effective - min);
        slider.setMinimumHeight(dp(36));
        slider.setProgressTintList(ColorStateList.valueOf(accent));
        slider.setThumbTintList(ColorStateList.valueOf(accent));
        slider.setProgressBackgroundTintList(ColorStateList.valueOf(line));
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int position, boolean fromUser) {
                if (!fromUser) return;
                int next = min + position;
                display.accept(next);
                reset.setVisibility(next == defaultValue ? View.INVISIBLE : View.VISIBLE);
                StudioPrefs.save(prefs.edit().putInt(key, next));
                cfg = snapshot(MyGboardSettingsActivity.this);
                palette = StudioPalette.resolve(MyGboardSettingsActivity.this, cfg);
                preview.update(cfg, palette);
                StudioKeyboardRuntime.requestLiveRefresh();
            }
            @Override public void onStartTrackingTouch(SeekBar bar) {}
            @Override public void onStopTrackingTouch(SeekBar bar) {}
        });
        card.addView(slider, size(MATCH_PARENT, dp(40)));
    }

    private void section(String title) {
        TextView view = bold(title, 17, ink);
        view.setPadding(dp(2), dp(14), 0, dp(9));
        content.addView(view);
    }

    private void note(String message) {
        TextView view = text(message, 13, secondary);
        view.setPadding(dp(3), dp(3), dp(3), dp(10));
        content.addView(view);
    }

    private LinearLayout card() {
        LinearLayout view = column();
        view.setPadding(dp(14), dp(9), dp(14), dp(9));
        view.setBackground(shape(surface, 20, line));
        content.addView(view, size(MATCH_PARENT, WRAP_CONTENT));
        return view;
    }

    private LinearLayout column() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    private LinearLayout row() {
        LinearLayout layout = new LinearLayout(this);
        layout.setGravity(Gravity.CENTER_VERTICAL);
        return layout;
    }

    private TextView text(String label, int sp, int color) {
        TextView view = new TextView(this);
        view.setText(label);
        view.setTextSize(sp);
        view.setTextColor(color);
        return view;
    }

    private TextView bold(String label, int sp, int color) {
        TextView view = text(label, sp, color);
        view.setTypeface(Typeface.DEFAULT_BOLD);
        return view;
    }

    private TextView button(String title, int fill, int color) {
        TextView button = bold(title, 13, color);
        button.setGravity(Gravity.CENTER);
        button.setMinHeight(dp(44));
        button.setPadding(dp(12), dp(6), dp(12), dp(6));
        button.setBackground(clickable(fill, 12, 0));
        return button;
    }

    private GradientDrawable shape(int fill, int radius, int border) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(fill);
        shape.setCornerRadius(dp(radius));
        if (border != 0) shape.setStroke(dp(1), border);
        return shape;
    }

    private RippleDrawable clickable(int fill, int radius, int border) {
        return ripple(shape(fill, radius, border));
    }

    private RippleDrawable ripple(GradientDrawable shape) {
        return new RippleDrawable(ColorStateList.valueOf(night ? 0x26FFFFFF : 0x18000000), shape, null);
    }

    private static LinearLayout.LayoutParams size(int w, int h) {
        return new LinearLayout.LayoutParams(w, h);
    }

    private static LinearLayout.LayoutParams weight() {
        return new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f);
    }

    private int dp(int value) {
        return Math.round(value * density);
    }

    private static String hex(int color) {
        return String.format(Locale.ROOT, "#%06X", color & 0xFFFFFF);
    }
}
