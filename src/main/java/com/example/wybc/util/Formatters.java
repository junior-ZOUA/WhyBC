package com.example.wybc.util;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public final class Formatters {
    private static final DateTimeFormatter SHORT_DATE = DateTimeFormatter.ofPattern("d MMM", Locale.FRENCH);

    private Formatters() {}

    public static String initials(String name) {
        if (name == null || name.isBlank()) return "W";
        String[] w = name.trim().split("\\s+");
        if (w.length > 1) return ("" + w[0].charAt(0) + w[w.length - 1].charAt(0)).toUpperCase();
        return name.length() >= 2 ? name.substring(0, 2).toUpperCase() : name.toUpperCase();
    }

    public static String todayCampusLabel() {
        return LocalDate.now().format(SHORT_DATE).toUpperCase();
    }

    public static String resultCount(int count) {
        return count + " résultat" + (count > 1 ? "s" : "");
    }
}
