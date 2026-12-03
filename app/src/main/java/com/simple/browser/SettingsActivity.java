package com.simple.browser;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.Base64;
import android.view.View;
import android.webkit.CookieManager;
import android.webkit.WebStorage;
import android.webkit.WebView;
import android.widget.EditText;
import android.widget.ImageButton;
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
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URL;

/** 独立设置页：搜索引擎、代理、浏览器功能、主页壁纸、关于。 */
public class SettingsActivity extends Activity {

    private static final int RC_WALL_PICK = 2001;
    private static final String WALL_FILE = "wallpaper.jpg";
    private static final String REPO_API =
            "https://api.github.com/repos/LinDS-9A/SimpleBrowser/releases/latest";
    private static final String REPO_URL = "https://github.com/LinDS-9A/SimpleBrowser";

    private int searchIndex;
    private int proxyType;

    private TextView[] searchChips;
    private TextView[] proxyChips;
    private EditText templateField;
    private EditText hostField;
    private EditText portField;
    private EditText userField;
    private EditText passField;
    private TextView proxyTip;
    private TextView versionView;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_settings);

        searchIndex = Prefs.searchIndex(this);
        proxyType = Prefs.proxyType(this);

        searchChips = new TextView[]{
                findViewById(R.id.chip_se_0),
                findViewById(R.id.chip_se_1),
                findViewById(R.id.chip_se_2),
                findViewById(R.id.chip_se_3),
                findViewById(R.id.chip_se_4),
                findViewById(R.id.chip_se_5)
        };
        proxyChips = new TextView[]{
                findViewById(R.id.chip_px_0),
                findViewById(R.id.chip_px_1),
                findViewById(R.id.chip_px_2)
        };

        templateField = findViewById(R.id.search_template);
        hostField = findViewById(R.id.proxy_host);
        portField = findViewById(R.id.proxy_port);
        userField = findViewById(R.id.proxy_user);
        passField = findViewById(R.id.proxy_pass);
        proxyTip = findViewById(R.id.proxy_tip);
        versionView = findViewById(R.id.tv_version);

        templateField.setText(Prefs.searchTemplate(this));
        hostField.setText(Prefs.proxyHost(this));
        userField.setText(Prefs.proxyUser(this));
        passField.setText(Prefs.proxyPass(this));
        int port = Prefs.proxyPort(this);
        if (port > 0) {
            portField.setText(String.valueOf(port));
        }

        for (int i = 0; i < searchChips.length; i++) {
            final int index = i;
            searchChips[i].setOnClickListener(v -> {
                searchIndex = index;
                if (index < Prefs.SEARCH_TEMPLATES.length) {
                    templateField.setText(Prefs.SEARCH_TEMPLATES[index]);
                } else {
                    templateField.setText("");
                    templateField.requestFocus();
                }
                refreshChips();
            });
        }
        for (int i = 0; i < proxyChips.length; i++) {
            final int index = i;
            proxyChips[i].setOnClickListener(v -> {
                proxyType = index;
                refreshChips();
            });
        }

        if (!supportsProxyOverride()) {
            proxyTip.setText("当前系统 WebView 版本不支持应用内代理，需在应用商店升级「Android System WebView」后使用。");
            proxyTip.setTextColor(0xFFD14343);
        }

        refreshChips();

        findViewById(R.id.btn_settings_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_settings_save).setOnClickListener(v -> save());

        findViewById(R.id.btn_proxy_test).setOnClickListener(v -> testProxy());

        findViewById(R.id.btn_history).setOnClickListener(v -> showHistory());
        findViewById(R.id.btn_to_home).setOnClickListener(v -> addToHome());
        findViewById(R.id.btn_downloads).setOnClickListener(v -> openDownloads());
        findViewById(R.id.btn_clear).setOnClickListener(v -> clearData());

        findViewById(R.id.btn_wall_pick).setOnClickListener(v -> pickWallpaper());
        findViewById(R.id.btn_wall_reset).setOnClickListener(v -> resetWallpaper());

        findViewById(R.id.btn_github).setOnClickListener(v -> openLink(REPO_URL));
        findViewById(R.id.btn_check_update).setOnClickListener(v -> checkUpdate());

        versionView.setText("版本 " + versionName());
    }

    private void refreshChips() {
        for (int i = 0; i < searchChips.length; i++) {
            searchChips[i].setSelected(i == searchIndex);
        }
        for (int i = 0; i < proxyChips.length; i++) {
            proxyChips[i].setSelected(i == proxyType);
        }
        boolean enabled = proxyType != Prefs.PROXY_NONE;
        EditText[] fields = {hostField, portField, userField, passField};
        for (EditText field : fields) {
            field.setEnabled(enabled);
            field.setAlpha(enabled ? 1f : 0.45f);
        }
    }

    private void save() {
        String template;
        if (searchIndex < Prefs.SEARCH_TEMPLATES.length) {
            template = Prefs.SEARCH_TEMPLATES[searchIndex];
        } else {
            template = templateField.getText().toString().trim();
            if (TextUtils.isEmpty(template)) {
                toast("请填写自定义搜索地址");
                return;
            }
            if (!template.startsWith("http://") && !template.startsWith("https://")) {
                toast("搜索地址需以 http:// 或 https:// 开头");
                return;
            }
            if (!template.contains("%s") && !template.contains("{query}")) {
                toast("搜索地址里需要用 %s 表示关键词");
                return;
            }
        }

        String host = hostField.getText().toString().trim();
        int port = 0;
        if (proxyType != Prefs.PROXY_NONE) {
            if (TextUtils.isEmpty(host)) {
                toast("请填写代理主机地址");
                return;
            }
            String portText = portField.getText().toString().trim();
            if (TextUtils.isEmpty(portText)) {
                toast("请填写代理端口");
                return;
            }
            try {
                port = Integer.parseInt(portText);
            } catch (NumberFormatException e) {
                toast("端口格式不正确");
                return;
            }
            if (port < 1 || port > 65535) {
                toast("端口需在 1–65535 之间");
                return;
            }
        }

        Prefs.save(this, searchIndex, template, proxyType, host, port,
                userField.getText().toString().trim(), passField.getText().toString());
        setResult(RESULT_OK);
        toast("已保存");
        finish();
    }

    // ==================== 浏览器功能 ====================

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
                .setPositiveButton("清空", (d, w) -> {
                    History.clear(this);
                    toast("历史已清空");
                })
                .setNegativeButton("取消", null)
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
        try {
            CookieManager.getInstance().removeAllCookies(null);
            CookieManager.getInstance().flush();
            WebStorage.getInstance().deleteAllData();
            History.clear(this);
            WebView probe = new WebView(this);
            probe.clearCache(true);
            probe.destroy();
            toast("缓存、Cookie 与历史已清除");
        } catch (Exception e) {
            toast("清除失败：" + e.getMessage());
        }
    }

    // ==================== 壁纸 ====================

    private void pickWallpaper() {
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
        toast("已恢复默认壁纸");
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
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
                toast("壁纸已更新");
            } catch (Exception e) {
                toast("保存壁纸失败：" + e.getMessage());
            }
        }
    }

    // ==================== 关于 / 更新 ====================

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

    private void checkUpdate() {
        toast("正在检查更新…");
        new Thread(() -> {
            String tag = null;
            String htmlUrl = null;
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
                htmlUrl = o.optString("html_url", REPO_URL);
            } catch (Exception e) {
                error = e.getClass().getSimpleName()
                        + (e.getMessage() == null ? "" : "：" + e.getMessage());
            }

            final String fTag = tag;
            final String fUrl = htmlUrl;
            final String fError = error;
            runOnUiThread(() -> {
                String current = versionName();
                if (fError != null) {
                    new AlertDialog.Builder(this)
                            .setTitle("检查更新失败")
                            .setMessage(fError + "\n\n可能是网络或代理不可用。")
                            .setPositiveButton("知道了", null)
                            .show();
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
                    toast("已是最新版本（" + current + "）");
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

    // ==================== 代理自检 ====================

    private boolean supportsProxyOverride() {
        try {
            return androidx.webkit.WebViewFeature.isFeatureSupported(
                    androidx.webkit.WebViewFeature.PROXY_OVERRIDE);
        } catch (Throwable t) {
            return false;
        }
    }

    private void testProxy() {
        String host = hostField.getText().toString().trim();
        String portText = portField.getText().toString().trim();
        if (TextUtils.isEmpty(host) || TextUtils.isEmpty(portText)) {
            toast("请先填写代理主机和端口");
            return;
        }
        final int port;
        try {
            port = Integer.parseInt(portText);
        } catch (NumberFormatException e) {
            toast("端口格式不正确");
            return;
        }
        final int type = proxyType;
        final String user = userField.getText().toString().trim();
        final String pass = passField.getText().toString();
        toast("正在测试代理…");

        new Thread(() -> {
            StringBuilder sb = new StringBuilder();

            boolean tcpOk = false;
            try {
                Socket probe = new Socket();
                probe.connect(new InetSocketAddress(host, port), 6000);
                probe.close();
                tcpOk = true;
                sb.append("① TCP 连接：成功\n\n");
            } catch (Exception e) {
                sb.append("① TCP 连接：失败\n").append(describe(e)).append("\n\n");
            }

            if (tcpOk) {
                if (type == Prefs.PROXY_SOCKS) {
                    sb.append("② SOCKS5 握手：").append(socksHandshake(host, port, user, pass)).append("\n");
                } else {
                    String auth = "";
                    if (!user.isEmpty()) {
                        auth = "Proxy-Authorization: Basic " + Base64.encodeToString(
                                (user + ":" + pass).getBytes(), Base64.NO_WRAP) + "\r\n";
                    }
                    String line = rawProbe(host, port,
                            "GET http://www.baidu.com/ HTTP/1.1\r\n"
                                    + "Host: www.baidu.com\r\n"
                                    + auth
                                    + "User-Agent: SimpleBrowser\r\n"
                                    + "Connection: close\r\n\r\n");
                    sb.append("② HTTP 转发：").append(explainHttp(line)).append("\n");

                    String tunnelBaidu = rawProbe(host, port,
                            "CONNECT www.baidu.com:443 HTTP/1.1\r\n"
                                    + "Host: www.baidu.com:443\r\n" + auth + "\r\n");
                    sb.append("③ CONNECT 百度:443：").append(explainConnect(tunnelBaidu)).append("\n");

                    String tunnel = rawProbe(host, port,
                            "CONNECT www.google.com:443 HTTP/1.1\r\n"
                                    + "Host: www.google.com:443\r\n" + auth + "\r\n");
                    sb.append("④ CONNECT 谷歌:443：").append(explainConnect(tunnel)).append("\n");
                }
            } else {
                sb.append("代理端口没连上，后面的协议测试跳过。\n")
                        .append("请确认地址、端口，以及手机网络能否访问该服务器。");
            }

            final String message = sb.toString().trim();
            new Handler(Looper.getMainLooper()).post(() -> new AlertDialog.Builder(this)
                    .setTitle("代理测试")
                    .setMessage(message)
                    .setPositiveButton("知道了", null)
                    .show());
        }).start();
    }

    private String rawProbe(String host, int port, String request) {
        Socket socket = null;
        try {
            socket = new Socket();
            socket.connect(new InetSocketAddress(host, port), 6000);
            socket.setSoTimeout(8000);
            OutputStream os = socket.getOutputStream();
            os.write(request.getBytes("UTF-8"));
            os.flush();
            BufferedReader reader = new BufferedReader(
                    new InputStreamReader(socket.getInputStream(), "UTF-8"));
            String line = reader.readLine();
            return line == null ? "(无响应)" : line.trim();
        } catch (Exception e) {
            return "异常 " + describe(e);
        } finally {
            if (socket != null) {
                try {
                    socket.close();
                } catch (IOException ignored) {
                    // 忽略
                }
            }
        }
    }

    private String socksHandshake(String host, int port, String user, String pass) {
        Socket socket = null;
        try {
            socket = new Socket();
            socket.connect(new InetSocketAddress(host, port), 6000);
            socket.setSoTimeout(8000);
            OutputStream os = socket.getOutputStream();
            InputStream is = socket.getInputStream();

            byte[] greeting = user.isEmpty()
                    ? new byte[]{5, 1, 0}
                    : new byte[]{5, 2, 0, 2};
            os.write(greeting);
            os.flush();

            int version = is.read();
            int method = is.read();
            if (version < 0 || method < 0) {
                return "无响应";
            }
            if (version != 5) {
                return "不是 SOCKS5 服务（版本字节 " + version + "）";
            }
            if (method == 0) {
                return "可用，无需认证";
            }
            if (method == 2) {
                if (user.isEmpty()) {
                    return "服务器要求用户名密码，请在设置里填写";
                }
                byte[] u = user.getBytes("UTF-8");
                byte[] p = pass.getBytes("UTF-8");
                byte[] auth = new byte[3 + u.length + p.length];
                auth[0] = 1;
                auth[1] = (byte) u.length;
                System.arraycopy(u, 0, auth, 2, u.length);
                auth[2 + u.length] = (byte) p.length;
                System.arraycopy(p, 0, auth, 3 + u.length, p.length);
                os.write(auth);
                os.flush();

                int subVer = is.read();
                int status = is.read();
                if (subVer < 0 || status < 0) {
                    return "认证无响应";
                }
                if (status == 0) {
                    return "认证通过，可用";
                }
                return "认证失败（用户名或密码错误，码 " + status + "）";
            }
            if (method == 0xFF) {
                return "服务器不接受提供的认证方式";
            }
            return "未知方法码 " + method;
        } catch (Exception e) {
            return "异常 " + describe(e);
        } finally {
            if (socket != null) {
                try {
                    socket.close();
                } catch (IOException ignored) {
                    // 忽略
                }
            }
        }
    }

    private String explainHttp(String line) {
        if (line.startsWith("HTTP/")) {
            if (line.contains(" 200") || line.contains(" 301") || line.contains(" 302")) {
                return line + "（代理转发正常）";
            }
            if (line.contains(" 403")) {
                return line + "（被服务器拒绝：通常是当前 IP 不在白名单）";
            }
            if (line.contains(" 407")) {
                return line + "（需要账号密码认证）";
            }
            return line;
        }
        return line;
    }

    private String explainConnect(String line) {
        if (line.startsWith("HTTP/")) {
            if (line.contains(" 200")) {
                return line + "（可以走 HTTPS）";
            }
            if (line.contains(" 403")) {
                return line + "（隧道被拒绝：ACL 限制或禁用了 CONNECT）";
            }
            return line;
        }
        return line;
    }

    private String describe(Exception e) {
        String msg = e.getMessage();
        return e.getClass().getSimpleName() + (msg == null ? "" : "：" + msg);
    }

    private void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }
}
