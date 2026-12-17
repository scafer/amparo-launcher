package io.github.scafer.amparo;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ServiceInfo;
import android.os.BatteryManager;
import android.os.Build;
import android.os.IBinder;

/**
 * Persistent service. Records only screen UNLOCKS, charger CONNECTIONS and low battery.
 * Does not read messages, apps, location or the screen.
 */
public class WatchService extends Service {

    private final BroadcastReceiver activity = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            if (Intent.ACTION_BATTERY_LOW.equals(i.getAction())) {
                BatteryManager bm = c.getSystemService(BatteryManager.class);
                Monitor.lowBattery(c, bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY));
                return;
            }
            if (Intent.ACTION_POWER_CONNECTED.equals(i.getAction())) {
                Prefs.p(c).edit().putBoolean("lowSent", false).apply();
            }
            Prefs.touch(c);
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(
                "apoio", getString(R.string.app_name), NotificationManager.IMPORTANCE_MIN));
        Notification n = new Notification.Builder(this, "apoio")
                .setContentTitle(getString(R.string.notif_active))
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setOngoing(true)
                .build();
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(1, n);
        }

        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_USER_PRESENT);
        f.addAction(Intent.ACTION_POWER_CONNECTED);
        f.addAction(Intent.ACTION_POWER_DISCONNECTED);
        f.addAction(Intent.ACTION_BATTERY_LOW);
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(activity, f, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(activity, f); // only receives system broadcasts
        }
        Monitor.schedule(this);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        try {
            unregisterReceiver(activity);
        } catch (Exception ignored) {
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
