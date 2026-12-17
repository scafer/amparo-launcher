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

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFFF5F5F5);
        root.setPadding(px, px, px, px);

        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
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
            bg.setColor(0xFFFFFFFF);
            bg.setCornerRadius(px * 2);
            bg.setStroke(px / 6, 0xFFCFD8DC);
            row.setBackground(bg);

            ImageView icon = new ImageView(this);
            icon.setImageDrawable(info.loadIcon(pm));
            row.addView(icon, new LinearLayout.LayoutParams(px * 6, px * 6));
            TextView name = new TextView(this);
            name.setText(info.loadLabel(pm));
            name.setTextSize(30);
            name.setTextColor(0xFF212121);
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

        TextView back = LauncherActivity.bigButton(this, getString(R.string.back), 0xFF37474F);
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { finish(); }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, px * 7);
        lp.setMargins(0, px, 0, 0);
        root.addView(back, lp);

        setContentView(root);
        LauncherActivity.hideStatusBar(this);
    }

    /** Closes when left (app opened, call, home button): the way back is always the home screen. */
    @Override
    protected void onStop() {
        super.onStop();
        finish();
    }

    @Override
    public void onUserInteraction() {
        super.onUserInteraction();
        Prefs.touchSoon(this);
    }
}
