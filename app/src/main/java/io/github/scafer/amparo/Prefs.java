package io.github.scafer.amparo;

import android.content.Context;
import android.content.SharedPreferences;

/** Settings stored on the phone only. Nothing leaves the device except the warning SMS. */
final class Prefs {
    private Prefs() {}

    static SharedPreferences p(Context c) {
        return c.getSharedPreferences("apoio", Context.MODE_PRIVATE);
    }

    static String get(Context c, String key, String def) {
        return p(c).getString(key, def);
    }

    static int getInt(Context c, String key, int def) {
        return p(c).getInt(key, def);
    }

    /** Time of the last real use (unlock, charger, call or a touch on an app screen). */
    static long lastActivity(Context c) {
        SharedPreferences s = p(c);
        if (!s.contains("last")) {
            s.edit().putLong("last", System.currentTimeMillis()).apply();
        }
        return s.getLong("last", System.currentTimeMillis());
    }

    /** The person used the phone (unlock, touch, answered call), unlike the charger, which a power cut also triggers. */
    static void used(Context c) {
        touch(c);
        Monitor.backInUse(c);
    }

    static void touch(Context c) {
        p(c).edit()
                .putLong("last", System.currentTimeMillis())
                .putLong("lastAlert", 0)
                .apply();
    }

    /**
     * A touch on an app screen counts as use. Needed without a lock screen, because Android then does not send
     * USER_PRESENT. At most one write per minute.
     */
    static void touchSoon(Context c) {
        if (System.currentTimeMillis() - p(c).getLong("last", 0) > 60000) used(c);
    }

    /** Photo chosen in settings for this number's button (may not exist). */
    static java.io.File photo(Context c, String number) {
        return new java.io.File(c.getFilesDir(), "photo_" + digits(number) + ".jpg");
    }

    static String digits(String s) {
        return s == null ? "" : s.replaceAll("[^0-9]", "");
    }

    /** Compares the last 9 digits, to ignore +351 and spaces. */
    static boolean sameNumber(String a, String b) {
        a = digits(a);
        b = digits(b);
        if (a.length() < 6 || b.length() < 6) return false;
        int n = Math.min(9, Math.min(a.length(), b.length()));
        return a.substring(a.length() - n).equals(b.substring(b.length() - n));
    }

    /** Lists stored as "Name;number[;options]" lines (buttons, auto-answer, family). */
    static java.util.ArrayList<String[]> people(Context c, String key) {
        java.util.ArrayList<String[]> out = new java.util.ArrayList<>();
        for (String line : get(c, key, "").split("\n")) {
            String[] p = line.split(";");
            if (p[0].trim().isEmpty()) continue;
            out.add(new String[]{p[0].trim(), p.length > 1 ? p[1].trim() : p[0].trim(),
                    p.length > 2 ? p[2].trim() : ""});
        }
        return out;
    }

    /** Ordinary call: compares the number. */
    static boolean isAllowed(Context c, String number) {
        for (String[] p : people(c, "auto")) {
            if (sameNumber(p[1], number)) return true;
        }
        return false;
    }

    /** WhatsApp/Telegram: the notification only carries the contact name. */
    static boolean nameAllowed(Context c, String text) {
        if (text == null) return false;
        String t = text.toLowerCase(java.util.Locale.ROOT);
        for (String[] p : people(c, "auto")) {
            if (t.contains(p[0].toLowerCase(java.util.Locale.ROOT))) return true;
        }
        return false;
    }
}
