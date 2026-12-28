package dev.mygboard.extension.motion;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.PorterDuff;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;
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

/**
 * Bytecode hook entry points invoked from Gboard popup views:
 * - POPUP_GLASS ("Minimal Monochrome"): clean, understated monochrome rounded surface with crisp
 *   pure-white/ink typography, subtle rim & zero purple Material tint.
 * - POPUP_STOCK ("Stock Gboard"): restores Gboard's native popup appearance cleanly.
 */
public final class StudioPopupRuntime {
    private static final DecelerateInterpolator MINIMAL_POP_INTERPOLATOR = new DecelerateInterpolator(1.8f);
    private static final WeakHashMap<View, ViewTreeObserver.OnPreDrawListener> PRE_DRAW_HOOKS = new WeakHashMap<>();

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
                        enforcePreDrawState(popupView);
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
                }
            });
        } catch (Throwable ignored) {
        }
    }

    private static void enforcePreDrawState(View popupView) {
        Context context = popupView.getContext();
        if (!StudioPrefs.isUserUnlocked(context)) return;
        StudioPrefs.Config cfg = StudioPrefs.snapshot(context);

        if (!cfg.enabled || cfg.popupMode == StudioPrefs.POPUP_STOCK) {
            if (popupView.getAlpha() < 0.99f) popupView.setAlpha(1f);
            if (popupView.getScaleX() < 0.05f || popupView.getScaleY() < 0.05f) {
                popupView.setScaleX(1f);
                popupView.setScaleY(1f);
            }
            restorePopupTree(popupView);
            return;
        }

        StudioPalette palette = StudioPalette.resolve(context, cfg);
        float density = context.getResources().getDisplayMetrics().density;
        float radiusPx = Math.max(cfg.resolvedKeyCornerDp(palette.dark), 0f) * density;
        Typeface tf = cfg.oppoFontEnabled ? StudioTypefaceLoader.getTypeface(palette.fontFamily, palette.boldLabels) : null;
        stylePopupTree(popupView, palette, cfg, tf, density, radiusPx);
    }

    private static void applyPopupBehavior(View popupView, boolean animate) {
        try {
            if (popupView == null) return;
            Context context = popupView.getContext();
            if (!StudioPrefs.isUserUnlocked(context)) return;

            StudioPrefs.Config cfg = StudioPrefs.snapshot(context);
            if (!cfg.enabled || cfg.popupMode == StudioPrefs.POPUP_STOCK) {
                popupView.animate().cancel();
                popupView.setAlpha(1f);
                popupView.setScaleX(1f);
                popupView.setScaleY(1f);
                restorePopupTree(popupView);
                return;
            }

            popupView.setAlpha(1f);
            StudioPalette palette = StudioPalette.resolve(context, cfg);
            float density = context.getResources().getDisplayMetrics().density;
            float radiusPx = Math.max(cfg.resolvedKeyCornerDp(palette.dark), 0f) * density;
            Typeface tf = cfg.oppoFontEnabled ? StudioTypefaceLoader.getTypeface(palette.fontFamily, palette.boldLabels) : null;

            stylePopupTree(popupView, palette, cfg, tf, density, radiusPx);

            if (animate && cfg.effectiveSpring(context)) {
                popupView.animate().cancel();
                int w = popupView.getWidth();
                int h = popupView.getHeight();
                if (w > 0 && h > 0) {
                    popupView.setPivotX(w * 0.5f);
                    popupView.setPivotY(h);
                }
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
            } else {
                popupView.setScaleX(1f);
                popupView.setScaleY(1f);
            }
        } catch (Throwable ignored) {
        }
    }

    private static void restorePopupTree(View view) {
        if (view == null) return;
        Drawable bg = view.getBackground();
        if (bg instanceof CouiGlassKeyDrawable glass) {
            view.setBackground(glass.getOriginal());
        }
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
        Drawable bg = view.getBackground();
        Object rawTag = view.getTag();
        String tag = rawTag instanceof String ? (String) rawTag : "";
        String lowerTag = tag.toLowerCase(Locale.US);

        boolean isHighlight = lowerTag.contains(".popup-highlight") || lowerTag.contains("popup_highlight");
        boolean isPopupBubble = bg != null && (lowerTag.contains(".popup") || view instanceof ViewGroup);

        if (isHighlight && bg != null) {
            // Theme long-press selected/highlighted suggestion pill cleanly without Material purple/blue bleed
            view.setBackgroundTintList(null);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                view.setForeground(null);
            }
            view.setStateListAnimator(null);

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
                    cfg.effectiveKeyContour(view.getContext(), palette.dark) ? (palette.dark ? 0.14f : 0.35f) : 0f,
                    0f,
                    palette.dark,
                    0,
                    false,
                    palette.configVersion);
        } else if (isPopupBubble) {
            // Strip Material tint & circular outline clip so the clean monochrome rounded card renders purely
            view.setBackgroundTintList(null);
            view.setClipToOutline(false);
            view.setOutlineProvider(null);
            view.setElevation(0f);
            view.setStateListAnimator(null);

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
            float lineAlpha = cfg.effectiveKeyContour(view.getContext(), palette.dark)
                    ? (palette.dark ? palette.keyContourLineAlpha * 0.85f : 0.25f)
                    : 0f;
            float glowAlpha = cfg.effectiveKeyContour(view.getContext(), palette.dark)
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
        } else if (view.getBackgroundTintList() != null) {
            view.setBackgroundTintList(null);
        }

        if (view instanceof TextView tv) {
            if (tf != null && tv.getTypeface() != tf) {
                tv.setTypeface(tf);
            }
            // Crisp monochrome glyph (pure white in dark mode, deep charcoal ink in light mode)
            tv.setTextColor(palette.dark ? 0xF5FFFFFF : 0xE6000000);
        } else if (view instanceof ImageView img) {
            if (!isPopupMediaImage(img, lowerTag)) {
                int iconColor = palette.dark ? 0xF5FFFFFF : 0xE6000000;
                img.setImageTintList(ColorStateList.valueOf(iconColor));
                img.setColorFilter(iconColor, PorterDuff.Mode.SRC_IN);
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
