package id.co.pln.tiketkantor;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.Toast;

public final class MainActivity extends Activity {
    private static final int REQUEST_BLUETOOTH_CONNECT = 1001;

    private WebView webView;
    private AppPreferences preferences;
    private BluetoothPrinterManager printerManager;
    private volatile boolean trustedPage = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        preferences = new AppPreferences(this);
        printerManager = new BluetoothPrinterManager(this);

        boolean needsSetup = !preferences.isConfigured();

        setContentView(R.layout.activity_main);
        webView = findViewById(R.id.webView);

        configureWebView();
        configureNativeControls();
        enterImmersiveMode();

        if (needsSetup) {
            openSettings();
        } else {
            requestBluetoothPermissionIfNeeded();
            loadKiosk();
        }
    }

    private void configureWebView() {
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setBuiltInZoomControls(false);
        settings.setDisplayZoomControls(false);
        settings.setMediaPlaybackRequiresUserGesture(false);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WebView.setSafeBrowsingEnabled(true);
        }

        webView.addJavascriptInterface(
                new PrinterBridge(
                        webView,
                        preferences,
                        printerManager,
                        () -> trustedPage
                ),
                "AndroidPrinter"
        );

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(
                    WebView view,
                    WebResourceRequest request
            ) {
                Uri target = request.getUrl();
                if (isTrustedUrl(target)) {
                    return false;
                }

                Toast.makeText(
                        MainActivity.this,
                        "Navigasi di luar server kiosk diblokir.",
                        Toast.LENGTH_SHORT
                ).show();
                return true;
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                trustedPage = isTrustedUrl(Uri.parse(url));
                super.onPageFinished(view, url);
            }
        });
    }

    private void configureNativeControls() {
        Button reloadButton = findViewById(R.id.reloadButton);
        Button settingsButton = findViewById(R.id.settingsButton);

        reloadButton.setOnClickListener(v -> {
            if (webView != null) webView.reload();
        });

        settingsButton.setOnClickListener(v ->
                Toast.makeText(
                        this,
                        "Tahan tombol pengaturan untuk membuka konfigurasi.",
                        Toast.LENGTH_SHORT
                ).show()
        );

        settingsButton.setOnLongClickListener(v -> {
            openSettings();
            return true;
        });
    }

    private void loadKiosk() {
        String url = preferences.getServerUrl() + "/kiosk?android=1";
        trustedPage = false;
        webView.loadUrl(url);
    }

    private boolean isTrustedUrl(Uri target) {
        String base = preferences.getServerUrl();
        if (base == null || base.trim().isEmpty() || target == null) return false;

        Uri configured = Uri.parse(base);

        String targetScheme = target.getScheme();
        String configuredScheme = configured.getScheme();
        if (targetScheme == null || configuredScheme == null) return false;

        boolean sameScheme = targetScheme.equalsIgnoreCase(configuredScheme);
        boolean sameHost = configured.getHost() != null
                && configured.getHost().equalsIgnoreCase(target.getHost());

        int configuredPort = effectivePort(configured);
        int targetPort = effectivePort(target);

        return sameScheme && sameHost && configuredPort == targetPort;
    }

    private static int effectivePort(Uri uri) {
        if (uri.getPort() != -1) return uri.getPort();
        if ("https".equalsIgnoreCase(uri.getScheme())) return 443;
        return 80;
    }

    private void requestBluetoothPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                && checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(
                    new String[]{Manifest.permission.BLUETOOTH_CONNECT},
                    REQUEST_BLUETOOTH_CONNECT
            );
        }
    }

    @Override
    public void onRequestPermissionsResult(
            int requestCode,
            String[] permissions,
            int[] grantResults
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_BLUETOOTH_CONNECT
                && (grantResults.length == 0
                || grantResults[0] != PackageManager.PERMISSION_GRANTED)) {
            Toast.makeText(
                    this,
                    "Izin Nearby Devices diperlukan agar kiosk dapat mencetak tiket.",
                    Toast.LENGTH_LONG
            ).show();
        }
    }

    private void openSettings() {
        startActivity(new Intent(this, SettingsActivity.class));
    }

    private void enterImmersiveMode() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            WindowInsetsController controller = getWindow().getInsetsController();
            if (controller != null) {
                controller.hide(WindowInsets.Type.statusBars()
                        | WindowInsets.Type.navigationBars());
                controller.setSystemBarsBehavior(
                        WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                );
            }
        } else {
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                            | View.SYSTEM_UI_FLAG_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            );
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        enterImmersiveMode();

        if (preferences.isConfigured() && webView != null) {
            requestBluetoothPermissionIfNeeded();

            String expectedPrefix = preferences.getServerUrl();
            String current = webView.getUrl();
            if (current == null || !current.startsWith(expectedPrefix)) {
                loadKiosk();
            }
        }
    }

    @Override
    public void onBackPressed() {
        // Kiosk mode: do not navigate away using the Android Back button.
        Toast.makeText(
                this,
                "Mode kiosk aktif.",
                Toast.LENGTH_SHORT
        ).show();
    }
}
