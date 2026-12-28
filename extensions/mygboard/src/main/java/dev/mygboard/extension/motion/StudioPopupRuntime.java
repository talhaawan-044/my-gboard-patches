package dev.mygboard.extension.motion;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.animation.StateListAnimator;
import android.graphics.ColorFilter;
import android.view.ViewOutlineProvider;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.animation.DecelerateInterpolator;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.Locale;
import java.util.WeakHashMap;

import dev.mygboard.extension.drawable.CouiGlassKeyDrawable;
import dev.mygboard.extension.theme.StudioPalette;
import dev.mygboard.extension.theme.StudioPrefs;
import dev.mygboard.extension.theme.StudioTypefaceLoader;

/** Apply the active palette to key popups and restore stock views when they are reused. */
public final class StudioPopupRuntime {
    private static final DecelerateInterpolator MINIMAL_POP_INTERPOLATOR = new DecelerateInterpolator(1.8f);
    private static final WeakHashMap<View, ViewTreeObserver.OnPreDrawListener> PRE_DRAW_HOOKS = new WeakHashMap<>();

    private static final WeakHashMap<View, Original> ORIGINALS = new WeakHashMap<>();

    private static final class Original {
        final ColorStateList backgroundTint, text, imageTint;
        final ColorFilter filter;
        final Typeface font;
        final Drawable foreground;
        final StateListAnimator animator;
        final ViewOutlineProvider outline;
        final boolean clipped;
        final float elevation;
        final float scaleX, scaleY, alpha;
        boolean animated;

        Original(View view) {
            backgroundTint = view.getBackgroundTintList();
            foreground = view.getForeground();
            animator = view.getStateListAnimator();
            outline = view.getOutlineProvider();
            clipped = view.getClipToOutline();
            elevation = view.getElevation();
            text = view instanceof TextView tv ? tv.getTextColors() : null;
            font = view instanceof TextView tv ? tv.getTypeface() : null;
            imageTint = view instanceof ImageView img ? img.getImageTintList() : null;
            filter = view instanceof ImageView img ? img.getColorFilter() : null;
            scaleX = view.getScaleX();
            scaleY = view.getScaleY();
            alpha = view.getAlpha();
        }

        void restore(View view) {
            if (animated) {
                view.animate().cancel();
                view.setScaleX(scaleX);
                view.setScaleY(scaleY);
                view.setAlpha(alpha);
            }
            if (view.getBackground() instanceof CouiGlassKeyDrawable glass) {
                view.setBackground(glass.getOriginal());
                view.setForeground(foreground);
                view.setStateListAnimator(animator);
                view.setOutlineProvider(outline);
                view.setClipToOutline(clipped);
                view.setElevation(elevation);
            }
            view.setBackgroundTintList(backgroundTint);
            if (view instanceof TextView tv) {
                tv.setTextColor(text);
                tv.setTypeface(font);
            } else if (view instanceof ImageView img) {
                img.setImageTintList(imageTint);
                img.setColorFilter(filter);
            }
        }
    }

    private StudioPopupRuntime() {
    }

    public static void onPopupAttached(View popupView) {
        ensurePreDrawGuard(popupView);
        applyPopupBehavior(popupView, true);
    }

    public static void onPopupVisibilityChanged(View popupView, int visibility) {
        if (visibility == View.VISIBLE) {
            ensurePreDrawGuard(popupView);
            applyPopupBehavior(popupView, true);
        }
    }

