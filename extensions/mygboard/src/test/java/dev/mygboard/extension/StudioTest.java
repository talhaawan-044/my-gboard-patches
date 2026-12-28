package dev.mygboard.extension;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.drawable.ColorDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import dev.mygboard.extension.drawable.CouiGlassKeyDrawable;
import dev.mygboard.extension.motion.StudioPopupRuntime;
import dev.mygboard.extension.runtime.StudioKeyboardRuntime;
import dev.mygboard.extension.settings.MyGboardSettingsActivity;
import dev.mygboard.extension.theme.HctColorUtil;
import dev.mygboard.extension.theme.StudioPalette;
import dev.mygboard.extension.theme.StudioPrefs;
import dev.mygboard.extension.theme.StylePreset;

import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import static dev.mygboard.extension.theme.StudioPrefs.*;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 35)
public class StudioTest {
    private Context context;

    @Before public void setUp() {
        context = RuntimeEnvironment.getApplication();
        StudioPrefs.get(context).edit().clear().commit();
        StudioPrefs.invalidate();
    }

    @Test public void everyPresetHasReadableLabelsInBothModes() {
        for (StylePreset preset : StylePreset.ALL) {
            for (boolean dark : new boolean[]{false, true}) {
                StudioPalette p = StudioPalette.resolve(context, StudioPrefs.Config.forPreset(preset.id), dark);
                assertEquals(preset.id, p.presetId);
                assertEquals(255, Color.alpha(p.primaryText));
                assertEquals(255, Color.alpha(p.secondaryText));
                assertEquals(255, Color.alpha(p.enterForeground));
                int backdrop = dark ? Color.WHITE : Color.BLACK;
                int panel = over(p.panelFill, backdrop);
                int key = over(p.letterKeyFill, panel);
                assertTrue(preset.id, HctColorUtil.contrast(p.primaryText, key) >= 4.5);
                int action = p.enterStyle == StylePreset.ENTER_OUTLINE ? panel : p.enterAccent;
                assertTrue(preset.id, HctColorUtil.contrast(p.enterForeground, action) >= 3);
            }
        }
    }

    private static int over(int fg, int bg) {
        float a = Color.alpha(fg) / 255f;
        return Color.rgb(Math.round(a * Color.red(fg) + (1-a) * Color.red(bg)),
                Math.round(a * Color.green(fg) + (1-a) * Color.green(bg)),
                Math.round(a * Color.blue(fg) + (1-a) * Color.blue(bg)));
    }

    @Test public void overridesRespectContrastAndTier() {
        assertTrue(importJson(context, "{\"preset\":\"paper\",\"texture\":\"dots\",\"visualTier\":2,"
                + "\"panelOpacity\":15,\"rimGlow\":true,\"accent\":\"#ffffff\",\"enterStyle\":\"outline\"}"));
        StudioPalette p = StudioPalette.resolve(context, snapshot(context), false);
        assertEquals(StylePreset.TEXTURE_DOTS, p.textureMode);
        assertTrue(Color.alpha(p.textureTint) > 0);
        assertFalse(p.rimGlow);
        assertEquals(255, Color.alpha(p.panelFill));
        assertTrue(HctColorUtil.contrast(p.enterForeground, p.panelFill) >= 4.5);
        assertTrue(importJson(context, "{\"enterAccentMode\":8}"));
        p = StudioPalette.resolve(context, snapshot(context), true);
        assertEquals(StylePreset.ENTER_MATCH, p.enterStyle);
        assertEquals(p.primaryText, p.enterForeground);
        assertEquals(p.letterKeyFill, p.enterAccent);
    }

