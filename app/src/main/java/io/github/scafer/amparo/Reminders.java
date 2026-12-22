package io.github.scafer.amparo;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.os.Build;

import java.util.ArrayList;
import java.util.Calendar;

/**
 * Reminders (medicine, meals, appointments). Stored as "HH:MM;text;days" lines in "reminders", where days are
 * Calendar.DAY_OF_WEEK digits (1 = Sunday … 7 = Saturday), e.g. "246"; empty means every day.
 * When one is due it goes to "remPending" ("at;text;smsSent" lines) until the person taps "Done";
 * if nobody confirms within an hour, the family gets an SMS.
 */
final class Reminders {
    private Reminders() {}

    static final int MAX = 8;
    private static final long ESCALATE_MS = 60 * 60 * 1000L;
    private static final long DROP_MS = 24 * 3600 * 1000L;
    private static final String CHANNEL = "reminders";
    private static final int NOTIF_ID = 2;

    /** Turned on or off by the family in settings (on by default; with no reminders it does nothing). */
    static boolean on(Context c) {
        return Prefs.p(c).getBoolean("remindersOn", true);
    }

    /** [time "HH:MM", text] in time order; empty when reminders are turned off. */
    static ArrayList<String[]> list(Context c) {
        ArrayList<String[]> out = on(c) ? Prefs.people(c, "reminders") : new ArrayList<String[]>();
        java.util.Collections.sort(out, (a, b) -> Integer.compare(minutes(a[0]), minutes(b[0])));
        return out;
    }

    /** All saved reminders, also while turned off (for the settings list). */
    static ArrayList<String[]> saved(Context c) {
        ArrayList<String[]> out = Prefs.people(c, "reminders");
        java.util.Collections.sort(out, (a, b) -> Integer.compare(minutes(a[0]), minutes(b[0])));
        return out;
    }

    static void store(Context c, ArrayList<String[]> items) {
        StringBuilder s = new StringBuilder();
        for (String[] r : items) {
            s.append(r[0]).append(';').append(r[1].replaceAll("[;\\n]", " "));
            if (r.length > 2 && !r[2].isEmpty()) s.append(';').append(r[2]);
            s.append('\n');
        }
        Prefs.p(c).edit().putString("reminders", s.toString()).apply();
        schedule(c);
    }

    /** "HH:MM" to minutes since midnight, -1 if invalid. */
    static int minutes(String hhmm) {
        try {
            String[] p = hhmm.split(":");
            int h = Integer.parseInt(p[0].trim()), m = Integer.parseInt(p[1].trim());
            return h >= 0 && h < 24 && m >= 0 && m < 60 ? h * 60 + m : -1;
        } catch (Exception e) {
            return -1;
        }
    }

    static String hour(long at) {
        return new java.text.SimpleDateFormat("HH:mm", java.util.Locale.ROOT).format(new java.util.Date(at));
    }

    /** True if the reminder's days (empty = every day) include the day of "cal". */
    static boolean onDay(String days, Calendar cal) {
        return days == null || days.isEmpty() || days.indexOf((char) ('0' + cal.get(Calendar.DAY_OF_WEEK))) >= 0;
    }

    /** First reminder time strictly after "after", or -1 if there are none. */
    static long next(Context c, long after) {
        long best = -1;
        for (String[] r : list(c)) {
            int m = minutes(r[0]);
            if (m < 0) continue;
            Calendar cal = Calendar.getInstance();
            cal.setTimeInMillis(after);
            cal.set(Calendar.HOUR_OF_DAY, m / 60);
            cal.set(Calendar.MINUTE, m % 60);
            cal.set(Calendar.SECOND, 0);
            cal.set(Calendar.MILLISECOND, 0);
            // Today if still ahead, else the next chosen day (at most a week away).
            for (int i = 0; i < 8; i++, cal.add(Calendar.DAY_OF_YEAR, 1)) {
                if (cal.getTimeInMillis() <= after || !onDay(r[2], cal)) continue;
                if (best < 0 || cal.getTimeInMillis() < best) best = cal.getTimeInMillis();
                break;
            }
        }
        return best;
    }

