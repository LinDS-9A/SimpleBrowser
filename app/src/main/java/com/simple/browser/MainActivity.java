package com.simple.browser;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.app.DownloadManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.content.res.ColorStateList;
import android.graphics.PorterDuff;
import android.graphics.drawable.ColorDrawable;
import android.graphics.PorterDuffColorFilter;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.webkit.CookieManager;
import android.webkit.GeolocationPermissions;
import android.webkit.HttpAuthHandler;
import android.webkit.PermissionRequest;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.webkit.ProxyConfig;
import androidx.webkit.ProxyController;
import androidx.webkit.WebViewFeature;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;

/**
 * 简洁浏览器：壁纸主页 + 快捷方式网格 + 悬浮沉浸底栏。
 */
public class MainActivity extends Activity {

    private static final int RC_WALLPAPER = 1001;
    private static final int RC_FILE = 1002;
    private static final int RC_PERM = 1003;
    private static final int RC_SETTINGS = 1004;
    private static final int RC_BOOKMARKS = 1005;
    private static final String INCOGNITO_PROFILE = "simple_incognito";
    private static final int MAX_TABS = 16;
    private static final int COLUMNS = 4;
    private static final String DOUBAO_CHAT = "https://www.doubao.com/chat/";
    private static final String DOUBAO_PKG = "com.larus.nova";

    /** 划词“问豆包”浮标：选中非输入框内的文字时才出现。 */
    private static final String SELECTION_SCRIPT =
            "(function(){" +
            "if(window.__dbSel)return;window.__dbSel=1;" +
            "var b=null,t=null;" +
            "function txt(){var s=window.getSelection?window.getSelection():null;" +
            "if(!s||s.rangeCount===0)return '';var v=s.toString().replace(/^\\s+|\\s+$/g,'');" +
            "if(!v)return '';var n=s.anchorNode,e=n&&n.nodeType===1?n:(n?n.parentNode:null);" +
            "while(e){var tg=e.tagName;if(tg==='INPUT'||tg==='TEXTAREA'||e.isContentEditable)return '';e=e.parentNode;}" +
            "return v;}" +
            "function rm(){if(b&&b.parentNode)b.parentNode.removeChild(b);b=null;}" +
            "function show(){var v=txt();if(!v){rm();return;}" +
            "var s=window.getSelection();var r=s.getRangeAt(0).getBoundingClientRect();" +
            "if(!b){b=document.createElement('div');b.textContent='\u95ee\u8c46\u5305';" +
            "b.style.cssText='position:fixed;z-index:2147483647;padding:6px 11px;background:#4E6EF2;color:#fff;font:12px sans-serif;border-radius:15px;box-shadow:0 4px 12px rgba(0,0,0,.25)';" +
            "b.addEventListener('mousedown',function(e){e.preventDefault();e.stopPropagation();});" +
            "b.addEventListener('click',function(e){e.preventDefault();e.stopPropagation();var x=txt();if(x&&window.SimpleAndroid)window.SimpleAndroid.ask(x);if(window.getSelection)window.getSelection().removeAllRanges();rm();});" +
            "document.documentElement.appendChild(b);}" +
            "var top=r.top-36;if(top<8)top=r.bottom+10;var left=r.left+r.width/2-28;if(left<8)left=8;" +
            "b.style.top=top+'px';b.style.left=left+'px';}" +
            "document.addEventListener('selectionchange',function(){if(t)clearTimeout(t);t=setTimeout(show,120);},true);" +
            "})();";

    private static final int RC_WEB_PERM = 4030;
    private static final int RC_NOTIFY_PERM = 4031;

    /** 网页侧增强：系统通知、媒体播放上报、剪贴板权限提示。 */
    private static final String WEB_API_SCRIPT =
            "(function(){if(window.__wnApi)return;window.__wnApi=1;" +
            "function ask(k){try{if(window.SimpleAndroid)window.SimpleAndroid.permAsk(k);}catch(e){}}" +
            "try{var F=function(t,o){o=o||{};try{if(window.SimpleAndroid)window.SimpleAndroid.notify(t?String(t):'',o.body?String(o.body):'',o.tag?String(o.tag):'');}catch(e){}" +
            "this.title=t;this.body=o.body||'';this.onclick=null;this.close=function(){};};" +
            "F.permission='granted';F.maxActions=2;" +
            "F.requestPermission=function(cb){ask('notification');if(cb)setTimeout(function(){cb('granted');},0);return Promise.resolve('granted');};" +
            "window.Notification=F;}catch(e){}" +
            "try{var c=navigator.clipboard;if(c&&c.readText){var rt=c.readText.bind(c);c.readText=function(){ask('clipboard');return rt();};}}catch(e){}" +
            "window.__wnCur=null;" +
            "function rep(p){try{if(window.SimpleAndroid)window.SimpleAndroid.mediaState(document.title||'网页媒体',p);}catch(e){}}" +
            "function bind(el){if(!el||el.__wnB)return;el.__wnB=1;" +
            "el.addEventListener('play',function(){window.__wnCur=el;rep(true);},true);" +
            "el.addEventListener('playing',function(){window.__wnCur=el;rep(true);},true);" +
            "el.addEventListener('pause',function(){if(window.__wnCur===el)rep(false);},true);" +
            "el.addEventListener('ended',function(){if(window.__wnCur===el){window.__wnCur=null;rep(false);}},true);}" +
            "function scan(){var v=document.querySelectorAll('audio,video');for(var i=0;i<v.length;i++)bind(v[i]);}" +
            "scan();document.addEventListener('play',function(e){bind(e.target);},true);" +
            "try{new MutationObserver(scan).observe(document.documentElement,{childList:true,subtree:true});}catch(e){}" +
            "window.__wnCtl=function(){var el=window.__wnCur||document.querySelector('video,audio');if(!el)return;" +
            "if(el.paused){var p=el.play();if(p&&p.catch)p.catch(function(){});}else{el.pause();}};" +
            "})();";

    private AiAssistant ai;
    private static final String WALL_FILE = "wallpaper.jpg";

    private FrameLayout root;
    private View homeLayer;
    private View browserLayer;
    private View bottomBar;
    private ImageView wall;
    private ScrollView homeScroll;
    private LinearLayout shortcutGrid;
    private EditText homeSearch;
    private EditText homeUrl;
    private ImageButton homeUrlGo;
    private ImageView homeSearchIcon;
    private ImageView permIcon;
    private LinearLayout homeTopBar;
    private WebNotice webNotice;
    private PermissionRequest pendingPermission;
    private android.content.BroadcastReceiver mediaReceiver;
    private final java.util.LinkedHashMap<String, Long> permActive = new java.util.LinkedHashMap<>();
    private Handler permHandler;
    private int permSpin;
    private boolean permLit;

    private WebView web;
    private EditText urlBar;
    private ProgressBar progress;
    private TextView errorView;
    private ImageButton btnBack;
    private ImageButton btnForward;
    private ImageButton btnReload;
    private ImageButton btnHome;
    private ImageButton btnSettings;
    private ImageButton btnTabs;
    private ImageButton btnBookmark;
    private ImageButton btnMenu;
    private View urlBox;

    private FrameLayout webContainer;
    private FrameLayout fullscreenLayer;
    private View customView;
    private WebChromeClient.CustomViewCallback customViewCallback;
    private ValueCallback<Uri[]> filePathCallback;

    private final List<WebView> tabs = new ArrayList<>();
    private final List<Boolean> tabIncognito = new ArrayList<>();
    private int uaIndex = 0;
    private boolean multiProfileSupported;
    private boolean restoringTabs;
    private int appliedThemeMode;
    private final java.util.HashMap<WebView, String> pendingUrls = new java.util.HashMap<>();
    private final java.util.HashMap<WebView, String> lastUrls = new java.util.HashMap<>();
    private int currentTabIndex = 0;

    private boolean showingHome = true;
    private boolean proxySupported;
    private LocalProxy localProxy;
    private int statusInset;
    private int navInset;
    private long lastBackPressed;

