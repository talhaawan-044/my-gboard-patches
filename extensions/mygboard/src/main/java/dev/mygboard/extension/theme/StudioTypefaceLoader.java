package dev.mygboard.extension.theme;

import android.content.Context;
import android.graphics.Typeface;
import android.net.Uri;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

/**
 * Loads typefaces matching the active My Gboard Studio preset, user typography override,
 * or an imported custom .ttf / .otf font stored in app-private storage.
 */
public final class StudioTypefaceLoader {
    private static final String CUSTOM_FONT_FILENAME = "studio_custom_font.ttf";
    private static final int MAX_FONT_BYTES = 16 * 1024 * 1024;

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
    private static volatile boolean customChecked;
    private static volatile Typeface cachedCustom;

    private StudioTypefaceLoader() {
    }

    public static File customFontFile(Context context) {
        return new File(context.getFilesDir(), CUSTOM_FONT_FILENAME);
    }

    public static boolean hasCustomFont(Context context) {
        if (context == null) return false;
        File file = customFontFile(context);
        return file.isFile() && file.length() > 128;
    }

    public static long customFontSizeBytes(Context context) {
        if (context == null) return 0L;
        File file = customFontFile(context);
        return file.isFile() ? file.length() : 0L;
    }

    public static void ensureLoaded(Context context) {
        if (context == null || customChecked) return;
        synchronized (StudioTypefaceLoader.class) {
            if (customChecked) return;
            loadCustomLocked(context);
        }
    }

    public static boolean importCustomFont(Context context, Uri uri) {
        if (context == null || uri == null) return false;
        File temp = new File(context.getCacheDir(), "studio_font_tmp.ttf");
        File target = customFontFile(context);
        try (InputStream in = context.getContentResolver().openInputStream(uri);
             FileOutputStream out = new FileOutputStream(temp)) {
            if (in == null) return false;
            byte[] buf = new byte[8192];
            int total = 0;
            int read;
            while ((read = in.read(buf)) != -1) {
                total += read;
                if (total > MAX_FONT_BYTES) {
                    return false;
                }
                out.write(buf, 0, read);
            }
            out.flush();
            if (total < 128) return false;

            Typeface test = Typeface.createFromFile(temp);
            if (test == null || test == Typeface.DEFAULT) {
                // On some devices Typeface.createFromFile returns DEFAULT on corrupt files.
                // Accept only if valid sfnt header bytes exist (TTF 0x00010000 / 'true' / OTF 'OTTO').
                if (!hasValidFontHeader(temp)) return false;
            }
            if (target.exists() && !target.delete()) {
                return false;
            }
            if (!temp.renameTo(target)) {
                return false;
            }
            synchronized (StudioTypefaceLoader.class) {
                cachedCustom = Typeface.createFromFile(target);
                customChecked = true;
            }
            return cachedCustom != null;
        } catch (Throwable ignored) {
            return false;
        } finally {
            if (temp.exists()) {
                //noinspection ResultOfMethodCallIgnored
                temp.delete();
            }
        }
    }

    public static void removeCustomFont(Context context) {
        if (context != null) {
            File file = customFontFile(context);
            if (file.exists()) {
                //noinspection ResultOfMethodCallIgnored
                file.delete();
            }
        }
        synchronized (StudioTypefaceLoader.class) {
            cachedCustom = null;
            customChecked = true;
        }
    }

    private static boolean hasValidFontHeader(File file) {
        try (java.io.FileInputStream fis = new java.io.FileInputStream(file)) {
            byte[] hdr = new byte[4];
            if (fis.read(hdr) != 4) return false;
            int sig = ((hdr[0] & 0xFF) << 24) | ((hdr[1] & 0xFF) << 16)
                    | ((hdr[2] & 0xFF) << 8) | (hdr[3] & 0xFF);
            return sig == 0x00010000 || sig == 0x4F54544F || sig == 0x74727565 || sig == 0x74746366;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static void loadCustomLocked(Context context) {
        try {
            File file = customFontFile(context);
            if (file.isFile() && file.canRead() && file.length() > 128) {
                cachedCustom = Typeface.createFromFile(file);
            } else {
                cachedCustom = null;
            }
        } catch (Throwable ignored) {
            cachedCustom = null;
        } finally {
            customChecked = true;
        }
    }

    public static Typeface getTypeface(int fontFamily, boolean bold) {
        Typeface base;
        switch (fontFamily) {
            case StylePreset.FONT_CUSTOM:
                base = cachedCustom != null ? cachedCustom : Typeface.SANS_SERIF;
                break;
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
