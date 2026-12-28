package dev.mygboard.extension.theme;

import android.graphics.Typeface;

import java.io.File;

/**
 * Loads typefaces matching the active My Gboard Studio preset or user typography override.
 */
public final class StudioTypefaceLoader {
    private static final String[] GEO_FONT_PATHS = new String[]{
            "/system_ext/fonts/OPPOSans-Medium.ttf",
            "/system/fonts/OPPOSans-Medium.ttf",
            "/system_ext/fonts/OneSans-Medium.ttf",
            "/system/fonts/OneSans-Medium.ttf",
            "/system_ext/fonts/OPPOSans-Regular.ttf",
            "/system/fonts/OPPOSans-Regular.ttf",
            "/system/fonts/GoogleSans-Medium.ttf",
            "/system/fonts/GoogleSans-Regular.ttf",
    };

    private static volatile boolean geoChecked;
    private static volatile Typeface cachedGeo;

    private StudioTypefaceLoader() {
    }

    public static Typeface getTypeface(int fontFamily, boolean bold) {
        Typeface base;
        switch (fontFamily) {
            case StylePreset.FONT_MONO:
                base = Typeface.MONOSPACE;
                break;
            case StylePreset.FONT_SERIF:
                base = Typeface.SERIF;
                break;
            case StylePreset.FONT_GEOMETRIC:
                base = loadGeometric();
                break;
            case StylePreset.FONT_SANS:
            default:
                base = Typeface.SANS_SERIF;
                break;
        }
        return bold ? Typeface.create(base, Typeface.BOLD) : base;
    }

    public static Typeface getKeyTypeface() {
        return loadGeometric();
    }

    private static Typeface loadGeometric() {
        if (geoChecked) {
            return cachedGeo;
        }
        synchronized (StudioTypefaceLoader.class) {
            if (geoChecked) {
                return cachedGeo;
            }
            for (String path : GEO_FONT_PATHS) {
                try {
                    File file = new File(path);
                    if (file.isFile() && file.canRead()) {
                        Typeface tf = Typeface.createFromFile(file);
                        if (tf != null) {
                            cachedGeo = tf;
                            geoChecked = true;
                            return cachedGeo;
                        }
                    }
                } catch (Throwable ignored) {
                }
            }
            try {
                cachedGeo = Typeface.create("sans-serif-medium", Typeface.NORMAL);
            } catch (Throwable ignored) {
                cachedGeo = Typeface.SANS_SERIF;
            }
            geoChecked = true;
            return cachedGeo;
        }
    }
}
