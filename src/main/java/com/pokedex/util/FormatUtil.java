package com.pokedex.util;

public final class FormatUtil {
    private FormatUtil() {}

    public static String capitalize(String s) {
        if (s == null || s.isEmpty()) return "";
        String[] parts = s.split("-");
        StringBuilder sb = new StringBuilder();
        for (String part : parts) {
            if (part.isEmpty()) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append(Character.toUpperCase(part.charAt(0)));
            if (part.length() > 1) sb.append(part.substring(1));
        }
        return sb.toString();
    }

    public static String formatId(int id) {
        return String.format("#%03d", id);
    }
}
