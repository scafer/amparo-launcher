package io.github.scafer.amparo;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** The few apps chosen by the family member, as big buttons. Tapping one opens it. */
public class AppsActivity extends Activity {

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        int px = (int) (12 * getResources().getDisplayMetrics().density);
        PackageManager pm = getPackageManager();
        Theme th = Theme.of(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(th.bg);
        root.setPadding(px, px, px, px);

        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        if (Prefs.p(this).getBoolean("torch", false)) torchButton(list, th, px);
        for (final String pkg : Prefs.get(this, "apps", "").split("\n")) {
            final Intent open = pkg.isEmpty() ? null : pm.getLaunchIntentForPackage(pkg);
            if (open == null) continue; // uninstalled in the meantime
            ApplicationInfo info;
            try {
                info = pm.getApplicationInfo(pkg, 0);
            } catch (PackageManager.NameNotFoundException e) {
                continue;
            }
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(px * 2, px * 2, px * 2, px * 2);
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(th.card);
            bg.setCornerRadius(px * 2);
            bg.setStroke(th.dark ? px / 4 : px / 6, th.stroke);
            row.setBackground(bg);

            ImageView icon = new ImageView(this);
            icon.setImageDrawable(info.loadIcon(pm));
            row.addView(icon, new LinearLayout.LayoutParams(px * 6, px * 6));
            TextView name = new TextView(this);
            name.setText(info.loadLabel(pm));
            name.setTextSize(th.sp(30));
            name.setTextColor(th.text);
            name.setPadding(px * 2, 0, 0, 0);
            row.addView(name);

            row.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { startActivity(open); }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, px / 2, 0, px);
            list.addView(row, lp);
        }
        ScrollView scroll = new ScrollView(this);
        scroll.addView(list);
        root.addView(scroll, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        TextView back = LauncherActivity.bigButton(this, getString(R.string.back), th.neutral);
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { finish(); }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Math.round(px * 7 * th.scale));
        lp.setMargins(0, px, 0, 0);
        root.addView(back, lp);

        setContentView(root);
        LauncherActivity.hideStatusBar(this);
    }

    /** Closes when left (app opened, call, home button): the way back is always the home screen. */
    @Override
    protected void onStop() {
        super.onStop();
        // Never leave the flashlight on unseen: it goes off with this screen.
        if (torchOn && torchCam != null) {
            try {
                getSystemService(android.hardware.camera2.CameraManager.class).setTorchMode(torchCam, false);
            } catch (Exception ignored) {
            }
        }
        finish();
    }

    private boolean torchOn;
    private String torchCam;

    /** Flashlight: one big button that turns it on and off. No permission needed. */
    private void torchButton(LinearLayout list, final Theme th, int px) {
        final android.hardware.camera2.CameraManager cm = getSystemService(android.hardware.camera2.CameraManager.class);
        String id = null;
        try {
            for (String c : cm.getCameraIdList()) {
                Boolean flash = cm.getCameraCharacteristics(c).get(
                        android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE);
                if (Boolean.TRUE.equals(flash)) {
                    id = c;
                    break;
                }
            }
        } catch (Exception ignored) {
        }
        if (id == null) return; // no flash on this phone
        final String cam = id;
        torchCam = id;
        final TextView b = LauncherActivity.bigButton(this, getString(R.string.torch_on), th.neutral);
        b.setTextSize(th.sp(30));
        b.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                try {
                    cm.setTorchMode(cam, !torchOn);
                } catch (Exception e) {
                    return;
                }
                torchOn = !torchOn;
                // While lit, the screen stays on: the light does not go out with the screen.
                if (torchOn) getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                else getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                int fill = torchOn ? 0xFFFFD600 : th.neutral;
                b.setText(torchOn ? R.string.torch_off : R.string.torch_on);
                b.setTextColor(Theme.on(fill));
                ((GradientDrawable) b.getBackground()).setColor(fill);
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Math.round(px * 8 * th.scale));
        lp.setMargins(0, px / 2, 0, px);
        list.addView(b, lp);
    }

    @Override
    public void onUserInteraction() {
        super.onUserInteraction();
        Prefs.touchSoon(this);
    }
}
