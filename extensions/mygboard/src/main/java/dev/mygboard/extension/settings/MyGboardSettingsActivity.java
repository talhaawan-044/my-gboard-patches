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
import android.graphics.Insets;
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
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.GridLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import dev.mygboard.extension.blur.StudioBlurController;
import dev.mygboard.extension.motion.OplusHaptics;
import dev.mygboard.extension.runtime.StudioKeyboardRuntime;
import dev.mygboard.extension.theme.StudioPalette;
import dev.mygboard.extension.theme.StudioPrefs;
import dev.mygboard.extension.theme.StudioTypefaceLoader;
import dev.mygboard.extension.theme.StylePreset;

/**
 * Redesigned My Gboard Studio settings screen.
 *
 * Key UX guarantees:
 * - Keeps the real keyboard open via a persistent live test input bar anchored directly above the
 *   IME, never unmounting the EditText when switching tabs, presets, or sliders.
 * - Uses WindowInsets.Type.ime() + adjustResize so the keyboard NEVER covers any option.
 * - Pushes live style updates straight into the open keyboard via StudioKeyboardRuntime.requestLiveRefresh().
 */
public final class MyGboardSettingsActivity extends Activity {
    private static final int TAB_PRESETS = 0;
    private static final int TAB_SHAPE = 1;
    private static final int TAB_COLOR = 2;
    private static final int TAB_EFFECTS = 3;
    private static final int TAB_BACKUP = 4;

    private static final String[] TAB_LABELS = new String[]{
            "Presets", "Shape", "Color", "Effects", "Backup"
    };

    private static final int[] ACCENT_PRESET_MODES = new int[]{
            StudioPrefs.ACCENT_PRESET,
            StudioPrefs.ACCENT_MONET,
            StudioPrefs.ACCENT_BLUE,
            StudioPrefs.ACCENT_RED,
            StudioPrefs.ACCENT_EMERALD,
            StudioPrefs.ACCENT_AMBER,
            StudioPrefs.ACCENT_VIOLET,
            StudioPrefs.ACCENT_CYAN,
            StudioPrefs.ACCENT_MATCH_KEYS,
    };

    private static final int[] ACCENT_SWATCH_COLORS = new int[]{
            0xFF94A3B8, // Preset (shown dynamically)
            0xFFA855F7, // Monet (multi-tone placeholder)
            0xFF60A5FA, // Blue
            0xFFD71921, // Red
            0xFF10B981, // Emerald
            0xFFFACC15, // Amber
            0xFFA78BFA, // Violet
            0xFF00F5D4, // Cyan
            0xFF64748B, // Match keys
    };

    private static final String[] ACCENT_MODE_NAMES = new String[]{
            "Preset", "Monet", "Blue", "Red", "Emerald", "Amber", "Violet", "Cyan", "Match"
    };

    private float density;
    private boolean uiDark;
    private int activeTab = TAB_PRESETS;
    private boolean userHidKeyboard = false;
    private boolean imeVisible = false;
    private boolean rootBuilt = false;

    // Theme tokens refreshed on theme/accent changes
    private int bgColor;
    private int cardBg;
    private int cardBorder;
    private int surfaceMuted;
    private int textPrimary;
    private int textSecondary;
    private int accentColor;

    // Persistent shell views (kept alive so the real keyboard never closes/flickers)
    private LinearLayout outerRoot;
    private LinearLayout topBar;
    private TextView titleView;
    private TextView subtitleView;
    private TextView backBtn;
    private TextView kbToggleBtn;
    private HorizontalScrollView tabScroll;
    private LinearLayout tabStrip;
    private ScrollView optionsScroll;
    private LinearLayout tabContent;
    private LinearLayout testBarContainer;
    private LinearLayout testBarPill;
    private EditText liveTestInput;
    private TextView clearTestBtn;
    private MiniKeyboardPreview fallbackPreview;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        density = getResources().getDisplayMetrics().density;

        Window window = getWindow();
        if (window != null) {
            window.setSoftInputMode(
                    WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE
                            | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                window.setDecorFitsSystemWindows(false);
            }
        }

        buildPersistentShell();
        applyChromeTheme();
        renderTabStrip();
        renderActiveTab();
        rootBuilt = true;

