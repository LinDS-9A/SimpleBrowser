package com.simple.browser;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.FileInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * 标签页会话存储。刻意不用 SharedPreferences：
 * 这里用独立文件同步写入并 fsync，进程被系统直接杀掉也不会丢。
 */
public final class SessionStore {

    public static class Item {
        public String url;
        public boolean incognito;
    }

    private static final String FILE_NAME = "tabs_session.json";

    private SessionStore() {
    }

    private static File file(Context c) {
        return new File(c.getApplicationContext().getFilesDir(), FILE_NAME);
    }

    public static void save(Context c, List<Item> items, int index, boolean atHome) {
        JSONObject root = new JSONObject();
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
        try {
            root.put("tabs", array);
            root.put("index", index);
            root.put("home", atHome);
            if (!items.isEmpty()) {
                int safe = Math.max(0, Math.min(index, items.size() - 1));
                root.put("last", items.get(safe).url);
            }
        } catch (Exception ignored) {
            return;
        }
        FileOutputStream out = null;
        try {
            File f = file(c);
            File parent = f.getParentFile();
            if (parent != null && !parent.exists()) {
                parent.mkdirs();
            }
            out = new FileOutputStream(f);
            out.write(root.toString().getBytes(StandardCharsets.UTF_8));
            out.getFD().sync();
        } catch (Exception ignored) {
            // 写失败就保持上一次的记录
        } finally {
            if (out != null) {
                try {
                    out.close();
                } catch (Exception ignored) {
                    // 忽略
                }
            }
        }
    }

    private static JSONObject read(Context c) {
        File f = file(c);
        if (!f.exists()) {
            return null;
        }
        FileInputStream in = null;
        try {
            in = new FileInputStream(f);
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            byte[] chunk = new byte[4096];
            int len;
            while ((len = in.read(chunk)) != -1) {
                buffer.write(chunk, 0, len);
            }
            String text = new String(buffer.toByteArray(), StandardCharsets.UTF_8);
            if (text.trim().isEmpty()) {
                return null;
            }
            return new JSONObject(text);
        } catch (Exception ignored) {
            return null;
        } finally {
            if (in != null) {
                try {
                    in.close();
                } catch (Exception ignored) {
                    // 忽略
                }
            }
        }
    }

    public static List<Item> load(Context c) {
        List<Item> items = new ArrayList<>();
        JSONObject root = read(c);
        if (root == null) {
            return items;
        }
        JSONArray array = root.optJSONArray("tabs");
        if (array == null) {
            return items;
        }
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
        return items;
    }

    public static int index(Context c) {
        JSONObject root = read(c);
        return root == null ? 0 : root.optInt("index", 0);
    }

    public static boolean atHome(Context c) {
        JSONObject root = read(c);
        return root != null && root.optBoolean("home", false);
    }

    public static void clear(Context c) {
        File f = file(c);
        if (f.exists()) {
            //noinspection ResultOfMethodCallIgnored
            f.delete();
        }
    }

    public static String lastUrl(Context c) {
        JSONObject root = read(c);
        return root == null ? "" : root.optString("last", "");
    }
}