    private static PendingIntent alarmIntent(Context c, long at) {
        return PendingIntent.getBroadcast(c, 2, new Intent(c, ReminderReceiver.class).putExtra("at", at),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    /** Sets one alarm for the next reminder. Cheap: called on every home screen and periodic check. */
    static void schedule(Context c) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        long now = System.currentTimeMillis();
        long at = next(c, now);
        // An alarm already set and not yet fired is kept (if its reminder still exists): an inexact
        // alarm can come minutes late, and moving it to tomorrow would lose today's reminder.
        long armed = Prefs.p(c).getLong("remArmed", 0);
        if (armed > now - 6 * 3600000L && (at < 0 || armed < at) && hasReminderAt(c, armed)) at = armed;
        if (at < 0) {
            am.cancel(alarmIntent(c, 0));
            Prefs.p(c).edit().remove("remArmed").apply();
            return;
        }
        Prefs.p(c).edit().putLong("remArmed", at).apply();
        PendingIntent pi = alarmIntent(c, at);
        try {
            if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) {
                // Alarm clock: rings on time even in battery saving (doze).
                PendingIntent show = PendingIntent.getActivity(c, 3, new Intent(c, ReminderActivity.class),
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                am.setAlarmClock(new AlarmManager.AlarmClockInfo(at, show), pi);
                return;
            }
        } catch (SecurityException ignored) {
        }
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
    }

    private static boolean hasReminderAt(Context c, long at) {
        int m = minutes(hour(at));
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(at);
        for (String[] r : list(c)) if (minutes(r[0]) == m && onDay(r[2], cal)) return true;
        return false;
    }

    /** The alarm went off: every reminder at that time becomes pending, and the screen and sound go on. */
    static void fire(Context c, long at) {
        Prefs.p(c).edit().remove("remArmed").apply();
        int m = minutes(hour(at));
        ArrayList<String[]> pending = pending(c);
        boolean any = false;
        Calendar day = Calendar.getInstance();
        day.setTimeInMillis(at);
        for (String[] r : list(c)) {
            if (minutes(r[0]) != m || !onDay(r[2], day)) continue;
            boolean dup = false;
            for (String[] p : pending) dup |= p[1].equals(r[1]) && Math.abs(Long.parseLong(p[0]) - at) < 120000;
            if (!dup) pending.add(new String[]{String.valueOf(at), r[1], "0"});
            any = true;
        }
        storePending(c, pending);
        schedule(c);
        if (!any) return;
        alert(c);
        try {
            // Phone in use (home screen visible): open the big screen at once; otherwise the notification's
            // full screen intent shows it (locked or screen off) or it stays as a heads-up and a home screen card.
            c.startActivity(new Intent(c, ReminderActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Exception ignored) {
        }
    }

    private static void alert(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        NotificationChannel ch = new NotificationChannel(CHANNEL, c.getString(R.string.reminders),
                NotificationManager.IMPORTANCE_HIGH);
        // Alarm sound: still heard when the ringer is low.
        ch.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION), new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
        ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        nm.createNotificationChannel(ch);
        String[] first = firstPending(c);
        PendingIntent open = PendingIntent.getActivity(c, 4, new Intent(c, ReminderActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification n = new Notification.Builder(c, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle(c.getString(R.string.reminder))
                .setContentText(first == null ? "" : first[1])
                .setCategory(Notification.CATEGORY_ALARM)
                .setContentIntent(open)
                .setFullScreenIntent(open, true)
                .setTimeoutAfter(10 * 60 * 1000L) // the sound repeats for up to 10 minutes
                .build();
        n.flags |= Notification.FLAG_INSISTENT;
        try {
            nm.notify(NOTIF_ID, n);
        } catch (SecurityException ignored) {
            // Notifications not allowed: the card on the home screen still shows.
        }
    }

    static ArrayList<String[]> pending(Context c) {
        ArrayList<String[]> out = new ArrayList<>();
        if (!on(c)) return out;
        long now = System.currentTimeMillis();
        for (String line : Prefs.get(c, "remPending", "").split("\n")) {
            String[] p = line.split(";", 3);
            if (p.length < 3) continue;
            try {
                // Stored as at;sent;text (text last), used as [at, text, sent].
                if (now - Long.parseLong(p[0]) < DROP_MS) out.add(new String[]{p[0], p[2], p[1]});
            } catch (NumberFormatException ignored) {
            }
        }
        return out;
    }

    private static void storePending(Context c, ArrayList<String[]> items) {
        StringBuilder s = new StringBuilder();
        for (String[] p : items) s.append(p[0]).append(';').append(p[2]).append(';').append(p[1]).append('\n');
        Prefs.p(c).edit().putString("remPending", s.toString()).apply();
    }

    /** [at, text] of the oldest reminder not yet confirmed, or null. */
    static String[] firstPending(Context c) {
        ArrayList<String[]> p = pending(c);
        return p.isEmpty() ? null : p.get(0);
    }

    /** The big screen is showing: it rings and speaks by itself, the notification would only cover it. */
    static void quiet(Context c) {
        c.getSystemService(NotificationManager.class).cancel(NOTIF_ID);
    }

    static void confirm(Context c, String at, String text) {
        ArrayList<String[]> p = pending(c);
        for (int i = 0; i < p.size(); i++) {
            if (p.get(i)[0].equals(at) && p.get(i)[1].equals(text)) {
                p.remove(i);
                break;
            }
        }
        storePending(c, p);
        if (p.isEmpty()) c.getSystemService(NotificationManager.class).cancel(NOTIF_ID);
    }

    /** Called by the periodic check: an hour without "Done" sends one SMS to the family. */
    static void escalate(Context c) {
        ArrayList<String[]> p = pending(c);
        long now = System.currentTimeMillis();
        boolean changed = false;
        String name = Prefs.get(c, "name", "");
        for (String[] r : p) {
            if (!"0".equals(r[2]) || now - Long.parseLong(r[0]) < ESCALATE_MS) continue;
            String when = hour(Long.parseLong(r[0]));
            String msg = name.isEmpty() ? c.getString(R.string.sms_reminder, r[1], when)
                    : c.getString(R.string.sms_reminder_named, name, r[1], when);
            if (Prefs.people(c, "family").isEmpty() || Monitor.send(c, msg) > 0) {
                r[2] = "1";
                changed = true;
            }
        }
        if (changed) storePending(c, p);
    }
}
