package io.github.scafer.amparo;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.app.NotificationManager;
import android.media.AudioManager;
import android.os.Build;

import java.util.Calendar;

/** Checks for inactivity and sends the warning SMS. */
final class Monitor {
    private Monitor() {}

    private static final long STEP_MS = 5 * 60 * 1000L;
    private static final long CHECK_EVERY_MS = 15 * 60 * 1000L;

    static void schedule(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        PendingIntent pi = PendingIntent.getBroadcast(
                c, 1, new Intent(c, AlarmReceiver.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,
                System.currentTimeMillis() + CHECK_EVERY_MS, pi);
    }

    private static boolean inQuiet(Context c, long t) {
        int start = Prefs.getInt(c, "quietStart", 22);
        int end = Prefs.getInt(c, "quietEnd", 8);
        if (start == end) return false;
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(t);
        int h = cal.get(Calendar.HOUR_OF_DAY);
        return start > end ? (h >= start || h < end) : (h >= start && h < end);
    }

    /** Shortest auto-answered (or app) call that counts as use: a shorter one may mean nobody spoke. */
    static final long TALK_MS = 60 * 1000L;

    /** Hours unused: stops during sleep hours and starts again from 0 when they end. */
    static double awakeHours(Context c, long from, long to) {
        long steps = 0;
        boolean slept = false;
        for (long t = from; t < to; t += STEP_MS) {
            if (inQuiet(c, t)) {
                slept = true;
                continue;
            }
            if (slept) steps = 0;
            slept = false;
            steps++;
        }
        return steps * STEP_MS / 3600000.0;
    }

    /** The count restarts every morning: a limit longer than the waking day would never be reached. */
    static int limitHours(Context c) {
        int limit = Prefs.getInt(c, "hours", 12);
        int sleep = Math.floorMod(Prefs.getInt(c, "quietEnd", 8) - Prefs.getInt(c, "quietStart", 22), 24);
        if (sleep > 0) limit = Math.min(limit, 24 - sleep - 1);
        return Math.max(1, limit);
    }

    static void check(Context c) {
        SmsOutbox.retry(c);
        Reminders.escalate(c);
        long now = System.currentTimeMillis();
        long last = Prefs.lastActivity(c);
        int limit = limitHours(c);
        if (awakeHours(c, last, now) < limit) return;

        long lastAlert = Prefs.p(c).getLong("lastAlert", 0);
        // Repeats the warning only after another full unused period.
        if (lastAlert != 0 && now - lastAlert < limit * 3600000L) return;

        String name = Prefs.get(c, "name", "");
        String msg = name.isEmpty() ? c.getResources().getQuantityString(R.plurals.sms_idle, limit, limit)
                : c.getResources().getQuantityString(R.plurals.sms_idle_named, limit, name, limit);
        msg += " " + c.getString(R.string.sms_details, lastUse(c), battery(c));
        if (send(c, msg) > 0) {
            Prefs.p(c).edit().putLong("lastAlert", now).putString("alertMsg", msg).apply();
        }
    }

    /** The person used the phone after an inactivity warning: tells the family. */
    static void backInUse(Context c) {
        String alert = Prefs.get(c, "alertMsg", "");
        if (alert.isEmpty()) return;
        SmsOutbox.drop(c, alert);
        String name = Prefs.get(c, "name", "");
        String time = new java.text.SimpleDateFormat("HH:mm", java.util.Locale.ROOT).format(new java.util.Date());
        if (send(c, name.isEmpty() ? c.getString(R.string.sms_back, time)
                : c.getString(R.string.sms_back_named, name, time)) > 0) {
            Prefs.p(c).edit().remove("alertMsg").apply();
        }
    }

    private static String lastUse(Context c) {
        return new java.text.SimpleDateFormat("dd/MM HH:mm", java.util.Locale.ROOT)
                .format(new java.util.Date(Prefs.lastActivity(c)));
    }

    private static int battery(Context c) {
        return c.getSystemService(android.os.BatteryManager.class)
                .getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY);
    }

    /** On Sundays, or every day if chosen (12:00-20:00), a short SMS saying all is working. If it does not arrive, something has stopped. */
    static void weekly(Context c) {
        long now = System.currentTimeMillis();
        Calendar cal = Calendar.getInstance();
        int h = cal.get(Calendar.HOUR_OF_DAY);
        boolean daily = Prefs.p(c).getBoolean("daily", false);
        if (!daily && cal.get(Calendar.DAY_OF_WEEK) != Calendar.SUNDAY || h < 12 || h >= 20) return;
        if (now - Prefs.p(c).getLong("lastWeekly", 0) < (daily ? 16 : 3 * 24) * 3600000L) return;
        if (send(c, status(c)) > 0) Prefs.p(c).edit().putLong("lastWeekly", now).apply();
    }

    /** "All working", with the battery level and the last use. */
    static String status(Context c) {
        String name = Prefs.get(c, "name", "");
        return name.isEmpty() ? c.getString(R.string.sms_weekly, battery(c), lastUse(c))
                : c.getString(R.string.sms_weekly_named, name, battery(c), lastUse(c));
    }

