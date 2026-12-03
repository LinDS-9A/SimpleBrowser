package com.simple.browser;

import android.app.Activity;
import android.app.Dialog;
import android.content.Intent;
import android.net.Uri;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** 浏览历史：圆角气泡卡片列表，点按任意一条打开网页。 */
public final class HistoryList {

    public interface Opener {
        void open(String url);
    }

    private HistoryList() {
    }

    /** opener 传 null 时用外部浏览器打开。 */
    public static void show(Activity activity, Opener opener, Runnable onClear) {
        java.util.List<History.Entry> entries = History.load(activity);
        if (entries.isEmpty()) {
            Toast.makeText(activity, "暂无浏览记录", Toast.LENGTH_SHORT).show();
            return;
        }
        final java.util.List<History.Entry> shown =
                entries.size() > 60 ? entries.subList(0, 60) : entries;

        LinearLayout column = new LinearLayout(activity);
        column.setOrientation(LinearLayout.VERTICAL);
        LayoutInflater inflater = LayoutInflater.from(activity);
        final Dialog[] holder = new Dialog[1];

        for (History.Entry entry : shown) {
            View card = inflater.inflate(R.layout.item_history, column, false);
            TextView title = card.findViewById(R.id.hist_title);
            TextView url = card.findViewById(R.id.hist_url);
            title.setText(TextUtils.isEmpty(entry.title) ? Shortcuts.hostOf(entry.url) : entry.title);
            url.setText(entry.url);
            card.setOnClickListener(v -> {
                if (holder[0] != null) {
                    holder[0].dismiss();
                }
                if (opener != null) {
                    opener.open(entry.url);
                    return;
                }
                try {
                    Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(entry.url));
                    activity.startActivity(intent);
                } catch (Exception e) {
                    Toast.makeText(activity, "打开失败", Toast.LENGTH_SHORT).show();
                }
            });
            column.addView(card);
        }

        ScrollView scroll = new ScrollView(activity);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(column);

        Dialog dialog = SheetDialog.build(activity, "浏览历史", scroll,
                new String[]{"关闭", "清空"},
                new Runnable[]{null, () -> {
                    History.clear(activity);
                    if (onClear != null) {
                        onClear.run();
                    }
                    Toast.makeText(activity, "历史已清空", Toast.LENGTH_SHORT).show();
                }});
        holder[0] = dialog;
    }
}
