package id.co.pln.tiketkantor;

import android.Manifest;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothSocket;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;

import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class BluetoothPrinterManager {
    public interface Callback {
        void onSuccess();
        void onError(String code, String message);
    }

    public static final class PairedPrinter {
        public final String name;
        public final String mac;

        public PairedPrinter(String name, String mac) {
            this.name = name == null || name.trim().isEmpty() ? "Bluetooth Device" : name;
            this.mac = mac;
        }

        @Override
        public String toString() {
            return name + " (" + mac + ")";
        }
    }

    // Standard Bluetooth Classic Serial Port Profile UUID used by common ESC/POS printers.
    private static final UUID SPP_UUID =
            UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");

    private final Context context;
    private final BluetoothAdapter adapter;

    public BluetoothPrinterManager(Context context) {
        this.context = context.getApplicationContext();
        BluetoothManager manager =
                (BluetoothManager) context.getSystemService(Context.BLUETOOTH_SERVICE);
        this.adapter = manager == null ? null : manager.getAdapter();
    }

    public boolean isBluetoothAvailable() {
        return adapter != null;
    }

    public boolean isBluetoothEnabled() {
        return adapter != null && adapter.isEnabled();
    }

    public boolean hasConnectPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true;
        return context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)
                == PackageManager.PERMISSION_GRANTED;
    }

    public List<PairedPrinter> getPairedDevices() {
        List<PairedPrinter> result = new ArrayList<>();
        if (adapter == null || !hasConnectPermission()) return result;

        try {
            Set<BluetoothDevice> devices = adapter.getBondedDevices();
            for (BluetoothDevice device : devices) {
                result.add(new PairedPrinter(device.getName(), device.getAddress()));
            }
        } catch (SecurityException ignored) {
            return result;
        }

        result.sort(Comparator.comparing(item -> item.name.toLowerCase()));
        return result;
    }

    public void printAsync(String mac, byte[] data, Callback callback) {
        new Thread(() -> {
            if (adapter == null) {
                callback.onError("BLUETOOTH_UNAVAILABLE",
                        "Perangkat Android tidak memiliki Bluetooth.");
                return;
            }

            if (!hasConnectPermission()) {
                callback.onError("BLUETOOTH_PERMISSION_DENIED",
                        "Izin Nearby Devices / Bluetooth belum diberikan.");
                return;
            }

            if (!adapter.isEnabled()) {
                callback.onError("BLUETOOTH_DISABLED",
                        "Bluetooth Android sedang nonaktif.");
                return;
            }

            if (mac == null || mac.trim().isEmpty()) {
                callback.onError("PRINTER_NOT_CONFIGURED",
                        "Printer Bluetooth belum dipilih.");
                return;
            }

            BluetoothSocket socket = null;
            OutputStream output = null;

            try {
                BluetoothDevice device = adapter.getRemoteDevice(mac);

                try {
                    socket = device.createRfcommSocketToServiceRecord(SPP_UUID);
                    socket.connect();
                } catch (IOException secureError) {
                    if (socket != null) {
                        try { socket.close(); } catch (IOException ignored) {}
                    }

                    // Some low-cost ESC/POS printers expose SPP but only accept
                    // an insecure RFCOMM socket after Android pairing.
                    socket = device.createInsecureRfcommSocketToServiceRecord(SPP_UUID);
                    socket.connect();
                }

                output = socket.getOutputStream();
                output.write(data);
                output.flush();

                // A short delay helps low-cost thermal printers consume the
                // outgoing RFCOMM buffer before the socket is closed.
                try {
                    Thread.sleep(350);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                }

                callback.onSuccess();
            } catch (SecurityException e) {
                callback.onError("BLUETOOTH_PERMISSION_DENIED",
                        "Android menolak akses Bluetooth.");
            } catch (IllegalArgumentException e) {
                callback.onError("INVALID_PRINTER_MAC",
                        "Alamat printer Bluetooth tidak valid.");
            } catch (IOException e) {
                callback.onError("PRINT_IO_ERROR",
                        safeMessage(e, "Gagal terhubung atau mengirim data ke printer."));
            } finally {
                if (output != null) {
                    try { output.close(); } catch (IOException ignored) {}
                }
                if (socket != null) {
                    try { socket.close(); } catch (IOException ignored) {}
                }
            }
        }, "escpos-printer").start();
    }

    private static String safeMessage(Exception error, String fallback) {
        String message = error.getMessage();
        if (message == null || message.trim().isEmpty()) return fallback;
        return fallback + " " + message;
    }
}
