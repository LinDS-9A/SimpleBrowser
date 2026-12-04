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
        return c.getApplicationContext().getSharedPreferences("settings", Context.MODE_PRIVATE);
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
        SharedPreferences.Editor editor = sp(c).edit()
                .putString("tab_session", array.toString())
                .putInt("tab_session_index", index)
                .putBoolean("tab_session_home", atHome);
        if (items.isEmpty()) {
            editor.remove("tab_last_url");
        } else {
            int safe = Math.max(0, Math.min(index, items.size() - 1));
            editor.putString("tab_last_url", items.get(safe).url);
        }
        // 必须同步落盘：进程被系统直接杀掉时 apply() 可能还没写进磁盘
        editor.commit();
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

    public static String lastUrl(Context c) {
        String url = sp(c).getString("tab_last_url", "");
        return url == null ? "" : url;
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
                .remove("tab_last_url")
                .commit();
    }
}