        // Open the real keyboard smoothly right after first frame
        outerRoot.postDelayed(() -> {
            if (!userHidKeyboard && !isFinishing()) {
                showKeyboard();
            }
        }, 120L);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (rootBuilt) {
            applyChromeTheme();
            renderTabStrip();
            renderActiveTab();
            if (!userHidKeyboard) {
                outerRoot.postDelayed(this::showKeyboard, 150L);
            }
        }
    }

    private void buildPersistentShell() {
        outerRoot = new LinearLayout(this);
        outerRoot.setOrientation(LinearLayout.VERTICAL);

        // Apply safe top system inset + bottom max(navBar, IME) inset so options sit cleanly above keyboard
        outerRoot.setOnApplyWindowInsetsListener((v, insets) -> {
            int topInset;
            int bottomInset;
            int leftInset = 0;
            int rightInset = 0;
            boolean isImeOpen;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Insets sys = insets.getInsets(WindowInsets.Type.systemBars());
                Insets ime = insets.getInsets(WindowInsets.Type.ime());
                topInset = sys.top;
                leftInset = sys.left;
                rightInset = sys.right;
                bottomInset = Math.max(sys.bottom, ime.bottom);
                isImeOpen = ime.bottom > dp(80);
            } else {
                topInset = insets.getSystemWindowInsetTop();
                leftInset = insets.getSystemWindowInsetLeft();
                rightInset = insets.getSystemWindowInsetRight();
                bottomInset = insets.getSystemWindowInsetBottom();
                isImeOpen = bottomInset > dp(120);
            }

            topBar.setPadding(dp(14) + leftInset, topInset + dp(10), dp(14) + rightInset, dp(8));
            outerRoot.setPadding(0, 0, 0, bottomInset);

            if (isImeOpen != imeVisible) {
                imeVisible = isImeOpen;
                updateKbToggleVisual();
                if (fallbackPreview != null) {
                    fallbackPreview.setVisibility(imeVisible ? View.GONE : View.VISIBLE);
                }
            }
            return insets;
        });

        // 1. Sleek Top Header Bar
        topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(dp(14), dp(12), dp(14), dp(8));

        backBtn = new TextView(this);
        backBtn.setText("←");
        backBtn.setGravity(Gravity.CENTER);
        backBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        backBtn.setOnClickListener(v -> finish());
        LinearLayout.LayoutParams backLp = new LinearLayout.LayoutParams(dp(36), dp(36));
        backLp.rightMargin = dp(10);
        topBar.addView(backBtn, backLp);

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);

        titleView = new TextView(this);
        titleView.setText("My Gboard Studio");
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        titleView.setTypeface(Typeface.DEFAULT_BOLD);
        titleCol.addView(titleView);

        subtitleView = new TextView(this);
        subtitleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        titleCol.addView(subtitleView);

        topBar.addView(titleCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        kbToggleBtn = new TextView(this);
        kbToggleBtn.setText("⌨");
        kbToggleBtn.setGravity(Gravity.CENTER);
        kbToggleBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        kbToggleBtn.setContentDescription("Toggle live keyboard");
        kbToggleBtn.setOnClickListener(v -> {
            if (imeVisible) {
                userHidKeyboard = true;
                hideKeyboard();
            } else {
                userHidKeyboard = false;
                showKeyboard();
            }
        });
        topBar.addView(kbToggleBtn, new LinearLayout.LayoutParams(dp(38), dp(36)));
        outerRoot.addView(topBar);

        // 2. Single-row Horizontal Pill Tabs
        tabScroll = new HorizontalScrollView(this);
        tabScroll.setHorizontalScrollBarEnabled(false);
        tabScroll.setPadding(dp(14), dp(2), dp(14), dp(8));
        tabScroll.setClipToPadding(false);

        tabStrip = new LinearLayout(this);
        tabStrip.setOrientation(LinearLayout.HORIZONTAL);
        tabScroll.addView(tabStrip);
        outerRoot.addView(tabScroll);

        // 3. Scrollable Options Area (always sits cleanly ABOVE the Live Test Bar & open keyboard)
        optionsScroll = new ScrollView(this);
        optionsScroll.setVerticalScrollBarEnabled(false);
        optionsScroll.setFillViewport(false);
        optionsScroll.setClipToPadding(false);

        tabContent = new LinearLayout(this);
        tabContent.setOrientation(LinearLayout.VERTICAL);
        tabContent.setPadding(dp(14), dp(4), dp(14), dp(18));
        optionsScroll.addView(tabContent);
        outerRoot.addView(optionsScroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // 4. Persistent Live Keyboard Playground / Focus Anchor Bar (pinned right above the open IME)
        testBarContainer = new LinearLayout(this);
        testBarContainer.setOrientation(LinearLayout.VERTICAL);
        testBarContainer.setPadding(dp(12), dp(7), dp(12), dp(8));

        testBarPill = new LinearLayout(this);
        testBarPill.setOrientation(LinearLayout.HORIZONTAL);
        testBarPill.setGravity(Gravity.CENTER_VERTICAL);
        testBarPill.setPadding(dp(14), dp(2), dp(8), dp(2));

        liveTestInput = new EditText(this);
        liveTestInput.setHint("Type here to test live keyboard...");
        liveTestInput.setSingleLine(true);
        liveTestInput.setBackground(null);
        liveTestInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        liveTestInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        liveTestInput.setImeOptions(EditorInfo.IME_ACTION_DONE | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        liveTestInput.setPadding(0, dp(8), dp(6), dp(8));
        liveTestInput.setOnEditorActionListener((tv, actionId, event) -> true); // keep keyboard open on Enter!
        liveTestInput.setOnClickListener(v -> userHidKeyboard = false);
        testBarPill.addView(liveTestInput, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        clearTestBtn = new TextView(this);
        clearTestBtn.setText("✕");
        clearTestBtn.setGravity(Gravity.CENTER);
        clearTestBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        clearTestBtn.setOnClickListener(v -> {
            liveTestInput.setText("");
            userHidKeyboard = false;
            showKeyboard();
        });
        testBarPill.addView(clearTestBtn, new LinearLayout.LayoutParams(dp(30), dp(30)));

        testBarContainer.addView(testBarPill, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(42)));
        outerRoot.addView(testBarContainer);

        setContentView(outerRoot);
        outerRoot.requestApplyInsets();
    }

    private void applyChromeTheme() {
        StudioPrefs.Config cfg = StudioPrefs.snapshot(this);
        uiDark = StudioPalette.resolveDarkMode(this, cfg);
        StudioPalette activePalette = StudioPalette.resolve(this, cfg);

        bgColor = uiDark ? 0xFF090C12 : 0xFFF2F5FA;
        cardBg = uiDark ? 0xFF131823 : 0xFFFFFFFF;
        cardBorder = uiDark ? 0xFF232C40 : 0xFFE2E8F0;
        surfaceMuted = uiDark ? 0xFF1C2333 : 0xFFE8EDF5;
        textPrimary = uiDark ? 0xFFF8FAFC : 0xFF0F172A;
        textSecondary = uiDark ? 0xFF94A3B8 : 0xFF475569;

        accentColor = activePalette.enterAccent;
        if ((accentColor >>> 24) < 0x80
                || (uiDark && HctColorUtilSafeLum(accentColor) < 0.08)
                || (!uiDark && HctColorUtilSafeLum(accentColor) > 0.86)) {
            accentColor = uiDark ? 0xFF60A5FA : 0xFF2563EB;
        }

        Window window = getWindow();
        if (window != null) {
            window.setStatusBarColor(bgColor);
            window.setNavigationBarColor(bgColor);
            int flags = window.getDecorView().getSystemUiVisibility();
            if (!uiDark) {
                flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            } else {
                flags &= ~(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
            }
            window.getDecorView().setSystemUiVisibility(flags);
        }

        outerRoot.setBackgroundColor(bgColor);
        titleView.setTextColor(textPrimary);

        StylePreset preset = cfg.activePreset(uiDark);
        boolean blurOk = StudioBlurController.isCrossWindowBlurSupported(this);
        subtitleView.setText(preset.displayName + " · " + (blurOk ? "Blur ready" : "Solid mode"));
        subtitleView.setTextColor(textSecondary);

        GradientDrawable backBg = new GradientDrawable();
        backBg.setShape(GradientDrawable.OVAL);
        backBg.setColor(surfaceMuted);
        backBtn.setBackground(backBg);
        backBtn.setTextColor(textPrimary);

        updateKbToggleVisual();

        testBarContainer.setBackgroundColor(uiDark ? 0xFF0D111A : 0xFFEAEEF6);
        GradientDrawable pillBg = new GradientDrawable();
        pillBg.setColor(cardBg);
        pillBg.setCornerRadius(dp(22));
        pillBg.setStroke(dp(1), cardBorder);
        testBarPill.setBackground(pillBg);

        liveTestInput.setTextColor(textPrimary);
        liveTestInput.setHintTextColor(textSecondary);
        clearTestBtn.setTextColor(textSecondary);
    }

    private void updateKbToggleVisual() {
        if (kbToggleBtn == null) return;
        GradientDrawable kbBg = new GradientDrawable();
        kbBg.setCornerRadius(dp(12));
        kbBg.setColor(imeVisible ? accentColor : surfaceMuted);
        kbToggleBtn.setBackground(kbBg);
        kbToggleBtn.setTextColor(imeVisible ? contrastOn(accentColor) : textPrimary);
    }

    private void renderTabStrip() {
        tabStrip.removeAllViews();
        for (int i = 0; i < TAB_LABELS.length; i++) {
            final int tabIdx = i;
            boolean active = (i == activeTab);
            TextView pill = new TextView(this);
            pill.setText(TAB_LABELS[i]);
            pill.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            pill.setTypeface(active ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            pill.setTextColor(active ? contrastOn(accentColor) : textSecondary);
            pill.setPadding(dp(14), dp(7), dp(14), dp(7));
            GradientDrawable gd = new GradientDrawable();
            gd.setCornerRadius(dp(999));
            gd.setColor(active ? accentColor : surfaceMuted);
            if (!active) {
                gd.setStroke(dp(1), cardBorder);
            }
            pill.setBackground(gd);
            pill.setOnClickListener(v -> {
                if (activeTab != tabIdx) {
                    activeTab = tabIdx;
                    renderTabStrip();
                    renderActiveTab();
                    optionsScroll.scrollTo(0, 0);
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i < TAB_LABELS.length - 1) lp.rightMargin = dp(8);
            tabStrip.addView(pill, lp);
        }
    }

    private void notifyChanged(boolean refreshChrome, boolean rerenderTab) {
        StudioPrefs.invalidate();
        StudioKeyboardRuntime.requestLiveRefresh();
        if (refreshChrome) {
            applyChromeTheme();
            renderTabStrip();
        }
        if (rerenderTab) {
            renderActiveTab();
        } else if (fallbackPreview != null && fallbackPreview.getVisibility() == View.VISIBLE) {
            StudioPrefs.Config cfg = StudioPrefs.snapshot(this);
            fallbackPreview.update(cfg, StudioPalette.resolve(this, cfg), density);
        }
    }

    private void renderActiveTab() {
        tabContent.removeAllViews();
        fallbackPreview = null;
        SharedPreferences sp = StudioPrefs.get(this);
        StudioPrefs.Config cfg = StudioPrefs.snapshot(this);
        StudioPalette pal = StudioPalette.resolve(this, cfg);

        switch (activeTab) {
            case TAB_PRESETS:
                renderPresetsTab(sp, cfg, pal);
                break;
            case TAB_SHAPE:
                renderShapeTab(sp, cfg, pal);
                break;
            case TAB_COLOR:
                renderColorTab(sp, cfg, pal);
                break;
            case TAB_EFFECTS:
                renderEffectsTab(sp, cfg);
                break;
            case TAB_BACKUP:
                renderBackupTab(sp, cfg);
                break;
        }
    }

    private void renderPresetsTab(SharedPreferences sp, StudioPrefs.Config cfg, StudioPalette pal) {
        // Fallback mini-preview card (only visible when real keyboard is collapsed)
        fallbackPreview = new MiniKeyboardPreview(this);
        fallbackPreview.update(cfg, pal, density);
        LinearLayout.LayoutParams prevLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(104));
        prevLp.bottomMargin = dp(10);
        fallbackPreview.setVisibility(imeVisible ? View.GONE : View.VISIBLE);
        tabContent.addView(fallbackPreview, prevLp);

        // Quick master + mode card
        LinearLayout topCard = makeCard();
        addSwitchRow(topCard, "Enable My Gboard Studio", "Apply custom style across the live keyboard",
                cfg.enabled, val -> {
                    sp.edit().putBoolean(StudioPrefs.KEY_ENABLED, val).apply();
                    notifyChanged(false, false);
                });
        addDivider(topCard);
        addSegmentedRow(topCard, "Theme Mode", new String[]{"Auto", "Dark", "Light"}, cfg.themeMode, idx -> {
            sp.edit().putInt(StudioPrefs.KEY_THEME_MODE, idx).apply();
            notifyChanged(true, true);
        });
        tabContent.addView(topCard);

        // Visual Dark Presets (show currently matching mode first!)
        if (uiDark) {
            addSectionHeader("Dark Mode Preset (Active)");
            tabContent.addView(makePresetGrid(StudioPrefs.KEY_DARK_PRESET, cfg.darkPresetId, true, sp));
            addSectionHeader("Light Mode Preset");
            tabContent.addView(makePresetGrid(StudioPrefs.KEY_LIGHT_PRESET, cfg.lightPresetId, false, sp));
        } else {
            addSectionHeader("Light Mode Preset (Active)");
            tabContent.addView(makePresetGrid(StudioPrefs.KEY_LIGHT_PRESET, cfg.lightPresetId, false, sp));
            addSectionHeader("Dark Mode Preset");
            tabContent.addView(makePresetGrid(StudioPrefs.KEY_DARK_PRESET, cfg.darkPresetId, true, sp));
        }
    }

    private void renderShapeTab(SharedPreferences sp, StudioPrefs.Config cfg, StudioPalette pal) {
        LinearLayout tierCard = makeCard();
        addSegmentedRow(tierCard, "Visual Tier", new String[]{"Full FX", "Balanced", "Solid"}, cfg.visualTier, idx -> {
            sp.edit().putInt(StudioPrefs.KEY_VISUAL_TIER, idx).apply();
            notifyChanged(true, false);
        });
        tabContent.addView(tierCard);

        addSectionHeader("Corners & Transparency");
        LinearLayout glassCard = makeCard();
        addSliderRow(glassCard, "Key Corner Radius", cfg.keyCornerDp, -1, 24,
                v -> v < 0 ? "Auto" : v + " dp", () -> {
                    sp.edit().putInt(StudioPrefs.KEY_KEY_CORNER_DP, StudioPrefs.OVERRIDE_AUTO).apply();
                    notifyChanged(false, true);
                }, v -> {
                    sp.edit().putInt(StudioPrefs.KEY_KEY_CORNER_DP, v).apply();
                    notifyChanged(false, false);
                });
        addDivider(glassCard);
        addSliderRow(glassCard, "Panel Top Radius", cfg.panelCornerDp, -1, 34,
                v -> v < 0 ? "Auto" : v + " dp", () -> {
                    sp.edit().putInt(StudioPrefs.KEY_PANEL_CORNER_DP, StudioPrefs.OVERRIDE_AUTO).apply();
                    notifyChanged(false, true);
                }, v -> {
                    sp.edit().putInt(StudioPrefs.KEY_PANEL_CORNER_DP, v).apply();
                    notifyChanged(false, false);
                });
        addDivider(glassCard);
        addSliderRow(glassCard, "Background Blur", cfg.blurRadiusPx, -1, 100,
                v -> v < 0 ? "Auto" : (v == 0 ? "Off" : v + " px"), () -> {
                    sp.edit().putInt(StudioPrefs.KEY_BLUR_RADIUS, StudioPrefs.OVERRIDE_AUTO).apply();
                    notifyChanged(false, true);
                }, v -> {
                    sp.edit().putInt(StudioPrefs.KEY_BLUR_RADIUS, v).apply();
                    notifyChanged(false, false);
                });
        addDivider(glassCard);
        addSliderRow(glassCard, "Panel Opacity", cfg.panelOpacity, -1, 100,
                v -> v < 0 ? "Auto" : v + "%", () -> {
                    sp.edit().putInt(StudioPrefs.KEY_PANEL_OPACITY, StudioPrefs.OVERRIDE_AUTO).apply();
                    notifyChanged(false, true);
                }, v -> {
                    sp.edit().putInt(StudioPrefs.KEY_PANEL_OPACITY, v).apply();
                    notifyChanged(false, false);
                });
        addDivider(glassCard);
        addSliderRow(glassCard, "Key Opacity", cfg.keyOpacity, -1, 100,
                v -> v < 0 ? "Auto" : v + "%", () -> {
                    sp.edit().putInt(StudioPrefs.KEY_KEY_OPACITY, StudioPrefs.OVERRIDE_AUTO).apply();
                    notifyChanged(false, true);
                }, v -> {
                    sp.edit().putInt(StudioPrefs.KEY_KEY_OPACITY, v).apply();
                    notifyChanged(false, false);
                });
        tabContent.addView(glassCard);

        addSectionHeader("Borders & Spacing");
        LinearLayout borderCard = makeCard();
        addSliderRow(borderCard, "Key Border Width", cfg.borderWidthTenths, -1, 25,
                v -> v < 0 ? "Auto" : String.format("%.1f dp", v / 10f), () -> {
                    sp.edit().putInt(StudioPrefs.KEY_BORDER_WIDTH_TENTHS, StudioPrefs.OVERRIDE_AUTO).apply();
                    notifyChanged(false, true);
                }, v -> {
                    sp.edit().putInt(StudioPrefs.KEY_BORDER_WIDTH_TENTHS, v).apply();
                    notifyChanged(false, false);
                });
        addDivider(borderCard);
        addSliderRow(borderCard, "Side Padding", cfg.sidePaddingDp, 0, 16,
                v -> v + " dp", () -> {
                    sp.edit().putInt(StudioPrefs.KEY_SIDE_PADDING_DP, StudioPrefs.DEFAULT_SIDE_PADDING_DP).apply();
                    notifyChanged(false, true);
                }, v -> {
                    sp.edit().putInt(StudioPrefs.KEY_SIDE_PADDING_DP, v).apply();
                    notifyChanged(false, false);
                });
        addDivider(borderCard);
        addSliderRow(borderCard, "Key Font Size", cfg.fontScalePct, 75, 130,
                v -> v + "%", () -> {
                    sp.edit().putInt(StudioPrefs.KEY_FONT_SCALE_PCT, StudioPrefs.DEFAULT_FONT_SCALE_PCT).apply();
                    notifyChanged(false, true);
                }, v -> {
                    sp.edit().putInt(StudioPrefs.KEY_FONT_SCALE_PCT, v).apply();
                    notifyChanged(false, false);
                });
        tabContent.addView(borderCard);
    }

    private void renderColorTab(SharedPreferences sp, StudioPrefs.Config cfg, StudioPalette pal) {
        addSectionHeader("Accent & Enter Color");
        LinearLayout accentCard = makeCard();

        // Inline swatch selector strip
        LinearLayout swatchCol = new LinearLayout(this);
        swatchCol.setOrientation(LinearLayout.VERTICAL);
        swatchCol.setPadding(dp(14), dp(12), dp(14), dp(12));

        LinearLayout swatchHdr = new LinearLayout(this);
        swatchHdr.setOrientation(LinearLayout.HORIZONTAL);
        swatchHdr.setGravity(Gravity.CENTER_VERTICAL);
        TextView swTitle = new TextView(this);
        swTitle.setText("Color Source");
        swTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        swTitle.setTypeface(Typeface.DEFAULT_BOLD);
        swTitle.setTextColor(textPrimary);
        swatchHdr.addView(swTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView customBtn = new TextView(this);
        customBtn.setText(cfg.enterAccentMode == StudioPrefs.ACCENT_CUSTOM
                ? String.format("#%06X", cfg.enterCustomColor & 0xFFFFFF)
                : "Custom #Hex");
        customBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        customBtn.setTypeface(Typeface.MONOSPACE);
        customBtn.setPadding(dp(10), dp(4), dp(10), dp(4));
        GradientDrawable cBg = new GradientDrawable();
        cBg.setCornerRadius(dp(999));
        cBg.setColor(cfg.enterAccentMode == StudioPrefs.ACCENT_CUSTOM ? accentColor : surfaceMuted);
        customBtn.setBackground(cBg);
        customBtn.setTextColor(cfg.enterAccentMode == StudioPrefs.ACCENT_CUSTOM ? contrastOn(accentColor) : textPrimary);
        customBtn.setOnClickListener(v -> showCustomHexDialog(sp, cfg.enterCustomColor));
        swatchHdr.addView(customBtn);
        swatchCol.addView(swatchHdr);

        HorizontalScrollView swScroll = new HorizontalScrollView(this);
        swScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout swRow = new LinearLayout(this);
        swRow.setOrientation(LinearLayout.HORIZONTAL);
        swRow.setPadding(0, dp(10), 0, dp(2));

        for (int i = 0; i < ACCENT_PRESET_MODES.length; i++) {
            final int mode = ACCENT_PRESET_MODES[i];
            boolean selected = cfg.enterAccentMode == mode;
            int dotColor = (mode == StudioPrefs.ACCENT_PRESET)
                    ? cfg.activePreset(uiDark).swatchColor
                    : ACCENT_SWATCH_COLORS[i];

            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(Gravity.CENTER_HORIZONTAL);
            item.setPadding(dp(4), dp(2), dp(4), dp(2));

            View dot = new View(this);
            GradientDrawable dg = new GradientDrawable();
            dg.setShape(GradientDrawable.OVAL);
            dg.setColor(dotColor);
            dg.setStroke(dp(selected ? 3 : 1), selected ? textPrimary : cardBorder);
            dot.setBackground(dg);
            item.addView(dot, new LinearLayout.LayoutParams(dp(28), dp(28)));

            TextView lbl = new TextView(this);
            lbl.setText(ACCENT_MODE_NAMES[i]);
            lbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
            lbl.setTextColor(selected ? textPrimary : textSecondary);
            lbl.setTypeface(selected ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            lbl.setPadding(0, dp(4), 0, 0);
            item.addView(lbl);

            item.setOnClickListener(v -> {
                sp.edit().putInt(StudioPrefs.KEY_ENTER_ACCENT_MODE, mode).apply();
                notifyChanged(true, true);
            });
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            ilp.rightMargin = dp(8);
            swRow.addView(item, ilp);
        }
        swScroll.addView(swRow);
        swatchCol.addView(swScroll);
        accentCard.addView(swatchCol);

        addDivider(accentCard);
        addSegmentedRow(accentCard, "Enter Key Style",
                new String[]{"Auto", "Solid", "Pill", "Outline", "Match"},
                cfg.enterStyle + 1, idx -> {
                    sp.edit().putInt(StudioPrefs.KEY_ENTER_STYLE, idx - 1).apply();
                    notifyChanged(false, false);
                });
        tabContent.addView(accentCard);

        addSectionHeader("Typography & Texture");
        LinearLayout typeCard = makeCard();
        addSegmentedRow(typeCard, "Key Font Family",
                new String[]{"Auto", "Sans", "Geo", "Mono", "Serif"},
                cfg.fontFamily + 1, idx -> {
                    sp.edit().putInt(StudioPrefs.KEY_FONT_FAMILY, idx - 1).apply();
                    notifyChanged(false, false);
                });
        addDivider(typeCard);
        addSegmentedRow(typeCard, "Panel Texture",
                new String[]{"Auto", "Clean", "Dots", "Scan"},
                cfg.textureMode + 1, idx -> {
                    sp.edit().putInt(StudioPrefs.KEY_TEXTURE_MODE, idx - 1).apply();
                    notifyChanged(false, false);
                });
        tabContent.addView(typeCard);

        addSectionHeader("Label Style");
        LinearLayout lblCard = makeCard();
        addTriStateRow(lblCard, "Bold Labels", cfg.boldLabelsMode, val -> {
            sp.edit().putInt(StudioPrefs.KEY_BOLD_LABELS_MODE, val).apply();
            notifyChanged(false, false);
        });
        addDivider(lblCard);
        addTriStateRow(lblCard, "Uppercase Keys", cfg.uppercaseMode, val -> {
            sp.edit().putInt(StudioPrefs.KEY_UPPERCASE_MODE, val).apply();
            notifyChanged(false, false);
        });
        tabContent.addView(lblCard);
    }

    private void renderEffectsTab(SharedPreferences sp, StudioPrefs.Config cfg) {
        addSectionHeader("Surface Lighting & Depth");
        LinearLayout surfaceCard = makeCard();
        addTriStateRow(surfaceCard, "Specular Rim Glow", cfg.rimGlowMode, val -> {
            sp.edit().putInt(StudioPrefs.KEY_RIM_GLOW_MODE, val).apply();
            notifyChanged(false, false);
        });
        addDivider(surfaceCard);
        addTriStateRow(surfaceCard, "3D Keycap Bevel Lip", cfg.bevelMode, val -> {
            sp.edit().putInt(StudioPrefs.KEY_BEVEL_MODE, val).apply();
            notifyChanged(false, false);
        });
        addDivider(surfaceCard);
        addTriStateRow(surfaceCard, "Hard Offset Shadow", cfg.hardShadowMode, val -> {
            sp.edit().putInt(StudioPrefs.KEY_HARD_SHADOW_MODE, val).apply();
            notifyChanged(false, false);
        });
        tabContent.addView(surfaceCard);

        addSectionHeader("Motion & Feedback");
        LinearLayout motionCard = makeCard();
        addSwitchRow(motionCard, "Spring Key Press", "Smooth damped scale bounce on press",
                cfg.springPressEnabled, val -> {
                    sp.edit().putBoolean(StudioPrefs.KEY_SPRING_PRESS, val).apply();
                    notifyChanged(false, false);
                });
        addDivider(motionCard);
        addSegmentedRow(motionCard, "Spring Strength",
                new String[]{"Subtle", "Normal", "Bouncy"}, cfg.springStrength, idx -> {
                    sp.edit().putInt(StudioPrefs.KEY_SPRING_STRENGTH, idx).apply();
                    notifyChanged(false, false);
                });
        addDivider(motionCard);
        addSwitchRow(motionCard, "Fingertip Spotlight", "Soft light following tap inside pressed key",
                cfg.spotlightEnabled, val -> {
                    sp.edit().putBoolean(StudioPrefs.KEY_SPOTLIGHT, val).apply();
                    notifyChanged(false, false);
                });
        addDivider(motionCard);
        addSwitchRow(motionCard, "Neighbor Key Glow", "Reflect light onto nearby keys",
                cfg.neighborGlowEnabled, val -> {
                    sp.edit().putBoolean(StudioPrefs.KEY_NEIGHBOR_GLOW, val).apply();
                    notifyChanged(false, false);
                });
        addDivider(motionCard);
        addSwitchRow(motionCard, "O-Haptics",
                OplusHaptics.isSupported(this) ? "OPPO/OnePlus linear motor tap" : "Not detected on this device",
                cfg.oplusHapticsEnabled, val -> {
                    sp.edit().putBoolean(StudioPrefs.KEY_OPLUS_HAPTICS, val).apply();
                    notifyChanged(false, false);
                });
        tabContent.addView(motionCard);

        addSectionHeader("Layout & Details");
        LinearLayout detailCard = makeCard();
        addSegmentedRow(detailCard, "Key Popup Style",
                new String[]{"Themed Minimal", "Stock Gboard"}, cfg.popupMode, idx -> {
                    sp.edit().putInt(StudioPrefs.KEY_POPUP_MODE, idx).apply();
                    notifyChanged(false, false);
                });
        addDivider(detailCard);
        addSwitchRow(detailCard, "Seamless Gesture Bar", "Match bottom bar with keyboard surface",
                cfg.seamlessNavBar, val -> {
                    sp.edit().putBoolean(StudioPrefs.KEY_SEAMLESS_NAV, val).apply();
                    notifyChanged(false, false);
                });
        addDivider(detailCard);
        addSwitchRow(detailCard, "Clean Outline Icons", "Minimal geometric icons in toolbar",
                cfg.oppoIconsEnabled, val -> {
                    sp.edit().putBoolean(StudioPrefs.KEY_OPPO_ICONS, val).apply();
                    notifyChanged(false, false);
                });
        addDivider(detailCard);
        addSwitchRow(detailCard, "Spacebar Waveform", "Subtle minimal bar on spacebar",
                cfg.spacebarWaveformEnabled, val -> {
                    sp.edit().putBoolean(StudioPrefs.KEY_SPACEBAR_WAVEFORM, val).apply();
                    notifyChanged(false, false);
                });
        addDivider(detailCard);
        addSwitchRow(detailCard, "Right-Align Toolbar", "Bring toolbar icons closer to thumb",
                cfg.rightAlignToolbar, val -> {
                    sp.edit().putBoolean(StudioPrefs.KEY_RIGHT_ALIGN_TOOLBAR, val).apply();
                    notifyChanged(false, false);
                });
        addDivider(detailCard);
        addSwitchRow(detailCard, "Hide Key Sub-Labels", "Cleaner minimalist letter keys",
                cfg.hideSubLabels, val -> {
                    sp.edit().putBoolean(StudioPrefs.KEY_HIDE_SUB_LABELS, val).apply();
                    notifyChanged(false, false);
                });
        addDivider(detailCard);
        addSwitchRow(detailCard, "Respect Battery Saver", "Auto-disable blur/FX in Power Save",
                cfg.respectPowerMode, val -> {
                    sp.edit().putBoolean(StudioPrefs.KEY_RESPECT_POWER_MODE, val).apply();
                    notifyChanged(false, false);
                });
        tabContent.addView(detailCard);
    }

    private void renderBackupTab(SharedPreferences sp, StudioPrefs.Config cfg) {
        addSectionHeader("Preset JSON Backup");
        LinearLayout card = makeCard();
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(14), dp(14), dp(14), dp(14));

        TextView desc = new TextView(this);
        desc.setText("Export your tuned config as JSON, or paste a preset exported from the HTML UI Studio.");
        desc.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        desc.setTextColor(textSecondary);
        desc.setPadding(0, 0, 0, dp(12));
        col.addView(desc);

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);

        Button exportBtn = makeActionBtn("Export JSON", accentColor, contrastOn(accentColor));
        exportBtn.setOnClickListener(v -> {
            String json = StudioPrefs.exportJson(this);
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("My Gboard Preset", json));
                Toast.makeText(this, "Preset JSON copied!", Toast.LENGTH_SHORT).show();
            }
        });
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, dp(42), 1f);
        lp1.rightMargin = dp(8);
        btnRow.addView(exportBtn, lp1);

        Button importBtn = makeActionBtn("Import JSON", surfaceMuted, textPrimary);
        importBtn.setOnClickListener(v -> showImportJsonDialog());
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(0, dp(42), 1f);
        btnRow.addView(importBtn, lp2);
        col.addView(btnRow);

        Button resetBtn = makeActionBtn("Reset All Slider & Toggle Overrides", surfaceMuted, 0xFFEF4444);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(42));
        rlp.topMargin = dp(10);
        resetBtn.setOnClickListener(v -> {
            StudioPrefs.resetPresetOverrides(this);
            notifyChanged(true, true);
            Toast.makeText(this, "Reset to preset defaults", Toast.LENGTH_SHORT).show();
        });
        col.addView(resetBtn, rlp);

        card.addView(col);
        tabContent.addView(card);

        addSectionHeader("Current Snapshot");
        LinearLayout snapCard = makeCard();
        TextView snap = new TextView(this);
        snap.setText(StudioPrefs.exportJson(this));
        snap.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        snap.setTypeface(Typeface.MONOSPACE);
        snap.setTextColor(textSecondary);
        snap.setPadding(dp(14), dp(12), dp(14), dp(12));
        snap.setTextIsSelectable(true);
        snapCard.addView(snap);
        tabContent.addView(snapCard);
    }

    private View makePresetGrid(String prefKey, String selectedId, boolean previewDark, SharedPreferences sp) {
        GridLayout grid = new GridLayout(this);
        grid.setColumnCount(2);
        grid.setUseDefaultMargins(false);

        for (int i = 0; i < StylePreset.ALL.length; i++) {
            final StylePreset preset = StylePreset.ALL[i];
            boolean selected = preset.id.equals(selectedId);

            LinearLayout tile = new LinearLayout(this);
            tile.setOrientation(LinearLayout.VERTICAL);
            tile.setPadding(dp(8), dp(8), dp(8), dp(9));
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(cardBg);
            bg.setCornerRadius(dp(16));
            bg.setStroke(dp(selected ? 2 : 1), selected ? accentColor : cardBorder);
            tile.setBackground(bg);

            // Real miniature keyboard thumbnail for this preset
            PresetSwatchView thumb = new PresetSwatchView(this, preset, previewDark, density);
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(42));
            tlp.bottomMargin = dp(6);
            tile.addView(thumb, tlp);

            LinearLayout meta = new LinearLayout(this);
            meta.setOrientation(LinearLayout.HORIZONTAL);
            meta.setGravity(Gravity.CENTER_VERTICAL);

            TextView name = new TextView(this);
            name.setText(preset.displayName);
            name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            name.setTypeface(selected ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            name.setTextColor(textPrimary);
            meta.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView tag = new TextView(this);
            tag.setText(selected ? "✓" : preset.badge);
            tag.setTextSize(TypedValue.COMPLEX_UNIT_SP, selected ? 12 : 9);
            tag.setTypeface(selected ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            tag.setTextColor(selected ? accentColor : textSecondary);
            meta.addView(tag);
            tile.addView(meta);

            tile.setOnClickListener(v -> {
                sp.edit().putString(prefKey, preset.id).apply();
                notifyChanged(true, true);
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
        LinearLayout wrap = new LinearLayout(this);
        wrap.setPadding(dp(18), dp(8), dp(18), 0);
        wrap.addView(input, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        AlertDialog dialog = new AlertDialog.Builder(this)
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
                            notifyChanged(true, true);
                            return;
                        } catch (Throwable ignored) {
                        }
                    }
                    Toast.makeText(this, "Enter a valid 6-digit hex (e.g. #60A5FA)", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .create();
        dialog.setOnDismissListener(d -> {
            if (!userHidKeyboard) outerRoot.postDelayed(this::showKeyboard, 120L);
        });
        dialog.show();
    }

    private void showImportJsonDialog() {
        EditText input = new EditText(this);
        input.setHint("Paste JSON exported from UI Studio or My Gboard...");
        input.setMinLines(4);
        LinearLayout wrap = new LinearLayout(this);
        wrap.setPadding(dp(18), dp(8), dp(18), 0);
        wrap.addView(input, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Import Preset JSON")
                .setView(wrap)
                .setPositiveButton("Import", (d, w) -> {
                    boolean ok = StudioPrefs.importJson(this, input.getText().toString());
                    Toast.makeText(this, ok ? "Preset imported!" : "Invalid preset JSON", Toast.LENGTH_SHORT).show();
                    if (ok) notifyChanged(true, true);
                })
                .setNegativeButton("Cancel", null)
                .create();
        dialog.setOnDismissListener(d -> {
            if (!userHidKeyboard) outerRoot.postDelayed(this::showKeyboard, 120L);
        });
        dialog.show();
    }

    private void showKeyboard() {
        if (liveTestInput == null) return;
        liveTestInput.requestFocus();
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) {
            imm.showSoftInput(liveTestInput, InputMethodManager.SHOW_IMPLICIT);
        }
    }

    private void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null && liveTestInput != null) {
            imm.hideSoftInputFromWindow(liveTestInput.getWindowToken(), 0);
        }
    }

    // ---- UI Builders ----

    private LinearLayout makeCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(cardBg);
        gd.setCornerRadius(dp(18));
        gd.setStroke(dp(1), cardBorder);
        card.setBackground(gd);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(4);
        card.setLayoutParams(lp);
        return card;
    }

    private void addSectionHeader(String label) {
        TextView tv = new TextView(this);
        tv.setText(label.toUpperCase());
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setLetterSpacing(0.07f);
        tv.setTextColor(textSecondary);
        tv.setPadding(dp(6), dp(12), dp(6), dp(6));
        tabContent.addView(tv);
    }

    private void addDivider(LinearLayout parent) {
        View v = new View(this);
        v.setBackgroundColor(cardBorder);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1);
        lp.leftMargin = dp(14);
        lp.rightMargin = dp(14);
        parent.addView(v, lp);
    }

    private Button makeActionBtn(String text, int bg, int fg) {
        Button btn = new Button(this);
        btn.setText(text);
        btn.setAllCaps(false);
        btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        btn.setTypeface(Typeface.DEFAULT_BOLD);
        btn.setTextColor(fg);
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(bg);
        gd.setCornerRadius(dp(12));
        btn.setBackground(gd);
        return btn;
    }

    private interface BoolCallback { void onChanged(boolean value); }
    private interface IntCallback { void onChanged(int value); }
    private interface Formatter { String format(int value); }

    private void addSwitchRow(LinearLayout parent, String title, String subtitle, boolean checked, BoolCallback cb) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(14), dp(10), dp(14), dp(10));

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        TextView tvTitle = new TextView(this);
        tvTitle.setText(title);
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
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
        sw.setThumbTintList(ColorStateList.valueOf(checked ? accentColor : (uiDark ? 0xFFCBD5E1 : 0xFF64748B)));
        sw.setTrackTintList(ColorStateList.valueOf(checked ? withAlpha(accentColor, 0.45f) : surfaceMuted));
        sw.setOnCheckedChangeListener((btn, isChecked) -> {
            sw.setThumbTintList(ColorStateList.valueOf(isChecked ? accentColor : (uiDark ? 0xFFCBD5E1 : 0xFF64748B)));
            sw.setTrackTintList(ColorStateList.valueOf(isChecked ? withAlpha(accentColor, 0.45f) : surfaceMuted));
            cb.onChanged(isChecked);
        });
        row.addView(sw);
        row.setOnClickListener(v -> sw.toggle());
        parent.addView(row);
    }

    private void addTriStateRow(LinearLayout parent, String title, int currentOverride, IntCallback cb) {
        addSegmentedRow(parent, title, new String[]{"Auto", "Off", "On"}, currentOverride + 1, idx -> cb.onChanged(idx - 1));
    }

    private void addSegmentedRow(LinearLayout parent, String title, String[] options, int selectedIdx, IntCallback cb) {
        int safeIdx = Math.max(0, Math.min(options.length - 1, selectedIdx));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(14), dp(10), dp(14), dp(11));

        TextView tvTitle = new TextView(this);
        tvTitle.setText(title);
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tvTitle.setTextColor(textPrimary);
        tvTitle.setPadding(0, 0, 0, dp(7));
        col.addView(tvTitle);

        LinearLayout track = new LinearLayout(this);
        track.setOrientation(LinearLayout.HORIZONTAL);
        track.setPadding(dp(3), dp(3), dp(3), dp(3));
        GradientDrawable trackBg = new GradientDrawable();
        trackBg.setCornerRadius(dp(12));
        trackBg.setColor(surfaceMuted);
        track.setBackground(trackBg);

        final TextView[] pills = new TextView[options.length];
        for (int i = 0; i < options.length; i++) {
            final int idx = i;
            TextView pill = new TextView(this);
            pill.setText(options[i]);
            pill.setGravity(Gravity.CENTER);
            pill.setSingleLine(true);
            pill.setTextSize(TypedValue.COMPLEX_UNIT_SP, options.length >= 5 ? 10 : 11);
            pill.setPadding(dp(4), dp(6), dp(4), dp(6));
            styleSegmentPill(pill, i == safeIdx);
            pills[i] = pill;
            pill.setOnClickListener(v -> {
                for (int j = 0; j < pills.length; j++) {
                    styleSegmentPill(pills[j], j == idx);
                }
                cb.onChanged(idx);
            });
            track.addView(pill, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        col.addView(track);
        parent.addView(col);
    }

    private void styleSegmentPill(TextView pill, boolean active) {
        pill.setTypeface(active ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        pill.setTextColor(active ? contrastOn(accentColor) : textSecondary);
        GradientDrawable gd = new GradientDrawable();
        gd.setCornerRadius(dp(9));
        gd.setColor(active ? accentColor : Color.TRANSPARENT);
        pill.setBackground(gd);
    }

    private void addSliderRow(
            LinearLayout parent,
            String title,
            int currentValue,
            int min,
            int max,
            Formatter formatter,
            Runnable onReset,
            IntCallback cb) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(14), dp(9), dp(14), dp(7));

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        TextView tvTitle = new TextView(this);
        tvTitle.setText(title);
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tvTitle.setTextColor(textPrimary);
        header.addView(tvTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView resetChip = new TextView(this);
        resetChip.setText("↺");
        resetChip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        resetChip.setTextColor(textSecondary);
        resetChip.setPadding(dp(6), dp(2), dp(8), dp(2));
        resetChip.setVisibility(currentValue != min ? View.VISIBLE : View.INVISIBLE);
        resetChip.setOnClickListener(v -> onReset.run());
        header.addView(resetChip);

        TextView valBadge = new TextView(this);
        valBadge.setText(formatter.format(currentValue));
        valBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        valBadge.setTypeface(Typeface.MONOSPACE);
        valBadge.setTextColor(currentValue != min ? accentColor : textSecondary);
        valBadge.setPadding(dp(8), dp(2), dp(8), dp(2));
        GradientDrawable badgeBg = new GradientDrawable();
        badgeBg.setCornerRadius(dp(8));
        badgeBg.setColor(surfaceMuted);
        valBadge.setBackground(badgeBg);
        header.addView(valBadge);
        col.addView(header);

        SeekBar sb = new SeekBar(this);
        sb.setMax(max - min);
        sb.setProgress(Math.max(0, Math.min(max - min, currentValue - min)));
        sb.setProgressTintList(ColorStateList.valueOf(accentColor));
        sb.setThumbTintList(ColorStateList.valueOf(accentColor));
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                int v = min + progress;
                valBadge.setText(formatter.format(v));
                valBadge.setTextColor(v != min ? accentColor : textSecondary);
                resetChip.setVisibility(v != min ? View.VISIBLE : View.INVISIBLE);
                if (fromUser) cb.onChanged(v);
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

    private static int withAlpha(int color, float alpha) {
        int a = Math.max(0, Math.min(255, Math.round(alpha * 255f)));
        return (a << 24) | (color & 0x00FFFFFF);
    }

    private static double HctColorUtilSafeLum(int c) {
        double r = ((c >> 16) & 0xFF) / 255.0;
        double g = ((c >> 8) & 0xFF) / 255.0;
        double b = (c & 0xFF) / 255.0;
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
    }

    private static int contrastOn(int bg) {
        return HctColorUtilSafeLum(bg) > 0.56 ? 0xFF0A0D14 : 0xFFFFFFFF;
    }

    /**
     * Authentic miniature keyboard thumbnail drawn inside every preset card.
     */
    private static final class PresetSwatchView extends View {
        private final StylePreset preset;
        private final boolean dark;
        private final float d;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();

        PresetSwatchView(Context context, StylePreset preset, boolean dark, float density) {
            super(context);
            this.preset = preset;
            this.dark = dark;
            this.d = density;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) return;

            StylePreset.ModePalette m = dark ? preset.dark : preset.light;
            float panelR = Math.min(preset.panelCornerDp * d * 0.35f, dp(10));

            // Backdrop tint behind translucent presets
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(dark ? 0xFF283052 : 0xFFC7D2FE);
            rect.set(0, 0, w, h);
            canvas.drawRoundRect(rect, panelR, panelR, paint);

            // Panel fill
            paint.setColor(withAlpha(m.panelRgb, preset.panelOpacityPct / 100f));
            canvas.drawRoundRect(rect, panelR, panelR, paint);

            // Mini texture
            if (preset.textureMode == StylePreset.TEXTURE_DOTS && (m.textureTint >>> 24) > 0) {
                paint.setColor(m.textureTint);
                float step = 6f * d;
                for (float y = step * 0.5f; y < h; y += step) {
                    for (float x = step * 0.5f; x < w; x += step) {
                        canvas.drawCircle(x, y, 0.7f * d, paint);
                    }
                }
            } else if (preset.textureMode == StylePreset.TEXTURE_SCANLINES && (m.textureTint >>> 24) > 0) {
                paint.setColor(m.textureTint);
                for (float y = 0; y < h; y += 2.5f * d) {
                    canvas.drawRect(0, y, w, y + 0.7f * d, paint);
                }
            }

            // Rim/border
            if (preset.rimGlow || preset.borderWidthDp > 0.1f) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(Math.max(0.8f * d, preset.borderWidthDp * d * 0.5f));
                paint.setColor(withAlpha(m.borderRgb, Math.max(0.35f, m.borderAlpha)));
                rect.set(0.5f * d, 0.5f * d, w - 0.5f * d, h - 0.5f * d);
                canvas.drawRoundRect(rect, panelR, panelR, paint);
            }

            // Draw 3 crisp miniature key rows
            float px = 5f * d;
            float py = 5f * d;
            float gap = 2.4f * d;
            float rh = (h - py * 2f - gap * 2f) / 3f;
            float kr = Math.min(preset.keyCornerDp * d * 0.45f, rh * 0.5f);
            int keyFill = withAlpha(m.letterRgb, preset.keyOpacityPct == 0 ? 0.12f : (preset.keyOpacityPct / 100f));
            int fnFill = withAlpha(m.modifierRgb, 0.85f);

            int[] counts = new int[]{7, 6, 4};
            for (int r = 0; r < 3; r++) {
                float y = py + r * (rh + gap);
                float side = r == 1 ? px + 5f * d : px;
                int c = counts[r];
                float avail = w - side * 2f - gap * (c - 1);
                float x = side;
                for (int k = 0; k < c; k++) {
                    float flex = (r == 2 && k == 1) ? 2.8f : (r == 2 && k == 3 ? 1.4f : 1f);
                    float total = (r == 2) ? 6.2f : c;
                    float kw = avail * (flex / total);
                    boolean isEnter = (r == 2 && k == 3);
                    boolean isFn = (r == 2 && k == 0);
                    float er = (isEnter && preset.enterStyle == StylePreset.ENTER_PILL) ? rh * 0.5f : kr;

                    if (preset.hardShadow && !isEnter) {
                        paint.setStyle(Paint.Style.FILL);
                        paint.setColor(0xFF000000);
                        rect.set(x + 1f * d, y + 1f * d, x + kw + 1f * d, y + rh + 1f * d);
                        canvas.drawRoundRect(rect, er, er, paint);
                    }
                    rect.set(x, y, x + kw, y + rh);
                    if (isEnter && preset.enterStyle == StylePreset.ENTER_OUTLINE) {
                        paint.setStyle(Paint.Style.STROKE);
                        paint.setStrokeWidth(1.1f * d);
                        paint.setColor(m.enterAccent);
                        canvas.drawRoundRect(rect, er, er, paint);
                    } else {
                        paint.setStyle(Paint.Style.FILL);
                        paint.setColor(isEnter ? m.enterAccent : (isFn ? fnFill : keyFill));
                        canvas.drawRoundRect(rect, er, er, paint);
                        if (preset.borderWidthDp > 0.1f && !isEnter) {
                            paint.setStyle(Paint.Style.STROKE);
                            paint.setStrokeWidth(0.65f * d);
                            paint.setColor(withAlpha(m.borderRgb, m.borderAlpha));
                            canvas.drawRoundRect(rect, er, er, paint);
                        }
                    }
                    x += kw + gap;
                }
            }
        }

        private float dp(float v) {
            return v * d;
        }
    }

    /**
     * Fallback mini-keyboard preview shown on the Presets tab only while the real IME is collapsed.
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

            paint.setStyle(Paint.Style.FILL);
            paint.setColor(pal.dark ? 0xFF1A2138 : 0xFFC7D2FE);
            rect.set(0, 0, w, h);
            float panelR = Math.min(cfg.resolvedPanelCornerDp(pal.dark) * d * 0.65f, h * 0.35f);
            canvas.drawRoundRect(rect, panelR, panelR, paint);

            paint.setColor(pal.panelFill);
            canvas.drawRoundRect(rect, panelR, panelR, paint);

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
                for (float y = 0; y < h; y += 3f * d) {
                    canvas.drawRect(0, y, w, y + 0.8f * d, paint);
                }
            }

            if (pal.rimGlow) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(1.1f * d);
                paint.setColor(pal.dark ? 0x55FFFFFF : 0xCCFFFFFF);
                rect.set(0.6f * d, 0.6f * d, w - 0.6f * d, h - 0.6f * d);
                canvas.drawRoundRect(rect, panelR, panelR, paint);
            }

            String[][] rows = new String[][]{
                    {"q", "w", "e", "r", "t", "y", "u", "i", "o", "p"},
                    {"a", "s", "d", "f", "g", "h", "j", "k", "l"},
                    {"⇧", "z", "x", "c", "v", "b", "n", "m", "⌫"},
                    {"?123", "SPACE", "↵"}
            };
            float padX = 8f * d;
            float padY = 8f * d;
            float gap = 3.2f * d;
            float rowH = (h - padY * 2f - gap * (rows.length - 1)) / rows.length;
            float keyR = Math.min(cfg.resolvedKeyCornerDp(pal.dark) * d * 0.65f, rowH * 0.5f);
            float bw = pal.borderWidthDp * d * 0.8f;
            textPaint.setTypeface(StudioTypefaceLoader.getTypeface(pal.fontFamily, pal.boldLabels));
            textPaint.setTextSize(10f * d * (cfg.fontScalePct / 100f));

            for (int r = 0; r < rows.length; r++) {
                String[] row = rows[r];
                float y = padY + r * (rowH + gap);
                float side = r == 1 ? padX + 9f * d : padX;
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
