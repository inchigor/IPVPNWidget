package by.inchigor.ipvpnwidget;

import java.util.Locale;

/** Snapshot shown by both the widget and the main activity. */
public final class IpInfo {
    public String ip = "-";
    public String countryCode = "";
    public String countryName = "";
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

    public String statusLine() {
        if (vpn) {
            return underlying.isEmpty() ? "VPN" : "VPN (" + underlying + ")";
        }
        return underlying.isEmpty() ? "Нет сети" : underlying;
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

    public String countryLine() {
        String name = localizedCountryName();
        String flag = flagEmoji(countryCode);
        if (!flag.isEmpty() && !name.isEmpty()) return flag + " " + name;
        if (!flag.isEmpty()) return flag;
        return name == null ? "" : name;
    }

    public String batteryLine() {
        if (batteryPct < 0) return "";
        String line = "Батарея: " + batteryPct + "%";
        if (!Float.isNaN(batteryTempC)) {
            line += " (" + String.format(Locale.getDefault(), "%.1f", batteryTempC) + "°)";
        }
        return line;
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
