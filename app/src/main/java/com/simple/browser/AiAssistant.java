package com.simple.browser;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;

/** 浏览器内的豆包 AI 面板：能读当前网页，也能替你执行打开、搜索、刷新、返回、复制。 */
public class AiAssistant {

    public interface PageReader {
        void onPage(String title, String url, String body);
    }

    public interface Host {
        String pageTitle();

        String pageUrl();

        void readPage(PageReader reader);
        void open(String url);
        void reload();
        void back();
        void action(String name);
        int dp(int value);
    }

    private static final String ENDPOINT =
            "https://ark.cn-beijing.volces.com/api/v3/chat/completions";

    private static final String SYSTEM =
            "你是内置在一个 Android 手机浏览器里的助手。这个浏览器叫「简洁浏览器」，用户正在看某个网页。"
            + "它的功能有：代理服务器（三种模式：系统网络、全局代理、白名单代理；白名单里的域名走代理，其余直连）、"
            + "位置模拟、多标签与无痕标签、广告拦截、深色模式（跟随系统/浅色/深色）、下载管理、收藏夹、浏览历史、"
            + "网页翻译、浏览器标识切换、主页快捷方式。"
            + "当用户问这些功能怎么用，直接告诉他路径（例如：右上角 ··· → 代理模式；设置 → 位置&代理 → 代理服务器）。"
            + "你只能输出一个 JSON 对象（不要 markdown 代码块），格式："
            + "{\"reply\":\"给用户看的中文回答\",\"actions\":[]}。"
            + "actions 可用类型："
            + "{\"type\":\"open\",\"url\":\"完整网址\"}、{\"type\":\"search\",\"query\":\"关键词\"}、"
            + "{\"type\":\"reload\"}、{\"type\":\"back\"}、{\"type\":\"copy\",\"text\":\"要复制的内容\"}、"
            + "{\"type\":\"whitelist_add\",\"domain\":\"域名\"}、{\"type\":\"whitelist_remove\",\"domain\":\"域名\"}、"
            + "{\"type\":\"proxy_mode\",\"mode\":\"system|global|whitelist\"}。"
            + "用户说“把这个域名加到白名单/代理白名单”时，domain 用当前页面网址的域名（不要带 https:// 或路径）；"
            + "用户只说“这个域名”就默认当前页面的域名。"
            + "不需要动作就给空数组。回答要短，直接说结论，不超过 200 字。";

    private final Activity activity;
    private final Host host;
    private final Handler ui = new Handler(Looper.getMainLooper());

    private FrameLayout overlay;
    private LinearLayout panel;
    private int imeBottom = -1;
    private LinearLayout messages;
    private ScrollView scroller;
    private EditText input;
    private TextView typing;
    private String lastPageUrl = "";

    public AiAssistant(Activity activity, Host host) {
        this.activity = activity;
        this.host = host;
    }

    public boolean isShowing() {
        return overlay != null && overlay.getParent() != null;
    }

    public void dismiss() {
        if (overlay != null && overlay.getParent() instanceof ViewGroup) {
            ((ViewGroup) overlay.getParent()).removeView(overlay);
        }
        hideKeyboard();
    }

    /** 打开面板，prefill 非空时直接填入输入框并发送。 */
    public void show(String prefill) {
        if (isShowing()) {
            if (prefill != null && !prefill.trim().isEmpty()) {
                send(prefill.trim());
            }
            return;
        }
        lastPageUrl = host.pageUrl();
        buildUi();
        if (prefill != null && !prefill.trim().isEmpty()) {
            send(prefill.trim());
        }
    }

    private void buildUi() {
        int card = activity.getResources().getColor(R.color.card_bg);
        int ink = activity.getResources().getColor(R.color.ink);
        int sub = activity.getResources().getColor(R.color.sub);
        int field = activity.getResources().getColor(R.color.field);

        FrameLayout root = activity.findViewById(android.R.id.content);

        overlay = new FrameLayout(activity);
        overlay.setBackgroundColor(0x99000000);
        overlay.setOnClickListener(v -> dismiss());

        panel = new LinearLayout(activity);
        panel.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(card);
        bg.setCornerRadii(new float[]{
                host.dp(22), host.dp(22), host.dp(22), host.dp(22), 0, 0, 0, 0});
        panel.setBackground(bg);
        panel.setOnClickListener(v -> { });
        int h = root.getHeight();
        if (h <= 0) {
            h = activity.getResources().getDisplayMetrics().heightPixels;
        }
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, (int) (h * 0.76f));
        lp.gravity = Gravity.BOTTOM;
        overlay.addView(panel, lp);
        // 直接用窗口 insets 里的键盘高度把面板顶到键盘上面，不依赖窗口是否被 resize。
        overlay.setOnApplyWindowInsetsListener((v, insets) -> {
            int ime = 0;
            try {
                if (android.os.Build.VERSION.SDK_INT >= 30) {
                    ime = insets.getInsets(android.view.WindowInsets.Type.ime()).bottom;
                } else {
                    ime = insets.getSystemWindowInsetBottom();
                    if (ime < host.dp(120)) {
                        ime = 0;
                    }
                }
            } catch (Throwable ignored) {
                ime = 0;
            }
            applyKeyboardInset(ime);
            return insets;
        });
        overlay.requestApplyInsets();

