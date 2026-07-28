package id.co.pln.tiketkantor;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.webkit.URLUtil;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public final class SettingsActivity extends Activity {
    private static final int REQUEST_BLUETOOTH_CONNECT = 2001;

    private AppPreferences preferences;
    private BluetoothPrinterManager printerManager;

    private EditText serverUrlInput;
    private Spinner printerSpinner;
    private TextView statusText;

    private final List<BluetoothPrinterManager.PairedPrinter> printers =
            new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        preferences = new AppPreferences(this);
        printerManager = new BluetoothPrinterManager(this);

        serverUrlInput = findViewById(R.id.serverUrlInput);
        printerSpinner = findViewById(R.id.printerSpinner);
        statusText = findViewById(R.id.statusText);

        Button testPrintButton = findViewById(R.id.testPrintButton);
        Button saveButton = findViewById(R.id.saveButton);
        Button cancelButton = findViewById(R.id.cancelButton);

        serverUrlInput.setText(preferences.getServerUrl());

        testPrintButton.setOnClickListener(v -> testPrint());
        saveButton.setOnClickListener(v -> saveAndClose());
        cancelButton.setOnClickListener(v -> finish());

        requestPermissionAndLoadPrinters();
    }

    private void requestPermissionAndLoadPrinters() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                && checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(
                    new String[]{Manifest.permission.BLUETOOTH_CONNECT},
                    REQUEST_BLUETOOTH_CONNECT
            );
            return;
        }
        loadPrinters();
    }

    private void loadPrinters() {
        printers.clear();

        if (!printerManager.isBluetoothAvailable()) {
            statusText.setText("Bluetooth tidak tersedia pada perangkat Android ini.");
            return;
        }

        if (!printerManager.isBluetoothEnabled()) {
            statusText.setText("Aktifkan Bluetooth Android, kemudian buka ulang pengaturan.");
        }

        printers.addAll(printerManager.getPairedDevices());

        List<String> labels = new ArrayList<>();
        if (printers.isEmpty()) {
            labels.add("Tidak ada perangkat Bluetooth yang sudah dipairing");
        } else {
            for (BluetoothPrinterManager.PairedPrinter printer : printers) {
                labels.add(printer.toString());
            }
        }

        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                labels
        );
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        printerSpinner.setAdapter(adapter);

        selectSavedPrinter();
    }

    private void selectSavedPrinter() {
        String savedMac = preferences.getPrinterMac();
        for (int i = 0; i < printers.size(); i++) {
            if (printers.get(i).mac.equalsIgnoreCase(savedMac)) {
                printerSpinner.setSelection(i);
                return;
            }
        }
    }

    private BluetoothPrinterManager.PairedPrinter selectedPrinter() {
        int index = printerSpinner.getSelectedItemPosition();
        if (index < 0 || index >= printers.size()) return null;
        return printers.get(index);
    }

    private void testPrint() {
        BluetoothPrinterManager.PairedPrinter printer = selectedPrinter();
        if (printer == null) {
            statusText.setText(
                    "Printer belum tersedia. Pairing IWARE X58Q melalui Settings Bluetooth Android."
            );
            return;
        }

        statusText.setText("Menghubungkan ke " + printer.name + "...");

        final byte[] bytes;
        try {
            bytes = EscPosFormatter.buildTestTicket(printer.name);
        } catch (IOException e) {
            statusText.setText("Gagal membuat data test print.");
            return;
        }

        printerManager.printAsync(
                printer.mac,
                bytes,
                new BluetoothPrinterManager.Callback() {
                    @Override
                    public void onSuccess() {
                        runOnUiThread(() ->
                                statusText.setText("TEST PRINT BERHASIL.")
                        );
                    }

                    @Override
                    public void onError(String code, String message) {
                        runOnUiThread(() ->
                                statusText.setText(code + ": " + message)
                        );
                    }
                }
        );
    }

    private void saveAndClose() {
        String serverUrl = AppPreferences.normalizeServerUrl(
                serverUrlInput.getText().toString()
        );
        BluetoothPrinterManager.PairedPrinter printer = selectedPrinter();

        if (!isValidServerUrl(serverUrl)) {
            serverUrlInput.setError(
                    "Gunakan URL lengkap, contoh http://192.168.1.10:8000"
            );
            serverUrlInput.requestFocus();
            return;
        }

        if (printer == null) {
            Toast.makeText(
                    this,
                    "Pilih printer Bluetooth yang sudah dipairing.",
                    Toast.LENGTH_LONG
            ).show();
            return;
        }

        preferences.setServerUrl(serverUrl);
        preferences.setPrinter(printer.mac, printer.name);

        Toast.makeText(
                this,
                "Pengaturan kiosk tersimpan.",
                Toast.LENGTH_SHORT
        ).show();
        finish();
    }

    private static boolean isValidServerUrl(String value) {
        return value != null
                && !value.trim().isEmpty()
                && URLUtil.isValidUrl(value)
                && (value.startsWith("http://") || value.startsWith("https://"));
    }

    @Override
    public void onRequestPermissionsResult(
            int requestCode,
            String[] permissions,
            int[] grantResults
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_BLUETOOTH_CONNECT) {
            if (grantResults.length > 0
                    && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                loadPrinters();
            } else {
                statusText.setText(
                        "Izin Nearby Devices ditolak. Printer tidak dapat digunakan."
                );
            }
        }
    }
}
