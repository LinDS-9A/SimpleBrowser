package com.simple.browser;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;

/** 主题模式：跟随系统 / 浅色 / 深色，并在 Activity 创建时强制夜间资源限定符。 */
public final class Theme {

    public static final int FOLLOW = 0;
    public static final int LIGHT = 1;
    public static final int DARK = 2;

    public static final String[] NAMES = {"跟随系统", "浅色模式", "深色模式"};

    private Theme() {
    }

    private static SharedPreferences sp(Context c) {
        return c.getApplicationContext().getSharedPreferences("settings", Context.MODE_PRIVATE);
    }

    public static int mode(Context c) {
        return sp(c).getInt("theme_mode", FOLLOW);
    }

    public static void setMode(Context c, int mode) {
        sp(c).edit().putInt("theme_mode", mode).apply();
    }

    /** 用用户选择覆盖当前 Context 的 uiMode，让 values-night 资源生效。 */
    public static Context wrap(Context base) {
        int mode = mode(base);
        if (mode != LIGHT && mode != DARK) {
            return base;
        }
        Configuration config = new Configuration(base.getResources().getConfiguration());
        config.uiMode = (config.uiMode & ~Configuration.UI_MODE_NIGHT_MASK)
                | (mode == DARK ? Configuration.UI_MODE_NIGHT_YES
                : Configuration.UI_MODE_NIGHT_NO);
        return base.createConfigurationContext(config);
    }

    public static boolean isNight(Context c) {
        return (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
    }
}
