package by.inchigor.ipvpnwidget;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.LinkAddress;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.BatteryManager;
import android.util.Log;
import android.widget.RemoteViews;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Reads local network/VPN state, fetches public IP + country, updates widgets. */
public final class IpRepository {

    public interface Callback {
        void onResult(IpInfo info);
    }

    private static final String PREFS = "ip_cache";
    private static final long CACHE_MS = 5 * 60_000L;
    private static final long MIN_FETCH_GAP_MS = 15_000L;

    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor();
    private static final Object FETCH_LOCK = new Object();
    private static long lastAttemptMs = 0L;

    // Latest network state delivered by NetworkCallback. getActiveNetwork() returns
    // null for background processes (widget host), so the callback is the reliable
    // source for VPN / transport detection from the widget.
    private static final String TAG = "IPVPNWidget";

    private static volatile ConnectivityManager.NetworkCallback networkCallback;
    private static volatile BroadcastReceiver dynamicReceiver;
    private static volatile NetworkCapabilities latestCaps;
    private static volatile LinkProperties latestLinkProperties;
    private static volatile Network latestNetwork;

    private IpRepository() {
    }

    public static synchronized void registerNetworkCallback(Context context) {
        registerDynamicReceivers(context);
        if (networkCallback != null) return;
        Context app = context.getApplicationContext();
        ConnectivityManager cm =
                (ConnectivityManager) app.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm == null) return;

