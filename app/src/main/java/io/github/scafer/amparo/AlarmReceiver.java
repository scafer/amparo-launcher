package io.github.scafer.amparo;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class AlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        Monitor.schedule(c);
        Monitor.check(c);
        Monitor.keepRinger(c);
        Monitor.weekly(c);
        Reminders.schedule(c);
        try {
            c.startForegroundService(new Intent(c, WatchService.class));
        } catch (Exception e) {
            // If the system refuses, the next boot or app launch recovers it.
        }
    }
}
