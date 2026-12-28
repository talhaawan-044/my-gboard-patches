package dev.mygboard.extension.drawable;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import dev.mygboard.extension.theme.StylePreset;

/**
 * Lightweight clipped overlay drawable that renders optional panel textures
 * (Dot Matrix for Nothing Mono, subtle Scanlines for Cyber Neon / Retro CRT).
 */
public final class StudioPanelTextureDrawable extends Drawable {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rectF = new RectF();
    private final Path clipPath = new Path();

    private int textureMode = StylePreset.TEXTURE_NONE;
    private int tintColor = 0;
    private float topRadius = 0f;
    private float bottomRadius = 0f;
    private float density = 2.75f;

    public void update(int textureMode, int tintColor, float topRadius, float bottomRadius, float density) {
        if (this.textureMode == textureMode
                && this.tintColor == tintColor
                && Math.abs(this.topRadius - topRadius) < 0.25f
                && Math.abs(this.bottomRadius - bottomRadius) < 0.25f
                && Math.abs(this.density - density) < 0.05f) {
            return;
        }
        this.textureMode = textureMode;
        this.tintColor = tintColor;
        this.topRadius = Math.max(0f, topRadius);
        this.bottomRadius = Math.max(0f, bottomRadius);
        this.density = Math.max(1f, density);
        paint.setColor(tintColor);
        invalidateSelf();
    }

    @Override
    public void draw(@NonNull Canvas canvas) {
        if (textureMode == StylePreset.TEXTURE_NONE || ((tintColor >>> 24) == 0)) {
            return;
        }
        Rect b = getBounds();
        if (b.isEmpty()) return;

        int save = canvas.save();
        rectF.set(b);
        clipPath.reset();
        clipPath.addRoundRect(rectF, new float[]{
                topRadius, topRadius,
                topRadius, topRadius,
                bottomRadius, bottomRadius,
                bottomRadius, bottomRadius
        }, Path.Direction.CW);
        canvas.clipPath(clipPath);

        if (textureMode == StylePreset.TEXTURE_DOTS) {
            float step = 8.5f * density;
            float r = Math.max(1.0f, 0.9f * density);
            paint.setStyle(Paint.Style.FILL);
            for (float y = b.top + step * 0.5f; y < b.bottom; y += step) {
                for (float x = b.left + step * 0.5f; x < b.right; x += step) {
                    canvas.drawCircle(x, y, r, paint);
                }
            }
        } else if (textureMode == StylePreset.TEXTURE_SCANLINES) {
            float step = Math.max(2f, 3.0f * density);
            float lineH = Math.max(1f, 0.9f * density);
            paint.setStyle(Paint.Style.FILL);
            for (float y = b.top; y < b.bottom; y += step) {
                canvas.drawRect(b.left, y, b.right, y + lineH, paint);
            }
        }
        canvas.restoreToCount(save);
    }

    @Override
    public void setAlpha(int alpha) {
        paint.setAlpha(alpha);
    }

    @Override
    public void setColorFilter(@Nullable ColorFilter colorFilter) {
        paint.setColorFilter(colorFilter);
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
