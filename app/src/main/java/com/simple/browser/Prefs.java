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

    public static final int PROXY_NONE = 0;
    public static final int PROXY_HTTP = 1;
    public static final int PROXY_SOCKS = 2;

    private Prefs() {
    }

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("settings", Context.MODE_PRIVATE);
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