    private static void ensurePreDrawGuard(View popupView) {
        if (popupView == null || PRE_DRAW_HOOKS.containsKey(popupView)) return;
        try {
            ViewTreeObserver vto = popupView.getViewTreeObserver();
            if (vto == null || !vto.isAlive()) return;
            ViewTreeObserver.OnPreDrawListener listener = () -> {
                try {
                    if (popupView.isAttachedToWindow() && popupView.getVisibility() == View.VISIBLE) {
                        applyPopupBehavior(popupView, false);
                    }
                } catch (Throwable ignored) {
                }
                return true;
            };
            vto.addOnPreDrawListener(listener);
            PRE_DRAW_HOOKS.put(popupView, listener);
            popupView.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
                @Override
                public void onViewAttachedToWindow(View v) {
                }

                @Override
                public void onViewDetachedFromWindow(View v) {
                    ViewTreeObserver.OnPreDrawListener removed = PRE_DRAW_HOOKS.remove(v);
                    if (removed != null) {
                        try {
                            ViewTreeObserver curVto = v.getViewTreeObserver();
                            if (curVto != null && curVto.isAlive()) {
                                curVto.removeOnPreDrawListener(removed);
                            }
                        } catch (Throwable ignored) {
                        }
                    }
                    v.removeOnAttachStateChangeListener(this);
                    restorePopupTree(v);
                }
            });
        } catch (Throwable ignored) {
        }
    }

    private static void applyPopupBehavior(View popupView, boolean animate) {
        try {
            if (popupView == null) return;
            Context context = popupView.getContext();
            if (!StudioPrefs.isUserUnlocked(context)) return;

            StudioPrefs.Config cfg = StudioPrefs.snapshot(context);
            if (!cfg.enabled || cfg.popupMode == StudioPrefs.POPUP_STOCK) {
                if (ORIGINALS.containsKey(popupView)) restorePopupTree(popupView);
                return;
            }

            StudioPalette palette = StudioPalette.resolve(context, cfg);
            float density = context.getResources().getDisplayMetrics().density;
            float radiusPx = Math.max(cfg.resolvedKeyCornerDp(palette.dark), 0f) * density;
            StudioTypefaceLoader.ensureLoaded(context);
            Typeface tf = cfg.oppoFontEnabled ? StudioTypefaceLoader.getTypeface(palette.fontFamily, palette.boldLabels) : null;

            stylePopupTree(popupView, palette, cfg, tf, density, radiusPx);

            if (animate && cfg.effectiveSpring(context)) {
                popupView.animate().cancel();
                ORIGINALS.get(popupView).animated = true;
                popupView.setScaleX(0.93f);
                popupView.setScaleY(0.93f);
                popupView.setAlpha(0.86f);
                popupView.animate()
                        .scaleX(1.0f)
                        .scaleY(1.0f)
                        .alpha(1.0f)
                        .setDuration(80L)
                        .setInterpolator(MINIMAL_POP_INTERPOLATOR)
                        .start();
            }
        } catch (Throwable ignored) {
        }
    }

    private static void restorePopupTree(View view) {
        if (view == null) return;
        Original state = ORIGINALS.remove(view);
        if (state != null) state.restore(view);
        if (view instanceof ViewGroup group) {
            for (int i = 0, c = group.getChildCount(); i < c; i++) {
                restorePopupTree(group.getChildAt(i));
            }
        }
    }

    private static void stylePopupTree(
            View view,
            StudioPalette palette,
            StudioPrefs.Config cfg,
            Typeface tf,
            float density,
            float radiusPx) {
        if (view == null) return;
        ORIGINALS.computeIfAbsent(view, Original::new);
        Drawable bg = view.getBackground();
        Object rawTag = view.getTag();
        String tag = rawTag instanceof String ? (String) rawTag : "";
        String lowerTag = tag.toLowerCase(Locale.US);

        boolean isHighlight = lowerTag.contains(".popup-highlight") || lowerTag.contains("popup_highlight");
        boolean isPopupBubble = bg != null && (lowerTag.contains(".popup") || view instanceof ViewGroup);

        if (isHighlight && bg != null) {
            // Theme long-press selected/highlighted suggestion pill cleanly without Material purple/blue bleed
            if (view.getBackgroundTintList() != null) view.setBackgroundTintList(null);
            view.setForeground(null);
            if (view.getStateListAnimator() != null) view.setStateListAnimator(null);

            CouiGlassKeyDrawable glass;
            if (bg instanceof CouiGlassKeyDrawable existing) {
                glass = existing;
            } else {
                Rect pad = new Rect();
                boolean hasPad = bg.getPadding(pad);
                glass = new CouiGlassKeyDrawable(
                        bg, CouiGlassKeyDrawable.ROLE_CHIP, density, null, pad, hasPad);
                view.setBackground(glass);
            }
            int highlightFill = palette.dark ? 0xFF3E3E44 : 0xFFE2E4E8;
            float highlightRadius = Math.max(radiusPx * 0.85f, 4f * density);
            glass.updateStyle(
                    highlightFill,
                    highlightFill,
                    highlightRadius,
                    (cfg.keyContour && palette.rimGlow) ? (palette.dark ? 0.14f : 0.35f) : 0f,
                    0f,
                    palette.dark,
                    0,
                    false,
                    palette.configVersion);
        } else if (isPopupBubble) {
            // Strip Material tint & circular outline clip so the clean monochrome rounded card renders purely
            if (view.getBackgroundTintList() != null) view.setBackgroundTintList(null);
            if (view.getClipToOutline()) view.setClipToOutline(false);
            if (view.getOutlineProvider() != null) view.setOutlineProvider(null);
            if (view.getElevation() != 0) view.setElevation(0f);
            if (view.getStateListAnimator() != null) view.setStateListAnimator(null);

            CouiGlassKeyDrawable glass;
            if (bg instanceof CouiGlassKeyDrawable existing) {
                glass = existing;
            } else {
                Rect pad = new Rect();
                boolean hasPad = bg.getPadding(pad);
                glass = new CouiGlassKeyDrawable(
                        bg, CouiGlassKeyDrawable.ROLE_POPUP, density, null, pad, hasPad);
                view.setBackground(glass);
            }

            // Follow active theme mode/solid tier cleanly with monochrome popup active fill
            int monoFill = palette.popupFill;
            int monoActive = palette.dark ? 0xFF3A3A3E : 0xFFE5E6E8;
            float lineAlpha = (cfg.keyContour && palette.rimGlow)
                    ? (palette.dark ? palette.keyContourLineAlpha * 0.85f : 0.25f)
                    : 0f;
            float glowAlpha = (cfg.keyContour && palette.rimGlow)
                    ? (palette.dark ? palette.keyInnerGlowAlpha * 0.65f : 0.04f)
                    : 0f;

            glass.updateStyle(
                    monoFill,
                    monoActive,
                    radiusPx,
                    lineAlpha,
                    glowAlpha,
                    palette.dark,
                    palette.keyShadowColor,
                    false,
                    palette.configVersion);
        }

        if (view instanceof TextView tv) {
            if (tf != null && tv.getTypeface() != tf) {
                tv.setTypeface(tf);
            }
            if (tv.getCurrentTextColor() != palette.primaryText) tv.setTextColor(palette.primaryText);
        } else if (view instanceof ImageView img) {
            if (!isPopupMediaImage(img, lowerTag)) {
                if (img.getColorFilter() != null) img.clearColorFilter();
                ColorStateList tint = ColorStateList.valueOf(palette.primaryText);
                if (img.getImageTintList() != tint) img.setImageTintList(tint);
            }
        }

        if (view instanceof ViewGroup group) {
            for (int i = 0, count = group.getChildCount(); i < count; i++) {
                stylePopupTree(group.getChildAt(i), palette, cfg, tf, density, radiusPx);
            }
        }
    }

    private static boolean isPopupMediaImage(ImageView img, String lowerTag) {
        Drawable d = img.getDrawable();
        if (d == null || d instanceof CouiGlassKeyDrawable || d instanceof BitmapDrawable) {
            return true;
        }
        String cls = img.getClass().getName().toLowerCase(Locale.US);
        return lowerTag.contains("emoji")
                || lowerTag.contains("sticker")
                || lowerTag.contains("gif")
                || lowerTag.contains("media")
                || cls.contains("emoji")
                || cls.contains("sticker")
                || cls.contains("gif");
    }
}
