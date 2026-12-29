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
import android.media.AudioManager;
import android.os.BatteryManager;
import android.os.Build;
import android.os.IBinder;
import android.os.SystemClock;

/**
 * Persistent service. Records only screen UNLOCKS, charger CONNECTIONS, CALLS (that one took place) and low battery.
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
            if (Intent.ACTION_USER_PRESENT.equals(i.getAction())) Prefs.used(c);
            else Prefs.touch(c);
        }
    };

    /** AudioManager.OnModeChangedListener (Android 12+): the only sign of WhatsApp and Telegram calls. */
    private Object callMode;
    private long talkingSince = 0;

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
        if (Build.VERSION.SDK_INT >= 31) {
            AudioManager.OnModeChangedListener l = new AudioManager.OnModeChangedListener() {
                @Override
                public void onModeChanged(int mode) {
                    long now = SystemClock.elapsedRealtime();
                    if (mode == AudioManager.MODE_IN_COMMUNICATION) {
                        if (talkingSince == 0) talkingSince = now;
                        return;
                    }
                    if (talkingSince != 0 && now - talkingSince >= Monitor.TALK_MS) Prefs.touch(WatchService.this);
                    talkingSince = 0;
                }
            };
            getSystemService(AudioManager.class).addOnModeChangedListener(getMainExecutor(), l);
            callMode = l;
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
        if (Build.VERSION.SDK_INT >= 31) {
            getSystemService(AudioManager.class)
                    .removeOnModeChangedListener((AudioManager.OnModeChangedListener) callMode);
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
