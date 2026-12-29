package io.github.scafer.amparo;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.telephony.SmsManager;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * Sends SMS and hears from the system whether they left the phone. The ones that did not (no signal,
 * airplane mode) wait here and go again on the next checks (15 min), for up to a day.
 */
public class SmsOutbox extends BroadcastReceiver {

    private static final long GIVE_UP_MS = 24 * 60 * 60 * 1000L;

    /** False if the system refused it at once (e.g. no permission): it is not kept for later. */
    static boolean send(Context c, String number, String msg) {
        return send(c, number, msg, System.currentTimeMillis());
    }

    private static boolean send(Context c, String number, String msg, long firstTry) {
        try {
            SmsManager sm = Build.VERSION.SDK_INT >= 31
                    ? c.getSystemService(SmsManager.class)
                    : SmsManager.getDefault();
            ArrayList<String> parts = sm.divideMessage(msg);
            String entry = firstTry + "\t" + number + "\t" + msg;
            PendingIntent result = PendingIntent.getBroadcast(c, entry.hashCode(),
                    new Intent(c, SmsOutbox.class).putExtra("entry", entry),
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            sm.sendMultipartTextMessage(number, null, parts,
                    new ArrayList<>(Collections.nCopies(parts.size(), result)), null);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** One result per part of the SMS: the set keeps a failed message only once. */
    @Override
    public void onReceive(Context c, Intent i) {
        String entry = i.getStringExtra("entry");
        if (getResultCode() == Activity.RESULT_OK || entry == null) return;
        Set<String> waiting = waiting(c);
        waiting.add(entry);
        store(c, waiting);
    }

    static void retry(Context c) {
        Set<String> waiting = waiting(c);
        if (waiting.isEmpty()) return;
        store(c, new HashSet<>()); // the ones that fail again come back through onReceive
        Set<String> refused = new HashSet<>();
        for (String entry : waiting) {
            String[] p = entry.split("\t", 3);
            long firstTry = Long.parseLong(p[0]);
            if (System.currentTimeMillis() - firstTry > GIVE_UP_MS) continue;
            if (!send(c, p[1], p[2], firstTry)) refused.add(entry);
        }
        if (!refused.isEmpty()) store(c, refused);
    }

    /** Forgets a message that is no longer true. */
    static void drop(Context c, String msg) {
        Set<String> waiting = waiting(c);
        if (waiting.removeIf(entry -> entry.endsWith("\t" + msg))) store(c, waiting);
    }

    private static Set<String> waiting(Context c) {
        return new HashSet<>(Prefs.p(c).getStringSet("outbox", Collections.emptySet()));
    }

    private static void store(Context c, Set<String> waiting) {
        Prefs.p(c).edit().putStringSet("outbox", waiting).apply();
    }
}
