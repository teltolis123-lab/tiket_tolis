package id.co.pln.tiketkantor;

import android.webkit.JavascriptInterface;
import android.webkit.WebView;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;

public final class PrinterBridge {
    public interface TrustEvaluator {
        boolean isTrustedPage();
    }

    private final WebView webView;
    private final AppPreferences preferences;
    private final BluetoothPrinterManager printerManager;
    private final TrustEvaluator trustEvaluator;

    public PrinterBridge(
            WebView webView,
            AppPreferences preferences,
            BluetoothPrinterManager printerManager,
            TrustEvaluator trustEvaluator
    ) {
        this.webView = webView;
        this.preferences = preferences;
        this.printerManager = printerManager;
        this.trustEvaluator = trustEvaluator;
    }

    @JavascriptInterface
    public boolean isAvailable() {
        return trustEvaluator.isTrustedPage()
                && preferences.isConfigured()
                && printerManager.isBluetoothAvailable()
                && printerManager.hasConnectPermission();
    }

    @JavascriptInterface
    public String getPrinterName() {
        if (!trustEvaluator.isTrustedPage()) return "";
        return preferences.getPrinterName();
    }

    @JavascriptInterface
    public void printTicket(String payloadJson) {
        if (!trustEvaluator.isTrustedPage()) {
            callbackError(-1, "UNTRUSTED_PAGE",
                    "Permintaan print ditolak karena halaman WebView tidak dipercaya.");
            return;
        }

        final JSONObject payload;
        try {
            payload = new JSONObject(payloadJson);
        } catch (JSONException e) {
            callbackError(-1, "INVALID_PRINT_PAYLOAD", "Payload tiket tidak valid.");
            return;
        }

        final int ticketId = payload.optInt("ticket_id", -1);
        final String queueNumber = payload.optString("queue_number", "");
        final String serviceName = payload.optString("service_name", "");
        final String createdAt = payload.optString("created_at", "");
        final String officeName = payload.optString("office_name", "PLN ULP Kotaraya");

        if (ticketId <= 0 || queueNumber.trim().isEmpty() || serviceName.trim().isEmpty()) {
            callbackError(ticketId, "INVALID_PRINT_PAYLOAD",
                    "Data tiket belum lengkap.");
            return;
        }

        final byte[] bytes;
        try {
            bytes = EscPosFormatter.buildTicket(
                    officeName,
                    queueNumber,
                    serviceName,
                    createdAt
            );
        } catch (IOException e) {
            callbackError(ticketId, "ESC_POS_FORMAT_ERROR",
                    "Gagal membuat data ESC/POS.");
            return;
        }

        printerManager.printAsync(
                preferences.getPrinterMac(),
                bytes,
                new BluetoothPrinterManager.Callback() {
                    @Override
                    public void onSuccess() {
                        callbackSuccess(ticketId);
                    }

                    @Override
                    public void onError(String code, String message) {
                        callbackError(ticketId, code, message);
                    }
                }
        );
    }

    private void callbackSuccess(int ticketId) {
        JSONObject result = new JSONObject();
        try {
            result.put("ticket_id", ticketId);
            result.put("success", true);
            result.put("code", "PRINTED");
            result.put("message", "Tiket berhasil dicetak.");
        } catch (JSONException ignored) {
            return;
        }
        emitResult(result);
    }

    private void callbackError(int ticketId, String code, String message) {
        JSONObject result = new JSONObject();
        try {
            result.put("ticket_id", ticketId);
            result.put("success", false);
            result.put("code", code);
            result.put("message", message);
        } catch (JSONException ignored) {
            return;
        }
        emitResult(result);
    }

    private void emitResult(JSONObject result) {
        String quoted = JSONObject.quote(result.toString());
        webView.post(() -> webView.evaluateJavascript(
                "window.onAndroidPrintResult && window.onAndroidPrintResult(" + quoted + ");",
                null
        ));
    }
}
