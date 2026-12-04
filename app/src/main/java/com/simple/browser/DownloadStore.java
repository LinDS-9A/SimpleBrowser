package com.simple.browser;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** 记录应用发起的下载任务（DownloadManager 的 id 与重试所需信息）。 */
public final class DownloadStore {

    /** id 为 0 表示任务已被移除，可重新开始。 */
    public static class Item {
        public long id;
        public String url;
        public String name;
        public String ua;
        public String mime;
    }

    private DownloadStore() {
    }

    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences("settings", Context.MODE_PRIVATE);
    }

    public static List<Item> load(Context c) {
        List<Item> result = new ArrayList<>();
        String raw = sp(c).getString("downloads", "[]");
        try {
            JSONArray array = new JSONArray(raw);
            for (int i = 0; i < array.length(); i++) {
                JSONObject o = array.optJSONObject(i);
                if (o == null) {
                    continue;
                }
                Item item = new Item();
                item.id = o.optLong("id", 0);
                item.url = o.optString("url", "");
                item.name = o.optString("name", "");
                item.ua = o.optString("ua", "");
                item.mime = o.optString("mime", "");
                if (!item.url.isEmpty()) {
                    result.add(item);
                }
            }
        } catch (Exception ignored) {
            // 记录损坏时按空处理
        }
        return result;
    }

    private static void save(Context c, List<Item> items) {
        JSONArray array = new JSONArray();
        for (Item item : items) {
            JSONObject o = new JSONObject();
            try {
                o.put("id", item.id);
                o.put("url", item.url);
                o.put("name", item.name);
                o.put("ua", item.ua);
                o.put("mime", item.mime);
                array.put(o);
            } catch (Exception ignored) {
                // 忽略单条异常
            }
        }
        sp(c).edit().putString("downloads", array.toString()).apply();
    }

    public static void add(Context c, long id, String url, String name, String ua, String mime) {
        List<Item> items = load(c);
        for (Item item : items) {
            if (item.url.equals(url)) {
                item.id = id;
                item.name = name;
                save(c, items);
                return;
            }
        }
        Item item = new Item();
        item.id = id;
        item.url = url;
        item.name = name;
        item.ua = ua;
        item.mime = mime;
        items.add(0, item);
        save(c, items);
    }

    public static void setId(Context c, String url, long id) {
        List<Item> items = load(c);
        for (Item item : items) {
            if (item.url.equals(url)) {
                item.id = id;
                break;
            }
        }
        save(c, items);
    }

    public static void remove(Context c, String url) {
        List<Item> items = load(c);
        for (int i = items.size() - 1; i >= 0; i--) {
            if (items.get(i).url.equals(url)) {
                items.remove(i);
            }
        }
        save(c, items);
    }
}
