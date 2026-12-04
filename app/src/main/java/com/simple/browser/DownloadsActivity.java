package com.simple.browser;

import android.content.Context;

import android.app.Activity;
import android.app.DownloadManager;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 应用内下载管理：进度、暂停 / 继续、取消、打开。 */
public class DownloadsActivity extends Activity {

    private DownloadManager manager;
    private LinearLayout container;
    private TextView empty;
    private ScrollView scroll;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean ticking;

    private boolean hasRunning;

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            if (!ticking) {
                return;
            }
            refresh();
            if (ticking && hasRunning) {
                handler.postDelayed(this, 800);
            }
        }
    };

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
        setContentView(R.layout.activity_downloads);

        manager = (DownloadManager) getSystemService(DOWNLOAD_SERVICE);
        container = findViewById(R.id.dl_container);
        empty = findViewById(R.id.dl_empty);
        scroll = findViewById(R.id.dl_scroll);

        ((ImageButton) findViewById(R.id.btn_dl_back)).setOnClickListener(v -> finish());
    }

    @Override
    protected void onResume() {
        super.onResume();
        ticking = true;
        handler.removeCallbacks(ticker);
        handler.post(ticker);
    }

    @Override
    protected void onPause() {
        super.onPause();
        ticking = false;
        handler.removeCallbacks(ticker);
    }

    private static class Row {
        int status;
        long downloaded;
        long total;
        String localUri;
        int reason;
    }

    private void refresh() {
        List<DownloadStore.Item> items = DownloadStore.load(this);
        boolean running = false;
        Map<Long, Row> rows = queryAll();

        int scrollY = scroll.getScrollY();
        container.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(this);

        if (items.isEmpty()) {
            empty.setVisibility(View.VISIBLE);
            hasRunning = false;
            return;
        }
        empty.setVisibility(View.GONE);

        for (DownloadStore.Item item : items) {
            Row row = item.id > 0 ? rows.get(item.id) : null;
            View card = inflater.inflate(R.layout.item_download, container, false);
            TextView name = card.findViewById(R.id.dl_name);
            TextView status = card.findViewById(R.id.dl_status);
            TextView action = card.findViewById(R.id.dl_action);
            TextView action2 = card.findViewById(R.id.dl_action2);
            ProgressBar bar = card.findViewById(R.id.dl_progress);

            name.setText(item.name);

            if (row == null) {
                bar.setProgress(0);
                status.setText(item.id > 0 ? "任务已被系统移除" : "已暂停，点「继续」重新下载");
                action.setText("继续");
                action2.setText("删除");
                action.setOnClickListener(v -> resume(item));
                action2.setOnClickListener(v -> delete(item));
            } else if (row.status == DownloadManager.STATUS_SUCCESSFUL) {
                bar.setProgress(100);
                status.setText("已完成 · " + size(row.total));
                action.setText("打开");
                action2.setText("删除");
                action.setOnClickListener(v -> open(item));
                action2.setOnClickListener(v -> delete(item));
            } else if (row.status == DownloadManager.STATUS_FAILED) {
                bar.setProgress(0);
                status.setText("下载失败" + reasonText(row.reason));
                action.setText("重试");
                action2.setText("删除");
                action.setOnClickListener(v -> resume(item));
                action2.setOnClickListener(v -> delete(item));
            } else {
                running = true;
                int percent = row.total > 0 ? (int) (row.downloaded * 100 / row.total) : 0;
                bar.setProgress(percent);
                if (row.status == DownloadManager.STATUS_PAUSED) {
                    status.setText("已暂停 " + percent + "%");
                } else if (row.total > 0) {
                    status.setText("正在下载 " + percent + "% · " + size(row.downloaded) + " / " + size(row.total));
                } else {
                    status.setText("正在下载 · 已下载 " + size(row.downloaded));
                }
                action.setText("暂停");
                action2.setText("取消");
                action.setOnClickListener(v -> pause(item, row));
                action2.setOnClickListener(v -> delete(item));
            }

            container.addView(card);
        }

        scroll.scrollTo(0, scrollY);
        this.hasRunning = running;
    }

    private Map<Long, Row> queryAll() {
        Map<Long, Row> map = new HashMap<>();
        Cursor cursor = null;
        try {
            cursor = manager.query(new DownloadManager.Query());
            if (cursor == null) {
                return map;
            }
            int idCol = cursor.getColumnIndex(DownloadManager.COLUMN_ID);
            int statusCol = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS);
            int downCol = cursor.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR);
            int totalCol = cursor.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES);
            int uriCol = cursor.getColumnIndex(DownloadManager.COLUMN_LOCAL_URI);
            int reasonCol = cursor.getColumnIndex(DownloadManager.COLUMN_REASON);
            while (cursor.moveToNext()) {
                Row row = new Row();
                row.status = statusCol >= 0 ? cursor.getInt(statusCol) : 0;
                row.downloaded = downCol >= 0 ? cursor.getLong(downCol) : 0;
                row.total = totalCol >= 0 ? cursor.getLong(totalCol) : 0;
                row.localUri = uriCol >= 0 ? cursor.getString(uriCol) : null;
                row.reason = reasonCol >= 0 ? cursor.getInt(reasonCol) : 0;
                map.put(cursor.getLong(idCol), row);
            }
        } catch (Exception ignored) {
            // 查询失败按空处理
        } finally {
            if (cursor != null) {
                cursor.close();
            }
        }
        return map;
    }

    private void pause(DownloadStore.Item item, Row row) {
        try {
            manager.remove(item.id);
        } catch (Exception ignored) {
            // 忽略
        }
        DownloadStore.setId(this, item.url, 0);
        Toast.makeText(this, "已暂停，继续时会从头下载", Toast.LENGTH_SHORT).show();
        refresh();
    }

    private void resume(DownloadStore.Item item) {
        try {
            DownloadManager.Request request = new DownloadManager.Request(Uri.parse(item.url));
            if (item.mime != null && !item.mime.isEmpty()) {
                request.setMimeType(item.mime);
            }
            if (item.ua != null && !item.ua.isEmpty()) {
                request.addRequestHeader("User-Agent", item.ua);
            }
            request.setTitle(item.name);
            request.setNotificationVisibility(
                    DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, item.name);
            long newId = manager.enqueue(request);
            DownloadStore.setId(this, item.url, newId);
            Toast.makeText(this, "已重新开始下载", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "无法继续：" + e.getMessage(), Toast.LENGTH_LONG).show();
        }
        refresh();
    }

    private void delete(DownloadStore.Item item) {
        if (item.id > 0) {
            try {
                manager.remove(item.id);
            } catch (Exception ignored) {
                // 已经不存在
            }
        }
        DownloadStore.remove(this, item.url);
        refresh();
    }

    private void open(DownloadStore.Item item) {
        try {
            Uri uri = manager.getUriForDownloadedFile(item.id);
            if (uri == null) {
                Toast.makeText(this, "文件已不存在", Toast.LENGTH_SHORT).show();
                return;
            }
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri, item.mime == null || item.mime.isEmpty()
                    ? "*/*" : item.mime);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(this, "没有能打开该文件的应用", Toast.LENGTH_SHORT).show();
        }
    }

    private String size(long bytes) {
        if (bytes <= 0) {
            return "0 B";
        }
        if (bytes < 1024) {
            return bytes + " B";
        }
        double kb = bytes / 1024.0;
        if (kb < 1024) {
            return String.format("%.0f KB", kb);
        }
        double mb = kb / 1024.0;
        if (mb < 1024) {
            return String.format("%.1f MB", mb);
        }
        return String.format("%.2f GB", mb / 1024.0);
    }

    private String reasonText(int reason) {
        switch (reason) {
            case DownloadManager.ERROR_INSUFFICIENT_SPACE:
                return "（存储空间不足）";
            case DownloadManager.ERROR_FILE_ERROR:
                return "（文件写入失败）";
            case DownloadManager.ERROR_HTTP_DATA_ERROR:
            case DownloadManager.ERROR_UNHANDLED_HTTP_CODE:
                return "（服务器返回异常）";
            case DownloadManager.ERROR_CANNOT_RESUME:
                return "（无法续传）";
            case DownloadManager.ERROR_TOO_MANY_REDIRECTS:
                return "（重定向过多）";
            case DownloadManager.ERROR_UNKNOWN:
                return "（未知原因，可能是网络中断）";
            default:
                return "（错误 " + reason + "）";
        }
    }
}
