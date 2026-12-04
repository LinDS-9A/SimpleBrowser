package com.simple.browser;

import android.content.Context;

import android.app.Activity;
import android.app.Dialog;
import android.app.DownloadManager;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** 设置页：分组列表 + 二级页。所有改动即时生效。 */
public class SettingsActivity extends Activity {

    private static final int RC_WALL_PICK = 2001;
    private static final int RC_PROXY = 2002;
    private static final int RC_LOCATION = 2003;
    private static final String WALL_FILE = "wallpaper.jpg";
    private static final String REPO_API =
            "https://api.github.com/repos/LinDS-9A/SimpleBrowser/releases/latest";
    private static final String REPO_URL = "https://github.com/LinDS-9A/SimpleBrowser";

    private static final String[] SEARCH_ITEMS = {
            "百度", "必应", "谷歌", "搜狗", "DuckDuckGo", "自定义…"
    };

    private TextView searchValue;
    private TextView wallpaperValue;
    private TextView themeValue;
    private TextView locationValue;
    private TextView historyValue;
    private TextView proxyValue;
    private TextView aiKeyValue;
    private TextView aiModelValue;
    private TextView versionValue;
    private TextView footer;

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(Theme.wrap(base));
    }

    @Override
    public void onConfigurationChanged(android.content.res.Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (Theme.mode(this) == Theme.FOLLOW) {
            recreate();
        }
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_settings);

        searchValue = findViewById(R.id.tv_search_value);
        wallpaperValue = findViewById(R.id.tv_wallpaper_value);
        themeValue = findViewById(R.id.tv_theme_value);
        locationValue = findViewById(R.id.tv_location_value);
        historyValue = findViewById(R.id.tv_history_value);
        proxyValue = findViewById(R.id.tv_proxy_value);
        aiKeyValue = findViewById(R.id.tv_ai_key_value);
        aiModelValue = findViewById(R.id.tv_ai_model_value);
        versionValue = findViewById(R.id.tv_version_value);
        footer = findViewById(R.id.tv_footer);

        findViewById(R.id.btn_settings_back).setOnClickListener(v -> finish());
        findViewById(R.id.row_theme).setOnClickListener(v -> pickTheme());
        findViewById(R.id.row_search).setOnClickListener(v -> pickSearchEngine());
        findViewById(R.id.row_wallpaper).setOnClickListener(v -> pickWallpaper());
        findViewById(R.id.row_history).setOnClickListener(v -> showHistory());
        findViewById(R.id.row_proxy).setOnClickListener(v -> {
            startActivityForResult(new Intent(this, ProxySettingsActivity.class), RC_PROXY);
        });
        findViewById(R.id.row_location).setOnClickListener(v ->
                startActivityForResult(new Intent(this, LocationSettingsActivity.class), RC_LOCATION));
        findViewById(R.id.row_ai_key).setOnClickListener(v -> editAiKey());
        findViewById(R.id.row_ai_model).setOnClickListener(v -> editAiModel());
        findViewById(R.id.row_downloads).setOnClickListener(v -> openDownloads());
        findViewById(R.id.row_clear).setOnClickListener(v -> clearData());
        findViewById(R.id.row_update).setOnClickListener(v -> checkUpdate());
        findViewById(R.id.row_github).setOnClickListener(v -> openLink(REPO_URL));
        findViewById(R.id.row_license).setOnClickListener(v -> showLicense());
    }

    private void editAiKey() {
        String current = Prefs.aiKey(this);
        EditText input = SheetDialog.field(this, current, "粘贴火山方舟的 API Key", false);
        SheetDialog.form(this, "豆包 API Key", input, "保存", () -> {
            String value = input.getText().toString().trim();
            Prefs.setAiKey(this, value);
            refreshValues();
            toast(value.isEmpty() ? "已清除 Key，改用分享给豆包" : "已保存，工具菜单的豆包会打开 AI 面板");
        });
    }

    private void editAiModel() {
        String key = Prefs.aiKey(this).replaceAll("[\\r\\n\\s]", "");
        if (key.isEmpty()) {
            toast("先在上一行填好豆包 API Key，再来自动检测");
            return;
        }
        toast("正在检测你的账号可用的模型…");
        new Thread(() -> {
            java.util.List<String> available = AiProbe.detect(key);
            runOnUiThread(() -> {
                if (available.isEmpty()) {
                    String hint = AiProbe.lastStatus == 401
                            ? "当前 Key 无效，请回上一行重新粘贴方舟控制台里复制的完整 Key。"
                            : "这个 Key 对应的账号还没有开通候选模型。先去火山方舟控制台 → 模型广场"
                            + "开通 Doubao-Seed-1.6 或 2.1，再回来检测。";
                    SheetDialog.build(this, "没有可用模型",
                            messageView(hint),
                            new String[]{"知道了"}, new Runnable[]{() -> { }}).show();
                    return;
                }
                String[] items = available.toArray(new String[0]);
                String current = Prefs.aiModel(this);
                int checked = -1;
                for (int i = 0; i < items.length; i++) {
                    if (items[i].equals(current)) {
                        checked = i;
                        break;
                    }
                }
                SheetDialog.list(this, "检测到可用模型", items, checked, which -> {
                    Prefs.setAiModel(this, items[which]);
                    refreshValues();
                    toast("已选择 " + items[which]);
                });
            });
        }).start();
    }

    private android.view.View messageView(String text) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(14);
        view.setTextColor(getResources().getColor(R.color.sub));
        int pad = (int) (getResources().getDisplayMetrics().density * 8);
        view.setPadding(pad, pad, pad, pad);
        return view;
    }

        @Override
    protected void onResume() {
        super.onResume();
        refreshValues();
    }

    private void refreshValues() {
        int themeMode = Theme.mode(this);
        if (themeMode < 0 || themeMode >= Theme.NAMES.length) {
            themeMode = Theme.FOLLOW;
        }
        themeValue.setText(Theme.NAMES[themeMode]);
        locationValue.setText(Locations.currentName(this));

        int index = Prefs.searchIndex(this);
        if (index >= 0 && index < Prefs.SEARCH_NAMES.length) {
            searchValue.setText(Prefs.SEARCH_NAMES[index]);
        } else {
            String host = Shortcuts.hostOf(Prefs.searchTemplate(this));
            searchValue.setText(TextUtils.isEmpty(host) ? "自定义" : host);
        }
        wallpaperValue.setText(new File(getFilesDir(), WALL_FILE).exists() ? "已自定义" : "默认壁纸");
        historyValue.setText(History.load(this).size() + " 条");

        int mode = Prefs.proxyMode(this);
        int type = Prefs.proxyType(this);
        String host = Prefs.proxyHost(this);
        int port = Prefs.proxyPort(this);
        if (mode == Prefs.MODE_SYSTEM) {
            proxyValue.setText("系统网络");
        } else if (mode == Prefs.MODE_WHITELIST) {
            proxyValue.setText("白名单 · " + Prefs.proxyWhitelist(this).size() + " 个域名");
        } else if (type == Prefs.PROXY_NONE) {
            proxyValue.setText("未使用");
        } else if (TextUtils.isEmpty(host)) {
            proxyValue.setText(type == Prefs.PROXY_SOCKS ? "SOCKS5 · 未配置" : "HTTP · 未配置");
        } else {
            proxyValue.setText((type == Prefs.PROXY_SOCKS ? "SOCKS5 " : "HTTP ") + host + ":" + port);
        }

        aiKeyValue.setText(Prefs.aiKey(this).trim().isEmpty() ? "未配置" : "已配置");
        aiModelValue.setText(Prefs.aiModel(this));

        String version = versionName();
        versionValue.setText(version);
        footer.setText("简洁浏览器 " + version + "\nMIT License · 基于系统 WebView");
    }

    // ==================== 搜索引擎 ====================

    private void pickTheme() {
        int mode = Theme.mode(this);
        SheetDialog.list(this, "深色模式", Theme.NAMES, mode, which -> {
            Theme.setMode(this, which);
            setResult(RESULT_OK);
            recreate();
        });
    }

    private void pickSearchEngine() {
        int current = Math.min(Prefs.searchIndex(this), SEARCH_ITEMS.length - 1);
        SheetDialog.list(this, "搜索引擎", SEARCH_ITEMS, current, which -> {
            if (which < Prefs.SEARCH_TEMPLATES.length) {
                Prefs.setSearchIndex(this, which);
                refreshValues();
            } else {
                askCustomTemplate();
            }
        });
    }

    private void askCustomTemplate() {
        String tpl = Prefs.searchTemplate(this);
        int index = Prefs.searchIndex(this);
        String initial = index < Prefs.SEARCH_TEMPLATES.length ? "" : tpl;
        EditText input = SheetDialog.field(this, initial, "https://example.com/search?q=%s", false);

        SheetDialog.form(this, "自定义搜索地址", input, "保存", () -> {
            String value = input.getText().toString().trim();
            if (!value.startsWith("http://") && !value.startsWith("https://")) {
                toast("地址需要以 http:// 或 https:// 开头");
                return;
            }
            if (!value.contains("%s") && !value.contains("{query}")) {
                toast("地址里需要用 %s 表示搜索词");
                return;
            }
            Prefs.save(this, Prefs.SEARCH_CUSTOM, value, Prefs.proxyType(this),
                    Prefs.proxyHost(this), Prefs.proxyPort(this),
                    Prefs.proxyUser(this), Prefs.proxyPass(this));
            refreshValues();
        });
    }

    // ==================== 壁纸 ====================

    private void pickWallpaper() {
        String[] items = {"从相册选择", "恢复默认壁纸"};
        SheetDialog.list(this, "主页壁纸", items, -1, which -> {
            if (which == 0) {
                pickWallpaperFile();
            } else {
                resetWallpaper();
            }
        });
    }

    private void pickWallpaperFile() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("image/*");
        try {
            startActivityForResult(intent, RC_WALL_PICK);
        } catch (Exception e) {
            toast("没有可用的图片选择器");
        }
    }

    private void resetWallpaper() {
        File file = new File(getFilesDir(), WALL_FILE);
        if (file.exists() && !file.delete()) {
            toast("重置失败");
            return;
        }
        setResult(RESULT_OK);
        refreshValues();
        toast("已恢复默认壁纸");
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == RC_LOCATION && resultCode == RESULT_OK) {
            setResult(RESULT_OK);
            refreshValues();
            return;
        }
        if (requestCode == RC_PROXY && resultCode == RESULT_OK) {
            setResult(RESULT_OK);
            refreshValues();
            return;
        }
        if (requestCode == RC_WALL_PICK && resultCode == RESULT_OK && data != null) {
            Uri uri = data.getData();
            if (uri == null) {
                return;
            }
            try (InputStream in = getContentResolver().openInputStream(uri);
                 OutputStream out = new FileOutputStream(new File(getFilesDir(), WALL_FILE))) {
                if (in == null) {
                    toast("读取图片失败");
                    return;
                }
                byte[] buffer = new byte[8192];
                int len;
                while ((len = in.read(buffer)) != -1) {
                    out.write(buffer, 0, len);
                }
                setResult(RESULT_OK);
                refreshValues();
                toast("壁纸已更新");
            } catch (Exception e) {
                toast("保存壁纸失败：" + e.getMessage());
            }
        }
    }

    // ==================== 其他功能 ====================

    private void showHistory() {
        HistoryList.show(this, url -> {
            Intent intent = new Intent(this, MainActivity.class);
            intent.putExtra("open_url", url);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(intent);
        }, this::refreshValues);
    }

    private void openDownloads() {
        startActivity(new Intent(this, DownloadsActivity.class));
    }

    private void clearData() {
        SheetDialog.message(this, "清除缓存与 Cookie",
                "会清空网页缓存、Cookie、站点数据和浏览历史。主页上的快捷方式不受影响。",
                "清除", () -> {
                    try {
                        android.webkit.CookieManager.getInstance().removeAllCookies(null);
                        android.webkit.CookieManager.getInstance().flush();
                        android.webkit.WebStorage.getInstance().deleteAllData();
                        History.clear(this);
                        android.webkit.WebView probe = new android.webkit.WebView(this);
                        probe.clearCache(true);
                        probe.destroy();
                        refreshValues();
                        toast("已清除");
                    } catch (Exception e) {
                        toast("清除失败：" + e.getMessage());
                    }
                }, "取消", null);
    }

    // ==================== 关于 ====================

    private String versionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "未知";
        }
    }

    private void openLink(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception e) {
            toast("没有可打开该链接的应用");
        }
    }

    private void showLicense() {
        SheetDialog.message(this, "MIT License",
                "Copyright (c) 2026 LinDS\n\n"
                        + "特此免费授予任何获得本软件及相关文档文件副本的人不受限制地处理本软件的权利，"
                        + "包括但不限于使用、复制、修改、合并、发布、分发、再许可和/或销售本软件副本的权利，"
                        + "但须在软件的所有副本或主要部分中保留上述版权声明和本许可声明。\n\n"
                        + "本软件按「原样」提供，不附带任何明示或暗示的担保。",
                "好", null, null, null);
    }

    private void checkUpdate() {
        toast("正在检查更新…");
        new Thread(() -> {
            String tag = null;
            String url = null;
            String error = null;
            try {
                HttpURLConnection conn = (HttpURLConnection) new URL(REPO_API).openConnection();
                conn.setConnectTimeout(8000);
                conn.setReadTimeout(8000);
                conn.setRequestProperty("Accept", "application/vnd.github+json");
                conn.setRequestProperty("User-Agent", "SimpleBrowser");
                int code = conn.getResponseCode();
                if (code != 200) {
                    throw new IOException("HTTP " + code);
                }
                BufferedReader reader = new BufferedReader(
                        new InputStreamReader(conn.getInputStream(), "UTF-8"));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    sb.append(line);
                }
                reader.close();
                JSONObject o = new JSONObject(sb.toString());
                tag = o.optString("tag_name", "");
                url = o.optString("html_url", REPO_URL);
            } catch (Exception e) {
                error = e.getClass().getSimpleName()
                        + (e.getMessage() == null ? "" : "：" + e.getMessage());
            }

            final String fTag = tag;
            final String fUrl = url;
            final String fError = error;
            runOnUiThread(() -> {
                String current = versionName();
                if (fError != null) {
                    SheetDialog.message(this, "检查更新失败",
                            fError + "\n\n可以检查一下网络，或稍后再试。",
                            "知道了", null, null, null);
                    return;
                }
                if (fTag == null || fTag.isEmpty()) {
                    toast("仓库里还没有发布版本");
                    return;
                }
                if (compareVersion(fTag, current) > 0) {
                    SheetDialog.message(this, "发现新版本 " + fTag,
                            "当前版本 " + current + "，新版本已经发布，要现在去看看吗？",
                            "前往下载", () -> openLink(fUrl), "稍后", null);
                } else {
                    SheetDialog.message(this, "已是最新版本",
                            "当前版本 " + current + "，远端最新版本 " + fTag + "。",
                            "好", null, null, null);
                }
            });
        }).start();
    }

    /** 比较 v2.3 与 2.2 这类版本号，返回正数表示 newer 更新。 */
    private int compareVersion(String a, String b) {
        if (a == null) {
            return 0;
        }
        String[] left = a.trim().replaceAll("^v", "").split("\\.");
        String[] right = (b == null ? "" : b.trim().replaceAll("^v", "")).split("\\.");
        int len = Math.max(left.length, right.length);
        for (int i = 0; i < len; i++) {
            int l = 0;
            int r = 0;
            try {
                l = i < left.length ? Integer.parseInt(left[i].replaceAll("[^0-9]", "")) : 0;
            } catch (NumberFormatException ignored) {
                l = 0;
            }
            try {
                r = i < right.length ? Integer.parseInt(right[i].replaceAll("[^0-9]", "")) : 0;
            } catch (NumberFormatException ignored) {
                r = 0;
            }
            if (l != r) {
                return l - r;
            }
        }
        return 0;
    }

    private void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }
}
