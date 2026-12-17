package io.github.scafer.amparo;

import android.app.ActivityOptions;
import android.app.Notification;
import android.app.PendingIntent;
import android.os.Build;
import android.os.Handler;
import android.util.Log;
import android.os.Looper;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import java.util.Locale;

/**
 * Answers WhatsApp and Telegram calls: when a call notification appears
 * from an approved name, it presses the notification's own "Answer" button.
 * Reads only call notifications from these apps and ignores everything else.
 */
public class CallNotificationListener extends NotificationListenerService {

    private static final String[] APPS = {
            "com.whatsapp", "com.whatsapp.w4b", "org.telegram.messenger"
    };

    private final Handler handler = new Handler(Looper.getMainLooper());
    /** WhatsApp updates the notification several times while ringing: schedule only once per call. */
    private final java.util.HashSet<String> scheduled = new java.util.HashSet<>();

    private static boolean watched(String pkg) {
        for (String a : APPS) if (a.equals(pkg)) return true;
        return false;
    }

    private static boolean looksLikeAnswer(CharSequence title) {
        if (title == null) return false;
        String t = title.toString().toLowerCase(Locale.ROOT);
        return t.contains("atender") || t.contains("answer") || t.contains("accept")
                || t.contains("aceitar") || t.contains("responder") || t.contains("contestar")
                || t.contains("répondre") || t.contains("repondre") || t.contains("décrocher")
                || t.contains("annehmen") || t.contains("rispondi") || t.contains("opnemen")
                || t.contains("beantwoorden") || t.contains("odbierz");
    }

    /**
     * Android 12+ (CallStyle): the Answer button is in EXTRA_ANSWER_INTENT, not in actions.
     * Older WhatsApp/Telegram versions use an ordinary button labelled "Answer".
     */
    @SuppressWarnings("deprecation")
    private static PendingIntent findAnswer(Notification n) {
        if (Build.VERSION.SDK_INT >= 31) {
            PendingIntent pi = n.extras.getParcelable(Notification.EXTRA_ANSWER_INTENT);
            if (pi != null) return pi;
        }
        if (n.actions == null) return null;
        for (Notification.Action a : n.actions) {
            if (looksLikeAnswer(a.title) && a.actionIntent != null) return a.actionIntent;
        }
        return null;
    }

    private static final java.util.regex.Pattern MISSED = java.util.regex.Pattern.compile(
            "^(\\d+ )?(chamadas? de (voz|v[ií]deo) perdidas?|missed (voice |video )?calls?"
                    + "|llamadas? (de voz |de v[ií]deo )?perdidas?|appels? (vocal |vocaux |vid[ée]o )?manqu[ée]s?"
                    + "|verpasste[rn]? (sprach|video)?anrufe?|chiamat[ae] (vocal[ei] |video )?pers[ae]"
                    + "|gemiste (spraak|video)?oproep(en)?|nieodebran[ey] połączen(ie|ia)( głosowe| wideo)?)");

    /** Missed WhatsApp/Telegram call: its own category or the text "Missed voice call". */
    static boolean isMissed(Notification n) {
        if ("missed_call".equals(n.category)) return true;
        CharSequence t = n.extras.getCharSequence(Notification.EXTRA_TEXT);
        return t != null && MISSED.matcher(t.toString().toLowerCase(Locale.ROOT)).find();
    }

    @Override
    public void onNotificationPosted(final StatusBarNotification sbn) {
        if (sbn == null || !watched(sbn.getPackageName())) return;
        Notification n = sbn.getNotification();
        if (isMissed(n)) {
            CharSequence who = n.extras.getCharSequence(Notification.EXTRA_TITLE);
            Log.i("Amparo", "missed call " + sbn.getPackageName());
            if (who != null && !who.toString().equalsIgnoreCase("WhatsApp")) {
                Prefs.p(this).edit().putString("appMissedName", who.toString())
                        .putLong("appMissedAt", sbn.getPostTime()).apply();
            }
            return;
        }
        if (!Notification.CATEGORY_CALL.equals(n.category)) return;
        boolean hasAnswer = findAnswer(n) != null;
        StringBuilder titles = new StringBuilder();
        if (n.actions != null) for (Notification.Action x : n.actions) titles.append('[').append(x.title).append(']');
        // Diagnostics without personal data: only field names and button labels.
        Log.i("Amparo", "call notification " + sbn.getPackageName() + ", answer button: " + hasAnswer
                + ", buttons " + titles + ", fields " + n.extras.keySet());
        if (!hasAnswer) return;

        CharSequence title = n.extras.getCharSequence(Notification.EXTRA_TITLE);
        CharSequence text = n.extras.getCharSequence(Notification.EXTRA_TEXT);
        String who = (title == null ? "" : title) + " " + (text == null ? "" : text);
        boolean allowed = Prefs.nameAllowed(this, who);
        Log.i("Amparo", "approved contact: " + allowed);
        if (!allowed) return;

        final String key = sbn.getKey();
        if (!scheduled.add(key)) return;
        int delay = Math.max(0, Math.min(20, Prefs.getInt(this, "delay", 10)));
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                scheduled.remove(key);
                answer(key);
            }
        }, delay * 1000L);
    }

    private void answer(String key) {
        try {
            for (StatusBarNotification s : getActiveNotifications()) {
                if (!s.getKey().equals(key)) continue; // already answered or declined
                PendingIntent a = findAnswer(s.getNotification());
                if (a != null) {
                    if (Build.VERSION.SDK_INT >= 34) {
                        // Answer may open the call screen: request permission to do so from the background.
                        a.send(this, 0, null, null, null, null, ActivityOptions.makeBasic()
                                .setPendingIntentBackgroundActivityStartMode(
                                        ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
                                .toBundle());
                    } else {
                        a.send();
                    }
                    Log.i("Amparo", "answered");
                    Monitor.speaker(this);
                }
                return;
            }
        } catch (PendingIntent.CanceledException e) {
            // The call has ended in the meantime.
        } catch (Exception ignored) {
        }
    }
}
