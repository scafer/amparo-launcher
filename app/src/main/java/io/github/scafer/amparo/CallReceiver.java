package io.github.scafer.amparo;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.telecom.TelecomManager;
import android.telephony.TelephonyManager;

/** Answers ordinary (GSM) calls from approved numbers only. */
public class CallReceiver extends BroadcastReceiver {

    private static long lastScheduled = 0;

    @Override
    public void onReceive(final Context c, Intent i) {
        if (!TelephonyManager.ACTION_PHONE_STATE_CHANGED.equals(i.getAction())) return;
        String state = i.getStringExtra(TelephonyManager.EXTRA_STATE);
        if (TelephonyManager.EXTRA_STATE_IDLE.equals(state)) Monitor.speakerOff(c);
        if (!TelephonyManager.EXTRA_STATE_RINGING.equals(state)) return;

        // The system sends two broadcasts; only the second carries the number.
        String number = i.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER);
        if (number == null || !Prefs.isAllowed(c, number)) return;

        long now = System.currentTimeMillis();
        if (now - lastScheduled < 3000) return;
        lastScheduled = now;

        int delay = Math.max(0, Math.min(20, Prefs.getInt(c, "delay", 10)));
        final PendingResult pending = goAsync();
        new Handler(Looper.getMainLooper()).postDelayed(new Runnable() {
            @Override
            public void run() {
                try {
                    answer(c);
                } finally {
                    pending.finish();
                }
            }
        }, delay * 1000L);
    }

    private void answer(Context c) {
        try {
            TelephonyManager tm = (TelephonyManager) c.getSystemService(Context.TELEPHONY_SERVICE);
            // Only answers if it is still ringing (the person may have answered or declined).
            if (tm.getCallState() != TelephonyManager.CALL_STATE_RINGING) return;
            if (c.checkSelfPermission(android.Manifest.permission.ANSWER_PHONE_CALLS)
                    != android.content.pm.PackageManager.PERMISSION_GRANTED) return;
            TelecomManager tc = (TelecomManager) c.getSystemService(Context.TELECOM_SERVICE);
            tc.acceptRingingCall();
            Monitor.speaker(c);
        } catch (Exception e) {
            // No permission or the system refused: the phone keeps ringing as usual.
        }
    }
}