    private final Executor mainExecutor =
            command -> new Handler(Looper.getMainLooper()).post(command);

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(Theme.wrap(base));
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_main);

        root = findViewById(R.id.root);
        homeLayer = findViewById(R.id.home_layer);
        browserLayer = findViewById(R.id.browser_layer);
        bottomBar = findViewById(R.id.bottom_bar);
        wall = findViewById(R.id.wall);
        homeScroll = findViewById(R.id.home_scroll);
        shortcutGrid = findViewById(R.id.shortcut_grid);
        homeSearch = findViewById(R.id.home_search);
        homeUrl = findViewById(R.id.home_url);
        homeUrlGo = findViewById(R.id.home_url_go);
        homeSearchIcon = findViewById(R.id.home_search_icon);
        homeTopBar = findViewById(R.id.home_top_bar);
        permIcon = findViewById(R.id.perm_icon);
        if (permIcon != null) {
            permIcon.setVisibility(View.GONE);
        }
        webNotice = new WebNotice(this);
        mediaReceiver = new android.content.BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                try {
                    if (web != null) {
                        web.evaluateJavascript(
                                "window.__wnCtl&&window.__wnCtl();", null);
                    }
                } catch (Throwable ignored) {
                    // 页面已销毁
                }
            }
        };
        try {
            IntentFilter filter = new IntentFilter(WebNotice.ACTION_TOGGLE);
            if (Build.VERSION.SDK_INT >= 33) {
                registerReceiver(mediaReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
            } else {
                registerReceiver(mediaReceiver, filter);
            }
        } catch (Throwable ignored) {
            // 注册失败不影响浏览
        }
        requestNotificationPermission();

        webContainer = findViewById(R.id.web_container);
        fullscreenLayer = findViewById(R.id.fullscreen_layer);
        urlBar = findViewById(R.id.url);
        progress = findViewById(R.id.progress);
        errorView = findViewById(R.id.error);
        btnBack = findViewById(R.id.btn_back);
        btnForward = findViewById(R.id.btn_forward);
        btnReload = findViewById(R.id.btn_reload);
        btnHome = findViewById(R.id.btn_home);
        findViewById(R.id.btn_doubao).setOnClickListener(v -> {
            showBrowser();
            openDoubaoEntry();
        });
        btnSettings = findViewById(R.id.btn_settings);
        btnTabs = findViewById(R.id.btn_tabs);
        btnBookmark = findViewById(R.id.btn_bookmark);
        btnBookmark.setOnClickListener(v -> toggleBookmark());
        btnMenu = findViewById(R.id.btn_menu);
        btnMenu.setOnClickListener(v -> showToolsMenu(btnMenu));
        View homeMenu = findViewById(R.id.home_menu);
        if (homeMenu != null) {
            homeMenu.setOnClickListener(v -> showToolsMenu(homeMenu));
        }
        urlBox = findViewById(R.id.url_box);
        multiProfileSupported = supportsMultiProfile();
        findViewById(R.id.home_btn_bookmarks).setOnClickListener(v -> openBookmarks());
        findViewById(R.id.home_btn_tabs).setOnClickListener(v -> {
            if (tabs.isEmpty()) {
                newTab(null);
            }
            showTabsPanel();
        });
        findViewById(R.id.home_btn_doubao).setOnClickListener(v -> openDoubaoEntry());
        findViewById(R.id.home_btn_settings).setOnClickListener(v -> openSettings());

        setupWindow();
        setupBrowserUi();
        setupHome();
        setupInsets();
        newTab(null);
        requestLegacyStoragePermission();

        appliedThemeMode = Theme.mode(this);
        proxySupported = supportsProxyOverride();
        applyProxy(false);

        boolean startAtHome = state == null || state.getBoolean("home", true);
        if (state != null && web != null) {
            web.restoreState(state);
        }

        boolean restored = false;
        java.util.List<SessionStore.Item> saved = SessionStore.load(this);
        if (saved.isEmpty()) {
            String lastUrl = SessionStore.lastUrl(this);
            if (!lastUrl.isEmpty()) {
                SessionStore.Item fallback = new SessionStore.Item();
                fallback.url = lastUrl;
                saved.add(fallback);
            }
        }
        if (!saved.isEmpty()) {
            restored = restoreTabs(saved);
        }
        if (restored && !SessionStore.atHome(this)) {
            showBrowser();
        } else if (restored || startAtHome) {
            showHome();
        } else {
            showBrowser();
        }

        String pending = getIntent() == null ? null : getIntent().getStringExtra("open_url");
        if (pending != null && !pending.isEmpty()) {
            getIntent().removeExtra("open_url");
            openUrl(pending);
        }
    }

    // ==================== 窗口与沉浸式 ====================

    private void setupWindow() {
        Window w = getWindow();
        w.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        w.setStatusBarColor(Color.TRANSPARENT);
        w.setNavigationBarColor(Color.TRANSPARENT);
    }

    private void setupInsets() {
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            statusInset = insets.getSystemWindowInsetTop();
            navInset = insets.getSystemWindowInsetBottom();
            applyInsets();
            return insets;
        });
        root.requestApplyInsets();
    }

    private void applyInsets() {
        applyTheme();
        root.setBackgroundColor(showingHome ? Color.TRANSPARENT
                : (isNight() ? Color.parseColor("#121215") : Color.WHITE));

        browserLayer.setPadding(0, statusInset, 0, 0);
        homeScroll.setPadding(0, statusInset + dp(56), 0, 0);

        FrameLayout.LayoutParams tbLp =
                (FrameLayout.LayoutParams) homeTopBar.getLayoutParams();
        tbLp.topMargin = statusInset + dp(8);
        homeTopBar.setLayoutParams(tbLp);

        View homeBar = findViewById(R.id.home_bar);
        if (homeBar != null) {
            FrameLayout.LayoutParams hbLp =
                    (FrameLayout.LayoutParams) homeBar.getLayoutParams();
            hbLp.bottomMargin = navInset + dp(20);
            homeBar.setLayoutParams(hbLp);
        }

        FrameLayout.LayoutParams bbLp = (FrameLayout.LayoutParams) bottomBar.getLayoutParams();
        bbLp.bottomMargin = navInset + dp(10);
        bottomBar.setLayoutParams(bbLp);

        // 网页内容不被悬浮底栏遮挡
        for (WebView w : tabs) {
            w.setPadding(0, 0, 0, dp(62) + navInset);
        }
    }

    private boolean isNight() {
        return (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
    }

    private void applyTheme() {
        boolean night = isNight();
        int pageBg = night ? Color.parseColor("#121215") : Color.WHITE;
        int ink = night ? Color.parseColor("#F2F2F4") : Color.parseColor("#121215");

        if (browserLayer != null) {
            browserLayer.setBackgroundColor(pageBg);
        }
        if (urlBar != null) {
            urlBar.setTextColor(ink);
            urlBar.setHintTextColor(night
                    ? Color.parseColor("#8C8C92") : Color.parseColor("#9A9AA0"));
            if (urlBox != null) {
                urlBox.setBackgroundResource(night ? R.drawable.bg_url_night : R.drawable.bg_url);
            }
        }
        if (bottomBar != null) {
            bottomBar.setBackgroundResource(
                    night ? R.drawable.bg_bottom_bar_night : R.drawable.bg_bottom_bar);
        }

        PorterDuffColorFilter filter =
                new PorterDuffColorFilter(ink, PorterDuff.Mode.SRC_IN);
        ImageButton[] icons = {btnSettings, btnBack, btnForward, btnReload, btnTabs, btnHome, btnBookmark, btnMenu};
        for (ImageButton button : icons) {
            if (button != null) {
                button.setColorFilter(filter);
            }
        }
        if (progress != null) {
            progress.setProgressTintList(ColorStateList.valueOf(ink));
        }
        if (tabs != null) {
            for (WebView tab : tabs) {
                tab.setBackgroundColor(pageBg);
                if (Build.VERSION.SDK_INT >= 29) {
                    tab.getSettings().setForceDark(night
                            ? WebSettings.FORCE_DARK_ON : WebSettings.FORCE_DARK_OFF);
                }
            }
        }
    }

    /** 执行面板里识别到的 App 功能动作。 */
    private void aiAction(String name) {
        String n = name == null ? "" : name;
        switch (n) {
            case "dark":
            case "light":
            case "system": {
                int target = "dark".equals(n) ? Theme.DARK
                        : "light".equals(n) ? Theme.LIGHT : Theme.FOLLOW;
                if (Theme.mode(this) == target) {
                    Toast.makeText(this, "已经是这个模式了", Toast.LENGTH_SHORT).show();
                    break;
                }
                Theme.setMode(this, target);
                appliedThemeMode = target;
                Toast.makeText(this, "正在切换主题", Toast.LENGTH_SHORT).show();
                new Handler(Looper.getMainLooper()).postDelayed(this::recreate, 650);
                break;
            }
            case "incognito":
                newTab(null, true);
                break;
            case "proxy":
                startActivity(new Intent(this, ProxySettingsActivity.class));
                break;
            case "location":
                startActivity(new Intent(this, LocationSettingsActivity.class));
                break;
            case "downloads":
                openDownloads();
                break;
            case "history":
                HistoryList.show(this, url -> openUrl(url), null);
                break;
            case "bookmarks":
                openBookmarks();
                break;
            case "settings":
                openSettings();
                break;
            case "home":
                showHome();
                break;
            case "tabs":
                showTabsPanel();
                break;
            case "reload":
                if (web != null) {
                    web.reload();
                }
                break;
            case "back":
                if (web != null && web.canGoBack()) {
                    web.goBack();
                }
                break;
            default:
                break;
        }
    }

    private void openDownloads() {
        startActivity(new Intent(this, DownloadsActivity.class));
    }

    private void clearBrowsingData() {
        try {
            for (WebView tab : tabs) {
                tab.clearCache(true);
                tab.clearHistory();
            }
            CookieManager.getInstance().removeAllCookies(null);
            CookieManager.getInstance().flush();
            android.webkit.WebStorage.getInstance().deleteAllData();
            History.clear(this);
            Toast.makeText(this, "缓存、Cookie 与历史已清除", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "清除失败：" + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void updateSystemBars() {
        int flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;
        if (!showingHome) {
            flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        }
        getWindow().getDecorView().setSystemUiVisibility(flags);
        applyTheme();
        root.setBackgroundColor(showingHome ? Color.TRANSPARENT
                : (isNight() ? Color.parseColor("#121215") : Color.WHITE));
    }

    // ==================== WebView ====================

    private void setupWebView(WebView w) {
        WebSettings s = w.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(true);
        s.setSupportZoom(true);
        s.setBuiltInZoomControls(true);
        s.setDisplayZoomControls(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setJavaScriptCanOpenWindowsAutomatically(true);
        if (Build.VERSION.SDK_INT >= 29 && isNight()) {
            s.setForceDark(WebSettings.FORCE_DARK_ON);
        }

        w.addJavascriptInterface(new DoubaoBridge(), "SimpleAndroid");
        w.setBackgroundColor(isNight() ? Color.parseColor("#121215") : Color.WHITE);
        w.setOverScrollMode(View.OVER_SCROLL_NEVER);
        w.setVerticalScrollBarEnabled(false);

        if (w instanceof GestureWebView) {
            ((GestureWebView) w).setGestureListener(new GestureWebView.Listener() {
                @Override
                public void onSwipeBack() {
                    if (w.canGoBack()) {
                        w.goBack();
                    }
                }

                @Override
                public void onPullRefresh() {
                    w.reload();
                }
            });
        }

        w.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                if (view != web) {
                    return;
                }
                if (newProgress >= 100) {
                    progress.setVisibility(View.GONE);
                } else {
                    progress.setProgress(newProgress);
                    progress.setVisibility(View.VISIBLE);
                }
            }

            @Override
            public void onReceivedTitle(WebView view, String title) {
                if (view == web) {
                    updateTabBadge();
                }
            }

            @Override
            public void onShowCustomView(View view, CustomViewCallback callback) {
                if (customView != null) {
                    callback.onCustomViewHidden();
                    return;
                }
                customView = view;
                customViewCallback = callback;
                fullscreenLayer.removeAllViews();
                fullscreenLayer.addView(view, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                fullscreenLayer.setVisibility(View.VISIBLE);
                getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
            }

            @Override
            public void onHideCustomView() {
                exitFullscreen();
            }

            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback,
                                             FileChooserParams params) {
                if (filePathCallback != null) {
                    filePathCallback.onReceiveValue(null);
                }
                filePathCallback = callback;
                try {
                    startActivityForResult(params.createIntent(), RC_FILE);
                    return true;
                } catch (Exception e) {
                    filePathCallback = null;
                    return false;
                }
            }

            @Override
            public void onPermissionRequest(PermissionRequest request) {
                try {
                    String[] res = request.getResources();
                    boolean camera = false;
                    boolean mic = false;
                    for (String r : res) {
                        if (r == null) {
                            continue;
                        }
                        if (r.contains("VIDEO_CAPTURE")) {
                            camera = true;
                        }
                        if (r.contains("AUDIO_CAPTURE")) {
                            mic = true;
                        }
                    }
                    if (camera) {
                        flashPerm("camera");
                    }
                    if (mic) {
                        flashPerm("mic");
                    }
                    String[] need = new String[0];
                    if (camera && mic) {
                        need = new String[]{"android.permission.CAMERA",
                                "android.permission.RECORD_AUDIO"};
                    } else if (camera) {
                        need = new String[]{"android.permission.CAMERA"};
                    } else if (mic) {
                        need = new String[]{"android.permission.RECORD_AUDIO"};
                    }
                    if (need.length > 0 && !allSystemGranted(need)) {
                        pendingPermission = request;
                        requestPermissions(need, RC_WEB_PERM);
                        return;
                    }
                    request.grant(res);
                } catch (Exception ignored) {
                    // 资源无效时忽略
                }
            }

            @Override
            public void onGeolocationPermissionsShowPrompt(String origin,
                                                           GeolocationPermissions.Callback callback) {
                flashPerm("location");
                callback.invoke(origin, true, false);
            }
        });

        w.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view,
                                                              WebResourceRequest request) {
                try {
                    String url = request.getUrl().toString();
                    if (AdBlock.blocked(url)) {
                        return new WebResourceResponse("text/plain", "utf-8",
                                new ByteArrayInputStream(new byte[0]));
                    }
                } catch (Exception ignored) {
                    // 拦截失败就让请求正常发出
                }
                return null;
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return openExternal(request.getUrl());
            }

            @Override
            public void onPageStarted(WebView view, String url, Bitmap favicon) {
                if (url != null && !url.isEmpty() && !"about:blank".equals(url)) {
                    lastUrls.put(view, url);
                    pendingUrls.remove(view);
                    saveTabs();
                    String injectNow = pageScript();
                    if (injectNow != null) {
                        try {
                            view.evaluateJavascript(injectNow, null);
                        } catch (Throwable ignored) {
                            // 页面还没就绪时忽略
                        }
                    }
                }
                if (view != web) {
                    return;
                }
                if (!urlBar.hasFocus()) {
                    urlBar.setText(displayUrl(url));
                }
                errorView.setVisibility(View.GONE);
                view.setVisibility(View.VISIBLE);
                syncNav();
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                if (url != null && !url.isEmpty() && !"about:blank".equals(url)) {
                    lastUrls.put(view, url);
                }
                if (view == web) {
                    progress.setVisibility(View.GONE);
                    syncNav();
                }
                int pageIndex = tabs.indexOf(view);
                if (pageIndex < 0 || pageIndex >= tabIncognito.size() || !tabIncognito.get(pageIndex)) {
                    History.add(MainActivity.this, url, view.getTitle());
                }
                updateTabBadge();
                refreshBookmarkIcon();
                pendingUrls.remove(view);
                saveTabs();
                String inject = pageScript();
                if (inject != null) {
                    try {
                        view.evaluateJavascript(inject, null);
                    } catch (Throwable ignored) {
                        // 页面不可用
                    }
                }
            }

            @Override
            public void onReceivedHttpAuthRequest(WebView view, HttpAuthHandler handler,
                                                  String host, String realm) {
                if (Prefs.proxyType(MainActivity.this) == Prefs.PROXY_HTTP
                        && Prefs.proxyNeedsAuth(MainActivity.this)) {
                    String proxyHost = Prefs.proxyHost(MainActivity.this);
                    boolean isProxy = host != null
                            && (host.equals(proxyHost)
                            || proxyHost.contains(host)
                            || host.contains(proxyHost));
                    if (isProxy) {
                        handler.proceed(Prefs.proxyUser(MainActivity.this),
                                Prefs.proxyPass(MainActivity.this));
                        return;
                    }
                }
                handler.cancel();
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request,
                                        WebResourceError error) {
                if (!request.isForMainFrame() || view != web) {
                    return;
                }
                progress.setVisibility(View.GONE);
                String desc = error.getDescription() == null
                        ? "" : error.getDescription().toString();
                String hint = "";
                if (desc.contains("PROXY") || desc.contains("TUNNEL")) {
                    hint = "\n代理连接失败，检查代理地址或服务器 ACL";
                } else if (desc.contains("NAME_NOT_RESOLVED")) {
                    hint = "\n域名解析失败";
                } else if (desc.contains("TIMED_OUT")) {
                    hint = "\n连接超时";
                } else if (desc.contains("RESET")) {
                    hint = "\n连接被重置，可能是代理或服务器拒绝";
                }
                errorView.setText("无法打开页面\n" + desc + hint + "\n轻触重试");
                view.setVisibility(View.INVISIBLE);
                errorView.setVisibility(View.VISIBLE);
            }
        });

        w.setDownloadListener((url, userAgent, contentDisposition, mimeType, contentLength) ->
                startDownload(url, userAgent, contentDisposition, mimeType));
    }

    // ==================== 标签页 ====================

    private WebView newTab(String url) {
        return newTab(url, false);
    }

    private WebView newTab(String url, boolean incognito) {
        return newTab(url, incognito, false);
    }

    /** lazy=true 时只登记网址不立刻加载，等切到这个标签再拉，冷启动恢复多标签时更省。 */
    private WebView newTab(String url, boolean incognito, boolean lazy) {
        if (tabs.size() >= MAX_TABS) {
            Toast.makeText(this, "标签已满（最多 " + MAX_TABS + " 个）", Toast.LENGTH_SHORT).show();
            return web;
        }
        GestureWebView fresh = new GestureWebView(this);
        fresh.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        fresh.setVisibility(View.GONE);
        webContainer.addView(fresh, 0);
        setupWebView(fresh);
        if (incognito) {
            bindIncognitoProfile(fresh);
        }
        tabs.add(fresh);
        tabIncognito.add(incognito);
        switchTab(tabs.size() - 1);
        if (url != null && !url.isEmpty()) {
            pendingUrls.put(fresh, url);
            lastUrls.put(fresh, url);
            if (!lazy) {
                fresh.loadUrl(url);
            }
        } else {
            showHome();
        }
        return fresh;
    }

    @Override
    protected void onPause() {
        super.onPause();
        saveTabs();
    }

    @Override
    protected void onStop() {
        super.onStop();
        saveTabs();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        String url = intent.getStringExtra("open_url");
        if (url != null && !url.isEmpty()) {
            intent.removeExtra("open_url");
            openUrl(url);
        }
    }

    /** 冷启动恢复上次的标签页；返回是否恢复成功。 */
    private boolean restoreTabs(java.util.List<SessionStore.Item> saved) {
        if (saved.isEmpty()) {
            return false;
        }
        restoringTabs = true;
        try {
            return doRestoreTabs(saved);
        } finally {
            restoringTabs = false;
        }
    }

    private boolean doRestoreTabs(java.util.List<SessionStore.Item> saved) {
        for (WebView old : tabs) {
            lastUrls.remove(old);
            pendingUrls.remove(old);
            webContainer.removeView(old);
            try {
                old.destroy();
            } catch (Throwable ignored) {
                // 忽略
            }
        }
        tabs.clear();
        tabIncognito.clear();
        currentTabIndex = 0;
        int count = Math.min(saved.size(), MAX_TABS);
        int focus = Math.max(0, Math.min(SessionStore.index(this), count - 1));
        for (int i = 0; i < count; i++) {
            SessionStore.Item item = saved.get(i);
            String url = item.empty || item.url == null || item.url.isEmpty() ? null : item.url;
            // 只有前台那个标签立刻加载，后台标签等切过去再拉
            newTab(url, item.incognito, url != null && i != focus);
        }
        if (tabs.isEmpty()) {
            return false;
        }
        int index = SessionStore.index(this);
        switchTab(Math.max(0, Math.min(index, tabs.size() - 1)));
        return true;
    }

    /** 把全部标签（含空白页）记录到本地，冷启动按原顺序还原。 */
    private void saveTabs() {
        if (restoringTabs) {
            return;
        }
        java.util.List<SessionStore.Item> items = new java.util.ArrayList<>();
        boolean anyReal = false;
        for (int i = 0; i < tabs.size(); i++) {
            WebView tab = tabs.get(i);
            String url = lastUrls.get(tab);
            if (url == null || url.isEmpty() || "about:blank".equals(url)) {
                try {
                    url = tab.getUrl();
                } catch (Throwable ignored) {
                    url = null;
                }
            }
            if (url == null || url.isEmpty() || "about:blank".equals(url)) {
                url = pendingUrls.get(tab);
            }
            boolean empty = url == null || url.isEmpty() || "about:blank".equals(url);
            SessionStore.Item item = new SessionStore.Item();
            item.url = empty ? "" : url;
            item.empty = empty;
            item.incognito = i < tabIncognito.size() && tabIncognito.get(i);
            String title = "";
            try {
                title = tab.getTitle();
            } catch (Throwable ignored) {
                title = "";
            }
            item.title = title == null ? "" : title;
            items.add(item);
            if (!empty) {
                anyReal = true;
            }
        }
        if (items.isEmpty() || !anyReal) {
            // 全是空白页（刚启动时的占位）不覆盖上一次会话
            return;
        }
        boolean atHome = homeLayer != null && homeLayer.getVisibility() == View.VISIBLE;
        SessionStore.save(this, items, currentTabIndex, atHome);
    }

    private void switchTab(int index) {
        if (index < 0 || index >= tabs.size()) {
            return;
        }
        for (int i = 0; i < tabs.size(); i++) {
            tabs.get(i).setVisibility(i == index ? View.VISIBLE : View.GONE);
        }
        currentTabIndex = index;
        web = tabs.get(index);
        loadPendingUrl(web);
        saveTabs();
        String current = pendingUrls.get(web);
        if (current == null || current.isEmpty()) {
            current = web.getUrl();
        }
        urlBar.setText(current == null ? "" : displayUrl(current));
        syncNav();
        updateTabBadge();
    }

    /** 切到懒加载的标签时才真正发起页面请求。 */
    private void loadPendingUrl(WebView tab) {
        if (tab == null) {
            return;
        }
        String url = pendingUrls.get(tab);
        if (url == null || url.isEmpty()) {
            return;
        }
        pendingUrls.remove(tab);
        lastUrls.put(tab, url);
        try {
            tab.loadUrl(url);
        } catch (Throwable ignored) {
            // 页面不可用时留空白
        }
    }

    private void closeTab(int index) {
        if (index < 0 || index >= tabs.size()) {
            return;
        }
        WebView closing = tabs.remove(index);
        if (index < tabIncognito.size()) {
            tabIncognito.remove(index);
        }
        webContainer.removeView(closing);
        try {
            closing.destroy();
        } catch (Throwable ignored) {
            // 已销毁时忽略
        }
        clearIncognitoProfileIfIdle();
        saveTabs();
        if (tabs.isEmpty()) {
            SessionStore.clear(this);
            newTab(null);
            return;
        }
        switchTab(Math.min(index, tabs.size() - 1));
    }

    private void updateTabBadge() {
        if (btnTabs == null) {
            return;
        }
        int count = Math.max(1, tabs.size());
        btnTabs.setContentDescription(count + " 个标签页");
        btnTabs.setAlpha(count > 1 ? 1f : 0.45f);
    }

    private void showTabsPanel() {
        Dialog dialog = new Dialog(this,
                android.R.style.Theme_Material_Light_Dialog_NoActionBar);
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundResource(R.drawable.bg_dialog);
        scroll.setVerticalScrollBarEnabled(false);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, dp(20), 0, dp(16));

        TextView title = new TextView(this);
        title.setText("标签页");
        title.setTextSize(20);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(isNight() ? Color.parseColor("#F2F2F4") : Color.parseColor("#121215"));
        title.setPadding(dp(22), 0, dp(22), dp(8));
        box.addView(title);

        int savedCount = SessionStore.load(this).size();
        TextView savedHint = new TextView(this);
        savedHint.setText("本机已记录：" + savedCount + " 个标签");
        savedHint.setTextSize(11);
        savedHint.setTextColor(isNight()
                ? Color.parseColor("#8E8E96") : Color.parseColor("#9A9AA0"));
        savedHint.setPadding(dp(23), 0, dp(22), dp(10));
        box.addView(savedHint);

        for (int i = 0; i < tabs.size(); i++) {
            final int index = i;
            WebView tab = tabs.get(i);
            String tabTitle = tab.getTitle();
            String tabUrl = tab.getUrl();
            boolean incognitoTab = i < tabIncognito.size() && tabIncognito.get(i);
            String label = (tabTitle == null || tabTitle.trim().isEmpty())
                    ? (tabUrl == null || tabUrl.isEmpty() ? "空白页" : displayUrl(tabUrl))
                    : tabTitle.trim();
            if (incognitoTab) {
                label = "无痕 · " + label;
            }

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(22), dp(4), dp(12), dp(4));
            row.setMinimumHeight(dp(46));

            TextView name = new TextView(this);
            name.setText((i == currentTabIndex ? "● " : "   ") + label);
            name.setTextSize(14);
            name.setSingleLine(true);
            name.setEllipsize(TextUtils.TruncateAt.END);
            name.setTextColor(i == currentTabIndex
                    ? (isNight() ? Color.parseColor("#FFFFFF") : Color.parseColor("#121215"))
                    : (isNight() ? Color.parseColor("#A0A0A6") : Color.parseColor("#6B6B70")));
            row.addView(name, new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            ImageButton close = new ImageButton(this);
            close.setBackgroundResource(R.drawable.bg_icon_button);
            close.setImageResource(R.drawable.ic_close);
            close.setPadding(dp(10), dp(10), dp(10), dp(10));
            close.setScaleType(ImageView.ScaleType.FIT_CENTER);
            close.setContentDescription("关闭标签");
            if (isNight()) {
                close.setColorFilter(new PorterDuffColorFilter(
                        Color.parseColor("#F2F2F4"), PorterDuff.Mode.SRC_IN));
            }
            LinearLayout.LayoutParams closeLp =
                    new LinearLayout.LayoutParams(dp(34), dp(34));
            row.addView(close, closeLp);

            row.setOnClickListener(v -> {
                switchTab(index);
                showBrowser();
                dialog.dismiss();
            });
            close.setOnClickListener(v -> {
                closeTab(index);
                dialog.dismiss();
                if (!tabs.isEmpty()) {
                    showTabsPanel();
                }
            });

            box.addView(row, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        LinearLayout addRow = new LinearLayout(this);
        addRow.setOrientation(LinearLayout.HORIZONTAL);
        addRow.setPadding(dp(22), dp(10), dp(22), dp(8));

        int addColor = isNight() ? Color.parseColor("#9FB4FF") : Color.parseColor("#3B5BDB");

        TextView addNew = new TextView(this);
        addNew.setText("＋ 新建标签");
        addNew.setTextSize(14);
        addNew.setTextColor(addColor);
        addNew.setSingleLine(true);
        addNew.setGravity(Gravity.CENTER_VERTICAL);
        addNew.setPadding(0, dp(6), 0, dp(6));
        addNew.setOnClickListener(v -> {
            dialog.dismiss();
            newTab(null);
        });
        addRow.addView(addNew, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView addIncognito = new TextView(this);
        addIncognito.setText("＋ 新建无痕标签");
        addIncognito.setTextSize(14);
        addIncognito.setTextColor(addColor);
        addIncognito.setSingleLine(true);
        addIncognito.setGravity(Gravity.CENTER_VERTICAL);
        addIncognito.setPadding(dp(8), dp(6), 0, dp(6));
        addIncognito.setOnClickListener(v -> {
            dialog.dismiss();
            openIncognitoTab();
        });
        addRow.addView(addIncognito, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        box.addView(addRow);

        scroll.addView(box);
        dialog.setContentView(scroll);

        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawableResource(android.R.color.transparent);
            window.setLayout((int) (getResources().getDisplayMetrics().widthPixels * 0.9),
                    WindowManager.LayoutParams.WRAP_CONTENT);
        }
        dialog.show();
    }

    private boolean supportsMultiProfile() {
        try {
            return androidx.webkit.WebViewFeature.isFeatureSupported(
                    androidx.webkit.WebViewFeature.MULTI_PROFILE);
        } catch (Throwable t) {
            return false;
        }
    }

    /** 无痕标签挂到独立 profile，Cookie、缓存、WebStorage、ServiceWorker 全部独立。 */
    private void bindIncognitoProfile(WebView view) {
        if (!multiProfileSupported) {
            return;
        }
        try {
            androidx.webkit.ProfileStore.getInstance().getOrCreateProfile(INCOGNITO_PROFILE);
            androidx.webkit.WebViewCompat.setProfile(view, INCOGNITO_PROFILE);
        } catch (Throwable ignored) {
            multiProfileSupported = false;
        }
    }

    /** 关闭最后一个无痕标签后删除整个 profile，数据不落地。 */
    private void clearIncognitoProfileIfIdle() {
        if (!multiProfileSupported) {
            return;
        }
        for (boolean flag : tabIncognito) {
            if (flag) {
                return;
            }
        }
        try {
            androidx.webkit.ProfileStore.getInstance().deleteProfile(INCOGNITO_PROFILE);
        } catch (Throwable ignored) {
            // 删除失败时保留同名 profile，不影响下次使用
        }
    }

    private void openIncognitoTab() {
        newTab(null, true);
        Toast.makeText(this, multiProfileSupported
                ? "无痕标签已打开：独立 Cookie 与缓存，关闭后清除"
                : "已打开无痕标签：不记录历史（本机 WebView 不支持独立 profile）",
                Toast.LENGTH_LONG).show();
    }

    private void translateCurrent() {
        String url = web == null ? null : web.getUrl();
        if (url == null || url.isEmpty() || url.startsWith("about:")) {
            Toast.makeText(this, "当前没有可翻译的网页", Toast.LENGTH_SHORT).show();
            return;
        }
        String target = "https://fanyi.baidu.com/transpage?query=" + Uri.encode(url)
                + "&from=auto&to=zh&source=url&render=1";
        openUrl(target);
    }

    private void showLocationPicker() {
        java.util.List<Locations.Item> items = Locations.load(this);
        if (items.isEmpty()) {
            Toast.makeText(this, "还没有添加位置，请到设置里添加", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] options = new String[items.size() + 1];
        options[0] = "关闭模拟";
        for (int i = 0; i < items.size(); i++) {
            Locations.Item item = items.get(i);
            options[i + 1] = item.name + "（" + item.lat + ", " + item.lon + "）";
        }
        int current = Locations.index(this);
        int selected = current >= 0 && current < items.size() ? current + 1 : 0;
        SheetDialog.list(this, "位置模拟", options, selected, which -> {
            Locations.setIndex(this, which - 1);
            reloadNow();
            Toast.makeText(this, which == 0
                    ? "已关闭位置模拟"
                    : "位置已切换为 " + items.get(which - 1).name,
                    Toast.LENGTH_SHORT).show();
        });
    }

    private void pickTheme() {
        int mode = Theme.mode(this);
        SheetDialog.list(this, "深色模式", Theme.NAMES, mode, which -> {
            Theme.setMode(this, which);
            recreate();
        });
    }

    private void showProxyModePicker() {
        int mode = Prefs.proxyMode(this);
        SheetDialog.list(this, "代理模式", Prefs.MODE_NAMES, mode, which -> {
            Prefs.setProxyMode(this, which);
            applyProxy(true);
        });
    }

    private void showUaPicker() {
        String[] items = {"默认 · 手机版", "电脑版 Chrome", "iPhone Safari"};
        SheetDialog.list(this, "浏览器标识", items, uaIndex, which -> {
            uaIndex = which;
            applyUserAgent();
        });
    }

    private void applyUserAgent() {
        String ua;
        if (uaIndex == 1) {
            ua = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) "
                    + "Chrome/126.0.0.0 Safari/537.36";
        } else if (uaIndex == 2) {
            ua = "Mozilla/5.0 (iPhone; CPU iPhone OS 17_0 like Mac OS X) AppleWebKit/605.1.15 "
                    + "(KHTML, like Gecko) Version/17.0 Mobile/15E148 Safari/604.1";
        } else {
            ua = null;
        }
        for (WebView tab : tabs) {
            tab.getSettings().setUserAgentString(ua);
        }
        if (web != null) {
            web.reload();
        }
        Toast.makeText(this, uaIndex == 0 ? "已恢复默认标识" : "已切换浏览器标识，正在刷新",
                Toast.LENGTH_SHORT).show();
    }

    private void showToolsMenu() {
        showToolsMenu(btnMenu);
    }

    private void showToolsMenu(View anchor) {
        View content = getLayoutInflater().inflate(R.layout.popup_tools, null);
        final PopupWindow popup = new PopupWindow(content,
                dp(176), ViewGroup.LayoutParams.WRAP_CONTENT, true);
        popup.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        popup.setOutsideTouchable(true);
        popup.setElevation(dp(10));

        content.findViewById(R.id.tool_history).setOnClickListener(v -> {
            popup.dismiss();
            showHistoryPanel();
        });
        content.findViewById(R.id.tool_bookmarks).setOnClickListener(v -> {
            popup.dismiss();
            openBookmarks();
        });
        content.findViewById(R.id.tool_incognito).setOnClickListener(v -> {
            popup.dismiss();
            openIncognitoTab();
        });
        content.findViewById(R.id.tool_translate).setOnClickListener(v -> {
            popup.dismiss();
            translateCurrent();
        });
        content.findViewById(R.id.tool_ua).setOnClickListener(v -> {
            popup.dismiss();
            showUaPicker();
        });
        TextView proxyEntry = content.findViewById(R.id.tv_tool_proxy);
        if (proxyEntry != null) {
            int mode = Prefs.proxyMode(this);
            proxyEntry.setText(mode >= 0 && mode < Prefs.MODE_NAMES.length
                    ? "代理模式 · " + Prefs.MODE_NAMES[mode] : "代理模式");
        }
        TextView locationEntry = content.findViewById(R.id.tv_tool_location);
        if (locationEntry != null) {
            locationEntry.setText("位置模拟 · " + Locations.currentName(this));
        }
        content.findViewById(R.id.tool_location).setOnClickListener(v -> {
            popup.dismiss();
            showLocationPicker();
        });
        TextView themeEntry = content.findViewById(R.id.tv_tool_theme);
        if (themeEntry != null) {
            int themeMode = Theme.mode(this);
            themeEntry.setText(themeMode >= 0 && themeMode < Theme.NAMES.length
                    ? "深色模式 · " + Theme.NAMES[themeMode] : "深色模式");
        }
        content.findViewById(R.id.tool_theme).setOnClickListener(v -> {
            popup.dismiss();
            pickTheme();
        });
        content.findViewById(R.id.tool_proxy).setOnClickListener(v -> {
            popup.dismiss();
            showProxyModePicker();
        });
        View doubaoRow = content.findViewById(R.id.tool_doubao);
        if (doubaoRow != null) {
            doubaoRow.setOnClickListener(v -> {
                popup.dismiss();
                openDoubaoEntry();
            });
        }
        content.findViewById(R.id.tool_addhome).setOnClickListener(v -> {
            popup.dismiss();
            addCurrentAsShortcut();
        });

        int anchorWidth = anchor == null ? dp(40) : Math.max(anchor.getWidth(), dp(40));
        popup.showAsDropDown(anchor == null ? btnMenu : anchor,
                -(dp(176) - anchorWidth), dp(4));
    }

    private void showHistoryPanel() {
        HistoryList.show(this, this::openUrl, null);
    }

    private void addCurrentAsShortcut() {
        if (web == null || web.getUrl() == null || web.getUrl().isEmpty()
                || "about:blank".equals(web.getUrl())) {
            Toast.makeText(this, "当前没有可添加的网页", Toast.LENGTH_SHORT).show();
            return;
        }
        String title = web.getTitle();
        String url = web.getUrl();
        String name = (title == null || title.trim().isEmpty()) ? Shortcuts.hostOf(url) : title.trim();
        Shortcuts.add(this, name, url);
        buildShortcuts();
        Toast.makeText(this, "已添加到主页：" + name, Toast.LENGTH_SHORT).show();
    }

    // ==================== 下载与全屏 ====================

    private void startDownload(String url, String userAgent, String contentDisposition,
                               String mimeType) {
        if (url == null || url.isEmpty()) {
            return;
        }
        if (url.startsWith("blob:") || url.startsWith("data:")) {
            Toast.makeText(this, "暂不支持这种链接的下载", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            String fileName = android.webkit.URLUtil.guessFileName(url, contentDisposition, mimeType);
            DownloadManager.Request request = new DownloadManager.Request(Uri.parse(url));
            request.setMimeType(mimeType);
            if (userAgent != null) {
                request.addRequestHeader("User-Agent", userAgent);
            }
            String cookie = CookieManager.getInstance().getCookie(url);
            if (cookie != null && !cookie.isEmpty()) {
                request.addRequestHeader("Cookie", cookie);
            }
            request.setTitle(fileName);
            request.setNotificationVisibility(
                    DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName);
            DownloadManager manager = (DownloadManager) getSystemService(DOWNLOAD_SERVICE);
            if (manager == null) {
                Toast.makeText(this, "系统中没有下载服务", Toast.LENGTH_SHORT).show();
                return;
            }
            long downloadId = manager.enqueue(request);
            DownloadStore.add(this, downloadId, url, fileName, userAgent, mimeType);
            Toast.makeText(this, "开始下载：" + fileName, Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "下载失败：" + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void exitFullscreen() {
        if (customView == null) {
            return;
        }
        fullscreenLayer.removeAllViews();
        fullscreenLayer.setVisibility(View.GONE);
        customView = null;
        if (customViewCallback != null) {
            customViewCallback.onCustomViewHidden();
            customViewCallback = null;
        }
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        updateSystemBars();
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(code, permissions, results);
        if (code == RC_WEB_PERM) {
            PermissionRequest req = pendingPermission;
            pendingPermission = null;
            if (req == null) {
                return;
            }
            try {
                req.grant(req.getResources());
            } catch (Exception e) {
                try {
                    req.deny();
                } catch (Exception ignored) {
                    // 页面已离开
                }
            }
        }
    }

    private boolean allSystemGranted(String[] perms) {
        for (String p : perms) {
            if (Build.VERSION.SDK_INT >= 23
                    && checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED) {
                return false;
            }
        }
        return true;
    }

    private void requestNotificationPermission() {
        try {
            if (Build.VERSION.SDK_INT >= 33
                    && checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                    != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},
                        RC_NOTIFY_PERM);
            }
        } catch (Throwable ignored) {
            // 申请失败就等用户在设置里开
        }
    }

    // ==================== 网址栏权限提示 ====================

    private void flashPerm(String kind) {
        if (permIcon == null) {
            return;
        }
        String key = kind == null ? "info" : kind;
        if ("notification".equals(key)) {
            key = "bell";
        }
        permActive.put(key, System.currentTimeMillis() + 4500);
        if (permHandler == null) {
            permHandler = new Handler(Looper.getMainLooper());
        }
        permHandler.removeCallbacks(permTick);
        permHandler.post(permTick);
    }

    private final Runnable permTick = new Runnable() {
        @Override
        public void run() {
            if (permIcon == null) {
                return;
            }
            long now = System.currentTimeMillis();
            java.util.Iterator<java.util.Map.Entry<String, Long>> it =
                    permActive.entrySet().iterator();
            while (it.hasNext()) {
                if (it.next().getValue() < now) {
                    it.remove();
                }
            }
            if (permActive.isEmpty()) {
                permIcon.setVisibility(View.GONE);
                return;
            }
            String[] keys = permActive.keySet().toArray(new String[0]);
            permSpin = (permSpin + 1) % keys.length;
            permIcon.setImageResource(permIconRes(keys[permSpin]));
            permIcon.setVisibility(View.VISIBLE);
            permLit = !permLit;
            permIcon.setAlpha(permLit ? 1f : 0.3f);
            if (permHandler != null) {
                permHandler.postDelayed(permTick, 460);
            }
        }
    };

    private int permIconRes(String kind) {
        switch (kind) {
            case "location":
                return R.drawable.ic_perm_location;
            case "camera":
                return R.drawable.ic_perm_camera;
            case "mic":
                return R.drawable.ic_perm_mic;
            case "clipboard":
                return R.drawable.ic_perm_clip;
            case "bell":
            default:
                return R.drawable.ic_perm_bell;
        }
    }

    private void requestLegacyStoragePermission() {
        if (Build.VERSION.SDK_INT < 29
                && checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(
                    new String[]{android.Manifest.permission.WRITE_EXTERNAL_STORAGE}, RC_PERM);
        }
    }

    private void setupBrowserUi() {
        btnBack.setOnClickListener(v -> {
            if (web.canGoBack()) {
                web.goBack();
            }
        });
        btnForward.setOnClickListener(v -> {
            if (web.canGoForward()) {
                web.goForward();
            }
        });
        btnReload.setOnClickListener(v -> {
            errorView.setVisibility(View.GONE);
            web.setVisibility(View.VISIBLE);
            web.reload();
        });
        btnHome.setOnClickListener(v -> showHome());
        btnTabs.setOnClickListener(v -> showTabsPanel());
        btnSettings.setOnClickListener(v -> openSettings());

        errorView.setOnClickListener(v -> {
            errorView.setVisibility(View.GONE);
            errorView.setText(R.string.err_page);
            web.setVisibility(View.VISIBLE);
            web.reload();
        });

        urlBar.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_GO
                    || actionId == EditorInfo.IME_ACTION_DONE
                    || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER)) {
                openQuery(urlBar.getText().toString());
                return true;
            }
            return false;
        });
        urlBar.setOnFocusChangeListener((v, hasFocus) -> {
            if (hasFocus) {
                urlBar.selectAll();
            }
        });
        urlBar.setOnClickListener(v -> urlBar.selectAll());

        syncNav();
    }

    private void syncNav() {
        if (web == null) {
            btnBack.setEnabled(false);
            btnBack.setAlpha(0.32f);
            btnForward.setEnabled(false);
            btnForward.setAlpha(0.32f);
            return;
        }
        boolean canBack = web.canGoBack();
        boolean canForward = web.canGoForward();
        btnBack.setEnabled(canBack);
        btnBack.setAlpha(canBack ? 1f : 0.32f);
        btnForward.setEnabled(canForward);
        btnForward.setAlpha(canForward ? 1f : 0.32f);
    }

    // ==================== 主页 ====================

    private void setupHome() {
        homeSearch.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_GO
                    || actionId == EditorInfo.IME_ACTION_DONE
                    || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER)) {
                openQuery(homeSearch.getText().toString());
                return true;
            }
            return false;
        });

        homeUrl.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_GO
                    || actionId == EditorInfo.IME_ACTION_DONE
                    || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER)) {
                openFromAddressBar();
                return true;
            }
            return false;
        });
        homeUrlGo.setOnClickListener(v -> openFromAddressBar());
        homeUrl.setOnFocusChangeListener((v, hasFocus) -> {
            if (!hasFocus && v instanceof TextView) {
                ((TextView) v).setHint("输入网址");
            }
        });

        // 长按搜索框左侧图标：切换搜索引擎
        homeSearchIcon.setOnLongClickListener(v -> {
            showSearchPicker();
            return true;
        });

        buildShortcuts();
        loadWallpaper();
        initDailyQuote();
    }

    private void buildShortcuts() {
        shortcutGrid.removeAllViews();
        List<Shortcuts.Item> items = Shortcuts.load(this);
        List<View> cells = new ArrayList<>();
        cells.add(buildDoubaoCell());
        for (Shortcuts.Item item : items) {
            cells.add(buildShortcutCell(item));
        }
        cells.add(buildAddCell());

        int rows = (cells.size() + COLUMNS - 1) / COLUMNS;
        for (int r = 0; r < rows; r++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rowLp.bottomMargin = dp(20);
            row.setLayoutParams(rowLp);

            for (int c = 0; c < COLUMNS; c++) {
                int index = r * COLUMNS + c;
                View cell = index < cells.size() ? cells.get(index) : new View(this);
                row.addView(cell, new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            }
            shortcutGrid.addView(row);
        }
    }

    private View buildShortcutCell(Shortcuts.Item item) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);

        FrameLayout iconWrap = new FrameLayout(this);
        iconWrap.setLayoutParams(new LinearLayout.LayoutParams(dp(52), dp(52)));

        View circle = new View(this);
        int color = Shortcuts.colorFor(item.name);
        GradientDrawable gd = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{color, Shortcuts.darken(color, 0.76f)});
        gd.setShape(GradientDrawable.OVAL);
        circle.setBackground(gd);
        iconWrap.addView(circle, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        TextView letter = new TextView(this);
        letter.setText(Shortcuts.initialOf(item.name));
        letter.setTextColor(Color.WHITE);
        letter.setTextSize(19);
        letter.setTypeface(Typeface.DEFAULT_BOLD);
        letter.setGravity(Gravity.CENTER);
        iconWrap.addView(letter, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        box.addView(iconWrap);

        TextView label = new TextView(this);
        label.setText(item.name);
        label.setTextColor(Color.WHITE);
        label.setTextSize(11);
        label.setSingleLine(true);
        label.setEllipsize(TextUtils.TruncateAt.END);
        label.setGravity(Gravity.CENTER);
        label.setShadowLayer(6f, 0f, 1f, 0x66000000);
        LinearLayout.LayoutParams labelLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        labelLp.topMargin = dp(7);
        box.addView(label, labelLp);

        box.setOnClickListener(v -> openUrl(item.url));
        box.setOnLongClickListener(v -> {
            confirmDeleteShortcut(item);
            return true;
        });
        return box;
    }

    private View buildAddCell() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);

        FrameLayout iconWrap = new FrameLayout(this);
        iconWrap.setLayoutParams(new LinearLayout.LayoutParams(dp(52), dp(52)));
        iconWrap.setBackground(getDrawable(R.drawable.bg_shortcut_add));

        ImageView plus = new ImageView(this);
        plus.setImageResource(R.drawable.ic_add);
        plus.setColorFilter(0xCCFFFFFF);
        plus.setPadding(dp(16), dp(16), dp(16), dp(16));
        plus.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iconWrap.addView(plus, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        box.addView(iconWrap);

        TextView label = new TextView(this);
        label.setText(R.string.shortcut_add);
        label.setTextColor(0xCCFFFFFF);
        label.setTextSize(11);
        label.setSingleLine(true);
        label.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams labelLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        labelLp.topMargin = dp(7);
        box.addView(label, labelLp);

        box.setOnClickListener(v -> showAddShortcutDialog());
        return box;
    }

    private void showAddShortcutDialog() {
        new ShortcutDialog(this, (name, url) -> {
            List<Shortcuts.Item> items = Shortcuts.load(this);
            items.add(new Shortcuts.Item(name, url));
            Shortcuts.save(this, items);
            buildShortcuts();
            Toast.makeText(this, "已添加到主页", Toast.LENGTH_SHORT).show();
        }).show();
    }

    private void confirmDeleteShortcut(Shortcuts.Item item) {
        SheetDialog.message(this, item.name,
                getString(R.string.shortcut_delete),
                "删除", () -> {
                    List<Shortcuts.Item> items = Shortcuts.load(this);
                    List<Shortcuts.Item> kept = new ArrayList<>();
                    for (Shortcuts.Item it : items) {
                        if (!it.url.equals(item.url)) {
                            kept.add(it);
                        }
                    }
                    Shortcuts.save(this, kept);
                    buildShortcuts();
                }, "取消", null);
    }

    // ==================== 壁纸 ====================

    private void loadWallpaper() {
        File file = new File(getFilesDir(), WALL_FILE);
        if (file.exists()) {
            Bitmap bmp = decodeSampled(file,
                    getResources().getDisplayMetrics().widthPixels,
                    getResources().getDisplayMetrics().heightPixels);
            if (bmp != null) {
                wall.setImageBitmap(bmp);
                return;
            }
        }
        wall.setImageDrawable(null);
        wall.setBackgroundResource(R.drawable.bg_default_wall);
    }

    private void pickWallpaper() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("image/*");
        try {
            startActivityForResult(intent, RC_WALLPAPER);
        } catch (Exception e) {
            Toast.makeText(this, "没有找到可用的图片选择器", Toast.LENGTH_SHORT).show();
        }
    }

    private void resetWallpaper() {
        File file = new File(getFilesDir(), WALL_FILE);
        if (file.exists()) {
            //noinspection ResultOfMethodCallIgnored
            file.delete();
        }
        loadWallpaper();
        Toast.makeText(this, "已恢复默认壁纸", Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == RC_FILE) {
            if (filePathCallback == null) {
                return;
            }
            Uri[] results = null;
            if (resultCode == RESULT_OK && data != null) {
                if (data.getClipData() != null) {
                    int count = data.getClipData().getItemCount();
                    results = new Uri[count];
                    for (int i = 0; i < count; i++) {
                        results[i] = data.getClipData().getItemAt(i).getUri();
                    }
                } else if (data.getData() != null) {
                    results = new Uri[]{data.getData()};
                }
            }
            filePathCallback.onReceiveValue(results);
            filePathCallback = null;
            return;
        }
        if (requestCode == RC_BOOKMARKS && resultCode == RESULT_OK && data != null) {
            String bmUrl = data.getStringExtra(BookmarksActivity.EXTRA_URL);
            if (bmUrl != null && !bmUrl.isEmpty()) {
                openUrl(bmUrl);
            }
            return;
        }
        if (requestCode == RC_SETTINGS && resultCode == RESULT_OK) {
            if (Theme.mode(this) != appliedThemeMode) {
                recreate();
                return;
            }
            buildShortcuts();
            loadWallpaper();
            applyProxy(true);
            return;
        }
        if (requestCode == RC_WALLPAPER && resultCode == RESULT_OK && data != null) {
            Uri uri = data.getData();
            if (uri != null) {
                copyWallpaper(uri);
            }
        }
    }

    private void copyWallpaper(Uri uri) {
        File target = new File(getFilesDir(), WALL_FILE);
        try (InputStream in = getContentResolver().openInputStream(uri);
             FileOutputStream out = new FileOutputStream(target)) {
            if (in == null) {
                throw new IllegalStateException("empty stream");
            }
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) > 0) {
                out.write(buffer, 0, read);
            }
        } catch (Exception e) {
            Toast.makeText(this, "读取图片失败", Toast.LENGTH_SHORT).show();
            return;
        }
        loadWallpaper();
        Toast.makeText(this, "壁纸已更新", Toast.LENGTH_SHORT).show();
    }

    private Bitmap decodeSampled(File file, int reqWidth, int reqHeight) {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(file.getAbsolutePath(), options);
        if (options.outWidth <= 0 || options.outHeight <= 0) {
            return null;
        }
        int sample = 1;
        while (options.outWidth / (sample * 2) >= reqWidth
                || options.outHeight / (sample * 2) >= reqHeight) {
            sample *= 2;
        }
        BitmapFactory.Options scaled = new BitmapFactory.Options();
        scaled.inSampleSize = sample;
        return BitmapFactory.decodeFile(file.getAbsolutePath(), scaled);
    }

    // ==================== 导航 ====================

    private void showHome() {
        showingHome = true;
        homeLayer.setVisibility(View.VISIBLE);
        browserLayer.setVisibility(View.GONE);
        bottomBar.setVisibility(View.GONE);
        urlBar.clearFocus();
        hideKeyboard();
        updateSystemBars();
        applyInsets();
    }

    private void showBrowser() {
        showingHome = false;
        homeLayer.setVisibility(View.GONE);
        browserLayer.setVisibility(View.VISIBLE);
        bottomBar.setVisibility(View.VISIBLE);
        updateSystemBars();
        applyInsets();
    }

    private void openFromAddressBar() {
        String q = homeUrl.getText().toString().trim();
        if (q.isEmpty()) {
            Toast.makeText(this, "请输入网址", Toast.LENGTH_SHORT).show();
            return;
        }
        homeUrl.setText("");
        homeUrl.clearFocus();
        hideKeyboard();
        if (q.startsWith("http://") || q.startsWith("https://")
                || q.startsWith("file:") || q.startsWith("about:")) {
            openUrl(q);
        } else if (looksLikeUrl(q)) {
            openUrl("https://" + q);
        } else {
            openUrl(Prefs.searchUrl(this, q));
        }
    }

    /** 长按搜索图标：选择搜索引擎，立即生效。 */
    private void showSearchPicker() {
        int current = Prefs.searchIndex(this);
        if (current >= Prefs.SEARCH_NAMES.length) {
            current = 0;
        }
        SheetDialog.list(this, "搜索引擎", Prefs.SEARCH_NAMES, current, which -> {
            Prefs.setSearchIndex(this, which);
            Toast.makeText(this, "已切换为「" + Prefs.SEARCH_NAMES[which] + "」",
                    Toast.LENGTH_SHORT).show();
        });
    }

    private void openQuery(String text) {
        String q = text == null ? "" : text.trim();
        if (q.isEmpty()) {
            return;
        }
        homeSearch.setText("");
        homeSearch.clearFocus();
        urlBar.clearFocus();
        hideKeyboard();
        showBrowser();

        String lower = q.toLowerCase();
        if (lower.startsWith("http://") || lower.startsWith("https://")
                || lower.startsWith("file:") || lower.startsWith("about:")) {
            openUrl(q);
        } else if (looksLikeUrl(q)) {
            openUrl("https://" + q);
        } else {
            openUrl(Prefs.searchUrl(this, q));
        }
    }

    // ==================== 豆包 AI ====================

    private class DoubaoBridge {
        @android.webkit.JavascriptInterface
        public void ask(final String text) {
            runOnUiThread(() -> askDoubao(text));
        }

        @android.webkit.JavascriptInterface
        public void notify(String title, String body, String tag) {
            runOnUiThread(() -> {
                if (webNotice != null) {
                    webNotice.web(title, body, tag);
                }
            });
        }

        @android.webkit.JavascriptInterface
        public void permAsk(String kind) {
            runOnUiThread(() -> flashPerm(kind));
        }

        @android.webkit.JavascriptInterface
        public void mediaState(String title, boolean playing) {
            runOnUiThread(() -> {
                if (webNotice != null) {
                    webNotice.mediaState(title, playing);
                }
            });
        }
    }

    private String pageScript() {
        StringBuilder sb = new StringBuilder();
        String loc = Locations.script(this);
        if (loc != null && !loc.isEmpty()) {
            sb.append(loc).append('\n');
        }
        sb.append(SELECTION_SCRIPT).append('\n');
        sb.append(WEB_API_SCRIPT);
        return sb.toString();
    }

    private String unquoteJs(String json) {
        if (json == null) {
            return "";
        }
        try {
            return new org.json.JSONArray("[" + json + "]").optString(0);
        } catch (Throwable e) {
            return json;
        }
    }

    /** 无 Key 走分享给豆包 App，有 Key 打开内置面板。 */
    private void openDoubaoEntry() {
        if (Prefs.aiKey(this).trim().isEmpty()) {
            shareToDoubao(null);
        } else {
            showAiPanel(null);
        }
    }

    private void askDoubao(String text) {
        String t = text == null ? "" : text.trim();
        if (t.isEmpty()) {
            return;
        }
        if (Prefs.aiKey(this).trim().isEmpty()) {
            shareToDoubao(t);
        } else {
            showAiPanel(t);
        }
    }

    private void showAiPanel(String prefill) {
        if (ai == null) {
            ai = new AiAssistant(this, new AiAssistant.Host() {
                @Override
                public String pageTitle() {
                    return web == null || web.getTitle() == null ? "" : web.getTitle();
                }

                @Override
                public String pageUrl() {
                    return web == null || web.getUrl() == null ? "" : web.getUrl();
                }

                @Override
                public void readPage(AiAssistant.PageReader reader) {
                    if (web == null) {
                        reader.onPage("", "", "");
                        return;
                    }
                    final String title = web.getTitle() == null ? "" : web.getTitle();
                    final String url = web.getUrl() == null ? "" : web.getUrl();
                    try {
                        web.evaluateJavascript(
                                "(function(){var t=document.body?document.body.innerText:'';"
                                        + "return t.slice(0,8000);})()",
                                value -> reader.onPage(title, url, unquoteJs(value)));
                    } catch (Throwable e) {
                        reader.onPage(title, url, "");
                    }
                }

                @Override
                public void open(String url) {
                    openUrl(url);
                }

                @Override
                public void reload() {
                    if (web != null) {
                        web.reload();
                    }
                }

                @Override
                public void back() {
                    if (web != null && web.canGoBack()) {
                        web.goBack();
                    }
                }

                @Override
                public void action(String name) {
                    MainActivity.this.aiAction(name);
                }

                @Override
                public int dp(int value) {
                    return MainActivity.this.dp(value);
                }
            });
        }
        ai.show(prefill);
    }

    /** 把当前页面的标题、网址和正文（或选中文字）发给豆包 App。 */
    private void shareToDoubao(String selection) {
        String title = web == null || web.getTitle() == null ? "" : web.getTitle();
        String url = web == null || web.getUrl() == null ? "" : web.getUrl();
        if (selection == null || selection.trim().isEmpty()) {
            if (web != null && url != null && !url.isEmpty() && !"about:blank".equals(url)) {
                try {
                    web.evaluateJavascript(
                            "(function(){var t=document.body?document.body.innerText:'';"
                                    + "return t.slice(0,1000);})()",
                            value -> doShareToDoubao(title, url, unquoteJs(value)));
                    return;
                } catch (Throwable ignored) {
                    // 退化为只分享网址
                }
            }
        }
        doShareToDoubao(title, url, selection);
    }

    private void doShareToDoubao(String title, String url, String body) {
        StringBuilder sb = new StringBuilder();
        if (title != null && !title.trim().isEmpty()) {
            sb.append(title.trim()).append('\n');
        }
        if (url != null && !url.isEmpty() && !"about:blank".equals(url)) {
            sb.append(url).append('\n');
        }
        if (body != null && !body.trim().isEmpty()) {
            sb.append('\n').append(body.trim());
        }
        String payload = sb.toString().trim();
        if (payload.isEmpty()) {
            Toast.makeText(this, "当前没有可发给豆包的内容", Toast.LENGTH_SHORT).show();
            return;
        }
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(Intent.EXTRA_TEXT, payload);
        boolean installed = false;
        try {
            getPackageManager().getPackageInfo(DOUBAO_PKG, 0);
            installed = true;
        } catch (Throwable ignored) {
            // 没装豆包
        }
        try {
            if (installed) {
                send.setPackage(DOUBAO_PKG);
                startActivity(send);
            } else {
                startActivity(Intent.createChooser(send, "发给豆包"));
            }
        } catch (Throwable e) {
            try {
                startActivity(Intent.createChooser(send, "发给豆包"));
            } catch (Throwable ignored) {
                Toast.makeText(this, "没有可用的分享目标", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private View buildDoubaoCell() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);

        FrameLayout iconWrap = new FrameLayout(this);
        iconWrap.setLayoutParams(new LinearLayout.LayoutParams(dp(52), dp(52)));

        View circle = new View(this);
        GradientDrawable gd = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF6C8BFF, 0xFF3D5BE0});
        gd.setShape(GradientDrawable.OVAL);
        circle.setBackground(gd);
        iconWrap.addView(circle, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        TextView letter = new TextView(this);
        letter.setText("豆");
        letter.setTextColor(Color.WHITE);
        letter.setTextSize(19);
        letter.setTypeface(Typeface.DEFAULT_BOLD);
        letter.setGravity(Gravity.CENTER);
        iconWrap.addView(letter, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        box.addView(iconWrap);

        TextView label = new TextView(this);
        label.setText("豆包");
        label.setTextColor(Color.WHITE);
        label.setTextSize(11);
        label.setSingleLine(true);
        label.setGravity(Gravity.CENTER);
        label.setShadowLayer(6f, 0f, 1f, 0x66000000);
        LinearLayout.LayoutParams labelLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        labelLp.topMargin = dp(7);
        box.addView(label, labelLp);

        box.setOnClickListener(v -> {
            if (Prefs.aiKey(this).trim().isEmpty()) {
                openUrl(DOUBAO_CHAT);
            } else {
                showAiPanel(null);
            }
        });
        return box;
    }

    // ==================== 每日一言 ====================

    private TextView dailyQuote;

    private void initDailyQuote() {
        dailyQuote = findViewById(R.id.daily_quote);
        java.util.List<String> cached = readQuotes();
        if (!cached.isEmpty()) {
            showQuote(cached);
        }
        new Thread(() -> {
            java.util.List<String> remote = fetchQuotes();
            if (remote != null && !remote.isEmpty()) {
                writeQuotes(remote);
                runOnUiThread(() -> showQuote(remote));
            }
        }).start();
    }

    private void showQuote(java.util.List<String> list) {
        if (dailyQuote == null || list.isEmpty()) {
            return;
        }
        long day = java.time.LocalDate.now().toEpochDay();
        int index = (int) Math.floorMod(day, (long) list.size());
        dailyQuote.setText(list.get(index));
        dailyQuote.setVisibility(View.VISIBLE);
    }

    private java.util.List<String> readQuotes() {
        java.util.List<String> list = new java.util.ArrayList<>();
        java.io.File file = new java.io.File(getFilesDir(), "quotes.txt");
        if (!file.exists()) {
            return list;
        }
        try (java.io.BufferedReader br = new java.io.BufferedReader(
                new java.io.InputStreamReader(new java.io.FileInputStream(file), "UTF-8"))) {
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (!line.isEmpty()) {
                    list.add(line);
                }
            }
        } catch (Throwable ignored) {
            // 读失败就用空列表
        }
        return list;
    }

    private void writeQuotes(java.util.List<String> list) {
        try (java.io.FileOutputStream out = new java.io.FileOutputStream(
                new java.io.File(getFilesDir(), "quotes.txt"))) {
            StringBuilder sb = new StringBuilder();
            for (String q : list) {
                sb.append(q).append('\n');
            }
            out.write(sb.toString().getBytes("UTF-8"));
        } catch (Throwable ignored) {
            // 缓存写失败不影响显示
        }
    }

    private java.util.List<String> fetchQuotes() {
        java.net.HttpURLConnection c = null;
        try {
            String url = "https://raw.githubusercontent.com/LinDS-9A/SimpleBrowser/main/quotes.csv";
            c = (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
            c.setConnectTimeout(8000);
            c.setReadTimeout(8000);
            if (c.getResponseCode() != 200) {
                return null;
            }
            java.util.List<String> list = new java.util.ArrayList<>();
            try (java.io.BufferedReader br = new java.io.BufferedReader(
                    new java.io.InputStreamReader(c.getInputStream(), "UTF-8"))) {
                String line;
                while ((line = br.readLine()) != null) {
                    line = line.trim();
                    if (line.isEmpty() || line.startsWith("#")) {
                        continue;
                    }
                    int comma = line.indexOf(',');
                    if (comma > 0 && comma <= 6) {
                        line = line.substring(comma + 1).trim();
                    }
                    if (!line.isEmpty()) {
                        list.add(line);
                    }
                }
            }
            return list;
        } catch (Throwable e) {
            return null;
        } finally {
            if (c != null) {
                c.disconnect();
            }
        }
    }

    private void openUrl(String url) {
        if (url == null || url.isEmpty()) {
            return;
        }
        showBrowser();
        errorView.setVisibility(View.GONE);
        web.setVisibility(View.VISIBLE);
        urlBar.setText(displayUrl(url));
        lastUrls.put(web, url);
        pendingUrls.put(web, url);
        web.loadUrl(url);
        saveTabs();
    }

    private boolean looksLikeUrl(String q) {
        if (q.contains(" ")) {
            return false;
        }
        if (q.matches("\\d+\\.\\d+")) {
            return false;
        }
        String host = q.split("[/?#]")[0].toLowerCase();
        if (host.equals("localhost")) {
            return true;
        }
        String noPort = host.replaceAll(":\\d+$", "");
        if (noPort.matches("\\d{1,3}(\\.\\d{1,3}){3}")) {
            return true;
        }
        return host.matches("[^\\s]+(\\.[^\\s.]{2,})+(:\\d+)?")
                && !host.matches(".*[\\u4e00-\\u9fa5].*");
    }

    private boolean openExternal(Uri uri) {
        String scheme = uri.getScheme();
        if (scheme == null || "http".equals(scheme) || "https".equals(scheme)
                || "about".equals(scheme) || "data".equals(scheme)) {
            return false;
        }
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, uri));
        } catch (Exception ignored) {
            // 无可用应用时忽略
        }
        return true;
    }

    private String displayUrl(String raw) {
        if (raw == null) {
            return "";
        }
        if (raw.startsWith("https://")) {
            return raw.substring(8);
        }
        return raw;
    }

    // ==================== 收藏夹 ====================

    private void openBookmarks() {
        startActivityForResult(new Intent(this, BookmarksActivity.class), RC_BOOKMARKS);
    }

    private void toggleBookmark() {
        if (web == null) {
            Toast.makeText(this, "当前没有打开的网页", Toast.LENGTH_SHORT).show();
            return;
        }
        String url = web.getUrl();
        if (url == null || url.isEmpty() || url.startsWith("about:")) {
            Toast.makeText(this, "当前页面不能收藏", Toast.LENGTH_SHORT).show();
            return;
        }
        if (Bookmarks.contains(this, url)) {
            Bookmarks.remove(this, url);
            Toast.makeText(this, "已取消收藏", Toast.LENGTH_SHORT).show();
        } else {
            String title = web.getTitle();
            Bookmarks.add(this, title == null ? "" : title.trim(), url);
            Toast.makeText(this, "已收藏到收藏夹", Toast.LENGTH_SHORT).show();
        }
        refreshBookmarkIcon();
    }

    private void refreshBookmarkIcon() {
        if (btnBookmark == null) {
            return;
        }
        String url = web == null ? null : web.getUrl();
        boolean marked = url != null && Bookmarks.contains(this, url);
        btnBookmark.setImageResource(marked ? R.drawable.ic_star_filled : R.drawable.ic_star);
    }

    // ==================== 设置与代理 ====================

    private void openSettings() {
        Intent intent = new Intent(this, SettingsActivity.class);
        String currentUrl = web == null ? null : web.getUrl();
        String currentTitle = web == null ? null : web.getTitle();
        intent.putExtra("current_url", currentUrl == null ? "" : currentUrl);
        intent.putExtra("current_title", currentTitle == null ? "" : currentTitle);
        startActivityForResult(intent, RC_SETTINGS);
    }

    private boolean supportsProxyOverride() {
        try {
            return WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE);
        } catch (Throwable t) {
            return false;
        }
    }

    private void applyProxy(boolean reloadAfter) {
        int mode = Prefs.proxyMode(this);
        int type = Prefs.proxyType(this);
        if (!proxySupported) {
            if (mode != Prefs.MODE_SYSTEM) {
                Toast.makeText(this, "当前系统 WebView 不支持应用内代理", Toast.LENGTH_LONG).show();
            }
            return;
        }
        stopLocalProxy();

        ProxyController controller = ProxyController.getInstance();
        if (mode != Prefs.MODE_SYSTEM && type == Prefs.PROXY_NONE) {
            controller.clearProxyOverride(mainExecutor, () -> {
                if (reloadAfter) {
                    Toast.makeText(this, "还没选择代理协议，请到设置里配置代理服务器",
                            Toast.LENGTH_LONG).show();
                    reloadNow();
                }
            });
            return;
        }
        if (mode == Prefs.MODE_SYSTEM) {
            controller.clearProxyOverride(mainExecutor, () -> {
                if (reloadAfter) {
                    Toast.makeText(this, mode == Prefs.MODE_SYSTEM
                            ? "已切换为系统网络，全部直连"
                            : "已关闭代理，使用直连", Toast.LENGTH_SHORT).show();
                    reloadNow();
                }
            });
            return;
        }

        String host = Prefs.proxyHost(this);
        int port = Prefs.proxyPort(this);
        if (host.isEmpty() || port <= 0) {
            controller.clearProxyOverride(mainExecutor, () -> {
                if (reloadAfter) {
                    Toast.makeText(this, "还没配置代理服务器，请先到设置里填写",
                            Toast.LENGTH_LONG).show();
                }
            });
            return;
        }

        final String user = Prefs.proxyUser(this);
        final String pass = Prefs.proxyPass(this);
        final int proxyType = type;
        final int proxyMode = mode;
        final java.util.List<String> rules = mode == Prefs.MODE_WHITELIST
                ? Prefs.proxyWhitelist(this) : null;
        final boolean reload = reloadAfter;

        // 本地转发端口要在后台线程启动（主线程禁止网络操作）
        new Thread(() -> {
            LocalProxy lp = new LocalProxy(proxyType, host, port, user, pass, rules);
            int localPort;
            try {
                localPort = lp.start();
            } catch (Exception e) {
                String msg = e.getClass().getSimpleName()
                        + (e.getMessage() == null ? "" : "：" + e.getMessage());
                mainExecutor.execute(() -> Toast.makeText(this,
                        "本地转发启动失败 " + msg, Toast.LENGTH_LONG).show());
                return;
            }
            localProxy = lp;

            String rule = "socks5://127.0.0.1:" + localPort;
            ProxyConfig config = new ProxyConfig.Builder().addProxyRule(rule).build();
            mainExecutor.execute(() -> {
                try {
                    controller.setProxyOverride(config, mainExecutor, () -> {
                        if (reload) {
                            if (proxyMode == Prefs.MODE_WHITELIST) {
                                int count = rules == null ? 0 : rules.size();
                                Toast.makeText(this, count == 0
                                        ? "白名单代理已启用，但白名单为空（等于直连）"
                                        : "白名单代理已启用，" + count + " 个域名走代理",
                                        Toast.LENGTH_SHORT).show();
                            } else {
                                String kind = proxyType == Prefs.PROXY_HTTP ? "HTTP" : "SOCKS5";
                                Toast.makeText(this, kind + " 全局代理已启用（本地转发 "
                                        + host + ":" + port + "）", Toast.LENGTH_SHORT).show();
                            }
                            reloadNow();
                        }
                    });
                } catch (Throwable t) {
                    Toast.makeText(this, "代理设置失败：" + t.getClass().getSimpleName(),
                            Toast.LENGTH_LONG).show();
                }
            });
        }, "proxy-apply").start();
    }

    private void stopLocalProxy() {
        LocalProxy lp = localProxy;
        localProxy = null;
        if (lp != null) {
            lp.stop();
        }
    }

    private void reloadNow() {
        if (!showingHome && web != null) {
            rebuildWebView();
        }
    }

    /** 代理变更后重建 WebView，避免旧网络上下文继续走直连。 */
    private void rebuildWebView() {
        if (tabs.isEmpty()) {
            newTab(null);
            return;
        }
        int index = currentTabIndex;
        String current = web == null ? null : web.getUrl();
        boolean inc = index < tabIncognito.size() && tabIncognito.get(index);
        WebView old = tabs.remove(index);
        if (index < tabIncognito.size()) {
            tabIncognito.remove(index);
        }
        webContainer.removeView(old);
        try {
            old.stopLoading();
            old.setWebChromeClient(null);
            old.setWebViewClient(null);
            old.destroy();
        } catch (Throwable ignored) {
            // 已销毁时忽略
        }

        GestureWebView fresh = new GestureWebView(this);
        fresh.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        fresh.setVisibility(View.GONE);
        webContainer.addView(fresh, 0);
        setupWebView(fresh);
        tabs.add(index, fresh);
        tabIncognito.add(index, inc);
        switchTab(index);
        applyInsets();
        if (current != null && !current.isEmpty()) {
            fresh.loadUrl(current);
        }
    }

    // ==================== 通用 ====================

    private void hideKeyboard() {
        InputMethodManager imm =
                (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) {
            imm.hideSoftInputFromWindow(urlBar.getWindowToken(), 0);
            imm.hideSoftInputFromWindow(homeSearch.getWindowToken(), 0);
        }
    }

    @Override
    public void onBackPressed() {
        if (customView != null) {
            exitFullscreen();
            return;
        }
        if (!showingHome) {
            if (web.canGoBack()) {
                web.goBack();
                syncNav();
                return;
            }
            showHome();
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastBackPressed < 2000) {
            finish();
            return;
        }
        lastBackPressed = now;
        Toast.makeText(this, R.string.exit_hint, Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        applyTheme();
        updateSystemBars();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        saveTabs();
        if (web != null) {
            web.saveState(outState);
        }
        outState.putBoolean("home", showingHome);
    }

    @Override
    public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        // 系统在回收后台进程前会发这个回调，趁机把标签写到磁盘
        if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
            saveTabs();
        }
    }

    @Override
    protected void onDestroy() {
        try {
            if (mediaReceiver != null) {
                unregisterReceiver(mediaReceiver);
            }
            if (permHandler != null) {
                permHandler.removeCallbacks(permTick);
            }
        } catch (Throwable ignored) {
            // 已取消
        }
        stopLocalProxy();
        for (WebView w : tabs) {
            try {
                w.stopLoading();
                w.setWebChromeClient(null);
                w.setWebViewClient(null);
                w.destroy();
            } catch (Throwable ignored) {
                // 单个标签销毁失败不影响其他
            }
        }
        tabs.clear();
        web = null;
        super.onDestroy();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
