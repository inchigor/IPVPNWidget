package by.inchigor.ipvpnwidget;

import android.content.Context;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Snapshot shown by both the widget and the main activity. */
public final class IpInfo {
    public String ip = "-";
    public String countryCode = "";
    public String countryName = "";
    public String city = "";
    public String source = "";
    public long fetchedAt = 0L;
    public boolean stale = true;

    public boolean vpn = false;
    public String underlying = "";
    public String localIp = "";
    public int batteryPct = -1;
    public float batteryTempC = Float.NaN;

    public String signature() {
        return vpn + "|" + underlying + "|" + localIp;
    }

    public String statusLine(String noNetworkLabel) {
        if (vpn) {
            return underlying.isEmpty() ? "VPN" : "VPN (" + underlying + ")";
        }
        return underlying.isEmpty() ? noNetworkLabel : underlying;
    }

    public String localizedCountryName() {
        if (countryCode == null || countryCode.length() != 2) {
            return countryName == null ? "" : countryName;
        }
        String localized = new Locale.Builder()
                .setRegion(countryCode.toUpperCase(Locale.ROOT))
                .build()
                .getDisplayCountry(Locale.getDefault());
        return (localized == null || localized.isEmpty()) ? countryName : localized;
    }

    public String countryLine(boolean includeFlag, boolean includeCity) {
        String name = localizedCountryName();
        String flag = includeFlag ? flagEmoji(countryCode) : "";
        StringBuilder out = new StringBuilder();
        if (!flag.isEmpty()) out.append(flag);
        if (!name.isEmpty()) {
            if (out.length() > 0) out.append(' ');
            out.append(name);
        }
        if (includeCity && city != null && !city.isEmpty()) {
            String cleanCity = cleanCity(city);
            if (!cleanCity.isEmpty()) {
                if (out.length() > 0) out.append(" • ");
                out.append(cleanCity);
            }
        }
        return out.toString();
    }

    /** DB-IP appends district details like "Budapest (District XIII.)" - widget shows the city only. */
    static String cleanCity(String raw) {
        int paren = raw.indexOf('(');
        String cleaned = paren > 0 ? raw.substring(0, paren).trim() : raw.trim();
        return cleaned;
    }

    public String batteryLine(Context context) {
        if (batteryPct < 0) return "";
        if (Float.isNaN(batteryTempC)) {
            return context.getString(R.string.battery_format_plain, batteryPct);
        }
        String temp = String.format(Locale.getDefault(), "%.1f", batteryTempC);
        return context.getString(R.string.battery_format, batteryPct, temp);
    }

    public String updatedLine() {
        if (fetchedAt <= 0) return "";
        return new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date(fetchedAt));
    }

    /** Regional-indicator flag emoji from an ISO country code, e.g. HU -> flag. */
    public static String flagEmoji(String code) {
        if (code == null || code.length() != 2) return "";
        String upper = code.toUpperCase(Locale.ROOT);
        StringBuilder out = new StringBuilder(4);
        for (int i = 0; i < 2; i++) {
            char c = upper.charAt(i);
            if (c < 'A' || c > 'Z') return "";
            out.appendCodePoint(0x1F1E6 + (c - 'A'));
        }
        return out.toString();
    }
}
