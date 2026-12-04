package com.simple.browser;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.Icon;
import android.os.Build;

/**
 * 网页通知与媒体播放通知：网页通过浏览器弹系统通知，网页视频/音乐播放时在通知栏显示播放器。
 */
public class WebNotice {

    public static final String CH_WEB = "web_pages";
    public static final String CH_MEDIA = "media_playback";
    public static final String ACTION_TOGGLE = "com.simple.browser.MEDIA_TOGGLE";

    private static final int ID_MEDIA = 1001;

    private final Context ctx;
    private boolean playing;
    private String title = "网页媒体";

    public WebNotice(Context ctx) {
        this.ctx = ctx;
        buildChannels();
    }

    private NotificationManager nm() {
        return (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
    }

    private void buildChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return;
        }
        NotificationManager m = nm();
        NotificationChannel web = new NotificationChannel(CH_WEB, "网页通知",
                NotificationManager.IMPORTANCE_DEFAULT);
        web.setDescription("网站通过浏览器推送的通知");
        m.createNotificationChannel(web);
        NotificationChannel media = new NotificationChannel(CH_MEDIA, "媒体播放",
                NotificationManager.IMPORTANCE_LOW);
        media.setDescription("网页播放视频或音乐时的播放控制");
        media.setShowBadge(false);
        m.createNotificationChannel(media);
    }

    private PendingIntent openIntent() {
        Intent i = new Intent(ctx, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }
        return PendingIntent.getActivity(ctx, 0, i, flags);
    }

    private PendingIntent toggleIntent() {
        Intent i = new Intent(ACTION_TOGGLE).setPackage(ctx.getPackageName());
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }
        return PendingIntent.getBroadcast(ctx, 1, i, flags);
    }

    private Notification.Builder builder(String channel) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            return new Notification.Builder(ctx, channel);
        }
        return new Notification.Builder(ctx);
    }

    /** 网页主动弹出的通知（new Notification / showNotification）。 */
    public void web(String nTitle, String nBody, String tag) {
        try {
            String t = nTitle == null ? "" : nTitle.trim();
            if (t.isEmpty()) {
                t = "网页通知";
            }
            String body = nBody == null ? "" : nBody;
            Notification.Builder b = builder(CH_WEB);
            b.setSmallIcon(R.drawable.ic_perm_bell)
                    .setContentTitle(t)
                    .setContentText(body)
                    .setStyle(new Notification.BigTextStyle().bigText(body))
                    .setAutoCancel(true)
                    .setWhen(System.currentTimeMillis())
                    .setContentIntent(openIntent());
            int id = tag == null || tag.isEmpty()
                    ? (int) (System.currentTimeMillis() % 100000)
                    : tag.hashCode();
            nm().notify(id, b.build());
        } catch (Throwable ignored) {
            // 通知失败不影响浏览
        }
    }

    /** 媒体开始或暂停；title 留空时沿用上一次标题。 */
    public void mediaState(String t, boolean isPlaying) {
        if (t != null && !t.trim().isEmpty()) {
            title = t.trim();
        }
        playing = isPlaying;
        showMedia(isPlaying ? "正在播放" : "已暂停");
    }

    public void mediaStop() {
        playing = false;
        try {
            nm().cancel(ID_MEDIA);
        } catch (Throwable ignored) {
            // 已取消
        }
    }

    public boolean isPlaying() {
        return playing;
    }

    private void showMedia(String state) {
        try {
            Notification.Builder b = builder(CH_MEDIA);
            b.setSmallIcon(R.drawable.ic_music)
                    .setContentTitle(title)
                    .setContentText(state)
                    .setOngoing(true)
                    .setOnlyAlertOnce(true)
                    .setContentIntent(openIntent());
            Icon icon = Icon.createWithResource(ctx, playing ? R.drawable.ic_pause : R.drawable.ic_play);
            b.addAction(new Notification.Action.Builder(icon, playing ? "暂停" : "播放",
                    toggleIntent()).build());
            b.setStyle(new Notification.MediaStyle().setShowActionsInCompactView(0));
            nm().notify(ID_MEDIA, b.build());
        } catch (Throwable ignored) {
            // 通知失败不影响播放
        }
    }
}
