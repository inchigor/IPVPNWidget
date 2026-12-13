package by.inchigor.ipvpnwidget;

import android.appwidget.AppWidgetManager;
import android.content.Context;
import android.content.SharedPreferences;

/** Display settings for one widget instance (or the defaults for new ones). */
public final class WidgetSettings {
    public static final int BG_NONE = 0;
    public static final int BG_PLATE = 1;
    public static final int BG_PLATE_FRAME = 2;

    public static final int TAP_REFRESH = 0;
    public static final int TAP_SETTINGS = 1;
    public static final int TAP_WIFI_SETTINGS = 2;

    public static final int TEXT_WHITE = 0;
    public static final int TEXT_BLACK = 1;

    public boolean showStatus = true;
    public boolean showPublicIp = true;
    public boolean showCountry = true;
    public boolean showCity = true;
    public boolean showFlag = true;
    public boolean showLocalIp = false;
    public boolean showBattery = true;
    public boolean showUpdated = true;
    public float fontScale = 1.0f;
    public int backgroundMode = BG_PLATE;
    public int backgroundOpacity = 60;
    public int tapAction = TAP_REFRESH;
    public int textColorMode = TEXT_WHITE;

    private static final String PREFS = "widget_settings";

    private WidgetSettings() {
    }

    private static String prefix(int widgetId) {
        return widgetId == AppWidgetManager.INVALID_APPWIDGET_ID
                ? "def_"
                : "w" + widgetId + "_";
    }

    public static WidgetSettings load(Context context, int widgetId) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        WidgetSettings s = new WidgetSettings();
        String p = prefix(widgetId);
        s.showStatus = bool(prefs, p, "status", true);
        s.showPublicIp = bool(prefs, p, "ip", true);
        s.showCountry = bool(prefs, p, "country", true);
        s.showCity = bool(prefs, p, "city", true);
        s.showFlag = bool(prefs, p, "flag", true);
        s.showLocalIp = bool(prefs, p, "local", false);
        s.showBattery = bool(prefs, p, "battery", true);
        s.showUpdated = bool(prefs, p, "updated", true);
        s.fontScale = floatValue(prefs, p, "scale", 1.0f);
        s.backgroundMode = intValue(prefs, p, "bgmode", BG_PLATE);
        s.backgroundOpacity = intValue(prefs, p, "bgopacity", 60);
        s.tapAction = intValue(prefs, p, "tap", TAP_REFRESH);
        s.textColorMode = intValue(prefs, p, "textcolor", TEXT_WHITE);
        return s;
    }

    // Per-widget value wins; otherwise fall back to the defaults.
    private static boolean bool(SharedPreferences prefs, String p, String key, boolean def) {
        if (prefs.contains(p + key)) return prefs.getBoolean(p + key, def);
        if (prefs.contains("def_" + key)) return prefs.getBoolean("def_" + key, def);
        return def;
    }

    private static int intValue(SharedPreferences prefs, String p, String key, int def) {
        if (prefs.contains(p + key)) return prefs.getInt(p + key, def);
        if (prefs.contains("def_" + key)) return prefs.getInt("def_" + key, def);
        return def;
    }

    private static float floatValue(SharedPreferences prefs, String p, String key, float def) {
        if (prefs.contains(p + key)) return prefs.getFloat(p + key, def);
        if (prefs.contains("def_" + key)) return prefs.getFloat("def_" + key, def);
        return def;
    }

    public static void save(Context context, int widgetId, WidgetSettings s) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String p = prefix(widgetId);
        prefs.edit()
                .putBoolean(p + "status", s.showStatus)
                .putBoolean(p + "ip", s.showPublicIp)
                .putBoolean(p + "country", s.showCountry)
                .putBoolean(p + "city", s.showCity)
                .putBoolean(p + "flag", s.showFlag)
                .putBoolean(p + "local", s.showLocalIp)
                .putBoolean(p + "battery", s.showBattery)
                .putBoolean(p + "updated", s.showUpdated)
                .putFloat(p + "scale", s.fontScale)
                .putInt(p + "bgmode", s.backgroundMode)
                .putInt(p + "bgopacity", s.backgroundOpacity)
                .putInt(p + "tap", s.tapAction)
                .putInt(p + "textcolor", s.textColorMode)
                .apply();
    }
}
