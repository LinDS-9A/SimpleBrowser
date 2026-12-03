package com.simple.browser;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/** 极简广告域名拦截表：命中就直接返回空内容。 */
public final class AdBlock {

    private static final Set<String> HOSTS = new HashSet<>(Arrays.asList(
            "doubleclick.net", "googleadservices.com", "googlesyndication.com",
            "google-analytics.com", "googletagmanager.com", "adservice.google.com",
            "adsystem.com", "amazon-adsystem.com", "adnxs.com", "appnexus.com",
            "criteo.com", "criteo.net", "taboola.com", "outbrain.com", "moatads.com",
            "scorecardresearch.com", "quantserve.com", "rubiconproject.com",
            "pubmatic.com", "openx.net", "adform.net", "smartadserver.com",
            "media.net", "adsafeprotected.com", "adsrvr.org", "casalemedia.com",
            "yieldmo.com", "sharethrough.com", "teads.tv", "bidswitch.net",
            "adcolony.com", "unityads.unity3d.com", "applovin.com", "inmobi.com",
            "mopub.com", "chartboost.com", "vungle.com", "ironsrc.com",
            "umeng.com", "cnzz.com", "cpro.baidu.com", "pos.baidu.com",
            "tanx.com", "alimama.com", "gdt.qq.com", "e.qq.com",
            "miui.com/ad", "admaster.com.cn", "miaozhen.com"
    ));

    private AdBlock() {
    }

    public static boolean blocked(String url) {
        String host = hostOf(url);
        if (host.isEmpty()) {
            return false;
        }
        if (HOSTS.contains(host)) {
            return true;
        }
        for (String blocked : HOSTS) {
            if (host.endsWith("." + blocked)) {
                return true;
            }
        }
        return false;
    }

    private static String hostOf(String url) {
        try {
            android.net.Uri uri = android.net.Uri.parse(url);
            String host = uri.getHost();
            return host == null ? "" : host.toLowerCase();
        } catch (Exception e) {
            return "";
        }
    }
}
