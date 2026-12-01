package dev.anya.themenuworks.bootstrap;

import java.util.HashMap;
import java.util.Map;

/** Original Menu Works geometric glyphs, shared in appearance with the resource-loading editor.
 * No third-party font data. Copyright (c) 2026 anya6666. All rights reserved. */
final class BootstrapGlyphs {
    static final Map<Character, int[]> GLYPHS = createGlyphs();
    private BootstrapGlyphs() { }

    static String textForGlyphs(String source, int limit) {
        if (source == null || source.isEmpty() || limit <= 0) return "";
        StringBuilder result = new StringBuilder(Math.min(source.length(), limit));
        int offset = 0;
        while (offset < source.length() && result.length() < limit) {
            int point = source.codePointAt(offset);
            offset += Character.charCount(point);
            if (point >= 'a' && point <= 'z') point -= 'a' - 'A';
            char value = point <= 127 ? (char) point : '?';
            if (value == '\n' || value == '\r' || value == '\t') value = ' ';
            result.append(GLYPHS.containsKey(value) ? value : '?');
        }
        if (offset < source.length() && result.length() >= 3) {
            result.replace(result.length() - 3, result.length(), "...");
        }
        return result.toString();
    }

    private static Map<Character, int[]> createGlyphs() {
        Map<Character, int[]> glyphs = new HashMap<>();
        // Original geometric lettering; each slash separates one five-pixel row.
        put(glyphs, ' ', "00000/00000/00000/00000/00000/00000/00000");
        put(glyphs, 'A', "01110/10001/10001/11111/10001/10001/10001");
        put(glyphs, 'B', "11110/10001/10001/11110/10001/10001/11110");
        put(glyphs, 'C', "01111/10000/10000/10000/10000/10000/01111");
        put(glyphs, 'D', "11110/10001/10001/10001/10001/10001/11110");
        put(glyphs, 'E', "11111/10000/10000/11110/10000/10000/11111");
        put(glyphs, 'F', "11111/10000/10000/11110/10000/10000/10000");
        put(glyphs, 'G', "01110/10001/10000/10111/10001/10001/01110");
        put(glyphs, 'H', "10001/10001/10001/11111/10001/10001/10001");
        put(glyphs, 'I', "01110/00100/00100/00100/00100/00100/01110");
        put(glyphs, 'J', "00111/00010/00010/00010/00010/10010/01100");
        put(glyphs, 'K', "10001/10010/10100/11000/10100/10010/10001");
        put(glyphs, 'L', "10000/10000/10000/10000/10000/10000/11111");
        put(glyphs, 'M', "10001/11011/10101/10101/10101/10001/10001");
        put(glyphs, 'N', "10001/11001/11001/10101/10011/10011/10001");
        put(glyphs, 'O', "01110/10001/10001/10001/10001/10001/01110");
        put(glyphs, 'P', "11110/10001/10001/11110/10000/10000/10000");
        put(glyphs, 'Q', "01110/10001/10001/10001/10101/10010/01101");
        put(glyphs, 'R', "11110/10001/10001/11110/10100/10010/10001");
        put(glyphs, 'S', "01111/10000/10000/01110/00001/00001/11110");
        put(glyphs, 'T', "11111/00100/00100/00100/00100/00100/00100");
        put(glyphs, 'U', "10001/10001/10001/10001/10001/10001/01110");
        put(glyphs, 'V', "10001/10001/10001/10001/01010/01010/00100");
        put(glyphs, 'W', "10001/10001/10001/10101/10101/11011/10001");
        put(glyphs, 'X', "10001/10001/01010/00100/01010/10001/10001");
        put(glyphs, 'Y', "10001/10001/01010/00100/00100/00100/00100");
        put(glyphs, 'Z', "11111/00001/00010/00100/01000/10000/11111");
        put(glyphs, '0', "01110/10011/10101/10101/11001/10001/01110");
        put(glyphs, '1', "00100/01100/00100/00100/00100/00100/01110");
        put(glyphs, '2', "01110/10001/00001/00010/00100/01000/11111");
        put(glyphs, '3', "11110/00001/00001/01110/00001/00001/11110");
        put(glyphs, '4', "00010/00110/01010/10010/11111/00010/00010");
        put(glyphs, '5', "11111/10000/10000/11110/00001/00001/11110");
        put(glyphs, '6', "01110/10000/10000/11110/10001/10001/01110");
        put(glyphs, '7', "11111/00001/00010/00100/01000/01000/01000");
        put(glyphs, '8', "01110/10001/10001/01110/10001/10001/01110");
        put(glyphs, '9', "01110/10001/10001/01111/00001/00001/01110");
        put(glyphs, '.', "00000/00000/00000/00000/00000/00110/00110");
        put(glyphs, ',', "00000/00000/00000/00000/00110/00100/01000");
        put(glyphs, ':', "00000/00100/00100/00000/00100/00100/00000");
        put(glyphs, ';', "00000/00100/00100/00000/00100/00100/01000");
        put(glyphs, '-', "00000/00000/00000/01110/00000/00000/00000");
        put(glyphs, '_', "00000/00000/00000/00000/00000/00000/11111");
        put(glyphs, '/', "00001/00010/00010/00100/01000/01000/10000");
        put(glyphs, '\\', "10000/01000/01000/00100/00010/00010/00001");
        put(glyphs, '!', "00100/00100/00100/00100/00100/00000/00100");
        put(glyphs, '?', "01110/10001/00001/00010/00100/00000/00100");
        put(glyphs, '(', "00010/00100/01000/01000/01000/00100/00010");
        put(glyphs, ')', "01000/00100/00010/00010/00010/00100/01000");
        put(glyphs, '[', "01110/01000/01000/01000/01000/01000/01110");
        put(glyphs, ']', "01110/00010/00010/00010/00010/00010/01110");
        put(glyphs, '+', "00000/00100/00100/11111/00100/00100/00000");
        put(glyphs, '=', "00000/00000/11111/00000/11111/00000/00000");
        put(glyphs, '%', "11001/11010/00100/00100/01000/10110/00110");
        put(glyphs, '#', "01010/01010/11111/01010/11111/01010/01010");
        put(glyphs, '\'', "00100/00100/01000/00000/00000/00000/00000");
        put(glyphs, '"', "01010/01010/00000/00000/00000/00000/00000");
        return Map.copyOf(glyphs);
    }

    private static void put(Map<Character, int[]> glyphs, char character, String rows) {
        String[] source = rows.split("/");
        int[] bits = new int[7];
        for (int row = 0; row < bits.length; row++) bits[row] = Integer.parseInt(source[row], 2);
        glyphs.put(character, bits);
    }
}
