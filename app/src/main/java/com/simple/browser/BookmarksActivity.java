package com.simple.browser;

import android.content.Context;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

/** 收藏夹页面：卡片列表，点按返回主页在浏览器中打开。 */
public class BookmarksActivity extends Activity {

    public static final String EXTRA_URL = "bookmark_url";

    private LinearLayout container;
    private TextView empty;
    private ScrollView scroll;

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
        setContentView(R.layout.activity_bookmarks);

        container = findViewById(R.id.bm_container);
        empty = findViewById(R.id.bm_empty);
        scroll = findViewById(R.id.bm_scroll);
        ((ImageButton) findViewById(R.id.btn_bm_back)).setOnClickListener(v -> finish());
        render();
    }

    private void render() {
        List<Bookmarks.Item> items = Bookmarks.load(this);
        int scrollY = scroll.getScrollY();
        container.removeAllViews();
        if (items.isEmpty()) {
            empty.setVisibility(View.VISIBLE);
            return;
        }
        empty.setVisibility(View.GONE);

        LayoutInflater inflater = LayoutInflater.from(this);
        for (Bookmarks.Item item : items) {
            View card = inflater.inflate(R.layout.item_bookmark, container, false);
            TextView title = card.findViewById(R.id.bm_title);
            TextView url = card.findViewById(R.id.bm_url);
            title.setText(TextUtils.isEmpty(item.name) ? Shortcuts.hostOf(item.url) : item.name);
            url.setText(item.url);
            card.setOnClickListener(v -> {
                Intent intent = new Intent(this, MainActivity.class);
                intent.putExtra("open_url", item.url);
                intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                startActivity(intent);
                finish();
            });
            card.findViewById(R.id.bm_delete).setOnClickListener(v -> {
                Bookmarks.remove(this, item.url);
                Toast.makeText(this, "已从收藏夹移除", Toast.LENGTH_SHORT).show();
                render();
            });
            container.addView(card);
        }
        scroll.scrollTo(0, scrollY);
    }
}
