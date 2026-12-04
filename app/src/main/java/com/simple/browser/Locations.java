package com.simple.browser;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** 位置模拟：预置若干坐标，网页读取定位时返回选中的那一个。 */
public final class Locations {

    public static class Item {
        public String name;
        public double lat;
        public double lon;
    }

    private Locations() {
    }

    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences("settings", Context.MODE_PRIVATE);
    }

    public static List<Item> load(Context c) {
        List<Item> items = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(sp(c).getString("locations", "[]"));
            for (int i = 0; i < array.length(); i++) {
                JSONObject o = array.optJSONObject(i);
                if (o == null) {
                    continue;
                }
                Item item = new Item();
                item.name = o.optString("n", "");
                item.lat = o.optDouble("lat", 0);
                item.lon = o.optDouble("lon", 0);
                if (!item.name.isEmpty()) {
                    items.add(item);
                }
            }
        } catch (Exception ignored) {
            // 数据损坏按空处理
        }
        return items;
    }

    public static void save(Context c, List<Item> items) {
        JSONArray array = new JSONArray();
        for (Item item : items) {
            JSONObject o = new JSONObject();
            try {
                o.put("n", item.name);
                o.put("lat", item.lat);
                o.put("lon", item.lon);
                array.put(o);
            } catch (Exception ignored) {
                // 忽略单条
            }
        }
        sp(c).edit().putString("locations", array.toString()).commit();
    }

    /** -1 表示关闭模拟。 */
    public static int index(Context c) {
        return sp(c).getInt("location_index", -1);
    }

    public static void setIndex(Context c, int index) {
        sp(c).edit().putInt("location_index", index).commit();
    }

    public static Item current(Context c) {
        int index = index(c);
        List<Item> items = load(c);
        if (index < 0 || index >= items.size()) {
            return null;
        }
        return items.get(index);
    }

    public static String currentName(Context c) {
        Item item = current(c);
        return item == null ? "关闭" : item.name;
    }

    /** 覆盖 navigator.geolocation 的注入脚本；关闭模拟时返回 null。 */
    public static String script(Context c) {
        Item item = current(c);
        if (item == null) {
            return null;
        }
        return "(function(){try{var p={coords:{latitude:" + item.lat
                + ",longitude:" + item.lon
                + ",accuracy:20,altitude:null,altitudeAccuracy:null,heading:null,speed:null},timestamp:Date.now()};"
                + "var g=navigator.geolocation;if(!g)return;"
                + "g.getCurrentPosition=function(s){s&&s(p)};"
                + "g.watchPosition=function(s){s&&s(p);return 1};"
                + "g.clearWatch=function(){};}catch(e){}})();";
    }
}