        networkCallback = new ConnectivityManager.NetworkCallback() {
            @Override
            public void onAvailable(Network network) {
                capture(cm, network, null);
                refreshAsync(app, false, null);
            }

            @Override
            public void onCapabilitiesChanged(Network network, NetworkCapabilities caps) {
                capture(cm, network, caps);
                refreshAsync(app, false, null);
            }

            @Override
            public void onLinkPropertiesChanged(Network network, LinkProperties lp) {
                capture(cm, network, null);
                refreshAsync(app, false, null);
            }

            @Override
            public void onLost(Network network) {
                if (network.equals(latestNetwork)) {
                    latestCaps = null;
                    latestLinkProperties = null;
                    latestNetwork = null;
                }
                refreshAsync(app, false, null);
            }
        };
        try {
            cm.registerDefaultNetworkCallback(networkCallback);
        } catch (RuntimeException ignored) {
            networkCallback = null;
        }
    }

    public static synchronized void unregisterNetworkCallback(Context context) {
        unregisterDynamicReceivers(context);
        if (networkCallback == null) return;
        ConnectivityManager cm = (ConnectivityManager)
                context.getApplicationContext().getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm != null) {
            try {
                cm.unregisterNetworkCallback(networkCallback);
            } catch (RuntimeException ignored) {
            }
        }
        networkCallback = null;
        latestCaps = null;
        latestLinkProperties = null;
        latestNetwork = null;
    }

    /**
     * Context-registered receiver for CONNECTIVITY_ACTION. A system broadcast
     * thaws a frozen (cached) app process to deliver it, unlike a NetworkCallback
     * binder call, so the widget refreshes immediately on VPN/Wi-Fi/mobile
     * switches even while Samsung keeps the process frozen. A manifest receiver
     * cannot be used: CONNECTIVITY_ACTION is delivered only to context-registered
     * receivers on targetSdk 24+. The PendingIntent variant of
     * registerNetworkCallback is one-shot (system releases it after the first
     * delivery), so it is not usable as a persistent trigger.
     */
    public static synchronized void registerDynamicReceivers(Context context) {
        if (dynamicReceiver != null) return;
        Context app = context.getApplicationContext();
        dynamicReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context receiverContext, Intent intent) {
                String action = intent.getAction();
                if (ConnectivityManager.CONNECTIVITY_ACTION.equals(action)) {
                    Log.i(TAG, "connectivity broadcast received");
                    captureFromIntent(receiverContext, intent);
                    refreshAsync(receiverContext, true, null);
                } else if (Intent.ACTION_BATTERY_CHANGED.equals(action)) {
                    refreshAsync(receiverContext, false, null);
                }
            }
        };
        IntentFilter filter = new IntentFilter();
        filter.addAction(ConnectivityManager.CONNECTIVITY_ACTION);
        filter.addAction(Intent.ACTION_BATTERY_CHANGED);
        try {
            app.registerReceiver(dynamicReceiver, filter);
            Log.i(TAG, "dynamic connectivity receiver registered");
        } catch (RuntimeException e) {
            dynamicReceiver = null;
            Log.w(TAG, "registerReceiver failed", e);
        }
    }

    public static synchronized void unregisterDynamicReceivers(Context context) {
        if (dynamicReceiver == null) return;
        try {
            context.getApplicationContext().unregisterReceiver(dynamicReceiver);
        } catch (RuntimeException ignored) {
        }
        dynamicReceiver = null;
    }

    /** Captures network state carried by a network-change broadcast intent. */
    public static void captureFromIntent(Context context, Intent intent) {
        ConnectivityManager cm = (ConnectivityManager)
                context.getApplicationContext().getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm == null) return;
        Network network = null;
        try {
            if (android.os.Build.VERSION.SDK_INT >= 31) {
                network = intent.getParcelableExtra(
                        ConnectivityManager.EXTRA_NETWORK, Network.class);
            } else {
                @SuppressWarnings("deprecation")
                Object raw = intent.getParcelableExtra(ConnectivityManager.EXTRA_NETWORK);
                network = (Network) raw;
            }
        } catch (RuntimeException ignored) {
        }
        if (network != null) capture(cm, network, null);
    }

    private static void capture(ConnectivityManager cm, Network network,
                                NetworkCapabilities knownCaps) {
        try {
            latestCaps = knownCaps != null ? knownCaps : cm.getNetworkCapabilities(network);
            latestLinkProperties = cm.getLinkProperties(network);
            latestNetwork = network;
        } catch (RuntimeException ignored) {
        }
    }

    public static void refreshAsync(Context context, boolean force, Callback callback) {
        Context app = context.getApplicationContext();
        EXEC.execute(() -> {
            IpInfo info = collect(app, force);
            updateWidgets(app, info);
            if (callback != null) callback.onResult(info);
        });
    }

    public static IpInfo collect(Context context, boolean force) {
        IpInfo info = readLocalState(context);
        if (info.underlying.isEmpty() && info.localIp.isEmpty()) {
            // Freshly woken background process: the in-process callback may not
            // have delivered yet. Give it a moment and re-read once.
            try {
                Thread.sleep(400);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            IpInfo retry = readLocalState(context);
            if (!retry.underlying.isEmpty() || !retry.localIp.isEmpty() || retry.vpn) {
                retry.batteryPct = info.batteryPct;
                retry.batteryTempC = info.batteryTempC;
                info = retry;
            }
        }
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        IpInfo cached = fromPrefs(prefs);
        String cachedSig = prefs.getString("sig", "");

        long now = System.currentTimeMillis();
        boolean cacheFresh = cached.fetchedAt > 0
                && cachedSig.equals(info.signature())
                && now - cached.fetchedAt < CACHE_MS;
        boolean tooSoon;
        synchronized (FETCH_LOCK) {
            tooSoon = now - lastAttemptMs < MIN_FETCH_GAP_MS;
        }

        if (!force && (cacheFresh || tooSoon) && !cached.ip.equals("-")) {
            copyPublic(cached, info);
            return info;
        }
        // Forced refreshes come in bursts on a network switch (several events a
        // few hundred ms apart). Reuse a fetch from the last few seconds when
        // the network signature did not change in between.
        if (force && !cached.ip.equals("-")
                && cachedSig.equals(info.signature())
                && cached.fetchedAt > 0 && now - cached.fetchedAt < 8_000L) {
            copyPublic(cached, info);
            info.stale = false;
            return info;
        }

        synchronized (FETCH_LOCK) {
            lastAttemptMs = System.currentTimeMillis();
        }
        IpInfo fresh = fetchRemote();
        if (fresh != null) {
            copyPublic(fresh, info);
            info.fetchedAt = System.currentTimeMillis();
            info.stale = false;
            toPrefs(prefs, info);
        } else if (!cached.ip.equals("-")) {
            copyPublic(cached, info);
            info.stale = true;
        }
        return info;
    }

    private static IpInfo readLocalState(Context context) {
        IpInfo info = new IpInfo();

        ConnectivityManager cm =
                (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm != null) {
            Network active = cm.getActiveNetwork();
            NetworkCapabilities caps = active != null ? cm.getNetworkCapabilities(active) : null;
            LinkProperties lp = active != null ? cm.getLinkProperties(active) : null;
            if (caps == null) caps = latestCaps;
            if (lp == null) lp = latestLinkProperties;
            if (caps != null) {
                info.vpn = caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN);
                if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                    info.underlying = context.getString(R.string.transport_wifi);
                } else if (caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) {
                    info.underlying = context.getString(R.string.transport_mobile);
                } else if (caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) {
                    info.underlying = context.getString(R.string.transport_ethernet);
                }
            }
            if (lp != null) info.localIp = firstLocalIp(lp);
        }

        Intent battery = context.registerReceiver(
                null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (battery != null) {
            int level = battery.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = battery.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
            if (level >= 0 && scale > 0) info.batteryPct = level * 100 / scale;
            int tempTenths = battery.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Integer.MIN_VALUE);
            if (tempTenths != Integer.MIN_VALUE) info.batteryTempC = tempTenths / 10.0f;
        }
        return info;
    }

    private static String firstLocalIp(LinkProperties lp) {
        String ipv6 = "";
        for (LinkAddress addr : lp.getLinkAddresses()) {
            InetAddress ia = addr.getAddress();
            if (ia.isLoopbackAddress() || ia.isLinkLocalAddress()) continue;
            String host = ia.getHostAddress();
            if (host == null) continue;
            if (ia instanceof Inet4Address) return host;
            if (ipv6.isEmpty()) ipv6 = host;
        }
        int zone = ipv6.indexOf('%');
        return zone >= 0 ? ipv6.substring(0, zone) : ipv6;
    }

    private static IpInfo fetchRemote() {
        // ipwho.is first: it localizes the city name when given a language
        // (e.g. ?lang=ru returns the city in Russian). DB-IP, which the
        // original IP Widget uses, always answers in English - kept as fallback.
        String[][] endpoints = {
                {"https://ipwho.is/?lang=" + geoLanguage(), "ipwho.is"},
                {"https://api.db-ip.com/v2/free/self", "db-ip"},
        };
        for (String[] ep : endpoints) {
            try {
                String body = httpGet(ep[0]);
                JSONObject json = new JSONObject(body);
                String ip = first(json, "ipAddress", "ip");
                if (ip.isEmpty() || "false".equals(json.optString("success"))) continue;
                IpInfo info = new IpInfo();
                info.ip = ip;
                info.countryCode = first(json, "countryCode", "country_code");
                info.countryName = first(json, "countryName", "country");
                info.city = first(json, "city");
                info.source = ep[1];
                Log.i(TAG, "public ip fetched via " + ep[1]);
                return info;
            } catch (Exception ignored) {
                // Try the next endpoint.
            }
        }
        return null;
    }

    // ipwho.is expects short codes for most languages ("ru", "de") but
    // full tags for Chinese and Brazilian Portuguese ("zh-CN", "pt-BR").
    private static String geoLanguage() {
        Locale locale = Locale.getDefault();
        String tag = locale.toLanguageTag().toLowerCase(Locale.ROOT);
        if (tag.startsWith("zh")) return "zh-CN";
        if (tag.contains("-br")) return "pt-BR";
        String lang = locale.getLanguage();
        return lang.isEmpty() ? "en" : lang;
    }

    private static String httpGet(String url) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setRequestMethod("GET");
        conn.setConnectTimeout(8_000);
        conn.setReadTimeout(8_000);
        conn.setRequestProperty("User-Agent", "IPVPNWidget/1.0 Android");
        conn.setRequestProperty("Accept", "application/json");
        try (InputStream in = conn.getInputStream();
             BufferedReader reader = new BufferedReader(
                     new InputStreamReader(in, StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) sb.append(line);
            return sb.toString();
        } finally {
            conn.disconnect();
        }
    }

    private static String first(JSONObject json, String... keys) {
        for (String key : keys) {
            String value = json.optString(key, "");
            if (!value.isEmpty()) return value;
        }
        return "";
    }

    private static void copyPublic(IpInfo from, IpInfo to) {
        to.ip = from.ip;
        to.countryCode = from.countryCode;
        to.countryName = from.countryName;
        to.city = from.city;
        to.source = from.source;
        to.fetchedAt = from.fetchedAt;
    }

    private static IpInfo fromPrefs(SharedPreferences prefs) {
        IpInfo info = new IpInfo();
        info.ip = prefs.getString("ip", "-");
        info.countryCode = prefs.getString("cc", "");
        info.countryName = prefs.getString("cn", "");
        info.city = prefs.getString("city", "");
        info.source = prefs.getString("src", "");
        info.fetchedAt = prefs.getLong("ts", 0L);
        return info;
    }

    private static void toPrefs(SharedPreferences prefs, IpInfo info) {
        prefs.edit()
                .putString("ip", info.ip)
                .putString("cc", info.countryCode)
                .putString("cn", info.countryName)
                .putString("city", info.city)
                .putString("src", info.source)
                .putString("sig", info.signature())
                .putLong("ts", info.fetchedAt)
                .apply();
    }

    private static int backgroundResource(Context context, WidgetSettings s) {
        if (s.backgroundMode == WidgetSettings.BG_NONE) return -1;
        int bucket = Math.round(s.backgroundOpacity / 10.0f) * 10;
        bucket = Math.max(0, Math.min(100, bucket));
        String name = (s.backgroundMode == WidgetSettings.BG_PLATE_FRAME ? "bg_frame_" : "bg_plate_") + bucket;
        int resId = context.getResources().getIdentifier(name, "drawable", context.getPackageName());
        return resId == 0 ? R.drawable.bg_plate_60 : resId;
    }

    private static PendingIntent tapPendingIntent(Context context, int widgetId, WidgetSettings s) {
        Intent intent;
        PendingIntent pi;
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        switch (s.tapAction) {
            case WidgetSettings.TAP_SETTINGS:
                intent = new Intent(context, MainActivity.class);
                intent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId);
                pi = PendingIntent.getActivity(context, 1000 + widgetId, intent, flags);
                break;
            case WidgetSettings.TAP_WIFI_SETTINGS:
                intent = new Intent(android.provider.Settings.ACTION_WIFI_SETTINGS);
                pi = PendingIntent.getActivity(context, 2000 + widgetId, intent, flags);
                break;
            case WidgetSettings.TAP_REFRESH:
            default:
                intent = new Intent(context, IpVpnWidgetProvider.class);
                intent.setAction(IpVpnWidgetProvider.ACTION_REFRESH);
                pi = PendingIntent.getBroadcast(context, 3000 + widgetId, intent, flags);
                break;
        }
        return pi;
    }

    public static void updateWidgets(Context context, IpInfo info) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        int[] ids = manager.getAppWidgetIds(
                new ComponentName(context, IpVpnWidgetProvider.class));
        if (ids.length == 0) return;

        for (int id : ids) {
            WidgetSettings s = WidgetSettings.load(context, id);
            RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_ip_vpn);
            views.setTextViewText(R.id.tv_status,
                    info.statusLine(context.getString(R.string.no_network)));
            views.setTextViewTextSize(R.id.tv_status,
                    android.util.TypedValue.COMPLEX_UNIT_SP, 15 * s.fontScale);
            views.setViewVisibility(R.id.tv_status,
                    s.showStatus ? android.view.View.VISIBLE : android.view.View.GONE);

            views.setTextViewText(R.id.tv_ip, info.ip);
            views.setTextViewTextSize(R.id.tv_ip,
                    android.util.TypedValue.COMPLEX_UNIT_SP, 20 * s.fontScale);
            views.setViewVisibility(R.id.tv_ip,
                    s.showPublicIp ? android.view.View.VISIBLE : android.view.View.GONE);

            views.setTextViewText(R.id.tv_country, info.countryLine(s.showFlag, s.showCity));
            views.setTextViewTextSize(R.id.tv_country,
                    android.util.TypedValue.COMPLEX_UNIT_SP, 17 * s.fontScale);
            views.setViewVisibility(R.id.tv_country,
                    s.showCountry ? android.view.View.VISIBLE : android.view.View.GONE);

            views.setTextViewText(R.id.tv_local,
                    info.localIp.isEmpty() ? "" : context.getString(R.string.local_ip_format, info.localIp));
            views.setTextViewTextSize(R.id.tv_local,
                    android.util.TypedValue.COMPLEX_UNIT_SP, 13 * s.fontScale);
            views.setViewVisibility(R.id.tv_local,
                    s.showLocalIp ? android.view.View.VISIBLE : android.view.View.GONE);

            int bgRes = backgroundResource(context, s);
            if (bgRes < 0) {
                views.setInt(R.id.widget_root, "setBackgroundColor", 0x00000000);
            } else {
                views.setInt(R.id.widget_root, "setBackgroundResource", bgRes);
            }

            views.setTextViewText(R.id.tv_battery, info.batteryLine(context));
            views.setTextViewTextSize(R.id.tv_battery,
                    android.util.TypedValue.COMPLEX_UNIT_SP, 13 * s.fontScale);
            views.setViewVisibility(R.id.tv_battery,
                    s.showBattery ? android.view.View.VISIBLE : android.view.View.GONE);

            views.setTextViewText(R.id.tv_updated, info.updatedLine());
            views.setTextViewTextSize(R.id.tv_updated,
                    android.util.TypedValue.COMPLEX_UNIT_SP, 11 * s.fontScale);
            views.setViewVisibility(R.id.tv_updated,
                    s.showUpdated ? android.view.View.VISIBLE : android.view.View.GONE);

            boolean darkText = s.textColorMode == WidgetSettings.TEXT_BLACK;
            int mainColor = darkText ? 0xFF000000 : 0xFFFFFFFF;
            int secondaryColor = darkText ? 0xFF333333 : 0xFFE0E0E0;
            int tertiaryColor = darkText ? 0xFF555555 : 0xFFBDBDBD;
            views.setTextColor(R.id.tv_status, mainColor);
            views.setTextColor(R.id.tv_ip, mainColor);
            views.setTextColor(R.id.tv_country, mainColor);
            views.setTextColor(R.id.tv_local, secondaryColor);
            views.setTextColor(R.id.tv_battery, secondaryColor);
            views.setTextColor(R.id.tv_updated, tertiaryColor);

            views.setOnClickPendingIntent(R.id.widget_root, tapPendingIntent(context, id, s));
            manager.updateAppWidget(id, views);
        }
    }
}
