package id.co.pln.tiketkantor;

import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.nio.charset.StandardCharsets;

public class EscPosFormatterTest {
    @Test
    public void ticketContainsQueueNumberAndService() throws Exception {
        byte[] bytes = EscPosFormatter.buildTicket(
                "PLN ULP Kotaraya",
                "A001",
                "Pasang Baru / Ubah Daya / Migrasi",
                "2026-07-24T08:15:00+08:00"
        );

        String text = new String(bytes, StandardCharsets.ISO_8859_1);
        assertTrue(text.contains("A001"));
        assertTrue(text.contains("Pasang Baru"));
        assertTrue(bytes.length > 80);
    }
}
