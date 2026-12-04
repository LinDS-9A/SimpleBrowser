package com.simple.browser;

import android.content.Context;
import android.graphics.Color;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** 主页快捷方式的数据与配色。 */
public final class Shortcuts {

    public static class Item {
        public String name;
        public String url;

        public Item(String name, String url) {
            this.name = name;
            this.url = url;
        }
    }

    private static final int[] PALETTE = {
            0xFF4C6EF5, 0xFF20C997, 0xFFF59F00, 0xFFF06595,
            0xFF7950F2, 0xFF339AF0, 0xFF51CF66, 0xFFFF6B6B
    };

    private Shortcuts() {
    }

    private static android.content.SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences("settings", Context.MODE_PRIVATE);
    }

    public static List<Item> load(Context c) {
        String raw = sp(c).getString("shortcuts", null);
        if (raw == null) {
            return defaults();
        }
        List<Item> list = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                String name = o.optString("n", "");
                String url = o.optString("u", "");
                if (!url.isEmpty()) {
                    list.add(new Item(name.isEmpty() ? hostOf(url) : name, url));
                }
            }
        } catch (Exception e) {
            return defaults();
        }
        return list;
    }

    /** 追加一项（同地址不重复），放到最前。 */
    public static void add(Context c, String name, String url) {
        List<Item> list = load(c);
        for (Item it : list) {
            if (it.url != null && it.url.equals(url)) {
                return;
            }
        }
        list.add(0, new Item(name, url));
        save(c, list);
    }

    public static void save(Context c, List<Item> list) {
        JSONArray arr = new JSONArray();
        for (Item it : list) {
            JSONObject o = new JSONObject();
            try {
                o.put("n", it.name);
                o.put("u", it.url);
            } catch (Exception ignored) {
                // 忽略单个条目的序列化问题
            }
            arr.put(o);
        }
        sp(c).edit().putString("shortcuts", arr.toString()).apply();
    }

    public static List<Item> defaults() {
        List<Item> list = new ArrayList<>();
        list.add(new Item("百度", "https://www.baidu.com"));
        list.add(new Item("知乎", "https://www.zhihu.com"));
        list.add(new Item("微博", "https://weibo.com"));
        list.add(new Item("哔哩哔哩", "https://www.bilibili.com"));
        list.add(new Item("淘宝", "https://www.taobao.com"));
        list.add(new Item("GitHub", "https://github.com"));
        return list;
    }

    public static int colorFor(String key) {
        int h = key == null ? 0 : key.hashCode();
        return PALETTE[Math.abs(h) % PALETTE.length];
    }

    public static int darken(int color, float factor) {
        int r = Math.round(Color.red(color) * factor);
        int g = Math.round(Color.green(color) * factor);
        int b = Math.round(Color.blue(color) * factor);
        return Color.rgb(r, g, b);
    }

    /** 图标上的首字：中文取第一个字，英文取大写首字母。 */
    public static String initialOf(String name) {
        if (name == null || name.isEmpty()) {
            return "?";
        }
        String first = name.substring(0, 1);
        return first.toUpperCase();
    }

    public static String hostOf(String url) {
        try {
            String u = url.replaceFirst("^(https?)://", "");
            int end = u.length();
            for (int i = 0; i < u.length(); i++) {
                char ch = u.charAt(i);
                if (ch == '/' || ch == '?' || ch == '#') {
                    end = i;
                    break;
                }
            }
            String host = u.substring(0, end);
            return host.startsWith("www.") ? host.substring(4) : host;
        } catch (Exception e) {
            return url;
        }
    }
}
