package com.simple.browser;

import android.content.Context;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.os.Bundle;
import android.text.InputType;
import android.text.TextUtils;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;

/** 代理配置二级页：类型、主机、端口、账号密码、自检。 */
public class ProxySettingsActivity extends Activity {

    private static final String[] TYPE_NAMES = {"不使用", "HTTP 代理", "SOCKS5 代理"};

    private int mode;
    private java.util.List<String> whitelist;
    private int type;
    private String host;
    private int port;
    private String user;
    private String pass;

    private TextView modeValue;
    private TextView saveConnBtn;
    private TextView saveListBtn;
    private boolean connDirty = true;
    private boolean listDirty = true;
    // 保存时的快照：只有和快照真的不一样才算“有改动”
    private boolean hasSnapConn;
    private boolean hasSnapList;
    private int snapMode;
    private int snapType;
    private int snapPort;
    private String snapHost = "";
    private String snapUser = "";
    private String snapPass = "";
    private java.util.List<String> snapWhitelist = new java.util.ArrayList<>();
    private LinearLayout whitelistBox;
    private View whitelistHeader;
    private TextView typeValue;
    private TextView hostValue;
    private TextView portValue;
    private TextView userValue;
    private TextView passValue;
    private TextView resultView;
    private View hostRow;
    private View portRow;
    private View userRow;
    private View passRow;

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(Theme.wrap(base));
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_proxy);

        mode = Prefs.proxyMode(this);
        whitelist = Prefs.proxyWhitelist(this);
        type = Prefs.proxyType(this);

        host = Prefs.proxyHost(this);
        port = Prefs.proxyPort(this);
        user = Prefs.proxyUser(this);
        pass = Prefs.proxyPass(this);

        hasSnapConn = Prefs.connSaved(this);
        snapMode = mode;
        snapType = type;
        snapHost = host;
        snapPort = port;
        snapUser = user;
        snapPass = pass;
        hasSnapList = Prefs.whitelistSaved(this);
        snapWhitelist = new java.util.ArrayList<>(whitelist);
        connDirty = !hasSnapConn;
        listDirty = !hasSnapList;

        modeValue = findViewById(R.id.tv_proxy_mode_value);
        whitelistBox = findViewById(R.id.layout_whitelist);
        whitelistHeader = findViewById(R.id.whitelist_header);
        typeValue = findViewById(R.id.tv_proxy_type_value);
        hostValue = findViewById(R.id.tv_proxy_host_value);
        portValue = findViewById(R.id.tv_proxy_port_value);
        userValue = findViewById(R.id.tv_proxy_user_value);
        passValue = findViewById(R.id.tv_proxy_pass_value);
        resultView = findViewById(R.id.tv_proxy_result);

        hostRow = findViewById(R.id.row_proxy_host);
        portRow = findViewById(R.id.row_proxy_port);
        userRow = findViewById(R.id.row_proxy_user);
        passRow = findViewById(R.id.row_proxy_pass);

        ((ImageButton) findViewById(R.id.btn_proxy_back)).setOnClickListener(v -> finish());
        saveConnBtn = findViewById(R.id.btn_proxy_save_conn);
        saveConnBtn.setOnClickListener(v -> saveConnection());

        findViewById(R.id.row_proxy_mode).setOnClickListener(v -> pickMode());
        findViewById(R.id.row_proxy_type).setOnClickListener(v -> pickType());
        refreshWhitelist();
        hostRow.setOnClickListener(v -> editText("主机地址", host, false, value -> {
            host = value;
            markConnDirty();
            refresh();
        updateSaveButtons();
        }));
        portRow.setOnClickListener(v -> editText("端口", port > 0 ? String.valueOf(port) : "",
                true, value -> {
                    try {
                        port = Integer.parseInt(value);
                    } catch (NumberFormatException e) {
                        toast("端口需要是数字");
                        return;
                    }
                    if (port < 1 || port > 65535) {
                        port = 0;
                        toast("端口需在 1–65535 之间");
                    }
                    markConnDirty();
                    refresh();
                }));
        userRow.setOnClickListener(v -> editText("用户名（可选）", user, false, value -> {
            user = value;
            markConnDirty();
            refresh();
        }));
        passRow.setOnClickListener(v -> editText("密码（可选）", pass, true, value -> {
            pass = value;
            markConnDirty();
            refresh();
        }));

        findViewById(R.id.row_proxy_test).setOnClickListener(v -> testProxy());
        refresh();
    }

    private void pickMode() {
        SheetDialog.list(this, "代理模式", Prefs.MODE_NAMES, mode, which -> {
            mode = which;
            markConnDirty();
            refresh();
        });
    }

    /** 只有与已保存的值真的不同才变蓝，点开看一眼同一个选项不会误判。 */
    private void markConnDirty() {
        if (hasSnapConn) {
            connDirty = snapMode != mode || snapType != type || snapPort != port
                    || !same(snapHost, host) || !same(snapUser, user) || !same(snapPass, pass);
        } else {
            connDirty = true;
        }
        updateSaveButtons();
    }

    private void markListDirty() {
        listDirty = !hasSnapList || !sameList(snapWhitelist, whitelist);
        updateSaveButtons();
    }

    private boolean same(String a, String b) {
        String left = a == null ? "" : a;
        String right = b == null ? "" : b;
        return left.equals(right);
    }

    private boolean sameList(java.util.List<String> a, java.util.List<String> b) {
        if (a.size() != b.size()) {
            return false;
        }
        for (int i = 0; i < a.size(); i++) {
            if (!same(a.get(i), b.get(i))) {
                return false;
            }
        }
        return true;
    }

    private void updateSaveButtons() {
        applySaveChip(saveConnBtn, connDirty, "保存连接设置");
        applySaveChip(saveListBtn, listDirty, "保存白名单");
    }

    /** 有改动时是蓝色胶囊「保存…」，已保存后变成白底气泡「已保存」。 */
    private void applySaveChip(TextView btn, boolean dirty, String text) {
        if (btn == null) {
            return;
        }
        btn.setText(dirty ? text : "已保存");
        btn.setBackgroundResource(dirty ? R.drawable.bg_chip_primary : R.drawable.bg_chip_saved);
        btn.setTextColor(dirty ? Color.WHITE : getResources().getColor(R.color.ink));
    }

    private void refreshWhitelist() {
        whitelistBox.removeAllViews();
        for (int i = 0; i < whitelist.size(); i++) {
            final int index = i;
            whitelistBox.addView(buildWhitelistRow(whitelist.get(i), index));
            whitelistBox.addView(separator());
        }
        whitelistBox.addView(buildAddRow());
        whitelistBox.addView(separator());
        whitelistBox.addView(buildSaveRow());
    }

    private View buildSaveRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.END);
        row.setPadding(dp(16), dp(8), dp(16), dp(10));

        TextView save = new TextView(this);
        save.setTextSize(13);
        save.setGravity(android.view.Gravity.CENTER);
        save.setPadding(dp(18), 0, dp(18), 0);
        save.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(34)));
        save.setOnClickListener(v -> saveWhitelist());
        saveListBtn = save;
        applySaveChip(save, listDirty, "保存白名单");
        row.addView(save);
        return row;
    }

    private View separator() {
        View line = new View(this);
        line.setBackgroundColor(getResources().getColor(R.color.sep));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                Math.max(1, dp(1) / 2));
        lp.leftMargin = dp(16);
        lp.rightMargin = dp(16);
        line.setLayoutParams(lp);
        return line;
    }

    private View buildWhitelistRow(String domain, int index) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), 0, dp(8), 0);
        row.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(56)));

        TextView name = new TextView(this);
        name.setText(domain);
        name.setTextSize(15);
        name.setTextColor(getResources().getColor(R.color.ink));
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.END);
        row.addView(name, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        ImageButton del = new ImageButton(this);
        del.setBackgroundResource(R.drawable.bg_icon_button);
        del.setImageResource(R.drawable.ic_close);
        del.setPadding(dp(9), dp(9), dp(9), dp(9));
        del.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        del.setContentDescription("删除");
        del.setOnClickListener(v -> {
            if (index >= 0 && index < whitelist.size()) {
                whitelist.remove(index);
                markListDirty();
                refreshWhitelist();
            }
        });
        row.addView(del, new LinearLayout.LayoutParams(dp(34), dp(34)));
        return row;
    }

    private View buildAddRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), 0, dp(16), 0);
        row.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(52)));
        row.setOnClickListener(v -> promptAddDomain());

        ImageButton plus = new ImageButton(this);
        plus.setBackground(null);
        plus.setImageResource(R.drawable.ic_plus_row);
        plus.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        plus.setContentDescription("添加域名");
        row.addView(plus, new LinearLayout.LayoutParams(dp(20), dp(20)));

        TextView label = new TextView(this);
        label.setText("添加域名");
        label.setTextSize(14);
        label.setTextColor(getResources().getColor(R.color.sub));
        label.setPadding(dp(10), 0, 0, 0);
        row.addView(label);
        return row;
    }

    private void promptAddDomain() {
        EditText input = SheetDialog.field(this, "", "github.com", false);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        SheetDialog.form(this, "添加白名单域名", input, "添加", () -> {
            String raw = input.getText().toString().trim();
            if (raw.isEmpty()) {
                return;
            }
            String value = raw.toLowerCase();
            if (value.startsWith("http://")) {
                value = value.substring(7);
            } else if (value.startsWith("https://")) {
                value = value.substring(8);
            }
            int slash = value.indexOf('/');
            if (slash >= 0) {
                value = value.substring(0, slash);
            }
            if (value.isEmpty()) {
                toast("域名格式不对");
                return;
            }
            for (String old : whitelist) {
                if (old.equalsIgnoreCase(value)) {
                    toast("已经在名单里了");
                    return;
                }
            }
            whitelist.add(value);
            markListDirty();
            refreshWhitelist();
        });
    }

    @Override
    public void onConfigurationChanged(android.content.res.Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (Theme.mode(this) == Theme.FOLLOW) {
            recreate();
        }
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density);
    }

    private void refresh() {
        if (type < 0 || type >= TYPE_NAMES.length) {
            type = Prefs.PROXY_NONE;
        }
        if (mode < 0 || mode >= Prefs.MODE_NAMES.length) {
            mode = Prefs.MODE_SYSTEM;
        }
        modeValue.setText(Prefs.MODE_NAMES[mode]);
        typeValue.setText(TYPE_NAMES[type].replace(" 代理", ""));
        hostValue.setText(TextUtils.isEmpty(host) ? "未填写" : host);
        portValue.setText(port > 0 ? String.valueOf(port) : "未填写");
        userValue.setText(TextUtils.isEmpty(user) ? "可选" : user);
        passValue.setText(TextUtils.isEmpty(pass) ? "可选" : "••••••");

        whitelistHeader.setVisibility(View.VISIBLE);
        whitelistBox.setVisibility(View.VISIBLE);

        boolean enabled = mode != Prefs.MODE_SYSTEM;
        View[] rows = {hostRow, portRow, userRow, passRow};
        for (View row : rows) {
            row.setEnabled(enabled);
            row.setClickable(enabled);
            row.setAlpha(enabled ? 1f : 0.4f);
        }
    }

    private void pickType() {
        SheetDialog.list(this, "代理类型", TYPE_NAMES, type, which -> {
            type = which;
            if (which == Prefs.PROXY_HTTP && (port == 0 || port == 1080)) {
                port = 8080;
            } else if (which == Prefs.PROXY_SOCKS && (port == 0 || port == 8080)) {
                port = 1080;
            }
            markConnDirty();
            refresh();
        });
    }

    private interface OnText {
        void onText(String value);
    }

    private void editText(String title, String initial, boolean numeric, OnText listener) {
        EditText input = SheetDialog.field(this, initial, "", false);
        if (numeric) {
            input.setInputType(InputType.TYPE_CLASS_NUMBER);
            input.setSelection(input.getText().length());
        } else if (title.contains("密码")) {
            input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        }
        SheetDialog.form(this, title, input, "确定",
                () -> listener.onText(input.getText().toString().trim()));
    }

    private boolean checkConnection() {
        if (mode != Prefs.MODE_SYSTEM && type == Prefs.PROXY_NONE) {
            toast("请选择代理协议：HTTP 或 SOCKS5");
            return false;
        }
        if (mode != Prefs.MODE_SYSTEM) {
            if (TextUtils.isEmpty(host)) {
                toast("请填写代理主机地址");
                return false;
            }
            if (port < 1 || port > 65535) {
                toast("请填写有效端口");
                return false;
            }
        }
        return true;
    }

    /** 只保存连接方式：模式、协议、主机、端口、账号密码。 */
    private void saveConnection() {
        if (!checkConnection()) {
            return;
        }
        Prefs.save(this, Prefs.searchIndex(this), Prefs.searchTemplate(this),
                type, host, port, user, pass);
        Prefs.setProxyMode(this, mode);
        Prefs.setConnSaved(this, true);
        hasSnapConn = true;
        snapMode = mode;
        snapType = type;
        snapHost = host;
        snapPort = port;
        snapUser = user;
        snapPass = pass;
        setResult(RESULT_OK);
        connDirty = false;
        updateSaveButtons();
        if (mode == Prefs.MODE_SYSTEM) {
            toast("连接设置已保存：系统网络，返回浏览器后生效");
        } else if (mode == Prefs.MODE_WHITELIST) {
            toast("连接设置已保存：白名单代理，返回浏览器后生效");
        } else {
            toast("连接设置已保存：全局代理，返回浏览器后生效");
        }
    }

    /** 只保存白名单列表。 */
    private void saveWhitelist() {
        if (mode == Prefs.MODE_WHITELIST) {
            if (!checkConnection()) {
                return;
            }
            Prefs.save(this, Prefs.searchIndex(this), Prefs.searchTemplate(this),
                    type, host, port, user, pass);
            Prefs.setProxyMode(this, mode);
        }
        Prefs.setProxyWhitelist(this, whitelist);
        Prefs.setWhitelistSaved(this, true);
        hasSnapList = true;
        snapWhitelist = new java.util.ArrayList<>(whitelist);
        setResult(RESULT_OK);
        listDirty = false;
        updateSaveButtons();
        String count = whitelist.isEmpty() ? "为空" : whitelist.size() + " 个域名";
        if (mode == Prefs.MODE_WHITELIST) {
            toast("白名单已保存（" + count + "）");
        } else {
            toast("白名单已保存（" + count + "），切到白名单模式后生效");
        }
    }

    // ==================== 自检 ====================

    private void testProxy() {
        if (mode == Prefs.MODE_SYSTEM) {
            toast("当前是系统网络，不走代理");
            return;
        }
        if (TextUtils.isEmpty(host) || port <= 0) {
            toast("请先填写主机和端口");
            return;
        }
        final String fHost = host;
        final int fPort = port;
        final int fType = type;
        final String fUser = user;
        final String fPass = pass;

        resultView.setVisibility(View.VISIBLE);
        resultView.setText("正在检查…");

        new Thread(() -> {
            StringBuilder sb = new StringBuilder();
            boolean tcpOk = false;
            try {
                Socket probe = new Socket();
                probe.connect(new InetSocketAddress(fHost, fPort), 6000);
                probe.close();
                tcpOk = true;
                sb.append("① TCP 连接　成功\n");
            } catch (Exception e) {
                sb.append("① TCP 连接　失败 · ").append(describe(e)).append("\n");
            }

            if (tcpOk) {
                if (fType == Prefs.PROXY_SOCKS) {
                    sb.append("② SOCKS5 握手　").append(socksHandshake(fHost, fPort, fUser, fPass)).append("\n");
                } else {
                    String auth = "";
                    if (!fUser.isEmpty()) {
                        auth = "Proxy-Authorization: Basic " + android.util.Base64.encodeToString(
                                (fUser + ":" + fPass).getBytes(), android.util.Base64.NO_WRAP) + "\r\n";
                    }
                    sb.append("② HTTP 转发　").append(explainHttp(rawProbe(fHost, fPort,
                            "GET http://www.baidu.com/ HTTP/1.1\r\nHost: www.baidu.com\r\n"
                                    + auth + "User-Agent: SimpleBrowser\r\nConnection: close\r\n\r\n"))).append("\n");
                    sb.append("③ CONNECT 443　").append(explainConnect(rawProbe(fHost, fPort,
                            "CONNECT www.baidu.com:443 HTTP/1.1\r\nHost: www.baidu.com:443\r\n"
                                    + auth + "\r\n"))).append("\n");
                }
            } else {
                sb.append("端口没连上，后续检测已跳过。请确认地址、端口和网络可达。");
            }

            final String message = sb.toString().trim();
            runOnUiThread(() -> resultView.setText(message));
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

            byte[] greeting = user.isEmpty() ? new byte[]{5, 1, 0} : new byte[]{5, 2, 0, 2};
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
                    return "服务器要求账号密码，请填写后重试";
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
                return "认证失败（账号或密码错误，码 " + status + "）";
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
                return line + "（转发正常）";
            }
            if (line.contains(" 403")) {
                return line + "（被拒绝：出口 IP 不在白名单）";
            }
            if (line.contains(" 407")) {
                return line + "（需要账号密码）";
            }
            return line;
        }
        return line;
    }

    private String explainConnect(String line) {
        if (line.startsWith("HTTP/")) {
            if (line.contains(" 200")) {
                return line + "（HTTPS 可走）";
            }
            if (line.contains(" 403")) {
                return line + "（隧道被拒：ACL 或禁用 CONNECT）";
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
