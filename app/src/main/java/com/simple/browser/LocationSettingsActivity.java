package com.simple.browser;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.os.Bundle;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/** 位置模拟管理页：添加、删除、选择要模拟的坐标。 */
public class LocationSettingsActivity extends Activity {

    private List<Locations.Item> items;
    private LinearLayout listBox;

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
        items = Locations.load(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(getResources().getColor(R.color.page_bg));
        root.setFitsSystemWindows(true);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(6), 0, dp(16), 0);
        bar.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(58)));

        ImageButton back = new ImageButton(this);
        back.setBackgroundResource(R.drawable.bg_icon_button);
        back.setImageResource(R.drawable.ic_back);
        back.setContentDescription("返回");
        back.setPadding(dp(10), dp(10), dp(10), dp(10));
        back.setScaleType(ImageView.ScaleType.FIT_CENTER);
        back.setOnClickListener(v -> finish());
        bar.addView(back, new LinearLayout.LayoutParams(dp(38), dp(38)));

        TextView title = new TextView(this);
        title.setText("位置模拟");
        title.setTextSize(22);
        title.setTextColor(getResources().getColor(R.color.ink));
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        titleLp.leftMargin = dp(6);
        bar.addView(title, titleLp);
        root.addView(bar);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        scroll.setVerticalScrollBarEnabled(false);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(0, 0, 0, dp(28));
        scroll.addView(content, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView desc = new TextView(this);
        desc.setText("网页请求定位时返回选中的坐标，不修改系统定位。添加后可在网页右上角工具菜单里切换或关闭。");
        desc.setTextSize(12);
        desc.setTextColor(getResources().getColor(R.color.hint));
        desc.setLineSpacing(dp(3), 1f);
        desc.setPadding(dp(22), 0, dp(22), dp(12));
        content.addView(desc);

        listBox = new LinearLayout(this);
        listBox.setOrientation(LinearLayout.VERTICAL);
        listBox.setBackgroundResource(R.drawable.bg_card);
        LinearLayout.LayoutParams boxLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        boxLp.leftMargin = dp(16);
        boxLp.rightMargin = dp(16);
        content.addView(listBox, boxLp);

        root.addView(scroll);
        setContentView(root);
        render();
    }

    private void render() {
        listBox.removeAllViews();
        int current = Locations.index(this);

        // 首行：关闭模拟
        LinearLayout offRow = new LinearLayout(this);
        offRow.setOrientation(LinearLayout.HORIZONTAL);
        offRow.setGravity(Gravity.CENTER_VERTICAL);
        offRow.setBackgroundResource(R.drawable.bg_row);
        offRow.setClickable(true);
        offRow.setFocusable(true);
        offRow.setPadding(dp(16), 0, dp(16), 0);
        offRow.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(60)));

        LinearLayout offTexts = new LinearLayout(this);
        offTexts.setOrientation(LinearLayout.VERTICAL);
        TextView offName = new TextView(this);
        offName.setText((current < 0 ? "● " : "   ") + "关闭位置模拟");
        offName.setTextSize(15);
        offName.setTextColor(getResources().getColor(R.color.ink));
        offTexts.addView(offName);
        TextView offHint = new TextView(this);
        offHint.setText("网页使用真实定位");
        offHint.setTextSize(11);
        offHint.setTextColor(getResources().getColor(R.color.hint));
        offTexts.addView(offHint);
        offRow.addView(offTexts, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        offRow.setOnClickListener(v -> {
            Locations.setIndex(this, -1);
            setResult(RESULT_OK);
            toast("已关闭位置模拟");
            finish();
        });
        listBox.addView(offRow);

        View offLine = new View(this);
        offLine.setBackgroundColor(getResources().getColor(R.color.sep));
        LinearLayout.LayoutParams offLineLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(1) / 2));
        offLineLp.leftMargin = dp(16);
        offLineLp.rightMargin = dp(16);
        offLine.setLayoutParams(offLineLp);
        listBox.addView(offLine);
        for (int i = 0; i < items.size(); i++) {
            final int index = i;
            Locations.Item item = items.get(i);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackgroundResource(R.drawable.bg_row);
            row.setClickable(true);
            row.setFocusable(true);
            row.setPadding(dp(16), 0, dp(8), 0);
            row.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(60)));

            LinearLayout texts = new LinearLayout(this);
            texts.setOrientation(LinearLayout.VERTICAL);
            TextView name = new TextView(this);
            name.setText((index == current ? "● " : "   ") + item.name);
            name.setTextSize(15);
            name.setTextColor(getResources().getColor(R.color.ink));
            name.setSingleLine(true);
            name.setEllipsize(TextUtils.TruncateAt.END);
            texts.addView(name);
            TextView coord = new TextView(this);
            coord.setText(item.lat + ", " + item.lon);
            coord.setTextSize(11);
            coord.setTextColor(getResources().getColor(R.color.hint));
            texts.addView(coord);
            row.addView(texts, new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            ImageButton del = new ImageButton(this);
            del.setBackgroundResource(R.drawable.bg_icon_button);
            del.setImageResource(R.drawable.ic_close);
            del.setPadding(dp(9), dp(9), dp(9), dp(9));
            del.setScaleType(ImageView.ScaleType.FIT_CENTER);
            del.setContentDescription("删除");
            del.setOnClickListener(v -> {
                if (index >= 0 && index < items.size()) {
                    items.remove(index);
                    Locations.save(this, items);
                    if (Locations.index(this) == index) {
                        Locations.setIndex(this, -1);
                    } else if (Locations.index(this) > index) {
                        Locations.setIndex(this, Locations.index(this) - 1);
                    }
                    setResult(RESULT_OK);
                    render();
                }
            });
            row.addView(del, new LinearLayout.LayoutParams(dp(34), dp(34)));

            row.setOnClickListener(v -> {
                Locations.setIndex(this, index);
                setResult(RESULT_OK);
                toast("已选择：" + item.name);
                finish();
            });
            listBox.addView(row);

            View line = new View(this);
            line.setBackgroundColor(getResources().getColor(R.color.sep));
            LinearLayout.LayoutParams lineLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(1) / 2));
            lineLp.leftMargin = dp(16);
            lineLp.rightMargin = dp(16);
            line.setLayoutParams(lineLp);
            listBox.addView(line);
        }

        LinearLayout add = new LinearLayout(this);
        add.setOrientation(LinearLayout.HORIZONTAL);
        add.setGravity(Gravity.CENTER_VERTICAL);
        add.setBackgroundResource(R.drawable.bg_row);
        add.setClickable(true);
        add.setFocusable(true);
        add.setPadding(dp(16), 0, dp(16), 0);
        add.setLayoutParams(new LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, dp(52)));

        ImageButton plus = new ImageButton(this);
        plus.setBackground(null);
        plus.setImageResource(R.drawable.ic_plus_row);
        plus.setScaleType(ImageView.ScaleType.FIT_CENTER);
        plus.setContentDescription("添加位置");
        add.addView(plus, new LinearLayout.LayoutParams(dp(20), dp(20)));

        TextView addLabel = new TextView(this);
        addLabel.setText("添加位置");
        addLabel.setTextSize(14);
        addLabel.setTextColor(getResources().getColor(R.color.sub));
        addLabel.setPadding(dp(10), 0, 0, 0);
        add.addView(addLabel);

        add.setOnClickListener(v -> promptName());
        listBox.addView(add);
    }

    private void promptName() {
        EditText input = SheetDialog.field(this, "", "例如：公司", false);
        SheetDialog.form(this, "位置名称", input, "下一步", () -> {
            String name = input.getText().toString().trim();
            if (name.isEmpty()) {
                toast("名称不能为空");
                return;
            }
            promptCoord(name);
        });
    }

    private void promptCoord(String name) {
        EditText input = SheetDialog.field(this, "", "39.9042, 116.4074", false);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        SheetDialog.form(this, "纬度, 经度", input, "添加", () -> {
            String[] parts = input.getText().toString().replace("，", ",").split(",");
            if (parts.length != 2) {
                toast("格式：纬度, 经度");
                return;
            }
            double lat;
            double lon;
            try {
                lat = Double.parseDouble(parts[0].trim());
                lon = Double.parseDouble(parts[1].trim());
            } catch (NumberFormatException e) {
                toast("坐标需要是数字");
                return;
            }
            if (lat < -90 || lat > 90 || lon < -180 || lon > 180) {
                toast("纬度 -90~90，经度 -180~180");
                return;
            }
            Locations.Item item = new Locations.Item();
            item.name = name;
            item.lat = lat;
            item.lon = lon;
            items.add(item);
            Locations.save(this, items);
            Locations.setIndex(this, items.size() - 1);
            setResult(RESULT_OK);
            toast("已添加并启用：" + name);
            render();
        });
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density);
    }

    private void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }
}
