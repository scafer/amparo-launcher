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

    private static final String MIME_WA_VIDEO = "vnd.android.cursor.item/vnd.com.whatsapp.video.call";
    private static final String WHATSAPP = "com.whatsapp";
    private static final String TELEGRAM = "org.telegram.messenger";
    private static final String MIME_WA_VOICE = "vnd.android.cursor.item/vnd.com.whatsapp.voip.call";

    private LinearLayout tiles;
    private TextView battery, missed, reminder, sos;
    private Theme theme;
    /** Theme and text size the screen was built with: rebuilt when the family changes them. */
    private String builtWith;
    private android.speech.tts.TextToSpeech tts;

    private final BroadcastReceiver batteryReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            showBattery(i);
        }
    };

    private static String look(Context c) {
        return Prefs.get(c, "theme", "light") + Prefs.getInt(c, "textSize", 0);
    }

    // Holding the clock is hidden on purpose; with a screen reader, settings open from the app icon.
    @android.annotation.SuppressLint("ClickableViewAccessibility")
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        theme = Theme.of(this);
        builtWith = look(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(theme.bg);
        root.setPadding(dp(12), dp(12), dp(12), dp(12));

        final TextClock clock = new TextClock(this);
        clock.setFormat24Hour("HH:mm");
        clock.setFormat12Hour("HH:mm");
        clock.setTextSize(theme.sp(56));
        clock.setTextColor(theme.text);
        clock.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        clock.setGravity(Gravity.CENTER);
        // Screen readers read the time itself and announce the tap action as "hear the time".
        clock.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            public void onInitializeAccessibilityNodeInfo(View host, android.view.accessibility.AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.addAction(new android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction(
                        android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK, getString(R.string.say_time_hint)));
            }
        });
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
            private long down;

            @Override
            public boolean onTouch(View v, android.view.MotionEvent e) {
                int a = e.getActionMasked();
                if (a == android.view.MotionEvent.ACTION_DOWN) {
                    down = e.getEventTime();
                    left[0] = 4;
                    v.postDelayed(tick[0], 1000);
                } else if (a == android.view.MotionEvent.ACTION_UP || a == android.view.MotionEvent.ACTION_CANCEL) {
                    v.removeCallbacks(tick[0]);
                    if (countdown != null) countdown.cancel();
                    countdown = null;
                    if (a == android.view.MotionEvent.ACTION_UP && e.getEventTime() - down < 1000) v.performClick();
                }
                return true;
            }
        });
        // A short tap says the time and date out loud: helps with low vision.
        clock.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                sayTime();
            }
        });
        root.addView(clock);

        TextClock date = new TextClock(this);
        date.setFormat24Hour(getString(R.string.date_format));
        date.setFormat12Hour(getString(R.string.date_format));
        date.setTextSize(theme.sp(22));
        date.setTextColor(theme.sub);
        date.setGravity(Gravity.CENTER);
        date.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                sayTime();
            }
        });
        root.addView(date);

        battery = new TextView(this);
        battery.setTextSize(theme.sp(20));
        battery.setGravity(Gravity.CENTER);
        battery.setPadding(dp(8), dp(4), dp(8), dp(4));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        blp.setMargins(dp(6), dp(4), dp(6), dp(8));
        root.addView(battery, blp);

        reminder = bigButton(this, "", theme.warn);
        reminder.setTextSize(theme.sp(24));
        reminder.setPadding(dp(8), dp(12), dp(8), dp(12));
        reminder.setVisibility(View.GONE);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rlp.setMargins(dp(6), 0, dp(6), dp(8));
        root.addView(reminder, rlp);

        missed = bigButton(this, "", theme.danger);
        missed.setTextSize(theme.sp(24));
        missed.setPadding(dp(8), dp(12), dp(8), dp(12));
        missed.setVisibility(View.GONE);
        root.addView(missed, new LinearLayout.LayoutParams(rlp));

        tiles = new LinearLayout(this);
        tiles.setOrientation(LinearLayout.VERTICAL);
        root.addView(tiles, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        TextView contacts = bigButton(this, getString(R.string.contacts), theme.neutral);
        contacts.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(LauncherActivity.this, ContactsActivity.class));
            }
        });
        appsButton = bigButton(this, getString(R.string.apps), theme.neutral);
        appsButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(LauncherActivity.this, AppsActivity.class));
            }
        });
        LinearLayout bottom = new LinearLayout(this);
        LinearLayout.LayoutParams half = new LinearLayout.LayoutParams(0, dp(80 + 8 * Math.round((theme.scale - 1) * 10)), 1f);
        half.setMargins(dp(6), dp(6), dp(6), dp(6));
        bottom.addView(contacts, half);
        bottom.addView(appsButton, new LinearLayout.LayoutParams(half));
        root.addView(bottom, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        sos = bigButton(this, getString(R.string.sos), theme.danger);
        sos.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        sos.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                askHelp(LauncherActivity.this);
            }
        });
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(72 + 8 * Math.round((theme.scale - 1) * 10)));
        slp.setMargins(dp(6), dp(6), dp(6), dp(6));
        root.addView(sos, slp);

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
    protected void onDestroy() {
        if (tts != null) tts.shutdown();
        super.onDestroy();
    }

    /** Says the time and the date with the phone's voice (started on first use, it takes a moment). */
    private void sayTime() {
        final String text = getString(R.string.say_time,
                java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(new java.util.Date()),
                android.text.format.DateFormat.format(getString(R.string.date_format), new java.util.Date()));
        if (tts != null) {
            tts.speak(text, android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, "time");
            return;
        }
        tts = new android.speech.tts.TextToSpeech(this, new android.speech.tts.TextToSpeech.OnInitListener() {
            public void onInit(int status) {
                if (status == android.speech.tts.TextToSpeech.SUCCESS && tts != null) {
                    tts.setSpeechRate(0.85f); // a little slower is easier to follow
                    tts.speak(text, android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, "time");
                }
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!look(this).equals(builtWith)) {
            recreate();
            return;
        }
        // The launcher is the first thing shown after boot: make sure the service is running.
        Monitor.schedule(this);
        Monitor.keepRinger(this);
        Reminders.schedule(this);
        hideStatusBar(this);
        appsButton.setVisibility(Prefs.get(this, "apps", "").isEmpty() && !Prefs.p(this).getBoolean("torch", false)
                ? View.GONE : View.VISIBLE);
        sos.setVisibility(Prefs.people(this, "family").isEmpty() || !Prefs.p(this).getBoolean("sos", true)
                ? View.GONE : View.VISIBLE);
        try {
            startForegroundService(new Intent(this, WatchService.class));
        } catch (Exception ignored) {
        }
        showReminder();
        showMissed();
        rebuild(); // after the cards: the room left for the buttons depends on them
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

    /** A reminder not yet confirmed: big card; tapping it opens the reminder screen. */
    private void showReminder() {
        String[] r = Reminders.firstPending(this);
        if (r == null) {
            reminder.setVisibility(View.GONE);
            return;
        }
        reminder.setText(getString(R.string.reminder_card, r[1], Reminders.hour(Long.parseLong(r[0]))));
        reminder.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                startActivity(new Intent(LauncherActivity.this, ReminderActivity.class));
            }
        });
        reminder.setVisibility(View.VISIBLE);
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
            battery.setTextColor(theme.ok);
            bg.setColor(Color.TRANSPARENT);
        } else if (pct <= 20) {
            battery.setText(getString(R.string.battery_low, pct));
            battery.setTextColor(Theme.on(theme.danger));
            bg.setColor(theme.danger);
        } else {
            battery.setText(getString(R.string.battery, pct));
            battery.setTextColor(theme.sub);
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

    /** What the buttons were last built from: skips decoding photos again on every return to home. */
    private String tilesBuiltFrom;

    private void rebuild() {
        ArrayList<String> lines = tileLines();
        StringBuilder from = new StringBuilder(lines.toString()).append(granted(Manifest.permission.READ_CONTACTS))
                .append(reminder.getVisibility()).append(missed.getVisibility());
        for (String l : lines) from.append(Prefs.photo(this, l.split(";").length > 1 ? l.split(";")[1] : "").lastModified());
        if (from.toString().equals(tilesBuiltFrom)) return;
        tilesBuiltFrom = from.toString();
        tiles.removeAllViews();
        int n = lines.size();
        tileCount = n;
        if (n == 0) {
            TextView t = new TextView(this);
            t.setText(R.string.setup_hint);
            t.setTextColor(theme.text);
            t.setTextSize(theme.sp(22));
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
        int fill = theme.tiles[idx % theme.tiles.length];
        int ink = Theme.on(fill);
        bg.setColor(fill);
        bg.setCornerRadius(dp(24));
        if (theme.dark && fill == theme.bg) bg.setStroke(dp(3), theme.stroke);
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
            initial.setTextColor(ink);
            initial.setGravity(Gravity.CENTER);
            pic = initial;
        }
        // The picture takes the height that is left, so the name below is never cut off
        // (e.g. when a reminder or missed call card takes room).
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        plp.setMargins(dp(10), dp(10), dp(10), 0);
        t.addView(pic, plp);
        // Too little room (cards on top, extra large text): hide the picture instead of showing a thin strip.
        final int minPic = dp(56);
        pic.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            public void onLayoutChange(final View v, int l, int top, int r, int bottom, int ol, int ot, int or, int ob) {
                if (bottom - top < minPic) v.post(new Runnable() {
                    public void run() { v.setVisibility(View.GONE); } // the name then sits in the middle
                });
            }
        });

        TextView label = new TextView(this);
        label.setText(name);
        label.setTextSize(theme.sp(tileCount <= 4 ? 26 : 24));
        label.setTextColor(ink);
        label.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        label.setMaxLines(2);
        label.setEllipsize(android.text.TextUtils.TruncateAt.END);
        label.setGravity(Gravity.CENTER);
        label.setPadding(dp(4), dp(4), dp(4), dp(10));
        t.addView(label);

        t.setContentDescription(name); // screen readers say "Maria", not "M, Maria"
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
            content.setBackgroundColor(Theme.of(a).bg);
        }
        if (Build.VERSION.SDK_INT >= 30) {
            // Dark themes need light navigation bar icons, light themes dark ones.
            WindowInsetsController ic = a.getWindow().getInsetsController();
            int light = WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS | WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS;
            if (ic != null) ic.setSystemBarsAppearance(Theme.of(a).dark ? 0 : light, light);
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
        b.setTextSize(Theme.of(a).sp(28));
        b.setTextColor(Theme.on(color));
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

    /** Big-print dialog box in the chosen theme, with a question on top. */
    static LinearLayout dialogBox(Activity a, String question) {
        Theme th = Theme.of(a);
        int px = (int) (16 * a.getResources().getDisplayMetrics().density);
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(th.dark ? th.bg : 0xFFFFFFFF);
        if (th.dark) bg.setStroke(px / 4, th.stroke);
        box.setBackground(bg);
        box.setPadding(px, px * 2, px, px);
        TextView q = new TextView(a);
        q.setText(question);
        q.setTextSize(th.sp(30));
        q.setTextColor(th.text);
        q.setGravity(Gravity.CENTER);
        q.setPadding(0, 0, 0, px);
        box.addView(q);
        return box;
    }

    static void showDialog(Dialog d, LinearLayout box) {
        d.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        // Long text at the biggest size: scrolls instead of pushing buttons off the screen.
        android.widget.ScrollView sv = new android.widget.ScrollView(d.getContext());
        sv.addView(box);
        d.setContentView(sv);
        d.show();
        d.getWindow().setLayout(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    static void choose(final Activity a, String name, final String number, String opts) {
        final Dialog d = new Dialog(a);
        int px = (int) (16 * a.getResources().getDisplayMetrics().density);
        LinearLayout box = dialogBox(a, a.getString(R.string.call_q, name));
        Theme th = Theme.of(a);
        // The person's photo on top: seeing the face confirms who will be called.
        java.io.File own = Prefs.photo(a, number);
        Uri contact = own.exists() ? null : photoUri(a, number);
        if (own.exists() || contact != null) {
            ImageView img = new ImageView(a);
            img.setScaleType(ImageView.ScaleType.CENTER_CROP);
            if (own.exists()) img.setImageBitmap(android.graphics.BitmapFactory.decodeFile(own.getPath()));
            else img.setImageURI(contact);
            GradientDrawable round = new GradientDrawable();
            round.setCornerRadius(px);
            img.setBackground(round);
            img.setClipToOutline(true);
            img.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(px * 9, px * 9);
            ilp.gravity = Gravity.CENTER_HORIZONTAL;
            ilp.bottomMargin = px;
            box.addView(img, 0, ilp);
        }

        // High contrast: yellow and white buttons; other themes: green and blue.
        int[] colors = "contrast".equals(Prefs.get(a, "theme", "light"))
                ? new int[]{th.ok, th.tiles[0], th.tiles[1], th.tiles[0]}
                : new int[]{0xFF2E7D32, 0xFF00695C, 0xFF00796B, 0xFF0277BD};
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
        option(a, d, box, px, a.getString(R.string.cancel), th.neutral, null, null);
        showDialog(d, box);
    }

    /**
     * SOS: one tap asks, the big red button confirms. Then an SMS goes to every family member
     * and the first one is called on speaker.
     */
    static void askHelp(final Activity a) {
        final Dialog d = new Dialog(a);
        int px = (int) (16 * a.getResources().getDisplayMetrics().density);
        LinearLayout box = dialogBox(a, a.getString(R.string.sos_q));
        Theme th = Theme.of(a);
        TextView yes = bigButton(a, a.getString(R.string.sos_yes), th.danger);
        yes.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                d.dismiss();
                sendHelp(a);
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, px * 6);
        lp.setMargins(0, px / 2, 0, px / 2);
        box.addView(yes, lp);
        option(a, d, box, px, a.getString(R.string.cancel), th.neutral, null, null);
        showDialog(d, box);
    }

    static void sendHelp(Activity a) {
        String name = Prefs.get(a, "name", "");
        int n = Monitor.send(a, name.isEmpty() ? a.getString(R.string.sms_sos)
                : a.getString(R.string.sms_sos_named, name));
        Toast.makeText(a, n > 0 ? R.string.sos_sent : R.string.send_failed, Toast.LENGTH_LONG).show();
        ArrayList<String[]> family = Prefs.people(a, "family");
        if (!family.isEmpty()) act(a, family.get(0)[1], "ligar");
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
        return photoUri(this, number);
    }

    private static Uri photoUri(Activity a, String number) {
        if (number == null || number.isEmpty() || !granted(a, Manifest.permission.READ_CONTACTS)) return null;
        Uri u = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number));
        try (Cursor c = a.getContentResolver().query(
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
