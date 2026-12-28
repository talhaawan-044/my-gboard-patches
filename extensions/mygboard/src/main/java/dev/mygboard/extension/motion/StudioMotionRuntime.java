package dev.mygboard.extension.motion;

import android.content.Context;
import android.view.MotionEvent;
import android.view.View;

import dev.mygboard.extension.theme.StudioPrefs;

/**
 * Bytecode hook entry points invoked from:
 * - SoftKeyView.setPressed(boolean)
 * - SoftKeyView.drawableHotspotChanged(float, float)
 * - InputView.dispatchTouchEvent(MotionEvent) (live screen touch tracking + stuck-key safety release)
 */
public final class StudioMotionRuntime {
    private StudioMotionRuntime() {
    }

    public static void onInputViewTouchEvent(View inputView, MotionEvent event) {
        try {
            if (event == null) return;
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE) {
                DampedSpringEngine.get().updateLiveTouchScreenPos(event.getRawX(), event.getRawY());
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                // Guaranteed release of every pressed key & neighbor glow the instant touch ends
                DampedSpringEngine.get().releaseAllPressed();
            }
        } catch (Throwable ignored) {
        }
    }

    public static void onKeyPressedChanged(View keyView, boolean pressed) {
        try {
            if (keyView == null) return;
            Context context = keyView.getContext();
            if (!StudioPrefs.isUserUnlocked(context)) return;

            StudioPrefs.Config cfg = StudioPrefs.snapshot(context);
            if (!cfg.enabled) return;

            // Skip candidate suggestion chips that don't represent tactile keycaps
            Object tag = keyView.getTag();
            if (tag instanceof String s && s.contains(".for-candidate-key")) {
                return;
            }

            boolean spring = cfg.effectiveSpring(context);
            boolean spotlight = cfg.effectiveSpotlight(context);
            boolean neighborGlow = cfg.effectiveNeighborGlow(context);
            if (spring || spotlight || neighborGlow) {
                DampedSpringEngine.get().onKeyPress(
                        keyView, pressed, spring, spotlight, neighborGlow, cfg.springStrength);
            }

            if (pressed) {
                switch (cfg.hapticMode) {
                    case StudioPrefs.HAPTIC_SUBTLE:
                        keyView.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK);
                        break;
                    case StudioPrefs.HAPTIC_CRISP:
                        keyView.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP);
                        break;
                    case StudioPrefs.HAPTIC_OPLUS:
                        OplusHaptics.triggerKeyTap(context);
                        break;
                    case StudioPrefs.HAPTIC_STOCK:
                    default:
                        if (cfg.oplusHapticsEnabled) {
                            OplusHaptics.triggerKeyTap(context);
                        }
                        break;
                }
            }
        } catch (Throwable ignored) {
            // Never allow motion hook to fail key input
        }
    }

    public static void onKeyHotspotChanged(View keyView, float x, float y) {
        try {
            if (keyView == null) return;
            Context context = keyView.getContext();
            if (!StudioPrefs.isUserUnlocked(context)) return;
            StudioPrefs.Config cfg = StudioPrefs.snapshot(context);
            if (!cfg.enabled || !cfg.effectiveSpotlight(context)) return;
            DampedSpringEngine.get().updateHotspot(keyView, x, y);
        } catch (Throwable ignored) {
        }
    }
}
