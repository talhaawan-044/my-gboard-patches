package dev.mygboard.extension.settings;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.view.MotionEvent;
import android.view.View;

import java.util.Locale;

import dev.mygboard.extension.drawable.CouiActionKeyDrawable;
import dev.mygboard.extension.drawable.CouiGlassKeyDrawable;
import dev.mygboard.extension.drawable.CouiPanelContourDrawable;
import dev.mygboard.extension.drawable.CouiVectorIcons;
import dev.mygboard.extension.drawable.StudioPanelTextureDrawable;
import dev.mygboard.extension.theme.StudioPalette;
import dev.mygboard.extension.theme.StudioPrefs;
import dev.mygboard.extension.theme.StudioTypefaceLoader;
import dev.mygboard.extension.theme.StylePreset;

/** Shares the key, texture and rim drawables with the IME. Only the backdrop is simulated. */
final class KeyboardPreview extends View {
    private static final String[][] ROWS = {
            {"q","w","e","r","t","y","u","i","o","p"},
            {"a","s","d","f","g","h","j","k","l"},
            {"⇧","z","x","c","v","b","n","m","⌫"},
            {"?123",","," ",".","↵"}
    };
    private static final String[][] SAMPLE = {{"a","s","d","f","g"}, {"⇧"," ","↵"}};

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint label = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private final StudioPanelTextureDrawable texture = new StudioPanelTextureDrawable();
    private final CouiPanelContourDrawable contour;
    private final CouiGlassKeyDrawable letter, modifier, space;
    private final CouiActionKeyDrawable enter;
    private final CouiVectorIcons.CouiIconDrawable shift, delete, actionIcon;
    private final float unit;
    private final boolean small;
    private StudioPalette colors;
    private StudioPrefs.Config config;
    private Shader backdrop;
    private float touchX = -1, touchY = -1;

    KeyboardPreview(Context context, boolean small) {
        super(context);
        this.small = small;
        unit = getResources().getDisplayMetrics().density * (small ? 0.50f : 0.74f);
        contour = new CouiPanelContourDrawable(unit);
        letter = cap(CouiGlassKeyDrawable.ROLE_LETTER);
        modifier = cap(CouiGlassKeyDrawable.ROLE_MODIFIER);
        space = cap(CouiGlassKeyDrawable.ROLE_SPACE);
        enter = new CouiActionKeyDrawable(null, unit, null, null, false);
        shift = CouiVectorIcons.create(CouiVectorIcons.ICON_SHIFT, unit, 0, 24);
        delete = CouiVectorIcons.create(CouiVectorIcons.ICON_BACKSPACE, unit, 0, 24);
        actionIcon = CouiVectorIcons.create(CouiVectorIcons.ICON_RETURN, unit, 0, 24);
        label.setTextAlign(Paint.Align.CENTER);
        if (small) setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    private CouiGlassKeyDrawable cap(int role) {
        return new CouiGlassKeyDrawable(null, role, unit, null, null, false);
    }

    void update(StudioPrefs.Config cfg, StudioPalette palette) {
        config = cfg;
        colors = palette;
        shift.setIconColor(colors.primaryText);
        delete.setIconColor(colors.primaryText);
        actionIcon.setIconColor(colors.enterForeground);
        label.setTypeface(StudioTypefaceLoader.getTypeface(colors.fontFamily, colors.boldLabels));
        float radius = cfg.resolvedKeyCornerDp(colors.dark) * unit;
        style(letter, colors.letterKeyFill, radius, false);
        style(modifier, colors.modifierKeyFill, radius, false);
        style(space, colors.spaceKeyFill, radius, cfg.spacebarWaveformEnabled);
        enter.setEnterStyle(colors.enterStyle, colors.borderWidthDp * unit, colors.hardShadow);
        enter.updateStyle(colors.enterAccent, radius, cfg.keyContour ? colors.actionContourLineAlpha : 0f,
                colors.dark, colors.configVersion);
        float corner = cfg.resolvedPanelCornerDp(colors.dark) * unit;
        texture.update(colors.textureMode, colors.textureTint, corner, corner, unit);
        contour.updateStyle(corner, colors.panelContourLineAlpha, colors.panelInnerGlowAlpha,
                colors.dark, cfg.panelTopGlow);
        setContentDescription(cfg.activePreset(colors.dark).displayName + " keyboard preview");
        backdrop = null;
        invalidate();
    }

    private void style(CouiGlassKeyDrawable cap, int fill, float radius, boolean waveform) {
        cap.setStudioEffects(colors.borderColor, colors.borderWidthDp * unit, colors.bevelLip, colors.hardShadow);
        cap.updateStyle(fill, colors.modifierActivatedFill, radius,
                config.keyContour ? colors.keyContourLineAlpha : 0,
                config.keyContour ? colors.keyInnerGlowAlpha : 0,
                colors.dark, colors.keyShadowColor, waveform, colors.configVersion);
    }

    @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        backdrop = null;
        contour.setBounds(0, 0, w, h);
        texture.setBounds(0, 0, w, h);
    }

