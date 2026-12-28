package plugproxy.util;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

public class HexDumpTest {

    // Helper method to create a simple byte array for testing
    private byte[] createByteArray(int[] values) {
        byte[] buffer = new byte[values.length];
        for (int i = 0; i < values.length; i++) {
            buffer[i] = (byte) values[i];
        }
        return buffer;
    }

    @Test
    void testToHex_EmptyBuffer() {
        byte[] buffer = new byte[0];
        String expected = "";
        assertEquals(expected, HexDump.toHex(buffer, 0));
    }

    @Test
    void testToHex_SmallerThanLine() {
        // 5 bytes: 01 02 03 04 05
        byte[] buffer = createByteArray(new int[]{0x01, 0x02, 0x03, 0x04, 0x05});
        String expected = "01 02 03 04 05                                    .....           \n"; // 5 bytes, space padding for remaining 11 digits
        assertEquals(expected, HexDump.toHex(buffer, 5));
    }

    @Test
    void testToHex_ExactLine() {
        // 16 bytes
        byte[] buffer = createByteArray(new int[]{
            0x01, 0x02, 0x03, 0x04, 0x05, 0x06, 0x07, 0x08, 0x09, 0x0A, 0x0B, 0x0C, 0x0D, 0x0E, 0x0F, 0x10
        });
        String expected = "01 02 03 04 05 06 07 08 09 0A 0B 0C 0D 0E 0F 10   ................\n";
        assertEquals(expected, HexDump.toHex(buffer, 16));
    }

    @Test
    void testToHex_MultipleLines() {
        // 33 bytes (two full lines + 1 byte)
        byte[] buffer = createByteArray(new int[]{
            0xAA, 0xBB, 0xCC, 0xDD, 0x11, 0x22, 0x33, 0x44, 0x55, 0x66, 0x77, 0x88, 0x99, 0x00, 0xFF, 0xEE,
            0x01, 0x02, 0x03, 0x04, 0x05, 0x06, 0x07, 0x08, 0x09, 0x0A, 0x0B, 0x0C, 0x0D, 0x0E, 0x0F, 0x11,
            0x22
        });
        // Line 1: 0xAA...0xEE
        String line1 = "AA BB CC DD 11 22 33 44-55 66 77 88 99 00 FF EE   .....\"3DUfw.....\n";
        // Line 2: 0x01...0x11
        String line2 = "01 02 03 04 05 06 07 08-09 0A 0B 0C 0D 0E 0F 11   ................\n";
        // Line 3: 0x22
        String line3 = "22                                                \"               \n";
        
        String expected = line1 + line2 + line3;
        assertEquals(expected, HexDump.toHex(buffer, 33));
    }

    @Test
    void testToHex_WithPrintableAscii() {
        // Test with printable ASCII: "Hello World" (11 bytes)
        byte[] buffer = {0x48, 0x65, 0x6C, 0x6C, 0x6F, 0x20, 0x57, 0x6F, 0x72, 0x6C, 0x64};
        String expected = "48 65 6C 6C 6F 20 57 6F 72 6C 64                  Hello World     \n";
        assertEquals(expected, HexDump.toHex(buffer, 11));
    }

    @Test
    void testToHex_WithNonPrintableChars() {
        // Test with control characters (non-printable)
        byte[] buffer = {0x01, 0x0A, (byte) 0x80, (byte) 0xF0, (byte) 0xFF, 0x00, 0x31, 0x32};
        // Expected: 01 0A .. F0- FF 00 31 32
        String expected = "01 0A 80 F0 FF 00 31 32                           ......12        \n";
        assertEquals(expected, HexDump.toHex(buffer, 8));
    }

    // --- Tests for convert method ---

    @Test
    void testConvert_PositiveByte() {
        // Testing 0x0A (10)
        assertEquals("0A", HexDump.convert((byte) 0x0A));
        // Testing 0xF0 (240)
        assertEquals("F0", HexDump.convert((byte) 0xF0));
    }

    @Test
    void testConvert_ZeroByte() {
        assertEquals("00", HexDump.convert((byte) 0x00));
    }

    @Test
    void testConvert_NegativeByte() {
        // Testing -1 (0xFF)
        assertEquals("FF", HexDump.convert((byte) -1));
        // Testing -80 (0xB0)
        assertEquals("B0", HexDump.convert((byte) 0xB0));
    }
}