package com.simple.browser;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** 收藏夹（书签）存储。 */
public final class Bookmarks {

    public static class Item {
        public String name;
        public String url;
    }

    private Bookmarks() {
    }

    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences("settings", Context.MODE_PRIVATE);
    }

    public static List<Item> load(Context c) {
        List<Item> items = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(sp(c).getString("bookmarks", "[]"));
            for (int i = 0; i < array.length(); i++) {
                JSONObject o = array.optJSONObject(i);
                if (o == null) {
                    continue;
                }
                Item item = new Item();
                item.name = o.optString("n", "");
                item.url = o.optString("u", "");
                if (!item.url.isEmpty()) {
                    items.add(item);
                }
            }
        } catch (Exception ignored) {
            // 数据损坏按空处理
        }
        return items;
    }

    private static void save(Context c, List<Item> items) {
        JSONArray array = new JSONArray();
        for (Item item : items) {
            JSONObject o = new JSONObject();
            try {
                o.put("n", item.name);
                o.put("u", item.url);
                array.put(o);
            } catch (Exception ignored) {
                // 忽略
            }
        }
        sp(c).edit().putString("bookmarks", array.toString()).apply();
    }

    public static boolean contains(Context c, String url) {
        if (url == null) {
            return false;
        }
        for (Item item : load(c)) {
            if (item.url.equals(url)) {
                return true;
            }
        }
        return false;
    }

    public static void add(Context c, String name, String url) {
        if (url == null || url.isEmpty() || contains(c, url)) {
            return;
        }
        List<Item> items = load(c);
        Item item = new Item();
        item.name = name == null || name.isEmpty() ? Shortcuts.hostOf(url) : name;
        item.url = url;
        items.add(0, item);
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
