package io.github.scafer.amparo;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        String a = i.getAction();
        if (!Intent.ACTION_BOOT_COMPLETED.equals(a) && !Intent.ACTION_MY_PACKAGE_REPLACED.equals(a)
                && !Intent.ACTION_TIME_CHANGED.equals(a) && !Intent.ACTION_TIMEZONE_CHANGED.equals(a)) return;
        Monitor.schedule(c);
        Reminders.schedule(c);
        try {
            c.startForegroundService(new Intent(c, WatchService.class));
        } catch (Exception e) {
            // Ignored: the periodic alarm tries again.
        }
    }
}