    /** 0 on silent, vibrate or Do not disturb. */
    static int ringerPercent(Context c) {
        AudioManager am = c.getSystemService(AudioManager.class);
        boolean dnd = c.getSystemService(NotificationManager.class).getCurrentInterruptionFilter()
                != NotificationManager.INTERRUPTION_FILTER_ALL;
        if (dnd || am.getRingerMode() != AudioManager.RINGER_MODE_NORMAL) return 0;
        return am.getStreamVolume(AudioManager.STREAM_RING) * 100 / am.getStreamMaxVolume(AudioManager.STREAM_RING);
    }

    private static final long RESTORE_AFTER_MS = 30 * 60 * 1000L;

    /**
     * If the ringer has been low, on vibrate/silent or on Do not disturb for 30 min, restores it to full.
     * Called on every check (15 min) and when the home screen appears: the actual delay is 30 to 45 min.
     */
    static void keepRinger(Context c) {
        AudioManager am = c.getSystemService(AudioManager.class);
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        int max = am.getStreamMaxVolume(AudioManager.STREAM_RING);
        boolean dnd = nm.getCurrentInterruptionFilter() != NotificationManager.INTERRUPTION_FILTER_ALL;
        boolean lowered = dnd || am.getRingerMode() != AudioManager.RINGER_MODE_NORMAL
                || am.getStreamVolume(AudioManager.STREAM_RING) < max;
        long since = Prefs.p(c).getLong("ringLoweredAt", 0);
        long now = System.currentTimeMillis();
        if (!lowered) {
            if (since != 0) Prefs.p(c).edit().putLong("ringLoweredAt", 0).apply();
            return;
        }
        if (since == 0) {
            Prefs.p(c).edit().putLong("ringLoweredAt", now).apply();
            return;
        }
        if (now - since < RESTORE_AFTER_MS) return;
        if (inQuiet(c, now)) return; // leave it at night; restore in the morning if still low
        ringerToMax(c);
        Prefs.p(c).edit().putLong("ringLoweredAt", 0).apply();
    }

    static void ringerToMax(Context c) {
        AudioManager am = c.getSystemService(AudioManager.class);
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        // Each step can fail on its own (e.g. Do not disturb without access): try the others anyway.
        try {
            if (nm.getCurrentInterruptionFilter() != NotificationManager.INTERRUPTION_FILTER_ALL
                    && nm.isNotificationPolicyAccessGranted()) {
                nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL);
            }
        } catch (Exception ignored) {
        }
        try {
            am.setRingerMode(AudioManager.RINGER_MODE_NORMAL);
        } catch (Exception ignored) {
        }
        try {
            am.setStreamVolume(AudioManager.STREAM_RING, am.getStreamMaxVolume(AudioManager.STREAM_RING), 0);
        } catch (Exception ignored) {
        }
    }

    /**
     * Puts an auto-answered call on speaker (ordinary or WhatsApp).
     * Tries twice: WhatsApp only picks its audio route once the call connects.
     */
    @SuppressWarnings("deprecation")
    static void speaker(Context c) {
        final AudioManager am = c.getSystemService(AudioManager.class);
        Runnable on = new Runnable() {
            public void run() {
                try {
                    if (Build.VERSION.SDK_INT >= 31) {
                        for (android.media.AudioDeviceInfo d : am.getAvailableCommunicationDevices()) {
                            if (d.getType() == android.media.AudioDeviceInfo.TYPE_BUILTIN_SPEAKER) {
                                am.setCommunicationDevice(d);
                            }
                        }
                    }
                    am.setSpeakerphoneOn(true);
                } catch (Exception ignored) {
                }
            }
        };
        android.os.Handler h = new android.os.Handler(android.os.Looper.getMainLooper());
        h.postDelayed(on, 1500);
        h.postDelayed(on, 4000);
    }

    /** Call ended: returns audio to the normal device (the system does this too, but the API asks for it). */
    static void speakerOff(Context c) {
        if (Build.VERSION.SDK_INT < 31) return;
        try {
            c.getSystemService(AudioManager.class).clearCommunicationDevice();
        } catch (Exception ignored) {
        }
    }

    /** Low battery: one SMS per discharge (re-armed when the charger is connected). */
    static void lowBattery(Context c, int level) {
        if (Prefs.p(c).getBoolean("lowSent", false)) return;
        String name = Prefs.get(c, "name", "");
        String msg = name.isEmpty() ? c.getString(R.string.sms_low, level)
                : c.getString(R.string.sms_low_named, name, level);
        if (send(c, msg) > 0) {
            Prefs.p(c).edit().putBoolean("lowSent", true).apply();
        }
    }

    /** To everyone in "Who gets the warnings". Returns how many SMS were handed to the system. */
    static int send(Context c, String msg) {
        int sent = 0;
        for (String[] p : Prefs.people(c, "family")) {
            if (SmsOutbox.send(c, p[1], msg)) sent++;
        }
        return sent;
    }
}
