package com.simple.browser;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** 上次打开过的标签页，用于冷启动恢复。 */
public final class TabsStore {

    public static class Item {
        public String url;
        public boolean incognito;
    }

    private TabsStore() {
    }

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("settings", Context.MODE_PRIVATE);
    }

    public static void save(Context c, List<Item> items, int index, boolean atHome) {
        JSONArray array = new JSONArray();
        for (Item item : items) {
            JSONObject o = new JSONObject();
            try {
                o.put("u", item.url);
                o.put("i", item.incognito);
                array.put(o);
            } catch (Exception ignored) {
                // 忽略单条
            }
        }
        sp(c).edit()
                .putString("tab_session", array.toString())
                .putInt("tab_session_index", index)
                .putBoolean("tab_session_home", atHome)
                .apply();
    }

    public static List<Item> load(Context c) {
        List<Item> items = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(sp(c).getString("tab_session", "[]"));
            for (int i = 0; i < array.length(); i++) {
                JSONObject o = array.optJSONObject(i);
                if (o == null) {
                    continue;
                }
                String url = o.optString("u", "");
                if (url.isEmpty()) {
                    continue;
                }
                Item item = new Item();
                item.url = url;
                item.incognito = o.optBoolean("i", false);
                items.add(item);
            }
        } catch (Exception ignored) {
            // 数据损坏按空处理
        }
        return items;
    }

    public static int index(Context c) {
        return sp(c).getInt("tab_session_index", 0);
    }

    public static boolean atHome(Context c) {
        return sp(c).getBoolean("tab_session_home", false);
    }

    public static void clear(Context c) {
        sp(c).edit()
                .remove("tab_session")
                .remove("tab_session_index")
                .remove("tab_session_home")
                .apply();
    }
}
