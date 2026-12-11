package com.ropcti.movil;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.UUID;

public class Formato {

    public static String money(double value) {
        return "$ " + String.format(Locale.US, "%.2f", value);
    }

    public static String nowIso() {
        return new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).format(new Date());
    }

    public static String hoy() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
    }

    public static String uuid() {
        return UUID.randomUUID().toString();
    }

    public static String fechaBonita(String isoDate) {
        if (isoDate == null || isoDate.length() < 10) {
            return "";
        }
        return isoDate.substring(8, 10) + "/" + isoDate.substring(5, 7) + "/" + isoDate.substring(0, 4);
    }
}
