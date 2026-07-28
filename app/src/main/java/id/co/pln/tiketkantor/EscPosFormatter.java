package id.co.pln.tiketkantor;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.Charset;
import java.util.Locale;

public final class EscPosFormatter {
    private static final Charset PRINTER_CHARSET = Charset.forName("CP437");

    private EscPosFormatter() {}

    public static byte[] buildTicket(
            String officeName,
            String queueNumber,
            String serviceName,
            String createdAt
    ) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();

        // ESC @ : initialize
        out.write(new byte[]{0x1B, 0x40});

        // ESC a 1 : center alignment
        out.write(new byte[]{0x1B, 0x61, 0x01});
        writeLine(out, sanitize(officeName).toUpperCase(Locale.ROOT));

        // Bold
        out.write(new byte[]{0x1B, 0x45, 0x01});
        writeLine(out, "NOMOR ANTREAN");
        out.write(new byte[]{0x1B, 0x45, 0x00});

        // GS ! 0x11 : double width + double height
        out.write(new byte[]{0x1D, 0x21, 0x11});
        writeLine(out, sanitize(queueNumber));
        out.write(new byte[]{0x1D, 0x21, 0x00});

        writeLine(out, wrap58(sanitize(serviceName), 30));

        // Left alignment for details
        out.write(new byte[]{0x1B, 0x61, 0x00});
        writeLine(out, "--------------------------------");
        writeLine(out, "Tanggal : " + printableDate(createdAt));
        writeLine(out, "Jam     : " + printableTime(createdAt) + " WITA");
        writeLine(out, "--------------------------------");

        // Center footer
        out.write(new byte[]{0x1B, 0x61, 0x01});
        writeLine(out, "Mohon menunggu nomor Anda");
        writeLine(out, "dipanggil pada layar TV.");
        writeLine(out, "");
        writeLine(out, "Terima kasih.");
        writeLine(out, "");
        writeLine(out, "");
        writeLine(out, "");

        return out.toByteArray();
    }

    public static byte[] buildTestTicket(String printerName) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(new byte[]{0x1B, 0x40});
        out.write(new byte[]{0x1B, 0x61, 0x01});
        out.write(new byte[]{0x1B, 0x45, 0x01});
        writeLine(out, "TEST PRINTER");
        out.write(new byte[]{0x1B, 0x45, 0x00});
        writeLine(out, "TIKET PLN ULP KOTARAYA");
        writeLine(out, "");
        writeLine(out, sanitize(printerName));
        writeLine(out, "");
        writeLine(out, "Bluetooth ESC/POS OK");
        writeLine(out, "");
        writeLine(out, "");
        writeLine(out, "");
        return out.toByteArray();
    }

    static String sanitize(String value) {
        if (value == null) return "";
        return value
                .replace('\n', ' ')
                .replace('\r', ' ')
                .replace('\t', ' ')
                .replaceAll("\\s{2,}", " ")
                .trim();
    }

    static String wrap58(String value, int width) {
        if (value == null || value.length() <= width) {
            return value == null ? "" : value;
        }

        StringBuilder result = new StringBuilder();
        String[] words = value.split(" ");
        int lineLength = 0;

        for (String word : words) {
            if (word.isEmpty()) continue;
            int extra = lineLength == 0 ? word.length() : word.length() + 1;

            if (lineLength > 0 && lineLength + extra > width) {
                result.append('\n');
                lineLength = 0;
            } else if (lineLength > 0) {
                result.append(' ');
            }

            result.append(word);
            lineLength += lineLength == 0 ? word.length() : extra;
        }

        return result.toString();
    }

    private static String printableDate(String createdAt) {
        // Backend ISO timestamp example: 2026-07-24T08:15:00+08:00
        if (createdAt == null || createdAt.length() < 10) return "-";
        String date = createdAt.substring(0, 10);
        if (!date.matches("\\d{4}-\\d{2}-\\d{2}")) return "-";
        return date.substring(8, 10) + "-"
                + date.substring(5, 7) + "-"
                + date.substring(0, 4);
    }

    private static String printableTime(String createdAt) {
        if (createdAt == null || createdAt.length() < 19) return "-";
        String time = createdAt.substring(11, 19);
        if (!time.matches("\\d{2}:\\d{2}:\\d{2}")) return "-";
        return time;
    }

    private static void writeLine(ByteArrayOutputStream out, String value) throws IOException {
        String normalized = value == null ? "" : value;
        String[] lines = normalized.split("\\n", -1);
        for (String line : lines) {
            out.write(line.getBytes(PRINTER_CHARSET));
            out.write('\n');
        }
    }
}
