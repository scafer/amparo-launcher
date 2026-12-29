package io.github.scafer.amparo;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.provider.Telephony;
import android.telephony.SmsMessage;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Off by default. Answers "Amparo PIN status" with the phone's status and, if that is also turned on,
 * obeys "hours 6", "sleep 22 8" and "sound" after the PIN; everyone who gets the warnings hears of each change.
 * Only for numbers in "Who gets the warnings" and with the right PIN: an SMS sender can be faked.
 */
public class SmsReceiver extends BroadcastReceiver {

    /** Each command in the app's languages. */
    private static final String STATUS = "status|estado|[ée]tat|stato|stan";
    private static final String HOURS = "hours|horas|heures|stunden|ore|uren|godziny";
    private static final String SLEEP = "sleep|sono|sue[ñn]o|sommeil|schlaf|sonno|slaap|sen";
    private static final String SOUND = "sound|som|sonido|son|ton|suono|geluid|d[źz]wi[ęe]k";
    private static final Pattern REQUEST = Pattern.compile(
            "\\s*amparo\\s+([0-9]{4,})\\s+(?:(" + STATUS + ")|(" + SOUND + ")|(?:" + HOURS + ")\\s+([0-9]{1,2})"
                    + "|(?:" + SLEEP + ")\\s+([0-9]{1,2})\\s+([0-9]{1,2}))[\\s.!]*",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final int MAX_WRONG = 3;
    private static final long LOCK_MS = 60 * 60 * 1000L;

    @Override
    public void onReceive(Context c, Intent i) {
        if (!Telephony.Sms.Intents.SMS_RECEIVED_ACTION.equals(i.getAction())) return;
        SharedPreferences p = Prefs.p(c);
        String pin = p.getString("remotePin", "");
        if (!p.getBoolean("remote", false) || pin.isEmpty()) return;

        SmsMessage[] parts = Telephony.Sms.Intents.getMessagesFromIntent(i);
        if (parts == null || parts.length == 0 || parts[0] == null) return;
        StringBuilder body = new StringBuilder();
        for (SmsMessage m : parts) body.append(m.getMessageBody());
        Matcher request = REQUEST.matcher(body);
        if (!request.matches()) return;

        String to = null;
        String who = null;
        for (String[] f : Prefs.people(c, "family")) {
            if (Prefs.sameNumber(f[1], parts[0].getOriginatingAddress())) {
                to = f[1];
                who = f[0];
            }
        }
        long now = System.currentTimeMillis();
        if (to == null || now < p.getLong("remoteLocked", 0)) return;

        if (!pin.equals(request.group(1))) {
            int wrong = p.getInt("remoteWrong", 0) + 1;
            boolean lock = wrong >= MAX_WRONG;
            p.edit().putInt("remoteWrong", lock ? 0 : wrong)
                    .putLong("remoteLocked", lock ? now + LOCK_MS : 0).apply();
            return;
        }
        p.edit().putInt("remoteWrong", 0).apply();
        String ringer = " " + c.getString(R.string.sms_ringer, Monitor.ringerPercent(c));
        if (request.group(2) != null) {
            SmsOutbox.send(c, to, Monitor.status(c) + ringer);
        } else if (!p.getBoolean("remoteChange", false)) {
            SmsOutbox.send(c, to, c.getString(R.string.sms_change_off));
        } else {
            change(c, request, to, who);
        }
    }

    private static void change(Context c, Matcher request, String to, String who) {
        String msg;
        if (request.group(3) != null) {
            Monitor.ringerToMax(c);
            msg = c.getString(R.string.sms_change_sound, who)
                    + " " + c.getString(R.string.sms_ringer, Monitor.ringerPercent(c));
        } else {
            SharedPreferences.Editor e = Prefs.p(c).edit();
            if (request.group(4) != null) {
                int hours = Integer.parseInt(request.group(4));
                if (hours < 1 || hours > 72) {
                    SmsOutbox.send(c, to, c.getString(R.string.sms_change_invalid));
                    return;
                }
                e.putInt("hours", hours);
            } else {
                int start = Integer.parseInt(request.group(5));
                int end = Integer.parseInt(request.group(6));
                if (start > 23 || end > 23) {
                    SmsOutbox.send(c, to, c.getString(R.string.sms_change_invalid));
                    return;
                }
                e.putInt("quietStart", start).putInt("quietEnd", end);
            }
            e.apply();
            // The hours that really apply: the sleep hours limit them.
            msg = c.getString(R.string.sms_change_done, who, Monitor.limitHours(c),
                    Prefs.getInt(c, "quietStart", 22), Prefs.getInt(c, "quietEnd", 8));
        }
        String name = Prefs.get(c, "name", "");
        Monitor.send(c, name.isEmpty() ? msg : msg + " (" + name + ")");
    }
}