        // 标题
        LinearLayout bar = new LinearLayout(activity);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(host.dp(18), host.dp(14), host.dp(12), host.dp(6));
        TextView title = new TextView(activity);
        title.setText("豆包 AI");
        title.setTextSize(16);
        title.setTextColor(ink);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        bar.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView clear = new TextView(activity);
        clear.setText("清空");
        clear.setTextSize(12);
        clear.setTextColor(sub);
        clear.setPadding(host.dp(8), host.dp(4), host.dp(8), host.dp(4));
        clear.setOnClickListener(v -> confirmClear());
        bar.addView(clear);

        TextView diag = new TextView(activity);
        diag.setText("诊断");
        diag.setTextSize(12);
        diag.setTextColor(sub);
        diag.setPadding(host.dp(8), host.dp(4), host.dp(8), host.dp(4));
        diag.setOnClickListener(v -> diagnose());
        bar.addView(diag);

        TextView close = new TextView(activity);
        close.setText("×");
        close.setTextSize(20);
        close.setTextColor(sub);
        close.setPadding(host.dp(10), 0, host.dp(10), 0);
        close.setOnClickListener(v -> dismiss());
        bar.addView(close);
        panel.addView(bar);

        TextView hint = new TextView(activity);
        hint.setText("可读取当前网页，也能替你打开网址、搜索、刷新、返回");
        hint.setTextSize(11);
        hint.setTextColor(sub);
        hint.setPadding(host.dp(18), 0, host.dp(18), host.dp(8));
        panel.addView(hint);

        scroller = new ScrollView(activity);
        scroller.setFillViewport(false);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        panel.addView(scroller, slp);
        messages = new LinearLayout(activity);
        messages.setOrientation(LinearLayout.VERTICAL);
        messages.setPadding(host.dp(14), host.dp(6), host.dp(14), host.dp(6));
        scroller.addView(messages);

