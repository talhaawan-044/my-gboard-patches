package dev.mygboard.extension.theme;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Persists user-named saved Studio themes (JSON snapshots) in SharedPreferences.
 * Survives "Reset overrides" so custom setups can be switched back in one tap.
 */
public final class StudioPresetLibrary {
    public static final String KEY_SAVED_PRESETS = "saved_presets_json";
    public static final int MAX_SAVED_PRESETS = 20;
    public static final int MAX_NAME_LENGTH = 32;

    public static final class SavedTheme {
        public final String name;
        public final String json;
        public final long savedAtMs;

        public SavedTheme(String name, String json, long savedAtMs) {
            this.name = name;
            this.json = json;
            this.savedAtMs = savedAtMs;
        }
    }

    private StudioPresetLibrary() {
    }

    public static List<SavedTheme> list(Context context) {
        List<SavedTheme> out = new ArrayList<>();
        if (context == null) return out;
        String raw = StudioPrefs.get(context).getString(KEY_SAVED_PRESETS, null);
        if (raw == null || raw.isEmpty()) return out;
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length() && out.size() < MAX_SAVED_PRESETS; i++) {
                JSONObject item = arr.optJSONObject(i);
                if (item == null) continue;
                String name = item.optString("name", "").trim();
                String json = item.optString("json", "").trim();
                long ts = item.optLong("ts", 0L);
                if (!name.isEmpty() && !json.isEmpty()) {
                    out.add(new SavedTheme(name, json, ts));
                }
            }
        } catch (Throwable ignored) {
            // Corrupt JSON degrades gracefully to empty list.
        }
        return out;
    }

    public static boolean saveCurrent(Context context, String rawName) {
        if (context == null || rawName == null) return false;
        String name = rawName.trim();
        if (name.isEmpty()) return false;
        if (name.length() > MAX_NAME_LENGTH) {
            name = name.substring(0, MAX_NAME_LENGTH);
        }
        String snapshotJson = StudioPrefs.exportJson(context);
        List<SavedTheme> items = list(context);
        // Replace existing entry with the same name (case-insensitive) or insert at front.
        for (int i = items.size() - 1; i >= 0; i--) {
            if (items.get(i).name.equalsIgnoreCase(name)) {
                items.remove(i);
            }
        }
        items.add(0, new SavedTheme(name, snapshotJson, System.currentTimeMillis()));
        while (items.size() > MAX_SAVED_PRESETS) {
            items.remove(items.size() - 1);
        }
        return writeAll(StudioPrefs.get(context), items);
    }

    public static boolean apply(Context context, SavedTheme theme) {
        if (context == null || theme == null || theme.json == null) return false;
        return StudioPrefs.importJson(context, theme.json);
    }

    public static boolean delete(Context context, String name) {
        if (context == null || name == null) return false;
        List<SavedTheme> items = list(context);
        boolean removed = false;
        for (int i = items.size() - 1; i >= 0; i--) {
            if (items.get(i).name.equals(name)) {
                items.remove(i);
                removed = true;
            }
        }
        return removed && writeAll(StudioPrefs.get(context), items);
    }

    public static String exportAllJson(Context context) {
        try {
            JSONArray arr = new JSONArray();
            for (SavedTheme item : list(context)) {
                JSONObject obj = new JSONObject();
                obj.put("name", item.name);
                obj.put("json", item.json);
                obj.put("ts", item.savedAtMs);
                arr.put(obj);
            }
            JSONObject root = new JSONObject();
            root.put("libraryVersion", 1);
            root.put("themes", arr);
            return root.toString(2);
        } catch (Throwable ignored) {
            return "{\"libraryVersion\":1,\"themes\":[]}";
        }
    }

    public static int importAllJson(Context context, String rawJson) {
        if (context == null || rawJson == null || rawJson.length() > 262144) return 0;
        try {
            JSONObject root = new JSONObject(rawJson.trim());
            JSONArray arr = root.optJSONArray("themes");
            if (arr == null) return 0;
            List<SavedTheme> current = list(context);
            int added = 0;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject item = arr.optJSONObject(i);
                if (item == null) continue;
                String name = item.optString("name", "").trim();
                String json = item.optString("json", "").trim();
                if (name.isEmpty() || json.isEmpty()) continue;
                if (name.length() > MAX_NAME_LENGTH) name = name.substring(0, MAX_NAME_LENGTH);
                long ts = item.optLong("ts", System.currentTimeMillis());
                for (int j = current.size() - 1; j >= 0; j--) {
                    if (current.get(j).name.equalsIgnoreCase(name)) {
                        current.remove(j);
                    }
                }
                current.add(new SavedTheme(name, json, ts));
                added++;
            }
            while (current.size() > MAX_SAVED_PRESETS) {
                current.remove(current.size() - 1);
            }
            if (added > 0) {
                writeAll(StudioPrefs.get(context), current);
            }
            return added;
        } catch (Throwable ignored) {
            return 0;
        }
    }

    private static boolean writeAll(SharedPreferences prefs, List<SavedTheme> items) {
        try {
            JSONArray arr = new JSONArray();
            for (SavedTheme item : items) {
                JSONObject obj = new JSONObject();
                obj.put("name", item.name);
                obj.put("json", item.json);
                obj.put("ts", item.savedAtMs);
                arr.put(obj);
            }
            StudioPrefs.save(prefs.edit().putString(KEY_SAVED_PRESETS, arr.toString()));
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }
}
