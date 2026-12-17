package io.github.scafer.amparo;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.provider.CallLog;
import android.telecom.TelecomManager;
import android.provider.ContactsContract;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextClock;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Locale;

/**
 * Simple home screen: a large clock and up to 6 buttons with photo and name.
 * Holding the clock opens the settings (with the PIN, if set).
 */
public class LauncherActivity extends Activity {

    private static final int[] COLORS = {
            0xFF1565C0, 0xFF2E7D32, 0xFFC62828, 0xFFEF6C00, 0xFF6A1B9A, 0xFF00838F
    };
    private static final String MIME_WA_VIDEO = "vnd.android.cursor.item/vnd.com.whatsapp.video.call";
    private static final String WHATSAPP = "com.whatsapp";
    private static final String TELEGRAM = "org.telegram.messenger";
    private static final String MIME_WA_VOICE = "vnd.android.cursor.item/vnd.com.whatsapp.voip.call";

    private LinearLayout tiles;
    private TextView battery, missed;

    private final BroadcastReceiver batteryReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            showBattery(i);
        }
    };

    // Holding the clock is hidden on purpose; with a screen reader, settings open from the app icon.
    @android.annotation.SuppressLint("ClickableViewAccessibility")
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFFF5F5F5);
        root.setPadding(dp(12), dp(12), dp(12), dp(12));

        final TextClock clock = new TextClock(this);
        clock.setFormat24Hour("HH:mm");
        clock.setFormat12Hour("HH:mm");
        clock.setTextSize(56);
        clock.setTextColor(0xFF212121);
        clock.setGravity(Gravity.CENTER);
        // Hold for 5 s (instead of the usual ~0.5 s long press) so the person does not open the settings by accident.
        // After 1 s a countdown (4, 3, 2, 1) appears so the family member knows it is working.
        final Runnable[] tick = new Runnable[1];
        final int[] left = new int[1];
        tick[0] = new Runnable() {
            public void run() {
                if (countdown != null) countdown.cancel();
                if (left[0] == 0) {
                    countdown = null;
                    askPin();
                    return;
                }
                countdown = Toast.makeText(LauncherActivity.this, getString(R.string.settings_in, left[0]), Toast.LENGTH_SHORT);
                countdown.show();
                left[0]--;
                clock.postDelayed(this, 1000);
            }
        };
        clock.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, android.view.MotionEvent e) {
                int a = e.getActionMasked();
                if (a == android.view.MotionEvent.ACTION_DOWN) {
                    left[0] = 4;
                    v.postDelayed(tick[0], 1000);
                } else if (a == android.view.MotionEvent.ACTION_UP || a == android.view.MotionEvent.ACTION_CANCEL) {
                    if (a == android.view.MotionEvent.ACTION_UP) v.performClick();
                    v.removeCallbacks(tick[0]);
                    if (countdown != null) countdown.cancel();
                    countdown = null;
                }
                return true;
            }
        });
        root.addView(clock);

        TextClock date = new TextClock(this);
        date.setFormat24Hour(getString(R.string.date_format));
        date.setFormat12Hour(getString(R.string.date_format));
        date.setTextSize(22);
        date.setTextColor(0xFF455A64);
        date.setGravity(Gravity.CENTER);
        root.addView(date);

        battery = new TextView(this);
        battery.setTextSize(22);
        battery.setGravity(Gravity.CENTER);
        battery.setPadding(dp(8), dp(4), dp(8), dp(4));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        blp.setMargins(dp(6), dp(4), dp(6), dp(8));
        root.addView(battery, blp);

        missed = bigButton(this, "", 0xFFC62828);
        missed.setTextSize(24);
        missed.setPadding(dp(8), dp(12), dp(8), dp(12));
        missed.setVisibility(View.GONE);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        mlp.setMargins(dp(6), 0, dp(6), dp(8));
        root.addView(missed, mlp);

        tiles = new LinearLayout(this);
        tiles.setOrientation(LinearLayout.VERTICAL);
        root.addView(tiles, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        TextView contacts = bigButton(this, getString(R.string.contacts), 0xFF37474F);
        contacts.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(LauncherActivity.this, ContactsActivity.class));
            }
        });
        appsButton = bigButton(this, getString(R.string.apps), 0xFF5E35B1);
        appsButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(LauncherActivity.this, AppsActivity.class));
            }
        });
        LinearLayout bottom = new LinearLayout(this);
        LinearLayout.LayoutParams half = new LinearLayout.LayoutParams(0, dp(88), 1f);
        half.setMargins(dp(6), dp(6), dp(6), dp(6));
        bottom.addView(contacts, half);
        bottom.addView(appsButton, new LinearLayout.LayoutParams(half));
        root.addView(bottom, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        setContentView(root);
        if (Build.VERSION.SDK_INT >= 33) {
            // Back does nothing on the home screen: the person must not leave it by mistake.
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, new android.window.OnBackInvokedCallback() {
                        public void onBackInvoked() {
                        }
                    });
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        // The launcher is the first thing shown after boot: make sure the service is running.
        Monitor.schedule(this);
        Monitor.keepRinger(this);
        hideStatusBar(this);
        appsButton.setVisibility(Prefs.get(this, "apps", "").isEmpty() ? View.GONE : View.VISIBLE);
        try {
            startForegroundService(new Intent(this, WatchService.class));
        } catch (Exception ignored) {
        }
        rebuild();
        showMissed();
        showBattery(registerReceiver(batteryReceiver, new IntentFilter(Intent.ACTION_BATTERY_CHANGED)));
    }

    @Override
    protected void onPause() {
        super.onPause();
        try {
            unregisterReceiver(batteryReceiver);
        } catch (Exception ignored) {
        }
    }

    private void showBattery(Intent i) {
        if (i == null) return;
        int level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        if (level < 0 || scale <= 0) return;
        int pct = level * 100 / scale;
        boolean charging = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0;
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(16));
        if (charging) {
            battery.setText(getString(R.string.charging, pct));
            battery.setTextColor(0xFF2E7D32);
            bg.setColor(Color.TRANSPARENT);
        } else if (pct <= 20) {
            battery.setText(getString(R.string.battery_low, pct));
            battery.setTextColor(Color.WHITE);
            bg.setColor(0xFFC62828);
        } else {
            battery.setText(getString(R.string.battery, pct));
            battery.setTextColor(0xFF455A64);
            bg.setColor(Color.TRANSPARENT);
        }
        battery.setBackground(bg);
    }

    /**
     * Shows the last call if it was missed (last 24 h). After calling back, the last
     * call is a different one and the card disappears on its own. Reads the log on the phone only.
     */
    private void showMissed() {
        missed.setVisibility(View.GONE);
        if (!granted(Manifest.permission.READ_CALL_LOG)) {
            showAppMissed(0);
            return;
        }
        try (Cursor c = getContentResolver().query(CallLog.Calls.CONTENT_URI,
                new String[]{CallLog.Calls.NUMBER, CallLog.Calls.CACHED_NAME,
                        CallLog.Calls.TYPE, CallLog.Calls.DATE},
                null, null, CallLog.Calls.DATE + " DESC")) {
            if (c == null || !c.moveToFirst()) {
                showAppMissed(0);
                return;
            }
            final String number = c.getString(0);
            String cached = c.getString(1);
            long when = c.getLong(3);
            if (showAppMissed(when)) return;
            if (c.getInt(2) != CallLog.Calls.MISSED_TYPE || number == null || number.isEmpty()
                    || System.currentTimeMillis() - when > 24 * 3600000L
                    || when <= Prefs.p(this).getLong("missedSeenAt", 0)) return;
            final long seen = when;
            final String who = cached == null || cached.isEmpty() ? number : cached;
            String hour = new java.text.SimpleDateFormat("HH:mm", Locale.ROOT).format(new java.util.Date(when));
            missed.setText(getString(R.string.missed, who, hour));
            missed.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    // Tapping the card counts as seen: it does not return, even after Cancel.
                    Prefs.p(LauncherActivity.this).edit().putLong("missedSeenAt", seen).apply();
                    missed.setVisibility(View.GONE);
                    choose(LauncherActivity.this, who, number);
                }
            });
            missed.setVisibility(View.VISIBLE);
        } catch (Exception ignored) {
        }
    }

    /**
     * Missed WhatsApp call (stored by CallNotificationListener), if more recent
     * than the last ordinary call. Tapping clears the card and calls back by contact name.
     */
    private boolean showAppMissed(long lastNormalCall) {
        final String name = Prefs.get(this, "appMissedName", "");
        long at = Prefs.p(this).getLong("appMissedAt", 0);
        if (name.isEmpty() || at <= lastNormalCall || System.currentTimeMillis() - at > 24 * 3600000L) return false;
        String hour = new java.text.SimpleDateFormat("HH:mm", Locale.ROOT).format(new java.util.Date(at));
        missed.setText(getString(R.string.missed, name, hour));
        missed.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Prefs.p(LauncherActivity.this).edit().putLong("appMissedAt", 0).apply();
                missed.setVisibility(View.GONE);
                String number = numberOf(name);
                if (number != null) {
                    choose(LauncherActivity.this, name, number);
                } else {
                    Intent wa = getPackageManager().getLaunchIntentForPackage("com.whatsapp");
                    if (wa != null) startActivity(wa);
                }
            }
        });
        missed.setVisibility(View.VISIBLE);
        return true;
    }

    /** Number of the contact with this exact name, or null. */
    private String numberOf(String name) {
        try (Cursor c = getContentResolver().query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                new String[]{ContactsContract.CommonDataKinds.Phone.NUMBER},
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + "=?", new String[]{name}, null)) {
            if (c != null && c.moveToFirst()) return c.getString(0);
        } catch (Exception ignored) {
        }
        return null;
    }

    @Override
    public void onUserInteraction() {
        super.onUserInteraction();
        Prefs.touchSoon(this);
    }


    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    private ArrayList<String> tileLines() {
        ArrayList<String> out = new ArrayList<>();
        for (String s : Prefs.get(this, "tiles", "").split("\n")) {
            if (!s.trim().isEmpty() && out.size() < 6) out.add(s.trim());
        }
        return out;
    }

    private int tileCount;
    private TextView appsButton;
    private Toast countdown;

    private void rebuild() {
        tiles.removeAllViews();
        ArrayList<String> lines = tileLines();
        int n = lines.size();
        tileCount = n;
        if (n == 0) {
            TextView t = new TextView(this);
            t.setText(R.string.setup_hint);
            t.setTextColor(0xFF212121);
            t.setTextSize(22);
            t.setGravity(Gravity.CENTER);
            tiles.addView(t);
            return;
        }
        int cols = n == 1 ? 1 : 2;
        int rows = (n + cols - 1) / cols;
        for (int r = 0; r < rows; r++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            tiles.addView(row, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
            for (int c = 0; c < cols; c++) {
                int idx = r * cols + c;
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
                lp.setMargins(dp(6), dp(6), dp(6), dp(6));
                if (idx < n) {
                    row.addView(tile(idx, lines.get(idx)), lp);
                } else {
                    row.addView(new View(this), lp);
                }
            }
        }
    }

    private View tile(int idx, String line) {
        String[] p = line.split(";");
        final String name = p[0].trim();
        final String number = p.length > 1 ? p[1].trim() : "";
        final String opts = p.length > 2 ? p[2].trim() : "";

        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        t.setGravity(Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(COLORS[idx % COLORS.length]);
        bg.setCornerRadius(dp(24));
        t.setBackground(bg);

        View pic;
        java.io.File own = Prefs.photo(this, number);
        Uri photo = own.exists() ? null : photoUri(number);
        if (own.exists() || photo != null) {
            ImageView img = new ImageView(this);
            img.setScaleType(ImageView.ScaleType.CENTER_CROP);
            // The photo chosen in settings takes priority over the contact's.
            if (own.exists()) img.setImageBitmap(android.graphics.BitmapFactory.decodeFile(own.getPath()));
            else img.setImageURI(photo);
            pic = img;
            GradientDrawable round = new GradientDrawable();
            round.setCornerRadius(dp(20));
            img.setBackground(round);
            img.setClipToOutline(true);
        } else {
            TextView initial = new TextView(this);
            initial.setText(name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase(Locale.ROOT));
            initial.setTextSize(48);
            initial.setTextColor(Color.WHITE);
            initial.setGravity(Gravity.CENTER);
            pic = initial;
        }
        // Fewer buttons = bigger buttons: the photo grows with them.
        int side = dp(tileCount <= 2 ? 180 : 96);
        t.addView(pic, new LinearLayout.LayoutParams(side, side));

        TextView label = new TextView(this);
        label.setText(name);
        label.setTextSize(22);
        label.setTextColor(Color.WHITE);
        label.setGravity(Gravity.CENTER);
        label.setPadding(dp(4), dp(8), dp(4), 0);
        t.addView(label);

        t.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                choose(LauncherActivity.this, name, number, opts);
            }
        });
        return t;
    }

    /**
     * Hides the status bar: the time and battery are already shown large, and it makes it
     * harder to pull down the notification shade by mistake (it then takes two swipes).
     */
    @SuppressWarnings("deprecation")
    static void hideStatusBar(Activity a) {
        if (Build.VERSION.SDK_INT >= 28) {
            // Light background in the camera cut-out too (otherwise a black strip shows); margin so the clock is not covered.
            a.getWindow().getAttributes().layoutInDisplayCutoutMode =
                    android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            View content = a.findViewById(android.R.id.content);
            if (Build.VERSION.SDK_INT < 30) content.setPadding(0, (int) (36 * a.getResources().getDisplayMetrics().density), 0, 0);
            content.setBackgroundColor(0xFFF5F5F5);
        }
        fitBars(a, 36);
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController c = a.getWindow().getInsetsController();
            if (c == null) return;
            c.hide(WindowInsets.Type.statusBars());
            c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        } else {
            a.getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN);
        }
    }

    /**
     * Android 15+ draws behind the system bars: keeps content clear of the camera, the status
     * bar and the navigation bar. minTopDp: minimum top margin (a hidden status bar
     * no longer counts, but the clock must not touch the top edge).
     */
    static void fitBars(Activity a, int minTopDp) {
        if (Build.VERSION.SDK_INT < 30) return;
        final int minTop = (int) (minTopDp * a.getResources().getDisplayMetrics().density);
        a.findViewById(android.R.id.content).setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            public WindowInsets onApplyWindowInsets(View v, WindowInsets w) {
                android.graphics.Insets i = w.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                v.setPadding(i.left, Math.max(i.top, minTop), i.right, i.bottom);
                return w;
            }
        });
    }

    static TextView bigButton(Activity a, String text, int color) {
        TextView b = new TextView(a);
        b.setText(text);
        b.setTextSize(28);
        b.setTextColor(Color.WHITE);
        b.setGravity(Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(24 * a.getResources().getDisplayMetrics().density);
        b.setBackground(bg);
        return b;
    }

    /**
     * Asks how to call, with big buttons. Choosing an option is the confirmation,
     * which prevents calls from accidental taps. Only shows apps that are installed.
     */
    /** Ways to call, in dialogue order: stored key and button label. */
    static final String[] OPT_KEYS = {"ligar", "whatsapp", "whatsappvoz", "telegram"};
    static String[] optLabels(Context c) {
        return c.getResources().getStringArray(R.array.call_ways);
    }

    /** Empty opts = all; otherwise a comma-separated list of OPT_KEYS. */
    static boolean allows(String opts, String key) {
        if (opts == null || opts.isEmpty()) return true;
        for (String o : opts.split(",")) if (o.trim().equals(key)) return true;
        return false;
    }

    static void choose(Activity a, String name, String number) {
        choose(a, name, number, "");
    }

    static void choose(final Activity a, String name, final String number, String opts) {
        final Dialog d = new Dialog(a);
        int px = (int) (16 * a.getResources().getDisplayMetrics().density);
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(0xFFFFFFFF);
        box.setPadding(px, px * 2, px, px);

        TextView q = new TextView(a);
        q.setText(a.getString(R.string.call_q, name));
        q.setTextSize(30);
        q.setTextColor(0xFF212121);
        q.setGravity(Gravity.CENTER);
        q.setPadding(0, 0, 0, px);
        box.addView(q);

        int[] colors = {0xFF2E7D32, 0xFF00695C, 0xFF00796B, 0xFF0277BD};
        String[] needs = {null, WHATSAPP, WHATSAPP, TELEGRAM};
        String[] labels = optLabels(a);
        int shown = 0;
        for (int i = 0; i < OPT_KEYS.length; i++) {
            if (!allows(opts, OPT_KEYS[i]) || (needs[i] != null && !installed(a, needs[i]))) continue;
            option(a, d, box, px, labels[i], colors[i], number, OPT_KEYS[i]);
            shown++;
        }
        // If the chosen options are not installed, never leave the person without a way to call.
        if (shown == 0) option(a, d, box, px, labels[0], colors[0], number, OPT_KEYS[0]);
        option(a, d, box, px, a.getString(R.string.cancel), 0xFF616161, null, null);

        d.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        d.setContentView(box);
        d.show();
        d.getWindow().setLayout(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    private static void option(final Activity a, final Dialog d, LinearLayout box, int px,
                               String text, int color, final String number, final String type) {
        TextView b = bigButton(a, text, color);
        b.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                d.dismiss();
                if (type != null) act(a, number, type);
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, px * 5);
        lp.setMargins(0, px / 2, 0, px / 2);
        box.addView(b, lp);
    }

    static boolean installed(Activity a, String pkg) {
        try {
            a.getPackageManager().getPackageInfo(pkg, 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    private Uri photoUri(String number) {
        if (number.isEmpty() || !granted(Manifest.permission.READ_CONTACTS)) return null;
        Uri u = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number));
        try (Cursor c = getContentResolver().query(
                u, new String[]{ContactsContract.PhoneLookup.PHOTO_URI}, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                String s = c.getString(0);
                if (s != null) return Uri.parse(s);
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private static boolean granted(Activity a, String perm) {
        return a.checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED;
    }

    private boolean granted(String perm) {
        return granted(this, perm);
    }

    static void act(Activity a, String number, String type) {
        try {
            switch (type) {
                case "whatsapp":
                    openWhatsApp(a, number, MIME_WA_VIDEO);
                    break;
                case "whatsappvoz":
                    openWhatsApp(a, number, MIME_WA_VOICE);
                    break;
                case "telegram":
                    // Opens the chat; Telegram has no reliable shortcut for a direct call.
                    a.startActivity(new Intent(Intent.ACTION_VIEW,
                            Uri.parse("tg://resolve?phone=" + Prefs.digits(number))));
                    break;
                default:
                    if (a.checkSelfPermission(Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED) {
                        // No permission: opens the dialler with the number, the person just taps call.
                        a.startActivity(new Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null)));
                        break;
                    }
                    // On speaker: easier to hear, no need to hold the phone to the ear.
                    Bundle extras = new Bundle();
                    extras.putBoolean(TelecomManager.EXTRA_START_CALL_WITH_SPEAKERPHONE, true);
                    a.getSystemService(TelecomManager.class)
                            .placeCall(Uri.fromParts("tel", number, null), extras);
            }
        } catch (Exception e) {
            Toast.makeText(a, R.string.cant_call, Toast.LENGTH_LONG).show();
        }
    }

    private static void openWhatsApp(Activity a, String number, String mime) {
        long id = whatsAppDataId(a, number, mime);
        if (id >= 0) {
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(Uri.parse("content://com.android.contacts/data/" + id), mime);
            i.setPackage(WHATSAPP);
            a.startActivity(i);
            return;
        }
        // No shortcut (contact not saved or no permission): opens the chat.
        a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/" + Prefs.digits(number))));
    }

    /** Finds the contact data row WhatsApp creates for calls. */
    private static long whatsAppDataId(Activity a, String number, String mime) {
        if (!granted(a, Manifest.permission.READ_CONTACTS)) return -1;
        try (Cursor c = a.getContentResolver().query(
                ContactsContract.Data.CONTENT_URI,
                new String[]{ContactsContract.Data._ID, ContactsContract.Data.DATA1},
                ContactsContract.Data.MIMETYPE + "=?", new String[]{mime}, null)) {
            while (c != null && c.moveToNext()) {
                if (Prefs.sameNumber(c.getString(1), number)) return c.getLong(0);
            }
        } catch (Exception ignored) {
        }
        return -1;
    }

    private void askPin() {
        startActivity(new Intent(this, MainActivity.class)); // the PIN is asked for on that screen
    }
}
