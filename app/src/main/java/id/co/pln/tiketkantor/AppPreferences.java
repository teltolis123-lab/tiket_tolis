package id.co.pln.tiketkantor;

import android.content.Context;
import android.content.SharedPreferences;

public final class AppPreferences {
    private static final String PREFS = "tiket_kantor_kiosk";
    private static final String KEY_SERVER_URL = "server_url";
    private static final String KEY_PRINTER_MAC = "printer_mac";
    private static final String KEY_PRINTER_NAME = "printer_name";

    private final SharedPreferences prefs;

    public AppPreferences(Context context) {
        this.prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public String getServerUrl() {
        return prefs.getString(KEY_SERVER_URL, "");
    }

    public void setServerUrl(String value) {
        prefs.edit().putString(KEY_SERVER_URL, normalizeServerUrl(value)).apply();
    }

    public String getPrinterMac() {
        return prefs.getString(KEY_PRINTER_MAC, "");
    }

    public String getPrinterName() {
        return prefs.getString(KEY_PRINTER_NAME, "");
    }

    public void setPrinter(String mac, String name) {
        prefs.edit()
                .putString(KEY_PRINTER_MAC, mac == null ? "" : mac)
                .putString(KEY_PRINTER_NAME, name == null ? "" : name)
                .apply();
    }

    public boolean isConfigured() {
        return !getServerUrl().trim().isEmpty() && !getPrinterMac().trim().isEmpty();
    }

    public static String normalizeServerUrl(String input) {
        if (input == null) return "";
        String value = input.trim();
        while (value.endsWith("/")) {
            value = value.substring(0, value.length() - 1);
        }
        return value;
    }
}
