package com.simple.browser;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.text.InputType;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** 统一的圆角卡片弹窗，替代系统方形 AlertDialog。 */
public final class SheetDialog {

    public interface OnPick {
        void onPick(int index);
    }

    private SheetDialog() {
    }

    /** 单选列表。checked 传 -1 表示没有选中项。 */
    public static Dialog list(Context ctx, String title, String[] items, int checked, OnPick pick) {
        LinearLayout column = new LinearLayout(ctx);
        column.setOrientation(LinearLayout.VERTICAL);

        for (int i = 0; i < items.length; i++) {
            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            row.setPadding(dp(ctx, 14), 0, dp(ctx, 14), 0);
            row.setBackgroundResource(R.drawable.bg_sheet_row);
            row.setClickable(true);
            row.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 50)));

            TextView label = new TextView(ctx);
            label.setText(items[i]);
            label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            label.setTextColor(ctx.getResources().getColor(R.color.ink));
            label.setLayoutParams(new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(label);

            if (i == checked) {
                ImageView check = new ImageView(ctx);
                check.setImageResource(R.drawable.ic_check);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(ctx, 20), dp(ctx, 20));
                lp.leftMargin = dp(ctx, 8);
                check.setLayoutParams(lp);
                row.addView(check);
            }

            if (i < items.length - 1) {
                column.addView(row);
                View line = new View(ctx);
                line.setBackgroundColor(ctx.getResources().getColor(R.color.sep));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(ctx, 0.5f)));
                lp.leftMargin = dp(ctx, 14);
                lp.rightMargin = dp(ctx, 14);
                column.addView(line, lp);
            } else {
                column.addView(row);
            }
        }

        ScrollView scroll = new ScrollView(ctx);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(column);

        final Dialog[] holder = new Dialog[1];
        for (int i = 0; i < column.getChildCount(); i++) {
            View child = column.getChildAt(i);
            if (!(child instanceof LinearLayout)) {
                continue;
            }
            final int index = i / 2;
            child.setOnClickListener(v -> {
                if (holder[0] != null) {
                    holder[0].dismiss();
                }
                pick.onPick(index);
            });
        }

        Dialog dialog = build(ctx, title, scroll, new String[]{"取消"}, new Runnable[]{null});
        holder[0] = dialog;
        return dialog;
    }

    /** 单按钮表单（输入框 / 确认）。 */
    public static Dialog form(Context ctx, String title, View content,
                              String positive, Runnable onPositive) {
        return build(ctx, title, content, new String[]{positive}, new Runnable[]{onPositive});
    }

    /** 说明型弹窗：positive + 可选 neutral。 */
    public static Dialog message(Context ctx, String title, String text,
                                 String positive, Runnable onPositive,
                                 String neutral, Runnable onNeutral) {
        TextView body = new TextView(ctx);
        body.setText(text);
        body.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        body.setTextColor(ctx.getResources().getColor(R.color.sub));
        body.setLineSpacing(dp(ctx, 4), 1f);

        if (neutral == null) {
            return build(ctx, title, body, new String[]{positive}, new Runnable[]{onPositive});
        }
        return build(ctx, title, body,
                new String[]{positive, neutral}, new Runnable[]{onPositive, onNeutral});
    }

    /** 圆角输入框。 */
    public static EditText field(Context ctx, String text, String hint, boolean numericOrPass) {
        EditText input = new EditText(ctx);
        input.setSingleLine(true);
        input.setText(text);
        input.setHint(hint);
        input.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        input.setTextColor(ctx.getResources().getColor(R.color.ink));
        input.setHintTextColor(ctx.getResources().getColor(R.color.hint));
        input.setBackgroundResource(R.drawable.bg_url_pill);
        input.setPadding(dp(ctx, 14), dp(ctx, 12), dp(ctx, 14), dp(ctx, 12));
        input.setInputType(numericOrPass
                ? InputType.TYPE_CLASS_NUMBER
                : InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        if (input.getText().length() > 0) {
            input.setSelection(input.getText().length());
        }
        return input;
    }

    public static Dialog build(Context ctx, String title, View content,
                               String[] labels, Runnable[] actions) {
        Dialog dialog = new Dialog(ctx);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.dialog_sheet);

        TextView titleView = dialog.findViewById(R.id.sheet_title);
        if (TextUtils.isEmpty(title)) {
            titleView.setVisibility(View.GONE);
        } else {
            titleView.setText(title);
        }

        FrameLayout box = dialog.findViewById(R.id.sheet_content);
        box.addView(content, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout bar = dialog.findViewById(R.id.sheet_actions);
        boolean any = false;
        if (labels != null) {
            for (int i = 0; i < labels.length; i++) {
                if (TextUtils.isEmpty(labels[i])) {
                    continue;
                }
                any = true;
                TextView button = new TextView(ctx);
                button.setText(labels[i]);
                button.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
                button.setGravity(android.view.Gravity.CENTER);
                button.setPadding(dp(ctx, 16), 0, dp(ctx, 16), 0);
                button.setBackgroundResource(R.drawable.bg_sheet_row);
                button.setClickable(true);
                int color = i == 0 ? R.color.ink : R.color.sub;
                button.setTextColor(ctx.getResources().getColor(color));
                if (i == 0) {
                    button.setTypeface(null, android.graphics.Typeface.BOLD);
                }
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, dp(ctx, 42));
                lp.leftMargin = i == 0 ? 0 : dp(ctx, 4);
                button.setLayoutParams(lp);
                final Runnable action = actions == null || i >= actions.length ? null : actions[i];
                button.setOnClickListener(v -> {
                    dialog.dismiss();
                    if (action != null) {
                        action.run();
                    }
                });
                bar.addView(button);
            }
        }
        if (!any) {
            bar.setVisibility(View.GONE);
        }

        dialog.show();
        applyWindow(dialog, ctx);
        return dialog;
    }

    private static void applyWindow(Dialog dialog, Context ctx) {
        Window window = dialog.getWindow();
        if (window == null) {
            return;
        }
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        window.setDimAmount(0.42f);

        DisplayMetrics metrics = ctx.getResources().getDisplayMetrics();
        int width = Math.min(metrics.widthPixels - dp(ctx, 40), dp(ctx, 520));

        View root = dialog.findViewById(R.id.sheet_root);
        root.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.AT_MOST),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int measured = root.getMeasuredHeight();
        int maxHeight = (int) (metrics.heightPixels * 0.78f);

        window.setLayout(width, measured > maxHeight ? maxHeight : ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private static int dp(Context ctx, float value) {
        return Math.round(value * ctx.getResources().getDisplayMetrics().density);
    }
}
