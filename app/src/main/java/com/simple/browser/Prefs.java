package com.simple.browser;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;

/** 应用设置的读写（搜索引擎、代理）。 */
public final class Prefs {

    public static final int SEARCH_CUSTOM = 5;

    public static final String[] SEARCH_NAMES = {
            "百度", "必应", "谷歌", "搜狗", "DuckDuckGo"
    };

    public static final String[] SEARCH_TEMPLATES = {
            "https://www.baidu.com/s?wd=%s",
            "https://cn.bing.com/search?q=%s",
            "https://www.google.com/search?q=%s",
            "https://www.sogou.com/web?query=%s",
            "https://duckduckgo.com/?q=%s"
    };

    public static final String CUSTOM_PLACEHOLDER = "https://www.baidu.com/s?wd=%s";

    public static final int MODE_SYSTEM = 0;
    public static final int MODE_GLOBAL = 1;
    public static final int MODE_WHITELIST = 2;

    public static final String[] MODE_NAMES = {"系统网络", "全局代理", "白名单代理"};

    public static final int PROXY_NONE = 0;
    public static final int PROXY_HTTP = 1;
    public static final int PROXY_SOCKS = 2;

    private Prefs() {
    }

    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences("settings", Context.MODE_PRIVATE);
    }

    public static int searchIndex(Context c) {
        return sp(c).getInt("search_index", 0);
    }

    public static String searchTemplate(Context c) {
        return sp(c).getString("search_template", SEARCH_TEMPLATES[0]);
    }

    /** 把关键词拼成搜索地址。模板里的 %s 会被替换成 URL 编码后的关键词。 */
    /** 只切换搜索引擎，其他设置保持不变。 */
    public static void setSearchIndex(Context c, int index) {
        String template = index >= 0 && index < SEARCH_TEMPLATES.length
                ? SEARCH_TEMPLATES[index] : searchTemplate(c);
        sp(c).edit()
                .putInt("search_index", index)
                .putString("search_template", template)
                .apply();
    }

    public static String searchUrl(Context c, String query) {
        String tpl = searchTemplate(c).trim();
        if (tpl.isEmpty()) {
            tpl = SEARCH_TEMPLATES[0];
        }
        if (!tpl.contains("%s") && !tpl.contains("{query}")) {
            tpl = tpl + (tpl.contains("?") ? "%s" : "?q=%s");
        }
        String encoded = Uri.encode(query);
        return tpl.contains("{query}")
                ? tpl.replace("{query}", encoded)
                : tpl.replace("%s", encoded);
    }

    public static int proxyType(Context c) {
        return sp(c).getInt("proxy_type", PROXY_NONE);
    }

    public static String proxyHost(Context c) {
        return sp(c).getString("proxy_host", "");
    }

    public static int proxyPort(Context c) {
        return sp(c).getInt("proxy_port", 0);
    }

    public static String proxyUser(Context c) {
        return sp(c).getString("proxy_user", "");
    }

    public static String proxyPass(Context c) {
        return sp(c).getString("proxy_pass", "");
    }

    /** 代理模式：系统网络 / 全局 / 白名单。未设置时按是否配置了代理推断。 */
    public static int proxyMode(Context c) {
        int def = proxyType(c) != PROXY_NONE ? MODE_GLOBAL : MODE_SYSTEM;
        return sp(c).getInt("proxy_mode", def);
    }

    public static void setProxyMode(Context c, int mode) {
        sp(c).edit().putInt("proxy_mode", mode).apply();
    }

    public static String aiChatLog(Context c) {
        return sp(c).getString("ai_chat_log", "");
    }

    public static void setAiChatLog(Context c, String log) {
        sp(c).edit().putString("ai_chat_log", log == null ? "" : log).apply();
    }

    public static String aiKey(Context c) {
        return sp(c).getString("ai_key", "");
    }

    public static void setAiKey(Context c, String key) {
        sp(c).edit().putString("ai_key", key == null ? "" : key).apply();
    }

    public static final String AI_MODEL_DEFAULT = "doubao-seed-2-1-lite-260915";

    public static final String[] AI_MODELS = {
            "doubao-seed-2-1-lite-260915",
            "doubao-seed-2-1-pro-260915",
            "doubao-seed-2-1-turbo-260628",
            "doubao-seed-2-0-lite-260428",
            "doubao-seed-2-0-pro-260215",
            "doubao-seed-1-6-flash-250615",
            "doubao-seed-1-6-250615"
    };

    public static String aiModel(Context c) {
        String m = sp(c).getString("ai_model", "");
        if (m == null || m.trim().isEmpty()) {
            return AI_MODEL_DEFAULT;
        }
        m = m.trim();
        for (String k : AI_MODELS) {
            if (k.equalsIgnoreCase(m)) {
                return k;
            }
        }
        // 只写了系列名（如 doubao-seed-2-1-lite）时，自动补上版本号。
        for (String k : AI_MODELS) {
            if (k.toLowerCase().startsWith(m.toLowerCase())) {
                return k;
            }
        }
        return m;
    }

    public static void setAiModel(Context c, String model) {
        sp(c).edit().putString("ai_model", model == null ? "" : model).apply();
    }

    /** 是否保存过连接设置（用于代理页按钮的“已保存”状态）。 */
    public static boolean connSaved(Context c) {
        return sp(c).getBoolean("proxy_conn_saved",
                sp(c).contains("proxy_mode") || proxyType(c) != PROXY_NONE);
    }

    public static void setConnSaved(Context c, boolean saved) {
        sp(c).edit().putBoolean("proxy_conn_saved", saved).apply();
    }

    /** 是否保存过白名单。 */
    public static boolean whitelistSaved(Context c) {
        return sp(c).getBoolean("proxy_list_saved", sp(c).contains("proxy_whitelist"));
    }

    public static void setWhitelistSaved(Context c, boolean saved) {
        sp(c).edit().putBoolean("proxy_list_saved", saved).apply();
    }

    public static java.util.List<String> proxyWhitelist(Context c) {
        java.util.List<String> list = new java.util.ArrayList<>();
        String raw = sp(c).getString("proxy_whitelist", "");
        for (String line : raw.split("\n")) {
            String item = line.trim();
            if (!item.isEmpty()) {
                list.add(item);
            }
        }
        return list;
    }

    public static void setProxyWhitelist(Context c, java.util.List<String> items) {
        StringBuilder sb = new StringBuilder();
        for (String item : items) {
            if (item == null) {
                continue;
            }
            String value = item.trim();
            if (value.isEmpty()) {
                continue;
            }
            if (sb.length() > 0) {
                sb.append('\n');
            }
            sb.append(value);
        }
        sp(c).edit().putString("proxy_whitelist", sb.toString()).apply();
    }

    /** 是否需要代理认证。 */
    public static boolean proxyNeedsAuth(Context c) {
        return !proxyUser(c).isEmpty();
    }

    public static void save(Context c, int searchIndex, String template,
                            int proxyType, String host, int port,
                            String user, String pass) {
        sp(c).edit()
                .putInt("search_index", searchIndex)
                .putString("search_template", template)
                .putInt("proxy_type", proxyType)
                .putString("proxy_host", host)
                .putInt("proxy_port", port)
                .putString("proxy_user", user == null ? "" : user)
                .putString("proxy_pass", pass == null ? "" : pass)
                .apply();
    }
}
