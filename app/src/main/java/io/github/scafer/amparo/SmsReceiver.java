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
 * Off by default. Answers "Amparo PIN status" with the phone's status. Changes nothing on the phone.
 * Only for numbers in "Who gets the warnings" and with the right PIN: an SMS sender can be faked.
 */
public class SmsReceiver extends BroadcastReceiver {

    /** "status" in the app's languages. */
    private static final Pattern REQUEST = Pattern.compile(
            "\\s*amparo\\s+([0-9]{4,})\\s+(status|estado|[ée]tat|stato|stan)\\W*",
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
        for (String[] f : Prefs.people(c, "family")) {
            if (Prefs.sameNumber(f[1], parts[0].getOriginatingAddress())) to = f[1];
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
        SmsOutbox.send(c, to, Monitor.status(c) + " " + c.getString(R.string.sms_ringer, Monitor.ringerPercent(c)));
    }
}
