package io.github.scafer.amparo;

import android.app.Activity;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Full screen reminder, also over the lock screen: big text, read out loud, one big "Done" button. */
public class ReminderActivity extends Activity {

    private TextView what, when;
    private String[] current;
    private TextToSpeech tts;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Theme th = Theme.of(this);
        int px = (int) (16 * getResources().getDisplayMetrics().density);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setBackgroundColor(th.bg);
        root.setPadding(px, px, px, px);

        TextView title = new TextView(this);
        title.setText(R.string.reminder);
        title.setTextSize(th.sp(28));
        title.setTextColor(th.sub);
        title.setGravity(Gravity.CENTER);
        root.addView(title);

        when = new TextView(this);
        when.setTextSize(th.sp(48));
        when.setTextColor(th.text);
        when.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        when.setGravity(Gravity.CENTER);
        root.addView(when);

        what = new TextView(this);
        what.setTextSize(th.sp(36));
        what.setTextColor(th.text);
        what.setGravity(Gravity.CENTER);
        what.setPadding(0, px * 2, 0, px * 2);
        root.addView(what, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        TextView done = LauncherActivity.bigButton(this, getString(R.string.reminder_done), th.ok);
        done.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        done.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                stopSound();
                if (current != null) Reminders.confirm(ReminderActivity.this, current[0], current[1]);
                if (!show()) finish();
            }
        });
        root.addView(done, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, px * 8));

        TextView later = LauncherActivity.bigButton(this, getString(R.string.reminder_later), th.neutral);
        later.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                finish(); // stays on the home screen as a card until confirmed
            }
        });
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, px * 5);
        llp.setMargins(0, px, 0, 0);
        root.addView(later, llp);

        setContentView(root);
        LauncherActivity.hideStatusBar(this);
        if (!show()) finish();
    }

    /** Shows the oldest reminder still to confirm and reads it out. False if there is none. */
    private boolean show() {
        current = Reminders.firstPending(this);
        if (current == null) return false;
        when.setText(Reminders.hour(Long.parseLong(current[0])));
        what.setText(current[1]);
        say = getString(R.string.reminder) + ". " + current[1];
        rounds = 0;
        handler.removeCallbacks(repeat);
        handler.post(repeat);
        return true;
    }

    private final android.os.Handler handler = new android.os.Handler(android.os.Looper.getMainLooper());
    private String say;
    private int rounds;
    private boolean ttsReady;
    private android.media.Ringtone ring;

    /** A sound, then the reminder read out loud, every 30 s for up to 10 minutes. */
    private final Runnable repeat = new Runnable() {
        public void run() {
            if (rounds++ >= 20) return;
            if (ring == null) {
                ring = android.media.RingtoneManager.getRingtone(ReminderActivity.this,
                        android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_NOTIFICATION));
                if (ring != null) ring.setAudioAttributes(new android.media.AudioAttributes.Builder()
                        .setUsage(android.media.AudioAttributes.USAGE_ALARM).build());
            }
            if (ring != null) ring.play();
            handler.postDelayed(speak, 1500);
            handler.postDelayed(this, 30000);
        }
    };

    private final Runnable speak = new Runnable() {
        public void run() {
            if (tts == null) {
                tts = new TextToSpeech(ReminderActivity.this, new TextToSpeech.OnInitListener() {
                    public void onInit(int status) {
                        ttsReady = status == TextToSpeech.SUCCESS;
                        if (ttsReady && tts != null) {
                            tts.setSpeechRate(0.85f);
                            tts.speak(say, TextToSpeech.QUEUE_FLUSH, null, "rem");
                        }
                    }
                });
            } else if (ttsReady) {
                tts.speak(say, TextToSpeech.QUEUE_FLUSH, null, "rem");
            }
        }
    };

    @Override
    protected void onResume() {
        super.onResume();
        Reminders.quiet(this);
        handler.removeCallbacks(repeat); // show() may have started it already: never run two loops
        if (current != null) {
            rounds = 0;
            handler.post(repeat);
        }
    }

    /** Leaving the screen stops the sound; the card stays on the home screen until "Done". */
    @Override
    protected void onPause() {
        super.onPause();
        stopSound();
    }

    private void stopSound() {
        handler.removeCallbacks(repeat);
        handler.removeCallbacks(speak);
        if (ring != null) ring.stop();
        if (tts != null) tts.stop();
    }

    @Override
    protected void onDestroy() {
        if (tts != null) tts.shutdown();
        super.onDestroy();
    }

    @Override
    public void onUserInteraction() {
        super.onUserInteraction();
        Prefs.touchSoon(this);
    }
}
