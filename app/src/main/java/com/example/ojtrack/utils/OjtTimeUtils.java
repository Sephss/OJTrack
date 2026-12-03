package com.example.ojtrack.utils;

import java.util.Locale;

public class OjtTimeUtils {

    /** 03:07:45 */
    public static String clock(long ms) {
        long s = Math.max(0, ms) / 1000;
        return String.format(Locale.US, "%02d:%02d:%02d", s / 3600, (s % 3600) / 60, s % 60);
    }

    /** 8h 15m, 8h, 45m, 0m */
    public static String duration(long ms) {
        long m = Math.max(0, ms) / 60000;
        long h = m / 60;
        m %= 60;
        if (h == 0) return m + "m";
        if (m == 0) return h + "h";
        return h + "h " + m + "m";
    }

    /** 540h, 198.8h */
    public static String hours(double h) {
        double r = Math.round(h * 10) / 10.0;
        return r == Math.floor(r)
                ? String.format(Locale.US, "%.0fh", r)
                : String.format(Locale.US, "%.1fh", r);
    }
}