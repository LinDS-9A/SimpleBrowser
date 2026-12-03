package com.simple.browser;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.text.TextUtils;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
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
    private static final String WALL_FILE = "wallpaper.jpg";
    private static final String REPO_API =
            "https://api.github.com/repos/LinDS-9A/SimpleBrowser/releases/latest";
    private static final String REPO_URL = "https://github.com/LinDS-9A/SimpleBrowser";

    private static final String[] SEARCH_ITEMS = {
            "百度", "必应", "谷歌", "搜狗", "DuckDuckGo", "自定义…"
    };

    private TextView searchValue;
    private TextView wallpaperValue;
    private TextView historyValue;
    private TextView proxyValue;
    private TextView versionValue;
    private TextView footer;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(0xFFF4F4F6);
        getWindow().setNavigationBarColor(0xFFF4F4F6);
        setContentView(R.layout.activity_settings);

        searchValue = findViewById(R.id.tv_search_value);
        wallpaperValue = findViewById(R.id.tv_wallpaper_value);
        historyValue = findViewById(R.id.tv_history_value);
        proxyValue = findViewById(R.id.tv_proxy_value);
        versionValue = findViewById(R.id.tv_version_value);
        footer = findViewById(R.id.tv_footer);

        findViewById(R.id.btn_settings_back).setOnClickListener(v -> finish());
        findViewById(R.id.row_search).setOnClickListener(v -> pickSearchEngine());
        findViewById(R.id.row_wallpaper).setOnClickListener(v -> pickWallpaper());
        findViewById(R.id.row_history).setOnClickListener(v -> showHistory());
        findViewById(R.id.row_proxy).setOnClickListener(v -> {
            startActivityForResult(new Intent(this, ProxySettingsActivity.class), RC_PROXY);
        });
        findViewById(R.id.row_home).setOnClickListener(v -> addToHome());
        findViewById(R.id.row_downloads).setOnClickListener(v -> openDownloads());
        findViewById(R.id.row_clear).setOnClickListener(v -> clearData());
        findViewById(R.id.row_update).setOnClickListener(v -> checkUpdate());
        findViewById(R.id.row_github).setOnClickListener(v -> openLink(REPO_URL));
        findViewById(R.id.row_license).setOnClickListener(v -> showLicense());
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshValues();
    }

    private void refreshValues() {
        int index = Prefs.searchIndex(this);
        if (index >= 0 && index < Prefs.SEARCH_NAMES.length) {
            searchValue.setText(Prefs.SEARCH_NAMES[index]);
        } else {
            String host = Shortcuts.hostOf(Prefs.searchTemplate(this));
            searchValue.setText(TextUtils.isEmpty(host) ? "自定义" : host);
        }
        wallpaperValue.setText(new File(getFilesDir(), WALL_FILE).exists() ? "已自定义" : "默认壁纸");
        historyValue.setText(History.load(this).size() + " 条");

        int type = Prefs.proxyType(this);
        String host = Prefs.proxyHost(this);
        int port = Prefs.proxyPort(this);
        if (type == Prefs.PROXY_NONE) {
            proxyValue.setText("未使用");
        } else if (TextUtils.isEmpty(host)) {
            proxyValue.setText(type == Prefs.PROXY_SOCKS ? "SOCKS5 · 未配置" : "HTTP · 未配置");
        } else {
            proxyValue.setText((type == Prefs.PROXY_SOCKS ? "SOCKS5 " : "HTTP ") + host + ":" + port);
        }

        String version = versionName();
        versionValue.setText(version);
        footer.setText("简洁浏览器 " + version + "\nMIT License · 基于系统 WebView");
    }

    // ==================== 搜索引擎 ====================

    private void pickSearchEngine() {
        int current = Math.min(Prefs.searchIndex(this), SEARCH_ITEMS.length - 1);
        new AlertDialog.Builder(this)
                .setTitle("搜索引擎")
                .setSingleChoiceItems(SEARCH_ITEMS, current, (dialog, which) -> {
                    dialog.dismiss();
                    if (which < Prefs.SEARCH_TEMPLATES.length) {
                        Prefs.setSearchIndex(this, which);
                        refreshValues();
                    } else {
                        askCustomTemplate();
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void askCustomTemplate() {
        EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_TEXT_VARIATION_URI);
        input.setSingleLine(true);
        input.setHint("https://example.com/search?q=%s");
        String tpl = Prefs.searchTemplate(this);
        int index = Prefs.searchIndex(this);
        input.setText(index < Prefs.SEARCH_TEMPLATES.length ? "" : tpl);

        FrameLayout box = new FrameLayout(this);
        int pad = dp(20);
        box.setPadding(pad, dp(8), pad, 0);
        box.addView(input, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        new AlertDialog.Builder(this)
                .setTitle("自定义搜索地址")
                .setMessage("用 %s 表示搜索词，例如 https://www.baidu.com/s?wd=%s")
                .setView(box)
                .setNegativeButton("取消", null)
                .setPositiveButton("确定", (d, w) -> {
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
                })
                .show();
    }

    // ==================== 壁纸 ====================

    private void pickWallpaper() {
        String[] items = {"从相册选择", "恢复默认壁纸"};
        new AlertDialog.Builder(this)
                .setTitle("主页壁纸")
                .setItems(items, (d, which) -> {
                    if (which == 0) {
                        pickWallpaperFile();
                    } else {
                        resetWallpaper();
                    }
                })
                .show();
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
        java.util.List<History.Entry> entries = History.load(this);
        if (entries.isEmpty()) {
            toast("暂无浏览记录");
            return;
        }
        final java.util.List<History.Entry> shown =
                entries.size() > 60 ? entries.subList(0, 60) : entries;
        String[] items = new String[shown.size()];
        for (int i = 0; i < shown.size(); i++) {
            History.Entry e = shown.get(i);
            items[i] = e.title + "\n" + e.url;
        }
        new AlertDialog.Builder(this)
                .setTitle("浏览历史")
                .setItems(items, (dialog, which) -> openLink(shown.get(which).url))
                .setNeutralButton("清空", (d, w) -> {
                    History.clear(this);
                    refreshValues();
                    toast("历史已清空");
                })
                .setNegativeButton("关闭", null)
                .show();
    }

    private void addToHome() {
        String url = getIntent().getStringExtra("current_url");
        String title = getIntent().getStringExtra("current_title");
        if (url == null || url.isEmpty() || "about:blank".equals(url)) {
            toast("当前没有打开的网页");
            return;
        }
        String name = (title == null || title.trim().isEmpty())
                ? Shortcuts.hostOf(url) : title.trim();
        Shortcuts.add(this, name, url);
        setResult(RESULT_OK);
        toast("已添加到主页：" + name);
    }

    private void openDownloads() {
        try {
            Intent intent = new Intent(DownloadManager.ACTION_VIEW_DOWNLOADS);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        } catch (Exception e) {
            toast("系统没有下载管理界面");
        }
    }

    private void clearData() {
        new AlertDialog.Builder(this)
                .setTitle("清除缓存与 Cookie")
                .setMessage("会清空网页缓存、Cookie、站点数据和浏览历史，主页快捷方式不受影响。")
                .setNegativeButton("取消", null)
                .setPositiveButton("清除", (d, w) -> {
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
                })
                .show();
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
        new AlertDialog.Builder(this)
                .setTitle("MIT License")
                .setMessage("Copyright (c) 2026 LinDS\n\n"
                        + "特此免费授予任何获得本软件及相关文档文件副本的人不受限制地处理本软件的权利，"
                        + "包括但不限于使用、复制、修改、合并、发布、分发、再许可和/或销售本软件副本的权利，"
                        + "但须在软件的所有副本或主要部分中保留上述版权声明和本许可声明。\n\n"
                        + "本软件按「原样」提供，不附带任何明示或暗示的担保。")
                .setPositiveButton("知道了", null)
                .show();
    }

    private void checkUpdate() {
        toast("正在检查更新…");
        new Thread(() -> {
            String tag = null;
            String downloadUrl = null;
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
                JSONObject assets = o.optJSONObject("assets");
                downloadUrl = o.optString("html_url", REPO_URL);
            } catch (Exception e) {
                error = e.getClass().getSimpleName()
                        + (e.getMessage() == null ? "" : "：" + e.getMessage());
            }

            final String fTag = tag;
            final String fUrl = downloadUrl;
            final String fError = error;
            runOnUiThread(() -> {
                String current = versionName();
                if (fError != null) {
                    new AlertDialog.Builder(this)
                            .setTitle("检查更新失败")
                            .setMessage(fError + "\n\n可以检查一下网络，或稍后再试。")
                            .setPositiveButton("知道了", null)
                            .show();
                    return;
                }
                if (fTag == null || fTag.isEmpty()) {
                    toast("仓库里还没有发布版本");
                    return;
                }
                if (compareVersion(fTag, current) > 0) {
                    new AlertDialog.Builder(this)
                            .setTitle("发现新版本 " + fTag)
                            .setMessage("当前版本 " + current + "，是否前往下载？")
                            .setPositiveButton("前往下载", (d, w) -> openLink(fUrl))
                            .setNegativeButton("稍后", null)
                            .show();
                } else {
                    new AlertDialog.Builder(this)
                            .setTitle("已是最新版本")
                            .setMessage("当前 " + current + "，远端 " + fTag + "。")
                            .setPositiveButton("好", null)
                            .show();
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

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }
}
