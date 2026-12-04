package com.simple.browser;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** 浏览历史：最多保留 200 条，存 SharedPreferences。 */
public final class History {

    public static class Entry {
        public final String url;
        public final String title;
        public final long time;

        Entry(String url, String title, long time) {
            this.url = url;
            this.title = title;
            this.time = time;
        }
    }

    private static final int MAX = 200;
    private static final String KEY = "history";

    private History() {
    }

    public static void add(Context c, String url, String title) {
        if (url == null || url.isEmpty() || url.startsWith("about:")) {
            return;
        }
        List<Entry> list = load(c);
        // 同一地址只保留最新一条
        list.removeIf(e -> e.url.equals(url));
        String name = (title == null || title.trim().isEmpty()) ? hostLabel(url) : title.trim();
        list.add(0, new Entry(url, name, System.currentTimeMillis()));
        while (list.size() > MAX) {
            list.remove(list.size() - 1);
        }
        save(c, list);
    }

    public static List<Entry> load(Context c) {
        List<Entry> out = new ArrayList<>();
        String raw = c.getApplicationContext().getSharedPreferences("settings", Context.MODE_PRIVATE)
                .getString(KEY, "");
        if (raw == null || raw.isEmpty()) {
            return out;
        }
        try {
            JSONArray array = new JSONArray(raw);
            for (int i = 0; i < array.length(); i++) {
                JSONObject o = array.getJSONObject(i);
                out.add(new Entry(o.optString("u"), o.optString("t"), o.optLong("d")));
            }
        } catch (Exception ignored) {
            // 数据损坏时当作空历史
        }
        return out;
    }

    public static void clear(Context c) {
        c.getApplicationContext().getSharedPreferences("settings", Context.MODE_PRIVATE)
                .edit().remove(KEY).apply();
    }

    private static void save(Context c, List<Entry> list) {
        JSONArray array = new JSONArray();
        for (Entry e : list) {
            try {
                JSONObject o = new JSONObject();
                o.put("u", e.url);
                o.put("t", e.title);
                o.put("d", e.time);
                array.put(o);
            } catch (Exception ignored) {
                // 单条失败跳过
            }
        }
        c.getApplicationContext().getSharedPreferences("settings", Context.MODE_PRIVATE)
                .edit().putString(KEY, array.toString()).apply();
    }

    private static String hostLabel(String url) {
        try {
            String host = android.net.Uri.parse(url).getHost();
            return host == null ? url : host;
        } catch (Exception e) {
            return url;
        }
    }
}
