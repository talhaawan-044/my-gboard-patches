package dev.mygboard.extension.theme;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.net.Uri;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

/**
 * Safely imports, downscales, optionally blurs, caches, and draws a custom keyboard
 * background photo from app-private storage (zero runtime permissions required).
 */
public final class StudioBackgroundManager {
    private static final String BG_FILENAME = "studio_bg.jpg";
    private static final int MAX_DIMENSION = 1280;
    private static final int MAX_RAW_BYTES = 16 * 1024 * 1024;

    private static volatile boolean loaded;
    private static volatile Bitmap cachedRaw;
    private static volatile Bitmap cachedBlurred;
    private static volatile int cachedBlurPct = -1;

    private StudioBackgroundManager() {
    }

    public static File backgroundFile(Context context) {
        return new File(context.getFilesDir(), BG_FILENAME);
    }

    public static boolean hasBackground(Context context) {
        if (context == null) return false;
        File f = backgroundFile(context);
        return f.isFile() && f.length() > 128;
    }

    public static long backgroundSizeBytes(Context context) {
        if (context == null) return 0L;
        File f = backgroundFile(context);
        return f.isFile() ? f.length() : 0L;
    }

    public static void ensureLoaded(Context context) {
        if (context == null || loaded) return;
        synchronized (StudioBackgroundManager.class) {
            if (loaded) return;
            loadLocked(context);
        }
    }

    public static boolean importBackground(Context context, Uri uri) {
        if (context == null || uri == null) return false;
        File temp = new File(context.getCacheDir(), "studio_bg_tmp.img");
        File target = backgroundFile(context);
        try (InputStream in = context.getContentResolver().openInputStream(uri);
             FileOutputStream rawOut = new FileOutputStream(temp)) {
            if (in == null) return false;
            byte[] buf = new byte[8192];
            int total = 0;
            int read;
            while ((read = in.read(buf)) != -1) {
                total += read;
                if (total > MAX_RAW_BYTES) return false;
                rawOut.write(buf, 0, read);
            }
            rawOut.flush();
            if (total < 128) return false;

            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(temp.getAbsolutePath(), bounds);
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return false;

            int sample = 1;
            int maxSide = Math.max(bounds.outWidth, bounds.outHeight);
            while (maxSide / sample > MAX_DIMENSION) {
                sample *= 2;
            }
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            Bitmap decoded = BitmapFactory.decodeFile(temp.getAbsolutePath(), opts);
            if (decoded == null) return false;

            Bitmap finalBmp = downscaleIfNeeded(decoded, MAX_DIMENSION);
            try (FileOutputStream jpgOut = new FileOutputStream(target)) {
                if (!finalBmp.compress(Bitmap.CompressFormat.JPEG, 88, jpgOut)) {
                    return false;
                }
            }
            synchronized (StudioBackgroundManager.class) {
                cachedRaw = finalBmp;
                cachedBlurred = null;
                cachedBlurPct = -1;
                loaded = true;
            }
            return true;
        } catch (Throwable ignored) {
            return false;
        } finally {
            if (temp.exists()) {
                //noinspection ResultOfMethodCallIgnored
                temp.delete();
            }
        }
    }

    public static void removeBackground(Context context) {
        if (context != null) {
            File f = backgroundFile(context);
            if (f.exists()) {
                //noinspection ResultOfMethodCallIgnored
                f.delete();
            }
        }
        synchronized (StudioBackgroundManager.class) {
            cachedRaw = null;
            cachedBlurred = null;
            cachedBlurPct = -1;
            loaded = true;
        }
    }

    public static Bitmap getBitmap(Context context, int blurPct) {
        ensureLoaded(context);
        Bitmap raw = cachedRaw;
        if (raw == null || raw.isRecycled()) return null;
        int clamped = Math.max(0, Math.min(100, blurPct));
        if (clamped <= 0) return raw;
        synchronized (StudioBackgroundManager.class) {
            if (cachedBlurred != null && !cachedBlurred.isRecycled() && cachedBlurPct == clamped) {
                return cachedBlurred;
            }
            cachedBlurred = createSoftBlur(raw, clamped);
            cachedBlurPct = clamped;
            return cachedBlurred != null ? cachedBlurred : raw;
        }
    }

    private static void loadLocked(Context context) {
        try {
            File f = backgroundFile(context);
            if (f.isFile() && f.canRead() && f.length() > 128) {
                cachedRaw = BitmapFactory.decodeFile(f.getAbsolutePath());
            } else {
                cachedRaw = null;
            }
        } catch (Throwable ignored) {
            cachedRaw = null;
        } finally {
            cachedBlurred = null;
            cachedBlurPct = -1;
            loaded = true;
        }
    }

    private static Bitmap downscaleIfNeeded(Bitmap src, int maxDim) {
        int w = src.getWidth();
        int h = src.getHeight();
        int max = Math.max(w, h);
        if (max <= maxDim) return src;
        float scale = (float) maxDim / (float) max;
        int nw = Math.max(1, Math.round(w * scale));
        int nh = Math.max(1, Math.round(h * scale));
        return Bitmap.createScaledBitmap(src, nw, nh, true);
    }

    /**
     * Fast cross-API soft blur using multi-pass downscale/upscale (zero NDK/RenderScript deps,
     * works identically on API 26–36 and Robolectric).
     */
    private static Bitmap createSoftBlur(Bitmap src, int blurPct) {
        try {
            float factor = 1f + (blurPct / 100f) * 18f;
            int w = src.getWidth();
            int h = src.getHeight();
            int sw = Math.max(12, Math.round(w / factor));
            int sh = Math.max(12, Math.round(h / factor));
            Bitmap small = Bitmap.createScaledBitmap(src, sw, sh, true);
            Bitmap smooth = Bitmap.createScaledBitmap(small, Math.max(sw * 2, 24), Math.max(sh * 2, 24), true);
            Bitmap result = Bitmap.createScaledBitmap(smooth, w, h, true);
            if (small != src && small != result) small.recycle();
            if (smooth != src && smooth != result) smooth.recycle();
            return result;
        } catch (Throwable ignored) {
            return src;
        }
    }

    /**
     * Rounded center-crop background drawable layered underneath the panel tint/gradient.
     */
    public static final class BackdropDrawable extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Matrix matrix = new Matrix();
        private final RectF rectF = new RectF();
        private final Path clipPath = new Path();
        private Bitmap bitmap;
        private float topRadius;
        private float bottomRadius;

        public void update(Bitmap bmp, float topRadius, float bottomRadius) {
            this.bitmap = bmp;
            this.topRadius = Math.max(0f, topRadius);
            this.bottomRadius = Math.max(0f, bottomRadius);
            invalidateSelf();
        }

        @Override
        public void draw(Canvas canvas) {
            Bitmap bmp = bitmap;
            if (bmp == null || bmp.isRecycled()) return;
            Rect b = getBounds();
            if (b.isEmpty()) return;

            int bw = bmp.getWidth();
            int bh = bmp.getHeight();
            float vw = b.width();
            float vh = b.height();
            float scale = Math.max(vw / bw, vh / bh);
            float dx = b.left + (vw - bw * scale) * 0.5f;
            float dy = b.top + (vh - bh * scale) * 0.5f;

            matrix.reset();
            matrix.setScale(scale, scale);
            matrix.postTranslate(dx, dy);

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
            canvas.drawBitmap(bmp, matrix, paint);
            canvas.restoreToCount(save);
        }

        @Override
        public void setAlpha(int alpha) {
            paint.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(ColorFilter colorFilter) {
            paint.setColorFilter(colorFilter);
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }
}