    @Test public void roundTripAndReset() throws Exception {
        String original = exportJson(context);
        assertTrue(importJson(context, "{\"enabled\":false,\"darkPreset\":\"cyber\",\"lightPreset\":\"paper\","
                + "\"font\":\"mono\",\"sidePaddingDp\":0,\"fontScale\":75,\"rightAlignToolbar\":true,"
                + "\"themeMode\":2,\"visualTier\":1,\"oppoIconsEnabled\":false,\"borderWidth\":1.4}"));
        String tuned = exportJson(context);
        assertEquals(14, new JSONObject(tuned).getInt("borderWidthTenths"));
        resetPresetOverrides(context);
        StudioPrefs.Config cfg = snapshot(context);
        assertFalse(cfg.enabled);
        assertEquals(StylePreset.ID_CYBER_NEON, cfg.darkPresetId);
        assertEquals(StylePreset.ID_WARM_PAPER, cfg.lightPresetId);
        assertEquals(THEME_LIGHT, cfg.themeMode);
        assertEquals(DEFAULT_SIDE_PADDING_DP, cfg.sidePaddingDp);
        assertEquals(DEFAULT_FONT_SCALE_PCT, cfg.fontScalePct);
        assertFalse(cfg.rightAlignToolbar);
        assertTrue(importJson(context, tuned));
        assertEquals(tuned, exportJson(context));
        assertTrue(importJson(context, original));
        assertEquals(original, exportJson(context));
        assertEquals(new JSONObject(original).length(), StudioPrefs.get(context).getAll().size());
    }

    @Test public void surfaceTintChangesHueWithoutChangingOpacity() {
        assertTrue(importJson(context, "{\"preset\":\"paper\",\"accent\":\"#0066FF\",\"surfaceTint\":0}"));
        StudioPalette original = StudioPalette.resolve(context, snapshot(context), true);
        assertTrue(importJson(context, "{\"surfaceTint\":100}"));
        StudioPalette tinted = StudioPalette.resolve(context, snapshot(context), true);
        assertNotEquals(original.panelFill, tinted.panelFill);
        assertNotEquals(original.letterKeyFill, tinted.letterKeyFill);
        assertEquals(Color.alpha(original.letterKeyFill), Color.alpha(tinted.letterKeyFill));
        assertTrue(Color.blue(tinted.panelFill) > Color.red(tinted.panelFill));
        assertTrue(HctColorUtil.contrast(tinted.primaryText, tinted.letterKeyFill) >= 4.5);
    }

    @Test public void stockPopupsRecoverOriginalAppearance() {
        assertTrue(importJson(context, "{\"springPress\":false,\"preset\":\"terminal\"}"));
        FrameLayout popup = new FrameLayout(context);
        ColorDrawable stock = new ColorDrawable(Color.CYAN);
        popup.setBackground(stock);
        popup.setElevation(12f);
        popup.setClipToOutline(true);
        var outline = popup.getOutlineProvider();
        TextView label = new TextView(context);
        label.setTextColor(Color.MAGENTA);
        var font = label.getTypeface();
        popup.addView(label);
        StudioPopupRuntime.onPopupAttached(popup);
        assertTrue(popup.getBackground() instanceof CouiGlassKeyDrawable);
        assertEquals(StudioPalette.resolve(context, snapshot(context)).primaryText, label.getCurrentTextColor());
        assertTrue(importJson(context, "{\"popupMode\":1}"));
        StudioPopupRuntime.onPopupVisibilityChanged(popup, View.VISIBLE);
        assertSame(stock, popup.getBackground());
        assertEquals(12f, popup.getElevation(), 0.01f);
        assertTrue(popup.getClipToOutline());
        assertSame(outline, popup.getOutlineProvider());
        assertEquals(Color.MAGENTA, label.getCurrentTextColor());
        assertSame(font, label.getTypeface());
    }

    @Test public void failedImportsAreAtomic() {
        String saved = exportJson(context);
        for (String invalid : new String[]{"{}", "[]", "{\"other\":true}", "{\"preset\":\"missing\"}",
                "{\"preset\":\"paper\",\"springPress\":1}", "{\"keyRadius\":45}",
                "{\"fontScale\":90.5}", "{\"blur\":9} garbage", "{\"accent\":\"#12ff\"}"}) {
            assertFalse(invalid, importJson(context, invalid));
            assertEquals(saved, exportJson(context));
        }
    }

    @Test public void switchingTabsPreservesInputAndUsesPresetValues() {
        var screen = Robolectric.buildActivity(MyGboardSettingsActivity.class).setup();
        View root = screen.get().findViewById(android.R.id.content);
        EditText editor = (EditText) find(root, "Try your keyboard");
        editor.setText("example");
        find(root, "Theme, Dark").performClick();
        find(root, "Warm Paper, Editorial").performClick();
        find(root, "Shape").performClick();
        assertEquals(10, ((SeekBar) find(root, "Adjust Key corners")).getProgress());
        find(root, "Color").performClick();
        find(root, "Red").performClick();
        assertEquals(ACCENT_RED, snapshot(context).enterAccentMode);
        find(root, "Effects").performClick();
        find(root, "Backup").performClick();
        find(root, "Reset overrides").performClick();
        assertEquals(ACCENT_PRESET, snapshot(context).enterAccentMode);
        find(root, "Undo last import or reset").performClick();
        assertEquals(ACCENT_RED, snapshot(context).enterAccentMode);
        assertSame(editor, find(root, "Try your keyboard"));
        assertEquals("example", editor.getText().toString());
        screen.pause().stop().destroy();
    }

