package com.simple.browser;

import android.app.Dialog;
import android.content.Context;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.Toast;

/** 添加主页快捷方式的对话框。 */
public class ShortcutDialog extends Dialog {

    public interface OnAdd {
        void onAdd(String name, String url);
    }

    private final OnAdd onAdd;
    private EditText nameField;
    private EditText urlField;

    public ShortcutDialog(Context context, OnAdd onAdd) {
        super(context, android.R.style.Theme_Material_Light_Dialog_NoActionBar);
        this.onAdd = onAdd;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.dialog_shortcut);

        Window w = getWindow();
        if (w != null) {
            w.setBackgroundDrawableResource(android.R.color.transparent);
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
            w.setLayout((int) (getContext().getResources().getDisplayMetrics().widthPixels * 0.9),
                    WindowManager.LayoutParams.WRAP_CONTENT);
        }

        nameField = findViewById(R.id.sc_name);
        urlField = findViewById(R.id.sc_url);

        findViewById(R.id.sc_cancel).setOnClickListener(v -> dismiss());
        findViewById(R.id.sc_save).setOnClickListener(v -> save());
    }

    private void save() {
        String url = urlField.getText().toString().trim();
        String name = nameField.getText().toString().trim();

        if (TextUtils.isEmpty(url)) {
            Toast.makeText(getContext(), "请输入网址", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!url.matches("(?i)^(http|https)://.*")) {
            url = "https://" + url;
        }
        if (!url.matches("(?i)^(https?)://[^\\s.]+\\.[^\\s]+")) {
            Toast.makeText(getContext(), "网址格式不正确", Toast.LENGTH_SHORT).show();
            return;
        }
        if (TextUtils.isEmpty(name)) {
            name = Shortcuts.hostOf(url);
        }

        dismiss();
        if (onAdd != null) {
            onAdd.onAdd(name, url);
        }
    }
}