    @Override protected void onDraw(Canvas canvas) {
        if (colors == null) return;
        float w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        float corner = config.resolvedPanelCornerDp(colors.dark) * unit;
        box.set(0, 0, w, h);
        if (Color.alpha(colors.panelFill) < 255) {
            if (backdrop == null) {
                int[] tones = colors.dark ? new int[]{0xFF245878, 0xFF643585, 0xFF182136}
                        : new int[]{0xFF9DDAFC, 0xFFEDCEF4, 0xFFB0BFFA};
                backdrop = new LinearGradient(0, h, w, 0, tones, null, Shader.TileMode.CLAMP);
            }
            paint.setShader(backdrop);
            paint.setColor(Color.WHITE);
            canvas.drawRoundRect(box, corner, corner, paint);
            paint.setShader(null);
        }
        if (config.panelGradientPct > 0) {
            int base = colors.panelFill;
            int alpha = base & 0xFF000000;
            float t = (config.panelGradientPct / 100f) * 0.28f;
            int acc = colors.enterAccent;
            int r = Math.round(((base >> 16) & 0xFF) + (((acc >> 16) & 0xFF) - ((base >> 16) & 0xFF)) * t);
            int g = Math.round(((base >> 8) & 0xFF) + (((acc >> 8) & 0xFF) - ((base >> 8) & 0xFF)) * t);
            int b = Math.round((base & 0xFF) + ((acc & 0xFF) - (base & 0xFF)) * t);
            paint.setShader(new LinearGradient(0, 0, 0, h, alpha | (r << 16) | (g << 8) | b, base, Shader.TileMode.CLAMP));
            paint.setColor(Color.WHITE);
            canvas.drawRoundRect(box, corner, corner, paint);
            paint.setShader(null);
        } else {
            paint.setColor(colors.panelFill);
            canvas.drawRoundRect(box, corner, corner, paint);
        }
        float pad = (config.sidePaddingDp + 6) * unit, gap = 5 * unit;
        String[][] rows = small ? SAMPLE : ROWS;
        float rowH = (h - 22 * unit - (rows.length - 1) * gap) / rows.length;
        float y = 11 * unit;
        for (int r = 0; r < rows.length; r++) {
            String[] keys = rows[r];
            float side = pad + (!small && r == 1 ? (w - 2 * pad) / 20 : 0);
            float width = w - 2 * side - gap * (keys.length - 1);
            float total = 0;
            for (String k : keys) total += weight(k);
            float x = side;
            for (String k : keys) {
                float keyW = width * weight(k) / total;
                drawKey(canvas, k, x, y, keyW, rowH);
                x += keyW + gap;
            }
            y += gap + rowH;
        }
        texture.draw(canvas);
        contour.draw(canvas);
    }

    private static float weight(String k) {
        return switch (k) {
            case " " -> 4.5f;
            case "↵", "?123" -> 1.8f;
            case "⇧", "⌫" -> 1.5f;
            default -> 1f;
        };
    }

    private void drawKey(Canvas canvas, String key, float x, float y, float w, float h) {
        boolean action = "↵".equals(key);
        boolean blank = " ".equals(key);
        boolean fn = !action && !blank && weight(key) > 1;
        Drawable cap = action ? (colors.enterStyle == StylePreset.ENTER_MATCH ? letter : enter)
                : blank ? space : fn ? modifier : letter;
        cap.setBounds(Math.round(x), Math.round(y), Math.round(x+w), Math.round(y+h));
        boolean down = touchX >= x && touchX < x+w && touchY >= y && touchY < y+h;
        int save = canvas.save();
        if (down && config.springPressEnabled) canvas.scale(0.92f, 0.92f, x+w/2, y+h/2);
        cap.draw(canvas);
        if (down) {
            paint.setColor(colors.dark ? 0x38FFFFFF : 0x24000000);
            box.set(x, y, x+w, y+h);
            float radius = config.resolvedKeyCornerDp(colors.dark) * unit;
            canvas.drawRoundRect(box, radius, radius, paint);
        }
        Drawable icon = switch (key) {
            case "⇧" -> shift;
            case "⌫" -> delete;
            case "↵" -> actionIcon;
            default -> null;
        };
        if (icon != null && config.oppoIconsEnabled) {
            int side = Math.round(Math.min(Math.min(w, h) * 0.70f, 25f * unit));
            int left = Math.round(x + (w - side) / 2);
            int top = Math.round(y + (h - side) / 2);
            icon.setBounds(left, top, left + side, top + side);
            icon.draw(canvas);
        } else if (!blank || !config.spacebarWaveformEnabled) {
            String text = blank ? "English" : colors.uppercaseKeys ? key.toUpperCase(Locale.ROOT) : key;
            label.setColor(action ? colors.enterForeground : blank ? colors.secondaryText : colors.primaryText);
            label.setTextSize((blank || key.length() > 1 ? 14 : 20) * unit * config.fontScalePct / 100f);
            float scale = Math.min(1f, Math.min(w * 0.86f / label.measureText(text), h * 0.78f / label.getTextSize()));
            label.setTextSize(label.getTextSize() * scale);
            canvas.drawText(text, x+w/2, y+h/2 - (label.ascent()+label.descent())/2, label);
        }
        canvas.restoreToCount(save);
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        if (small) return false;
        boolean release = event.getActionMasked() == MotionEvent.ACTION_UP
                || event.getActionMasked() == MotionEvent.ACTION_CANCEL;
        touchX = release ? -1 : event.getX();
        touchY = release ? -1 : event.getY();
        invalidate();
        if (event.getActionMasked() == MotionEvent.ACTION_UP) performClick();
        return true;
    }

    @Override public boolean performClick() {
        super.performClick();
        return true;
    }
}