    private static View find(View view, String label) {
        if (label.equals(view.getContentDescription()) || (view instanceof TextView text
                && (label.equals(text.getText().toString()) || label.equals(text.getHint())))) return view;
        if (view instanceof ViewGroup group) {
            for (int i = 0; i < group.getChildCount(); i++) {
                View found = find(group.getChildAt(i), label);
                if (found != null) return found;
            }
        }
        return null;
    }

    @Test public void keyboardInsetsDoNotAccumulateAcrossTabs() {
        var screen = Robolectric.buildActivity(MyGboardSettingsActivity.class).setup();
        ViewGroup content = screen.get().findViewById(android.R.id.content);
        View root = content.getChildAt(0);
        EditText input = (EditText) find(root, "Try your keyboard");
        WindowInsets.Builder builder = new WindowInsets.Builder()
                .setInsets(WindowInsets.Type.systemBars(), Insets.of(5, 60, 7, 42))
                .setInsets(WindowInsets.Type.ime(), Insets.of(0, 0, 0, 780))
                .setVisible(WindowInsets.Type.ime(), true);
        root.dispatchApplyWindowInsets(builder.build());
        find(root, "Effects").performClick();
        root.dispatchApplyWindowInsets(builder.build());
        assertEquals(780, root.getPaddingBottom());
        assertEquals(60, root.getPaddingTop());
        assertSame(input, find(root, "Try your keyboard"));
        root.dispatchApplyWindowInsets(builder.setVisible(WindowInsets.Type.ime(), false)
                .setInsets(WindowInsets.Type.ime(), Insets.NONE).build());
        assertEquals(42, root.getPaddingBottom());
        screen.pause().stop().destroy();
    }

