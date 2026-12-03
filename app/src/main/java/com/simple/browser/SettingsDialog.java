package com.simple.browser;

import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Context;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.Base64;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;

/** 应用内设置：搜索引擎 + HTTP / SOCKS5 代理。 */
public class SettingsDialog extends Dialog {

    private final Runnable onSaved;
    private final Runnable onHistory;
    private final Runnable onAddToHome;
    private final Runnable onClearData;
    private final Runnable onPickWallpaper;
    private final Runnable onClearWallpaper;
    private final boolean proxySupported;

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

    public SettingsDialog(Context context, boolean proxySupported,
                          Runnable onSaved, Runnable onHistory, Runnable onAddToHome,
                          Runnable onClearData, Runnable onPickWallpaper,
                          Runnable onClearWallpaper) {
        super(context, android.R.style.Theme_Material_Light_Dialog_NoActionBar);
        this.proxySupported = proxySupported;
        this.onSaved = onSaved;
        this.onHistory = onHistory;
        this.onAddToHome = onAddToHome;
        this.onClearData = onClearData;
        this.onPickWallpaper = onPickWallpaper;
        this.onClearWallpaper = onClearWallpaper;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.dialog_settings);

        Window w = getWindow();
        if (w != null) {
            w.setBackgroundDrawableResource(android.R.color.transparent);
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
            w.setLayout((int) (getContext().getResources().getDisplayMetrics().widthPixels * 0.94),
                    WindowManager.LayoutParams.WRAP_CONTENT);
        }

        Context ctx = getContext();
        searchIndex = Prefs.searchIndex(ctx);
        proxyType = Prefs.proxyType(ctx);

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

        templateField.setText(Prefs.searchTemplate(ctx));
        hostField.setText(Prefs.proxyHost(ctx));

        userField.setText(Prefs.proxyUser(ctx));
        passField.setText(Prefs.proxyPass(ctx));

        int port = Prefs.proxyPort(ctx);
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

        if (!proxySupported) {
            proxyTip.setText("当前系统 WebView 版本不支持应用内代理，需在应用商店升级「Android System WebView」后使用。");
            proxyTip.setTextColor(0xFFD14343);
        }

        refreshChips();

        findViewById(R.id.btn_cancel).setOnClickListener(v -> dismiss());
        findViewById(R.id.btn_save).setOnClickListener(v -> save());

        findViewById(R.id.btn_proxy_test).setOnClickListener(v -> testProxy());

        findViewById(R.id.btn_history).setOnClickListener(v -> {
            dismiss();
            if (onHistory != null) {
                onHistory.run();
            }
        });
        findViewById(R.id.btn_to_home).setOnClickListener(v -> {
            dismiss();
            if (onAddToHome != null) {
                onAddToHome.run();
            }
        });
        findViewById(R.id.btn_clear).setOnClickListener(v -> {
            dismiss();
            if (onClearData != null) {
                onClearData.run();
            }
        });

        findViewById(R.id.btn_wall_pick).setOnClickListener(v -> {
            dismiss();
            if (onPickWallpaper != null) {
                onPickWallpaper.run();
            }
        });
        findViewById(R.id.btn_wall_reset).setOnClickListener(v -> {
            dismiss();
            if (onClearWallpaper != null) {
                onClearWallpaper.run();
            }
        });
    }

    private void refreshChips() {
        for (int i = 0; i < searchChips.length; i++) {
            searchChips[i].setSelected(i == searchIndex);
        }
        for (int i = 0; i < proxyChips.length; i++) {
            proxyChips[i].setSelected(i == proxyType);
        }
        boolean enabled = proxyType != Prefs.PROXY_NONE;
        hostField.setEnabled(enabled);
        portField.setEnabled(enabled);
        userField.setEnabled(enabled);
        passField.setEnabled(enabled);
        hostField.setAlpha(enabled ? 1f : 0.45f);
        portField.setAlpha(enabled ? 1f : 0.45f);
        userField.setAlpha(enabled ? 1f : 0.45f);
        passField.setAlpha(enabled ? 1f : 0.45f);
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

        String user = userField.getText().toString().trim();
        String pass = passField.getText().toString();
        Prefs.save(getContext(), searchIndex, template, proxyType, host, port, user, pass);
        dismiss();
        if (onSaved != null) {
            onSaved.run();
        }
    }

    /** 分段探测：TCP → HTTP 转发 → HTTPS 隧道，逐步定位问题。 */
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
        final String user = userField == null ? "" : userField.getText().toString().trim();
        final String pass = passField == null ? "" : passField.getText().toString();
        toast("正在测试代理…");

        new Thread(() -> {
            StringBuilder sb = new StringBuilder();

            // 1) TCP 是否通
            boolean tcpOk = false;
            try {
                Socket probe = new Socket();
                probe.connect(new InetSocketAddress(host, port), 6000);
                probe.close();
                tcpOk = true;
                sb.append("① TCP 连接：成功\n\n");
            } catch (Exception e) {
                sb.append("① TCP 连接：失败\n")
                        .append(describe(e))
                        .append("\n\n");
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
                                    + "Host: www.baidu.com:443\r\n"
                                    + auth + "\r\n");
                    sb.append("③ CONNECT 百度:443：").append(explainConnect(tunnelBaidu)).append("\n");

                    String tunnel = rawProbe(host, port,
                            "CONNECT www.google.com:443 HTTP/1.1\r\n"
                                    + "Host: www.google.com:443\r\n"
                                    + auth + "\r\n");
                    sb.append("④ CONNECT 谷歌:443：").append(explainConnect(tunnel)).append("\n");
                }
            } else {
                sb.append("代理端口没连上，后面的协议测试跳过。\n")
                        .append("请确认地址、端口，以及手机网络能否访问该服务器。");
            }

            final String message = sb.toString().trim();
            new Handler(Looper.getMainLooper()).post(() -> {
                if (getContext() instanceof android.app.Activity
                        && ((android.app.Activity) getContext()).isFinishing()) {
                    return;
                }
                new AlertDialog.Builder(getContext(),
                        android.R.style.Theme_Material_Light_Dialog_Alert)
                        .setTitle("代理测试")
                        .setMessage(message)
                        .setPositiveButton("知道了", null)
                        .show();
            });
        }).start();
    }

    /** 发一次请求并读取响应首行，失败时返回错误描述。 */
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

    /** SOCKS5 握手，支持用户名密码子协商（RFC 1929）。 */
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
        Toast.makeText(getContext(), msg, Toast.LENGTH_SHORT).show();
    }
}
