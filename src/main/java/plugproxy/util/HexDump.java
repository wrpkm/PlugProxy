package plugproxy.util;

/*
 * (c) Copyright 2001,2002 - Christopher A. Longo
 * ======================================
 *
 * PlugProxy is free software; you can redistribute this file and/or modify it
 * under the terms of the GNU General Public License as published by the Free
 * Software Foundation; either version 2 of the License, or (at your option)
 * any later version.
 */

/**
 * Generates hexadecimal dumps of byte buffers.
 */
public final class HexDump
{
    private static final int BYTES_PER_LINE = 16;

    protected HexDump(){
        super();
    }

    /**
     * Returns a hexadecimal dump of the supplied buffer.
     *
     * @param buffer the buffer to dump
     * @param size the number of bytes from the buffer to dump
     * @return a hexadecimal dump of the supplied buffer
     */
    public static String toHex(byte[] buffer, int size)
    {
        StringBuffer out = new StringBuffer(size * 80);

        for (int i = 0; i < size; i += BYTES_PER_LINE)
        {
            appendHexBytes(out, buffer, i, size);
            appendAsciiBytes(out, buffer, i, size);
            out.append("\n");
        }

        return out.toString();
    }

    private static void appendHexBytes(StringBuffer out, byte[] buffer,
            int lineStart, int size)
    {
        for (int j = 0; j < BYTES_PER_LINE; j++)
        {
            int byteIndex = lineStart + j;
            if (byteIndex >= size)
            {
                out.append("   ");
                continue;
            }

            out.append(convert(buffer[byteIndex]));
            out.append(getHexSeparator(j, lineStart, size));
        }

        out.append("  ");
    }

    private static char getHexSeparator(int column, int lineStart, int size)
    {
        boolean hasFollowingLine = lineStart + BYTES_PER_LINE < size;
        return column == 7 && hasFollowingLine ? '-' : ' ';
    }

    private static void appendAsciiBytes(StringBuffer out, byte[] buffer,
            int lineStart, int size)
    {
        for (int j = 0; j < BYTES_PER_LINE; j++)
        {
            int byteIndex = lineStart + j;
            if (byteIndex >= size)
            {
                out.append(' ');
                continue;
            }

            char ch = (char) buffer[byteIndex];
            out.append(ch >= 32 && ch < 128 ? ch : '.');
        }
    }

    /**
     * Converts a byte to a two-character hexadecimal string.
     *
     * @param b the byte to convert
     * @return the byte represented in two-character hexadecimal format
     */
    protected static String convert(byte b)
    {
        int value = b & ~0xffffff00;

        String s = Integer.toHexString(value).toUpperCase();

        if(value <= 0x0f)
            s = '0' + s;

        return s;
    }
}