        // 输入行
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.BOTTOM);
        row.setPadding(host.dp(12), host.dp(8), host.dp(12), host.dp(12));
        input = new EditText(activity);
        input.setHint("问问豆包，或让它打开某个网站");
        input.setTextSize(14);
        input.setTextColor(ink);
        input.setHintTextColor(sub);
        input.setBackground(null);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        input.setMaxLines(4);
        input.setPadding(host.dp(14), host.dp(10), host.dp(14), host.dp(10));
        GradientDrawable inputBg = new GradientDrawable();
        inputBg.setColor(field);
        inputBg.setCornerRadius(host.dp(18));
        input.setBackground(inputBg);
        row.addView(input, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView send = new TextView(activity);
        send.setText("发送");
        send.setTextSize(13);
        send.setTextColor(Color.WHITE);
        send.setGravity(Gravity.CENTER);
        GradientDrawable sendBg = new GradientDrawable();
        sendBg.setColor(0xFF4E6EF2);
        sendBg.setCornerRadius(host.dp(18));
        send.setBackground(sendBg);
        send.setPadding(host.dp(16), host.dp(9), host.dp(16), host.dp(9));
        LinearLayout.LayoutParams sendLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sendLp.leftMargin = host.dp(8);
        row.addView(send, sendLp);
        send.setOnClickListener(v -> {
            String q = input.getText().toString().trim();
            if (q.isEmpty()) {
                return;
            }
            input.setText("");
            send(q);
        });
        panel.addView(row);

        root.addView(overlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        restoreLog();
        input.requestFocus();
        ui.postDelayed(this::showKeyboard, 150);
    }

    /** 键盘高度变化时把面板底边抬到键盘上方，并同步压缩面板高度。 */
    private void applyKeyboardInset(int ime) {
        if (panel == null) {
            return;
        }
        int real = Math.max(0, ime);
        if (real == imeBottom) {
            return;
        }
        imeBottom = real;
        int full = overlay == null ? 0 : overlay.getHeight();
        if (full <= 0) {
            full = activity.getResources().getDisplayMetrics().heightPixels;
        }
        int avail = full - real;
        if (avail < host.dp(240)) {
            avail = full;
        }
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) panel.getLayoutParams();
        if (lp == null) {
            return;
        }
        lp.bottomMargin = real;
        lp.height = (int) (avail * 0.76f);
        panel.setLayoutParams(lp);
        scrollToBottom();
    }

    private void scrollToBottom() {
        if (scroller == null) {
            return;
        }
        scroller.post(() -> scroller.fullScroll(View.FOCUS_DOWN));
    }

    private void send(final String question) {
        String key = Prefs.aiKey(activity);
        if (key == null || key.trim().isEmpty()) {
            addBubble("还没有配置豆包 API Key，去设置里填上就能用了。", false);
            return;
        }
        final String cleanKey = key.replaceAll("[\\r\\n\\s]", "");
        if (cleanKey.matches("\\d+")) {
            addBubble("当前 Key 是一串纯数字，应该是被旧版本截断了。请去设置 → AI 助手 → 豆包 API Key，"
                    + "清空后重新粘贴完整 Key。", false);
            return;
        }

        addBubble(question, true);

        // 本 App 自带的功能（深色模式、无痕、代理、下载……）既不是网址也不该去搜，先本地执行。
        String action = localAction(question);
        if (action != null) {
            addBubble(actionReply(action), false);
            host.action(action);
            return;
        }

        // 打开、访问、搜索这类指令不需要读网页，也不值得等模型，直接做。
        String quickUrl = quickUrl(question);
        if (quickUrl != null) {
            addBubble("好的，这就去。", false);
            host.open(quickUrl);
            return;
        }

        final TextView pending = addBubble("思考中…", false, false);
        final String title = host.pageTitle();
        final String url = host.pageUrl();
        final boolean wantBody = needsBody(question);
        final boolean[] started = {false};

        Runnable start = () -> {
            if (started[0]) {
                return;
            }
            started[0] = true;
            String ctx = "当前页面标题：" + safe(title) + "\n当前页面网址：" + safe(url);
            request(cleanKey, Prefs.aiModel(activity), ctx, question, pending);
        };

        Runnable startWithBody = () -> {
            if (started[0]) {
                return;
            }
            started[0] = true;
            host.readPage((t, u, body) -> {
                String clean = body == null ? "" : body.replaceAll("[\t ]+", " ")
                        .replaceAll("\n{3,}", "\n\n");
                if (clean.length() > 6000) {
                    clean = clean.substring(0, 6000);
                }
                String ctx = "当前页面标题：" + safe(t) + "\n当前页面网址：" + safe(u)
                        + "\n当前页面正文（可能被截断）：\n" + clean;
                request(cleanKey, Prefs.aiModel(activity), ctx, question, pending);
            });
        };

        if (wantBody) {
            startWithBody.run();
            // 网页长时间不给正文时，退回只用标题和网址，避免一直卡住。
            ui.postDelayed(() -> {
                if (!started[0]) {
                    String ctx = "当前页面标题：" + safe(title) + "\n当前页面网址：" + safe(url);
                    started[0] = true;
                    request(cleanKey, Prefs.aiModel(activity), ctx, question, pending);
                }
            }, 2500);
        } else {
            start.run();
        }
    }

    /** 只有问“这篇网页讲了什么”这类问题时才需要抓正文。 */
    private boolean needsBody(String q) {
        if (q == null) {
            return false;
        }
        String[] keys = {"总结", "概括", "这篇文章", "这页", "这个页面", "正文", "内容",
                "讲了什么", "说了什么", "解释一下这", "翻译这", "提炼"};
        for (String k : keys) {
            if (q.contains(k)) {
                return true;
            }
        }
        return false;
    }

    /** 识别「打开深色模式/开无痕/去设置」这类 App 功能指令，返回动作名；普通网址返回 null。 */
    private String localAction(String q) {
        if (q == null) {
            return null;
        }
        String t = q.trim();
        // 明确说“搜索”的绝不当作功能指令，避免“搜索深色模式”被误执行成切主题。
        String[] searchHeads = {"帮我搜索", "帮我搜", "搜索", "搜一下", "搜"};
        for (String h : searchHeads) {
            if (t.startsWith(h)) {
                return null;
            }
        }
        String rest = t;
        String[] heads = {"帮我打开", "帮我开启", "帮我切换", "帮我设置", "请打开", "请开启",
                "请切换", "打开一下", "打开", "开启", "切换到", "切换", "设置一下", "设置",
                "进入", "回到"};
        for (String h : heads) {
            if (t.startsWith(h)) {
                rest = t.substring(h.length()).trim();
                break;
            }
        }
        rest = rest.replace("模式", "").replace("主题", "").replace("一下", "")
                .replace("功能", "").replace("页面", "").trim();
        if (rest.isEmpty()) {
            return null;
        }
        if (containsAny(rest, "深色", "夜间", "暗色", "黑暗", "dark")) {
            return "dark";
        }
        if (containsAny(rest, "浅色", "日间", "白天", "亮色", "light")) {
            return "light";
        }
        if (containsAny(rest, "跟随系统", "自动")) {
            return "system";
        }
        if (containsAny(rest, "无痕", "隐私")) {
            return "incognito";
        }
        if (containsAny(rest, "代理", "proxy")) {
            return "proxy";
        }
        if (containsAny(rest, "位置模拟", "定位", "位置", "gps")) {
            return "location";
        }
        if (containsAny(rest, "下载")) {
            return "downloads";
        }
        if (containsAny(rest, "历史")) {
            return "history";
        }
        if (containsAny(rest, "收藏", "书签")) {
            return "bookmarks";
        }
        if (containsAny(rest, "设置", "偏好")) {
            return "settings";
        }
        if (containsAny(rest, "主页", "首页")) {
            return "home";
        }
        if (containsAny(rest, "标签")) {
            return "tabs";
        }
        if (containsAny(rest, "刷新", "重新加载")) {
            return "reload";
        }
        if (containsAny(rest, "返回", "后退")) {
            return "back";
        }
        return null;
    }

    private boolean containsAny(String text, String... words) {
        String lower = text.toLowerCase();
        for (String w : words) {
            if (lower.contains(w.toLowerCase())) {
                return true;
            }
        }
        return false;
    }

    private String actionReply(String action) {
        switch (action) {
            case "dark":
                return Theme.mode(activity) == Theme.DARK ? "现在已经是深色模式了。"
                        : "已切到深色模式，界面马上变暗。";
            case "light":
                return Theme.mode(activity) == Theme.LIGHT ? "现在已经是浅色模式了。"
                        : "已切到浅色模式，界面马上变亮。";
            case "system":
                return "已改为跟随系统的深浅色。";
            case "incognito":
                return "已新建一个无痕标签，这个标签不留历史和 Cookie。";
            case "proxy":
                return "已打开代理设置。";
            case "location":
                return "已打开位置模拟。";
            case "downloads":
                return "已打开下载管理。";
            case "history":
                return "已打开历史记录。";
            case "bookmarks":
                return "已打开收藏夹。";
            case "settings":
                return "已打开设置。";
            case "home":
                return "已回到主页。";
            case "tabs":
                return "已打开标签页列表。";
            case "reload":
                return "已刷新当前页面。";
            case "back":
                return "已返回上一页。";
            default:
                return "好的。";
        }
    }

    /** “打开/访问/去/搜索 + 关键词”可直接执行，返回目标网址。 */
    private String quickUrl(String q) {
        if (q == null) {
            return null;
        }
        String t = q.trim();
        String rest = null;
        String[] openHeads = {"帮我打开", "帮我访问", "请打开", "打开一下", "打开", "访问", "去"};
        for (String h : openHeads) {
            if (t.startsWith(h)) {
                rest = t.substring(h.length()).trim();
                break;
            }
        }
        if (rest == null) {
            String[] searchHeads = {"帮我搜索", "帮我搜一下", "帮我搜", "搜索一下", "搜索", "搜一下", "搜"};
            for (String h : searchHeads) {
                if (t.startsWith(h)) {
                    String kw = t.substring(h.length()).trim();
                    return kw.isEmpty() ? null : searchUrl(kw);
                }
            }
            return null;
        }
        if (rest.isEmpty()) {
            return null;
        }
        String clean = rest.replace("官网", "").replace("网页", "").replace("网站", "").trim();
        if (t.contains("http://") || t.contains("https://")) {
            int from = rest.startsWith("www.") ? 0 : rest.indexOf("http");
            String u = from >= 0 ? rest.substring(from) : rest;
            return u.startsWith("http") ? u : "https://" + u;
        }
        String known = knownSite(clean);
        if (known != null) {
            return known;
        }
        if (looksLikeDomain(clean)) {
            return "https://" + clean;
        }
        return searchUrl(rest);
    }

    private String knownSite(String kw) {
        if (kw == null) {
            return null;
        }
        String k = kw.toLowerCase();
        if (k.contains("steam")) {
            return "https://store.steampowered.com/";
        }
        if (k.contains("github")) {
            return "https://github.com/";
        }
        if (k.contains("youtube")) {
            return "https://www.youtube.com/";
        }
        if (k.contains("b站") || k.contains("哔哩") || k.contains("bilibili")) {
            return "https://www.bilibili.com/";
        }
        if (k.contains("淘宝")) {
            return "https://www.taobao.com/";
        }
        if (k.contains("京东")) {
            return "https://www.jd.com/";
        }
        if (k.contains("知乎")) {
            return "https://www.zhihu.com/";
        }
        if (k.contains("微博")) {
            return "https://weibo.com/";
        }
        if (k.contains("百度")) {
            return "https://www.baidu.com/";
        }
        if (k.contains("豆包")) {
            return "https://www.doubao.com/chat/";
        }
        return null;
    }

    private boolean looksLikeDomain(String s) {
        if (s == null || s.isEmpty() || s.contains(" ")) {
            return false;
        }
        return s.matches("(?i)^[a-z0-9-]+(\\.[a-z0-9-]+)+(/.*)?$") && s.contains(".");
    }

    private String searchUrl(String kw) {
        try {
            return "https://www.bing.com/search?q=" + URLEncoder.encode(kw, "UTF-8");
        } catch (Exception e) {
            return "https://www.bing.com/search?q=" + kw;
        }
    }

    private void request(final String key, final String model, final String context,
                         final String question, final TextView pending) {
        final String body = buildBody(model, context, question);
        final boolean[] finished = {false};
        ui.postDelayed(() -> {
            if (finished[0]) {
                return;
            }
            finished[0] = true;
            removePending(pending);
            addBubble("请求 90 秒没有完成，已中止。", false);
        }, 90000);
        new Thread(() -> {
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection) new URL(ENDPOINT).openConnection();
                conn.setRequestMethod("POST");
                conn.setConnectTimeout(15000);
                conn.setReadTimeout(45000);
                conn.setDoOutput(true);
                byte[] data = body.getBytes("UTF-8");
                conn.setFixedLengthStreamingMode(data.length);
                conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                conn.setRequestProperty("Accept", "text/event-stream");
                conn.setRequestProperty("Authorization", "Bearer " + key);
                OutputStream os = conn.getOutputStream();
                os.write(data);
                os.flush();
                os.close();
                int code = conn.getResponseCode();
                if (code < 200 || code >= 300) {
                    String raw = readAll(conn.getErrorStream());
                    final String err = raw.contains("ModelNotOpen")
                            ? "模型 " + model + " 在你的账号里还没开通。去火山方舟控制台 → 模型广场，"
                            + "把这个模型开通，或者点右上角「诊断」看哪些模型已可用。"
                            : "接口返回 " + code + "：" + clip(raw, 300);
                    ui.post(() -> {
                        if (finished[0]) {
                            return;
                        }
                        finished[0] = true;
                        removePending(pending);
                        addBubble(err, false);
                    });
                    return;
                }
                BufferedReader br = new BufferedReader(
                        new InputStreamReader(conn.getInputStream(), "UTF-8"));
                final StringBuilder acc = new StringBuilder();
                String line;
                while ((line = br.readLine()) != null) {
                    String piece = null;
                    if (line.startsWith("data:")) {
                        String d = line.substring(5).trim();
                        if ("[DONE]".equals(d)) {
                            break;
                        }
                        piece = contentOf(d);
                    } else if (line.trim().startsWith("{")) {
                        piece = contentOf(line.trim());
                    }
                    if (piece != null && !piece.isEmpty()) {
                        final String p = piece;
                        ui.post(() -> {
                            acc.append(p);
                            if (pending != null && pending.getParent() != null) {
                                pending.setText(acc.toString());
                            }
                        });
                    }
                }
                br.close();
                final String full = acc.toString();
                ui.post(() -> {
                    if (finished[0]) {
                        return;
                    }
                    finished[0] = true;
                    removePending(pending);
                    if (full.isEmpty()) {
                        addBubble("模型没有返回文本。", false);
                    } else {
                        render(full);
                    }
                });
            } catch (Exception e) {
                final String err = e.getClass().getSimpleName() + "：" + e.getMessage();
                ui.post(() -> {
                    if (finished[0]) {
                        return;
                    }
                    finished[0] = true;
                    removePending(pending);
                    addBubble("出错了：" + err, false);
                });
            } finally {
                if (conn != null) {
                    conn.disconnect();
                }
            }
        }).start();
    }

    private void removePending(TextView pending) {
        if (pending != null && pending.getParent() instanceof ViewGroup) {
            ((ViewGroup) pending.getParent()).removeView(pending);
        }
    }

    private String readAll(java.io.InputStream in) {
        if (in == null) {
            return "";
        }
        try {
            BufferedReader br = new BufferedReader(new InputStreamReader(in, "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line);
            }
            br.close();
            return sb.toString();
        } catch (Throwable e) {
            return "";
        }
    }

    private String clip(String text, int max) {
        if (text == null) {
            return "";
        }
        return text.length() > max ? text.substring(0, max) : text;
    }

    /** 从流式分片或完整响应里取文本。 */
    private String contentOf(String json) {
        try {
            JSONObject o = new JSONObject(json);
            JSONArray choices = o.optJSONArray("choices");
            if (choices == null || choices.length() == 0) {
                return "";
            }
            JSONObject choice = choices.getJSONObject(0);
            JSONObject delta = choice.optJSONObject("delta");
            if (delta != null && delta.has("content")) {
                return delta.optString("content", "");
            }
            JSONObject message = choice.optJSONObject("message");
            if (message != null) {
                return message.optString("content", "");
            }
            return "";
        } catch (Throwable e) {
            return "";
        }
    }

    private String buildBody(String model, String context, String question) {
        try {
            JSONArray msgs = new JSONArray();
            msgs.put(new JSONObject().put("role", "system").put("content", SYSTEM));
            msgs.put(new JSONObject().put("role", "user")
                    .put("content", context + "\n\n用户问题：" + question));
            JSONObject body = new JSONObject();
            body.put("model", model);
            body.put("messages", msgs);
            body.put("temperature", 0.2);
            body.put("max_tokens", 600);
            body.put("stream", true);
            body.put("thinking", new JSONObject().put("type", "disabled"));
            return body.toString();
        } catch (Exception e) {
            return "{}";
        }
    }

    /** 解析模型返回：要么是 JSON 协议，要么是纯文本。 */
    private void render(String content) {
        String text = content == null ? "" : content.trim();
        if (text.startsWith("```")) {
            int first = text.indexOf('\n');
            int last = text.lastIndexOf("```");
            if (first > 0 && last > first) {
                text = text.substring(first + 1, last).trim();
            }
        }
        String reply = text;
        JSONArray actions = null;
        if (text.startsWith("{")) {
            try {
                JSONObject obj = new JSONObject(text);
                reply = obj.optString("reply", text);
                actions = obj.optJSONArray("actions");
            } catch (Exception ignored) {
                // 不是标准协议，整段当回答
            }
        }
        addBubble(reply, false);
        if (actions == null) {
            return;
        }
        for (int i = 0; i < actions.length(); i++) {
            JSONObject act = actions.optJSONObject(i);
            if (act == null) {
                continue;
            }
            String type = act.optString("type", "");
            if ("open".equals(type)) {
                String url = act.optString("url", "");
                if (!url.isEmpty()) {
                    addBubble("→ 打开 " + url, false, false);
                    host.open(url);
                }
            } else if ("search".equals(type)) {
                String q = act.optString("query", "");
                if (!q.isEmpty()) {
                    addBubble("→ 搜索 " + q, false, false);
                    try {
                        host.open("https://www.bing.com/search?q="
                                + URLEncoder.encode(q, "UTF-8"));
                    } catch (Exception ignored) {
                    }
                }
            } else if ("reload".equals(type)) {
                addBubble("→ 刷新当前页", false, false);
                host.reload();
            } else if ("back".equals(type)) {
                addBubble("→ 返回上一页", false, false);
                host.back();
            } else if ("whitelist_add".equals(type)) {
                addDomainToWhitelist(act.optString("domain", ""));
            } else if ("whitelist_remove".equals(type)) {
                removeDomainFromWhitelist(act.optString("domain", ""));
            } else if ("proxy_mode".equals(type)) {
                String m = act.optString("mode", "");
                if ("system".equals(m)) {
                    Prefs.setProxyMode(activity, Prefs.MODE_SYSTEM);
                    addBubble("→ 已切到系统网络", false, false);
                } else if ("whitelist".equals(m)) {
                    Prefs.setProxyMode(activity, Prefs.MODE_WHITELIST);
                    addBubble("→ 已切到白名单代理", false, false);
                } else if ("global".equals(m)) {
                    Prefs.setProxyMode(activity, Prefs.MODE_GLOBAL);
                    addBubble("→ 已切到全局代理", false, false);
                }
            } else if ("copy".equals(type)) {
                String copyText = act.optString("text", "");
                if (!copyText.isEmpty()) {
                    copyText(copyText);
                    addBubble("→ 已复制到剪贴板", false, false);
                }
            }
        }
    }

    private TextView addBubble(String text, boolean mine) {
        return addBubble(text, mine, true);
    }

    private TextView addBubble(String text, boolean mine, boolean persist) {
        TextView bubble = new TextView(activity);
        bubble.setText(text);
        bubble.setTextSize(13.5f);
        bubble.setTextColor(mine ? Color.WHITE : activity.getResources().getColor(R.color.ink));
        bubble.setPadding(host.dp(13), host.dp(9), host.dp(13), host.dp(9));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(host.dp(14));
        bg.setColor(mine ? 0xFF4E6EF2 : activity.getResources().getColor(R.color.field));
        bubble.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = mine ? Gravity.END : Gravity.START;
        lp.topMargin = host.dp(6);
        int max = activity.getResources().getDisplayMetrics().widthPixels
                - host.dp(96);
        bubble.setMaxWidth(max);
        messages.addView(bubble, lp);
        if (persist) {
            saveLog(text, mine);
        }
        scroller.post(() -> scroller.fullScroll(View.FOCUS_DOWN));
        return bubble;
    }


    private static final String WELCOME = "我已读取当前网页，可以帮你解释、总结，或者替你打开和搜索。";

    private java.io.File logFile() {
        return new java.io.File(activity.getFilesDir(), "ai_chat.json");
    }

    /** 读取对话记录：优先用文件（同步落盘更可靠），旧版本留在 SharedPreferences 里的做迁移。 */
    private JSONArray loadLog() {
        try {
            java.io.File f = logFile();
            if (f.exists()) {
                BufferedReader br = new BufferedReader(new InputStreamReader(
                        new java.io.FileInputStream(f), "UTF-8"));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = br.readLine()) != null) {
                    sb.append(line);
                }
                br.close();
                String raw = sb.toString().trim();
                if (!raw.isEmpty()) {
                    return new JSONArray(raw);
                }
            }
        } catch (Throwable ignored) {
            // 文件坏了就走旧存储
        }
        try {
            String raw = Prefs.aiChatLog(activity);
            if (raw != null && !raw.trim().isEmpty()) {
                return new JSONArray(raw);
            }
        } catch (Throwable ignored) {
            // 旧数据损坏当作空
        }
        return new JSONArray();
    }

    /** 文件与 SharedPreferences 双写，任一路丢都能恢复。 */
    private void storeLog(JSONArray array) {
        try {
            java.io.FileOutputStream out = new java.io.FileOutputStream(logFile(), false);
            out.write(array.toString().getBytes("UTF-8"));
            out.flush();
            out.close();
        } catch (Throwable ignored) {
            // 写文件失败还有 Prefs
        }
        try {
            Prefs.setAiChatLog(activity, array.toString());
        } catch (Throwable ignored) {
            // 双写失败不影响本次会话
        }
    }

    private void saveLog(String text, boolean mine) {
        try {
            JSONArray array = loadLog();
            array.put(new JSONObject().put("r", mine ? "u" : "a").put("t", text));
            if (array.length() > 60) {
                JSONArray trimmed = new JSONArray();
                for (int i = array.length() - 60; i < array.length(); i++) {
                    trimmed.put(array.get(i));
                }
                array = trimmed;
            }
            storeLog(array);
        } catch (Throwable ignored) {
            // 单条保存失败不打断对话
        }
    }

    private void restoreLog() {
        if (messages == null) {
            return;
        }
        messages.removeAllViews();
        JSONArray array = loadLog();
        for (int i = 0; i < array.length(); i++) {
            JSONObject o = array.optJSONObject(i);
            if (o == null) {
                continue;
            }
            String text = o.optString("t", "");
            if (text.startsWith("我已读取当前网页")) {
                continue;
            }
            addBubble(text, "u".equals(o.optString("r", "a")), false);
        }
        if (messages.getChildCount() == 0) {
            addBubble(WELCOME, false, false);
        }
        scrollToBottom();
    }

    private void confirmClear() {
        new android.app.AlertDialog.Builder(activity)
                .setTitle("清空对话")
                .setMessage("会删掉面板里保存的全部聊天记录，清空后无法恢复。")
                .setNegativeButton("取消", null)
                .setPositiveButton("清空", (d, w) -> {
                    clearLog();
                    if (messages != null) {
                        messages.removeAllViews();
                    }
                    addBubble(WELCOME, false, false);
                    scrollToBottom();
                    Toast.makeText(activity, "对话记录已清空", Toast.LENGTH_SHORT).show();
                })
                .show();
    }

    private void clearLog() {
        try {
            java.io.FileOutputStream out = new java.io.FileOutputStream(logFile(), false);
            out.write(new byte[0]);
            out.flush();
            out.close();
        } catch (Throwable ignored) {
            // 文件删不掉就至少清掉 Prefs
        }
        try {
            Prefs.setAiChatLog(activity, "");
        } catch (Throwable ignored) {
            // 忽略
        }
    }

    private void addDomainToWhitelist(String domain) {
        String d = normalizeDomain(domain);
        if (d.isEmpty()) {
            d = normalizeDomain(lastPageUrl);
        }
        if (d.isEmpty()) {
            addBubble("没拿到域名，麻烦说一下要加哪个域名。", false);
            return;
        }
        java.util.List<String> list = Prefs.proxyWhitelist(activity);
        for (String item : list) {
            if (item.equalsIgnoreCase(d)) {
                addBubble("白名单里已经有 " + d + " 了。", false);
                return;
            }
        }
        list.add(d);
        Prefs.setProxyWhitelist(activity, list);
        Prefs.setWhitelistSaved(activity, true);
        Prefs.setProxyMode(activity, Prefs.MODE_WHITELIST);
        addBubble("已把 " + d + " 加入代理白名单，并切到白名单模式。刷新页面后生效。", false);
    }

    private void removeDomainFromWhitelist(String domain) {
        String d = normalizeDomain(domain);
        if (d.isEmpty()) {
            d = normalizeDomain(lastPageUrl);
        }
        java.util.List<String> list = Prefs.proxyWhitelist(activity);
        boolean removed = false;
        java.util.Iterator<String> it = list.iterator();
        while (it.hasNext()) {
            String item = it.next();
            if (item.equalsIgnoreCase(d)) {
                it.remove();
                removed = true;
            }
        }
        if (!removed) {
            addBubble("白名单里没有 " + d + "。", false);
            return;
        }
        Prefs.setProxyWhitelist(activity, list);
        Prefs.setWhitelistSaved(activity, true);
        addBubble("已把 " + d + " 从白名单移除。", false);
    }

    private String normalizeDomain(String raw) {
        if (raw == null) {
            return "";
        }
        String s = raw.trim();
        if (s.isEmpty()) {
            return "";
        }
        int scheme = s.indexOf("://");
        if (scheme >= 0) {
            s = s.substring(scheme + 3);
        }
        int cut = s.length();
        for (char stop : new char[]{'/', '?', '#', ' '}) {
            int idx = s.indexOf(stop);
            if (idx >= 0 && idx < cut) {
                cut = idx;
            }
        }
        s = s.substring(0, cut);
        int at = s.indexOf('@');
        if (at >= 0) {
            s = s.substring(at + 1);
        }
        return s.toLowerCase();
    }

    /** 发一条最小请求，返回 {HTTP 码, 响应正文}。 */
    private Object[] probeModel(String key, String model) {
        javax.net.ssl.HttpsURLConnection c = null;
        try {
            c = (javax.net.ssl.HttpsURLConnection) new URL(ENDPOINT).openConnection();
            c.setRequestMethod("POST");
            c.setConnectTimeout(12000);
            c.setReadTimeout(20000);
            c.setDoOutput(true);
            byte[] d = ("{\"model\":\"" + model.replace("\"", "")
                    + "\",\"messages\":[{\"role\":\"user\",\"content\":\"ping\"}],"
                    + "\"max_tokens\":8,\"thinking\":{\"type\":\"disabled\"}}").getBytes("UTF-8");
            c.setFixedLengthStreamingMode(d.length);
            c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            c.setRequestProperty("Authorization", "Bearer " + key);
            OutputStream os = c.getOutputStream();
            os.write(d);
            os.flush();
            os.close();
            int code = c.getResponseCode();
            java.io.InputStream in = code >= 200 && code < 300
                    ? c.getInputStream() : c.getErrorStream();
            String body = readAll(in);
            return new Object[]{code, body};
        } catch (Throwable e) {
            return new Object[]{-1, e.toString()};
        } finally {
            if (c != null) {
                c.disconnect();
            }
        }
    }

    private void diagnose() {
        addBubble("开始网络诊断…", false, false);
        new Thread(() -> {
            StringBuilder r = new StringBuilder("诊断结果：\n");
            try {
                long t0 = System.currentTimeMillis();
                java.net.InetAddress[] addrs =
                        java.net.InetAddress.getAllByName("ark.cn-beijing.volces.com");
                r.append("1) DNS 正常 ").append(addrs[0].getHostAddress())
                        .append("（").append(System.currentTimeMillis() - t0).append("ms）\n");
            } catch (Throwable e) {
                r.append("1) DNS 失败：").append(e.toString()).append("\n");
            }
            try {
                long t1 = System.currentTimeMillis();
                java.net.Socket socket = new java.net.Socket();
                socket.connect(new java.net.InetSocketAddress("ark.cn-beijing.volces.com", 443), 10000);
                socket.close();
                r.append("2) 443 端口连接成功（")
                        .append(System.currentTimeMillis() - t1).append("ms）\n");
            } catch (Throwable e) {
                r.append("2) 443 连接失败：").append(e.toString()).append("\n");
            }
            try {
                long t2 = System.currentTimeMillis();
                javax.net.ssl.HttpsURLConnection c = (javax.net.ssl.HttpsURLConnection)
                        new URL("https://ark.cn-beijing.volces.com/api/v3/models").openConnection();
                c.setConnectTimeout(10000);
                c.setReadTimeout(15000);
                c.setRequestMethod("GET");
                int code = c.getResponseCode();
                c.disconnect();
                r.append("3) HTTPS 返回 ").append(code).append("（")
                        .append(System.currentTimeMillis() - t2).append("ms）")
                        .append(code == 401 || code == 404 ? "，说明网络通畅"
                                : (code >= 200 && code < 500 ? "" : "，疑似被拦截"));
            } catch (Throwable e) {
                r.append("3) HTTPS 失败：").append(e.toString());
            }
            String k = Prefs.aiKey(activity).replaceAll("[\\r\\n\\s]", "");
            String m = Prefs.aiModel(activity).replace("\"", "");
            Object[] res = probeModel(k, m);
            int code4 = (Integer) res[0];
            String b4 = (String) res[1];
            r.append("4) 实测 POST 返回 ").append(code4);
            if (code4 == 200) {
                r.append("，Key 和模型都正常，可以直接用。");
            } else if (code4 == 401) {
                r.append("，Key 无效，请重新复制粘贴。");
            } else if (b4.contains("ModelNotOpen")) {
                r.append("，Key 有效，但这个模型没开通。");
            } else {
                r.append("，").append(clip(b4.replaceAll("[\\s]+", " "), 160));
            }
            r.append("\n");

            r.append("5) 你的账号可用的模型：\n");
            String[] candidates = {
                    "doubao-seed-2-1-lite-260915", "doubao-seed-2-1-pro-260915",
                    "doubao-seed-2-1-turbo-260628", "doubao-seed-2-0-lite-260428",
                    "doubao-seed-2-0-pro-260215", "doubao-seed-1-6-flash-250615",
                    "doubao-seed-1-6-250615"
            };
            for (String cm : candidates) {
                Object[] one = probeModel(k, cm);
                int code = (Integer) one[0];
                r.append("   ").append(cm).append(" → ");
                if (code == 200) {
                    r.append("可用");
                } else if (code == 401) {
                    r.append("Key 无效");
                    break;
                } else {
                    r.append("未开通");
                }
                r.append("\n");
            }
            String out = r.toString();
            ui.post(() -> addBubble(out, false));
        }).start();
    }
    private void copyText(String text) {
        try {
            ClipboardManager cm = (ClipboardManager) activity.getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("豆包", text));
        } catch (Throwable ignored) {
        }
    }

    private void showKeyboard() {
        try {
            InputMethodManager imm = (InputMethodManager) activity.getSystemService(Context.INPUT_METHOD_SERVICE);
            imm.showSoftInput(input, InputMethodManager.SHOW_IMPLICIT);
        } catch (Throwable ignored) {
        }
    }

    private void hideKeyboard() {
        try {
            InputMethodManager imm = (InputMethodManager) activity.getSystemService(Context.INPUT_METHOD_SERVICE);
            imm.hideSoftInputFromWindow(input == null ? null : input.getWindowToken(), 0);
        } catch (Throwable ignored) {
        }
    }

    private static String safe(String s) {
        return s == null ? "" : s;
    }
}
