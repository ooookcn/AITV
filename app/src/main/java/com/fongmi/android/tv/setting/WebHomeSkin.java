package com.fongmi.android.tv.setting;

import com.fongmi.android.tv.utils.Util;
import com.github.catvod.utils.Prefers;

public class WebHomeSkin {

    public static final int DEFAULT = 0;
    public static final int ECLIPSE = 1;
    public static final int CUSTOM = 2;

    private static final String KEY_MODE = "web_home_skin";
    private static final String KEY_HOME_DEFAULT = "desktop_home_default";
    private static final String KEY_HOME_ECLIPSE = "desktop_home_eclipse";
    private static final String ECLIPSE_MOBILE_URL = "file:///android_asset/webhome/eclipse_mobile.html";

    public static int getMode() {
        int mode = Prefers.getInt(KEY_MODE, DEFAULT);
        return mode == ECLIPSE || mode == CUSTOM ? mode : DEFAULT;
    }

    public static void putMode(int mode) {
        Prefers.put(KEY_MODE, mode == ECLIPSE || mode == CUSTOM ? mode : DEFAULT);
    }

    public static boolean isDefault() {
        return getMode() == DEFAULT;
    }

    public static boolean isEclipse() {
        return getMode() == ECLIPSE;
    }

    public static boolean isCustom() {
        return getMode() == CUSTOM;
    }

    public static void onHomeChanged(String key) {
        int mode = getMode();
        if (mode != DEFAULT && mode != ECLIPSE || key == null || key.isEmpty()) return;
        Prefers.put(mode == ECLIPSE ? KEY_HOME_ECLIPSE : KEY_HOME_DEFAULT, key);
    }

    public static String getHomeKey(int mode) {
        return Prefers.getString(mode == ECLIPSE ? KEY_HOME_ECLIPSE : KEY_HOME_DEFAULT, "");
    }

    public static boolean isActive() {
        return !getUrl().isEmpty();
    }

    public static String getUrl() {
        return getMode() == ECLIPSE && !Util.isLeanback() ? ECLIPSE_MOBILE_URL : "";
    }
}
