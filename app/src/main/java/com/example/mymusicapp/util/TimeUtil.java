package com.example.mymusicapp.util;

import java.util.Locale;

public final class TimeUtil {
    private TimeUtil() {}

    /** 83000 -> "01:23" ; >= 1 giờ -> "1:02:03" */
    public static String format(long ms) {
        long total = Math.max(0, ms) / 1000;
        long h = total / 3600, m = (total % 3600) / 60, s = total % 60;
        if (h > 0) return String.format(Locale.getDefault(), "%d:%02d:%02d", h, m, s);
        return String.format(Locale.getDefault(), "%02d:%02d", m, s);
    }
}