    @Test public void autoModeStylesAndRestoresAnAttachedKey() {
        assertTrue(importJson(context, "{\"preset\":\"nothing\",\"fontScale\":120}"));
        var host = Robolectric.buildActivity(Activity.class).setup();
        FrameLayout root = new FrameLayout(host.get());
        root.setTag(".keyboard-base-area.keyboard-outline");
        TextView key = new TextView(host.get());
        key.setText("a");
        key.setTag(".keytop");
        key.setTextColor(Color.MAGENTA);
        ColorDrawable original = new ColorDrawable(Color.YELLOW);
        key.setBackground(original);
        float size = key.getTextSize();
        var transformation = key.getTransformationMethod();
        root.addView(key, 80, 100);
        TextView action = new TextView(host.get());
        action.setTag(".keytop.for-action-key");
        action.setText("Go");
        action.setTextColor(Color.RED);
        root.addView(action, 100, 100);
        var stockOutline = root.getOutlineProvider();
        host.get().setContentView(root);
        root.measure(View.MeasureSpec.makeMeasureSpec(400, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(300, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 400, 300);
        StudioKeyboardRuntime.onInputViewAttached(root);
        assertTrue(key.getBackground() instanceof CouiGlassKeyDrawable);
        assertEquals(StudioPalette.resolve(context, snapshot(context)).primaryText, key.getCurrentTextColor());
        assertSame(transformation, key.getTransformationMethod());
        assertEquals(size * 1.2f, key.getTextSize(), 0.4f);
        assertNotSame(stockOutline, root.getOutlineProvider());
        assertEquals(StudioPalette.resolve(context, snapshot(context)).enterForeground, action.getCurrentTextColor());
        assertTrue(importJson(context, "{\"panelRadius\":0,\"enterStyle\":\"match\"}"));
        root.getViewTreeObserver().dispatchOnPreDraw();
        assertSame(stockOutline, root.getOutlineProvider());
        assertTrue(action.getBackground() instanceof CouiGlassKeyDrawable);
        assertEquals(key.getCurrentTextColor(), action.getCurrentTextColor());
        assertTrue(importJson(context, "{\"enabled\":false}"));
        root.getViewTreeObserver().dispatchOnPreDraw();
        assertNull(action.getBackground());
        assertEquals(Color.RED, action.getCurrentTextColor());
        assertSame(original, key.getBackground());
        assertEquals(Color.MAGENTA, key.getCurrentTextColor());
        assertSame(transformation, key.getTransformationMethod());
        assertEquals(size, key.getTextSize(), 0.4f);
        StudioKeyboardRuntime.onInputViewDetached(root);
        host.pause().stop().destroy();
    }

    @Test public void savedPresetLibraryPersistsAcrossResetAndRoundTrips() {
        assertTrue(importJson(context, "{\"preset\":\"cyber\",\"hapticMode\":2,\"spacebarText\":\"MY GBOARD\"}"));
        assertEquals(StudioPrefs.HAPTIC_CRISP, snapshot(context).hapticMode);
        assertEquals("MY GBOARD", snapshot(context).spacebarText);

        assertTrue(dev.mygboard.extension.theme.StudioPresetLibrary.saveCurrent(context, "Night Cyber"));
        assertTrue(dev.mygboard.extension.theme.StudioPresetLibrary.saveCurrent(context, "night cyber"));
        var items = dev.mygboard.extension.theme.StudioPresetLibrary.list(context);
        assertEquals(1, items.size());
        assertEquals("night cyber", items.get(0).name);

        resetPresetOverrides(context);
        assertEquals(StudioPrefs.HAPTIC_STOCK, snapshot(context).hapticMode);
        assertEquals("", snapshot(context).spacebarText);
        assertEquals(1, dev.mygboard.extension.theme.StudioPresetLibrary.list(context).size());

        assertTrue(dev.mygboard.extension.theme.StudioPresetLibrary.apply(context, items.get(0)));
        assertEquals(StudioPrefs.HAPTIC_CRISP, snapshot(context).hapticMode);
        assertEquals("MY GBOARD", snapshot(context).spacebarText);

        assertTrue(dev.mygboard.extension.theme.StudioPresetLibrary.delete(context, "night cyber"));
        assertTrue(dev.mygboard.extension.theme.StudioPresetLibrary.list(context).isEmpty());
    }

    @Test public void customFontFallsBackSafelyWhenMissing() {
        dev.mygboard.extension.theme.StudioTypefaceLoader.removeCustomFont(context);
        assertFalse(dev.mygboard.extension.theme.StudioTypefaceLoader.hasCustomFont(context));
        assertNotNull(dev.mygboard.extension.theme.StudioTypefaceLoader.getTypeface(StylePreset.FONT_CUSTOM, false));
        assertNotNull(dev.mygboard.extension.theme.StudioTypefaceLoader.getTypeface(StylePreset.FONT_CUSTOM, true));
    }

    @Test public void gradientAndLibraryBundleRoundTripSafely() {
        assertTrue(importJson(context, "{\"preset\":\"obsidian\",\"panelGradientPct\":65,\"bgBlurPct\":40}"));
        assertEquals(65, snapshot(context).panelGradientPct);
        assertEquals(40, snapshot(context).bgBlurPct);

        assertTrue(dev.mygboard.extension.theme.StudioPresetLibrary.saveCurrent(context, "OLED Grad"));
        String bundle = dev.mygboard.extension.theme.StudioPresetLibrary.exportAllJson(context);
        assertTrue(dev.mygboard.extension.theme.StudioPresetLibrary.delete(context, "OLED Grad"));
        assertTrue(dev.mygboard.extension.theme.StudioPresetLibrary.list(context).isEmpty());

        assertEquals(1, dev.mygboard.extension.theme.StudioPresetLibrary.importAllJson(context, bundle));
        assertEquals(1, dev.mygboard.extension.theme.StudioPresetLibrary.list(context).size());
        assertEquals(0, dev.mygboard.extension.theme.StudioPresetLibrary.importAllJson(context, "{invalid"));

        dev.mygboard.extension.theme.StudioBackgroundManager.removeBackground(context);
        assertFalse(dev.mygboard.extension.theme.StudioBackgroundManager.hasBackground(context));
        assertNull(dev.mygboard.extension.theme.StudioBackgroundManager.getBitmap(context, 50));
    }
}
