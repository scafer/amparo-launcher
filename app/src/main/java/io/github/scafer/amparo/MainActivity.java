package io.github.scafer.amparo;

import android.app.AlertDialog;
import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.ContactsContract;
import android.provider.ContactsContract.CommonDataKinds.Phone;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;

/** Settings screen for the family member. No ads, no internet. */
public class MainActivity extends Activity {

    /** People lists: preference key, title, maximum. The index is the picker's requestCode. */
    private static final String[] LIST_KEYS = {"tiles", "auto", "family"};
    private static final int[] LIST_TITLES = {R.string.sec_tiles, R.string.sec_auto, R.string.sec_family};
    private static final int[] LIST_HINTS = {R.string.list_tiles, R.string.list_auto, R.string.list_family};
    private static final int[] LIST_MAX = {6, 20, 5};
    /** requestCode for "create contact" = NEW_CONTACT + list index. */
    private static final int NEW_CONTACT = 100;

    private final LinearLayout[] listBoxes = new LinearLayout[LIST_KEYS.length];
    private EditText name, pin, hours, quietStart, quietEnd, delay;
    private TextView status, summary;
    private LinearLayout steps;
    private int pad;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        // Restored after the app was closed in the background: ask for the PIN again unless it was already given.
        if (b != null) {
            photoFor = b.getString("photoFor");
            unlocked = b.getBoolean("unlocked");
        }
        if (!unlocked) askPin();
        LauncherActivity.fitBars(this, 0); // also when opened from the app icon

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        pad = (int) (16 * getResources().getDisplayMetrics().density);
        root.setPadding(pad, pad, pad, pad);

        // 0. Always a visible way out, also for whoever does not know the system Back gesture.
        homeButton(root);

        // 1. Status and remaining steps, each with its own button.
        summary = new TextView(this);
        summary.setTextSize(22);
        summary.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        root.addView(summary);
        steps = new LinearLayout(this);
        steps.setOrientation(LinearLayout.VERTICAL);
        root.addView(steps);

        // 2. The person
        title(root, R.string.sec_person);
        name = field(root, R.string.f_name, "name", "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        pin = field(root, R.string.f_pin, "pin", "", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        pin.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence c, int a, int b, int n) {}
            public void onTextChanged(CharSequence c, int a, int b, int n) {}
            public void afterTextChanged(android.text.Editable e) {
                if (e.toString().trim().matches("[0-9]{4,}")) {
                    save();
                    refresh();
                }
            }
        });

        // 3. People and apps
        for (int i = 0; i < LIST_KEYS.length; i++) listSection(root, i);
        sosSection(root);
        remindersSection(root);
        appsSection(root);
        appearanceSection(root);

        // 4. Numbers that hardly anyone needs to change: hidden until asked for.
        final LinearLayout more = new LinearLayout(this);
        more.setOrientation(LinearLayout.VERTICAL);
        more.setVisibility(View.GONE);
        final Button toggle = new Button(this);
        toggle.setText(R.string.more_options);
        toggle.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                boolean open = more.getVisibility() != View.VISIBLE;
                more.setVisibility(open ? View.VISIBLE : View.GONE);
                toggle.setText(open ? R.string.less_options : R.string.more_options);
            }
        });
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tlp.setMargins(0, pad, 0, 0);
        root.addView(toggle, tlp);
        root.addView(more);
        hours = number(more, R.string.f_hours, "hours", 12);
        quietStart = number(more, R.string.f_quiet_start, "quietStart", 22);
        quietEnd = number(more, R.string.f_quiet_end, "quietEnd", 8);
        delay = number(more, R.string.f_delay, "delay", 10);
        toggle(more, R.string.daily_on, "daily", false, null);
        remoteSection(more);
        status = new TextView(this);
        status.setTextSize(15);
        status.setPadding(0, pad, 0, 0);
        more.addView(status);

        // 5. The phone itself: go back to the original home screen, or open Android settings.
        title(root, R.string.sec_phone);
        hint(root, R.string.phone_hint);
        button(root, R.string.change_home, new View.OnClickListener() {
            public void onClick(View v) { openSettings(Settings.ACTION_HOME_SETTINGS); }
        });
        button(root, R.string.phone_settings, new View.OnClickListener() {
            public void onClick(View v) { openSettings(Settings.ACTION_SETTINGS); }
        });

        // 6. About: version and project website (no donation wording: Play payments policy).
        TextView about = new TextView(this);
        about.setTextSize(15);
        about.setGravity(Gravity.CENTER_HORIZONTAL);
        about.setPadding(0, pad * 2, 0, 0);
        String ver = "";
        try { ver = getPackageManager().getPackageInfo(getPackageName(), 0).versionName; }
        catch (PackageManager.NameNotFoundException ignored) { }
        about.setText(getString(R.string.about_version, getString(R.string.app_name), ver));
        root.addView(about);
        // Privacy policy inside the app too: Play requires it for sensitive permissions.
        linkButton(root, R.string.about_site, R.string.project_url);
        linkButton(root, R.string.privacy_policy, R.string.privacy_url);
        linkButton(root, R.string.terms, R.string.terms_url);

        homeButton(root);

        ScrollView sv = new ScrollView(this);
        sv.addView(root);
        setContentView(sv);
    }

    /** Saves and goes to the phone's home screen (Amparo, if it is the chosen one). */
    private void homeButton(LinearLayout root) {
        button(root, R.string.back_home, new View.OnClickListener() {
            public void onClick(View v) {
                save();
                startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                finish();
            }
        });
    }

    /** Some phones lack the home screen page: then the general settings open instead. */
    private void openSettings(String action) {
        save();
        try {
            startActivity(new Intent(action));
        } catch (Exception e) {
            try {
                startActivity(new Intent(Settings.ACTION_SETTINGS));
            } catch (Exception ignored) {
                toast(getString(R.string.cant_open));
            }
        }
    }

    private void linkButton(LinearLayout root, int label, final int url) {
        Button b = new Button(this);
        b.setText(label);
        b.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(getString(url))));
                } catch (Exception e) {
                    Toast.makeText(MainActivity.this, url, Toast.LENGTH_LONG).show();
                }
            }
        });
        root.addView(b, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
    }

    @Override
    protected void onResume() {
        super.onResume();
        Prefs.lastActivity(this);
        Monitor.schedule(this);
        try {
            startForegroundService(new Intent(this, WatchService.class));
        } catch (Exception ignored) {
        }
        load(hours, "hours", 12);
        load(quietStart, "quietStart", 22);
        load(quietEnd, "quietEnd", 8);
        refresh();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putString("photoFor", photoFor);
        out.putBoolean("unlocked", unlocked);
    }

    @Override
    protected void onPause() {
        super.onPause();
        save(); // no Save button: everything is saved on leaving
    }

    @Override
    public void onUserInteraction() {
        super.onUserInteraction();
        Prefs.touchSoon(this);
    }

    // ---- people lists (picked from contacts, no typing) ----

    private void listSection(LinearLayout root, final int idx) {
        title(root, LIST_TITLES[idx]);
        hint(root, LIST_HINTS[idx]);

        listBoxes[idx] = new LinearLayout(this);
        listBoxes[idx].setOrientation(LinearLayout.VERTICAL);
        root.addView(listBoxes[idx]);

        // A single button: pick from contacts or create a new contact.
        button(root, R.string.add_person, new View.OnClickListener() {
            public void onClick(View v) {
                if (Prefs.people(MainActivity.this, LIST_KEYS[idx]).size() >= LIST_MAX[idx]) {
                    toast(getString(R.string.max_n, LIST_MAX[idx]));
                    return;
                }
                new AlertDialog.Builder(MainActivity.this)
                        .setItems(new String[]{getString(R.string.add_from_contacts), getString(R.string.create_contact)},
                                new android.content.DialogInterface.OnClickListener() {
                                    public void onClick(android.content.DialogInterface d, int w) {
                                        if (w == 0) pickContact(idx);
                                        else newContact(idx);
                                    }
                                })
                        .show();
            }
        });
        if (LIST_KEYS[idx].equals("family")) {
            button(root, R.string.b_test, new View.OnClickListener() {
                public void onClick(View v) {
                    int n = Monitor.send(MainActivity.this, getString(R.string.sms_test));
                    toast(n > 0 ? getResources().getQuantityString(R.plurals.sent_n, n, n) : getString(R.string.send_failed));
                }
            });
        }
        renderList(idx);
    }

    private void title(LinearLayout root, int text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(20);
        t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        t.setPadding(0, pad + pad / 2, 0, pad / 4);
        root.addView(t);
    }

    private void hint(LinearLayout root, int text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(15);
        t.setPadding(0, 0, 0, pad / 2);
        root.addView(t);
    }

    private void pickContact(int idx) {
        try {
            startActivityForResult(new Intent(Intent.ACTION_PICK, Phone.CONTENT_URI), idx);
        } catch (Exception e) {
            toast(getString(R.string.cant_open_contacts));
        }
    }

    private void newContact(int idx) {
        // Creates it on the phone (photo, WhatsApp and auto-answer depend on the saved contact).
        Intent i = new Intent(Intent.ACTION_INSERT, ContactsContract.Contacts.CONTENT_URI);
        i.putExtra("finishActivityOnSaveCompleted", true);
        try {
            startActivityForResult(i, NEW_CONTACT + idx);
        } catch (Exception e) {
            toast(getString(R.string.cant_create_contact));
        }
    }

    // ---- photo for each home screen button (chosen from the gallery, copied into the app) ----

    private static final int PICK_PHOTO = 200;
    private String photoFor;

    private void pickPhoto(String number) {
        photoFor = number;
        try {
            // Android 13+: system photo picker, one tap to choose and no permission needed.
            Intent i = Build.VERSION.SDK_INT >= 33
                    ? new Intent(android.provider.MediaStore.ACTION_PICK_IMAGES)
                    : new Intent(Intent.ACTION_GET_CONTENT).setType("image/*");
            startActivityForResult(i, PICK_PHOTO);
        } catch (Exception e) {
            toast(getString(R.string.cant_save));
        }
    }

    /** Stores a small square copy: keeps working if the original photo is deleted. */
    private void savePhoto(Uri src) {
        try {
            android.graphics.Bitmap bm;
            if (Build.VERSION.SDK_INT >= 28) { // honours the rotation of camera photos
                bm = android.graphics.ImageDecoder.decodeBitmap(
                        android.graphics.ImageDecoder.createSource(getContentResolver(), src),
                        new android.graphics.ImageDecoder.OnHeaderDecodedListener() {
                            public void onHeaderDecoded(android.graphics.ImageDecoder d,
                                                        android.graphics.ImageDecoder.ImageInfo info,
                                                        android.graphics.ImageDecoder.Source s) {
                                int big = Math.max(info.getSize().getWidth(), info.getSize().getHeight());
                                if (big > 1200) d.setTargetSampleSize(big / 600);
                            }
                        });
            } else {
                android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
                o.inSampleSize = 4;
                try (java.io.InputStream in = getContentResolver().openInputStream(src)) {
                    bm = android.graphics.BitmapFactory.decodeStream(in, null, o);
                }
            }
            int side = Math.min(bm.getWidth(), bm.getHeight());
            android.graphics.Bitmap sq = android.graphics.Bitmap.createBitmap(bm,
                    (bm.getWidth() - side) / 2, (bm.getHeight() - side) / 2, side, side);
            android.graphics.Bitmap small = android.graphics.Bitmap.createScaledBitmap(sq, 480, 480, true);
            java.io.File f = Prefs.photo(this, photoFor);
            java.io.File tmp = new java.io.File(f.getPath() + ".tmp");
            try (java.io.FileOutputStream out = new java.io.FileOutputStream(tmp)) {
                small.compress(android.graphics.Bitmap.CompressFormat.JPEG, 85, out);
            }
            if (!tmp.renameTo(f)) throw new java.io.IOException("rename");
            renderList(0);
        } catch (Exception e) {
            toast(getString(R.string.cant_save));
        }
    }

    @android.annotation.SuppressLint("SetTextI18n") // number and texts already translated
    private void renderList(final int idx) {
        LinearLayout box = listBoxes[idx];
        box.removeAllViews();
        final ArrayList<String[]> people = Prefs.people(this, LIST_KEYS[idx]);
        if (people.isEmpty()) {
            TextView e = new TextView(this);
            e.setText(R.string.nobody);
            box.addView(e);
        }
        for (int i = 0; i < people.size(); i++) {
            final int pos = i;
            final String[] p = people.get(i);
            // One card per person: text on top, spaced buttons below.
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(pad, pad, pad, pad / 2);
            android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
            bg.setColor(0xFFECEFF1);
            bg.setCornerRadius(pad);
            card.setBackground(bg);

            TextView who = new TextView(this);
            who.setText(p[0]);
            who.setTextSize(20);
            who.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            card.addView(who);
            TextView info = new TextView(this);
            info.setText(p[1] + (idx == 0 ? "\n" + optsSummary(p[2]) : ""));
            info.setTextSize(16);
            card.addView(info);

            LinearLayout actions = new LinearLayout(this);
            actions.setGravity(Gravity.END);
            actions.setPadding(0, pad / 2, 0, 0);
            if (idx == 0) {
                Button ph = new Button(this);
                ph.setText(R.string.photo);
                ph.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) { pickPhoto(p[1]); }
                });
                LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                plp.setMarginEnd(pad);
                actions.addView(ph, plp);
                Button opt = new Button(this);
                opt.setText(R.string.options);
                opt.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) { editOptions(people, pos); }
                });
                LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                olp.setMarginEnd(pad);
                actions.addView(opt, olp);
            }
            Button del = new Button(this);
            del.setText(R.string.remove);
            del.setTextColor(0xFFC62828);
            del.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    new android.app.AlertDialog.Builder(MainActivity.this)
                            .setMessage(getString(R.string.remove_q, p[0]))
                            .setPositiveButton(R.string.remove, new android.content.DialogInterface.OnClickListener() {
                                public void onClick(android.content.DialogInterface d, int w) {
                                    people.remove(pos);
                                    if (idx == 0) Prefs.photo(MainActivity.this, p[1]).delete();
                                    storeList(idx, people);
                                }
                            })
                            .setNegativeButton(R.string.cancel, null)
                            .show();
                }
            });
            actions.addView(del);
            card.addView(actions);

            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            clp.setMargins(0, pad / 2, 0, pad / 2);
            box.addView(card, clp);
        }
    }

    private void storeList(int idx, ArrayList<String[]> people) {
        StringBuilder s = new StringBuilder();
        for (String[] p : people) {
            // ';' and line breaks are separators: strip them from the name.
            s.append(p[0].replaceAll("[;\\n]", " ")).append(';').append(p[1]);
            if (p.length > 2 && !p[2].isEmpty()) s.append(';').append(p[2]);
            s.append('\n');
        }
        Prefs.p(this).edit().putString(LIST_KEYS[idx], s.toString()).apply();
        renderList(idx);
        refresh(); // the SOS note depends on the family list
    }

    private String optsSummary(String opts) {
        if (opts.isEmpty()) return getString(R.string.all_ways);
        String[] labels = LauncherActivity.optLabels(this);
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < LauncherActivity.OPT_KEYS.length; i++) {
            if (!LauncherActivity.allows(opts, LauncherActivity.OPT_KEYS[i])) continue;
            if (s.length() > 0) s.append(", ");
            s.append(labels[i]);
        }
        return s.toString();
    }

    /** Chooses which buttons appear when this person is tapped (phone call, WhatsApp, Telegram). */
    private void editOptions(final ArrayList<String[]> people, final int pos) {
        final String[] keys = LauncherActivity.OPT_KEYS;
        final boolean[] on = new boolean[keys.length];
        for (int i = 0; i < keys.length; i++) on[i] = LauncherActivity.allows(people.get(pos)[2], keys[i]);
        new android.app.AlertDialog.Builder(this)
                .setTitle(people.get(pos)[0])
                .setMultiChoiceItems(LauncherActivity.optLabels(this), on,
                        new android.content.DialogInterface.OnMultiChoiceClickListener() {
                            public void onClick(android.content.DialogInterface d, int w, boolean c) { on[w] = c; }
                        })
                .setPositiveButton(R.string.save, new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int w) {
                        StringBuilder s = new StringBuilder();
                        boolean all = true;
                        for (int i = 0; i < keys.length; i++) {
                            if (on[i]) s.append(s.length() > 0 ? "," : "").append(keys[i]);
                            else all = false;
                        }
                        if (s.length() == 0) {
                            toast(getString(R.string.choose_one));
                            return;
                        }
                        people.get(pos)[2] = all ? "" : s.toString();
                        storeList(0, people);
                    }
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        if (res != RESULT_OK || data == null || data.getData() == null) return;
        if (req == PICK_PHOTO) {
            if (photoFor != null) savePhoto(data.getData());
            return;
        }
        boolean created = req >= NEW_CONTACT;
        int idx = created ? req - NEW_CONTACT : req;
        if (idx < 0 || idx >= LIST_KEYS.length) return;
        try {
            // The picker returns the chosen phone; "create" returns the contact: look up its number.
            Cursor c = created
                    ? getContentResolver().query(Phone.CONTENT_URI,
                            new String[]{Phone.DISPLAY_NAME, Phone.NUMBER},
                            Phone.CONTACT_ID + "=?", new String[]{contactId(data.getData())}, null)
                    : getContentResolver().query(data.getData(),
                            new String[]{Phone.DISPLAY_NAME, Phone.NUMBER}, null, null, null);
            try {
                if (c == null || !c.moveToFirst()) {
                    toast(getString(created ? R.string.contact_saved_no_number : R.string.contact_no_number));
                    return;
                }
                addPerson(idx, c.getString(0), c.getString(1));
            } finally {
                if (c != null) c.close();
            }
        } catch (Exception e) {
            toast(getString(created ? R.string.contact_created_use_add : R.string.cant_read_contact));
        }
    }

    private String contactId(Uri contact) {
        try (Cursor c = getContentResolver().query(contact,
                new String[]{ContactsContract.Contacts._ID}, null, null, null)) {
            return c != null && c.moveToFirst() ? c.getString(0) : "-1";
        }
    }

    private void addPerson(int idx, String n, String num) {
        if (num == null) return;
        ArrayList<String[]> people = Prefs.people(this, LIST_KEYS[idx]);
        for (String[] p : people) {
            if (Prefs.sameNumber(p[1], num)) {
                toast(getString(R.string.already_listed));
                return;
            }
        }
        people.add(new String[]{n == null || n.trim().isEmpty() ? num : n.trim(), num.trim(), ""});
        storeList(idx, people);
    }

    // ---- simple fields ----

    private EditText field(LinearLayout root, int label, String key, String def, int type) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setPadding(0, 24, 0, 0);
        root.addView(t);
        EditText e = new EditText(this);
        e.setInputType(type);
        // Numeric fields are stored as int: getString would crash on reopening.
        Object v = Prefs.p(this).getAll().get(key);
        e.setText(v == null ? def : v.toString());
        root.addView(e);
        return e;
    }

    private EditText number(LinearLayout root, int label, String key, int def) {
        EditText e = field(root, label, key, "", InputType.TYPE_CLASS_NUMBER);
        load(e, key, def);
        return e;
    }

    /** The tag keeps what was loaded, to save only what was edited here: the rest may change by SMS meanwhile. */
    private void load(EditText e, String key, int def) {
        String v = String.valueOf(Prefs.getInt(this, key, def));
        e.setText(v);
        e.setTag(v);
    }

    private void saveNumber(EditText e, String key, int def, int min, int max) {
        String v = e.getText().toString();
        if (v.equals(e.getTag())) return;
        Prefs.p(this).edit().putInt(key, intOf(e, def, min, max)).apply();
        e.setTag(v);
    }

    // ---- SOS, reminders and appearance ----

    private boolean unlocked;

    /** On/off switch stored as a boolean preference; onChange runs after each change. */
    private android.widget.Switch toggle(LinearLayout root, int label, final String key, boolean def, final Runnable onChange) {
        final android.widget.Switch sw = new android.widget.Switch(this);
        sw.setText(label);
        sw.setTextSize(17);
        sw.setChecked(Prefs.p(this).getBoolean(key, def));
        sw.setPadding(0, pad / 2, 0, pad / 2);
        sw.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            public void onCheckedChanged(android.widget.CompoundButton b, boolean on) {
                Prefs.p(MainActivity.this).edit().putBoolean(key, on).apply();
                if (onChange != null) onChange.run();
            }
        });
        root.addView(sw);
        return sw;
    }

    private void sosSection(LinearLayout root) {
        title(root, R.string.sec_sos);
        hint(root, R.string.sos_hint);
        toggle(root, R.string.sos_show, "sos", true, new Runnable() {
            public void run() { refresh(); }
        });
        sosNote = new TextView(this);
        sosNote.setText(R.string.sos_needs_family);
        sosNote.setTextColor(0xFFE65100);
        sosNote.setTextSize(15);
        root.addView(sosNote);
    }

    private TextView sosNote;

    private EditText remotePin;
    private android.widget.Switch remote;

    private void remoteSection(LinearLayout root) {
        title(root, R.string.sec_remote);
        hint(root, R.string.remote_hint);
        remote = toggle(root, R.string.remote_on, "remote", false, new Runnable() {
            public void run() {
                if (remote.isChecked() && !has(Manifest.permission.RECEIVE_SMS)) {
                    requestPermissions(new String[]{Manifest.permission.RECEIVE_SMS}, 2);
                }
            }
        });
        remotePin = field(root, R.string.remote_pin, "remotePin", "", InputType.TYPE_CLASS_NUMBER);
        toggle(root, R.string.change_on, "remoteChange", false, null);
        hint(root, R.string.change_hint);
    }

    private LinearLayout remindersBox;
    private View remindersAdd;

    private void remindersSection(LinearLayout root) {
        title(root, R.string.reminders);
        hint(root, R.string.reminders_hint);
        toggle(root, R.string.reminders_on, "remindersOn", true, new Runnable() {
            public void run() {
                Reminders.schedule(MainActivity.this);
                renderReminders();
            }
        });
        remindersBox = new LinearLayout(this);
        remindersBox.setOrientation(LinearLayout.VERTICAL);
        root.addView(remindersBox);
        button(root, R.string.add_reminder, new View.OnClickListener() {
            public void onClick(View v) { addReminder(); }
        });
        remindersAdd = root.getChildAt(root.getChildCount() - 1);
        renderReminders();
    }

    @android.annotation.SuppressLint("SetTextI18n") // time and text written by the family
    private void renderReminders() {
        remindersBox.removeAllViews();
        boolean on = Reminders.on(this);
        remindersBox.setVisibility(on ? View.VISIBLE : View.GONE);
        if (remindersAdd != null) remindersAdd.setVisibility(on ? View.VISIBLE : View.GONE);
        final ArrayList<String[]> items = Reminders.saved(this);
        if (items.isEmpty()) {
            TextView e = new TextView(this);
            e.setText(R.string.nobody_reminders);
            remindersBox.addView(e);
        }
        for (final String[] r : items) {
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(pad, pad / 2, pad / 2, pad / 2);
            android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
            bg.setColor(0xFFECEFF1);
            bg.setCornerRadius(pad);
            row.setBackground(bg);
            TextView t = new TextView(this);
            t.setText(r[0] + "   " + r[1] + "\n" + daysLabel(r[2]));
            t.setTextSize(18);
            row.addView(t, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            Button del = new Button(this);
            del.setText(R.string.remove);
            del.setTextColor(0xFFC62828);
            del.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    new AlertDialog.Builder(MainActivity.this)
                            .setMessage(getString(R.string.remove_q, r[1]))
                            .setPositiveButton(R.string.remove, (d, w) -> {
                                ArrayList<String[]> all = Reminders.saved(MainActivity.this);
                                for (int i = 0; i < all.size(); i++) {
                                    if (all.get(i)[0].equals(r[0]) && all.get(i)[1].equals(r[1])) {
                                        all.remove(i);
                                        break;
                                    }
                                }
                                Reminders.store(MainActivity.this, all);
                                renderReminders();
                            })
                            .setNegativeButton(R.string.cancel, null)
                            .show();
                }
            });
            row.addView(del);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, pad / 2, 0, pad / 2);
            remindersBox.addView(row, lp);
        }
    }

    /** Time first (clock picker), then the text. */
    private void addReminder() {
        if (Reminders.saved(this).size() >= Reminders.MAX) {
            toast(getString(R.string.max_n, Reminders.MAX));
            return;
        }
        new android.app.TimePickerDialog(this, (picker, h, m) -> {
            final String time = String.format(Locale.ROOT, "%02d:%02d", h, m);
            final EditText text = new EditText(this);
            text.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
            text.setHint(R.string.reminder_example);
            LinearLayout wrap = new LinearLayout(this);
            wrap.setPadding(pad, 0, pad, 0);
            wrap.addView(text, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT));
            new AlertDialog.Builder(this)
                    .setTitle(getString(R.string.reminder_at, time))
                    .setView(wrap)
                    .setPositiveButton(R.string.save, (d, w) -> {
                        String t = text.getText().toString().trim();
                        if (t.isEmpty()) {
                            toast(getString(R.string.reminder_empty));
                            return;
                        }
                        chooseDays(time, t);
                    })
                    .setNegativeButton(R.string.cancel, null)
                    .show();
        }, 9, 0, true).show();
    }

    /** Calendar.DAY_OF_WEEK values, Monday first (as in every country of the app's languages). */
    private static final int[] WEEK = {2, 3, 4, 5, 6, 7, 1};

    private static int[] weekOrder() { return WEEK; }

    /** Last step of a new reminder: which days. All ticked = every day (stored as empty). */
    private void chooseDays(final String time, final String text) {
        final int[] order = weekOrder();
        String[] names = new java.text.DateFormatSymbols().getWeekdays();
        final String[] labels = new String[7];
        final boolean[] on = new boolean[7];
        for (int i = 0; i < 7; i++) {
            labels[i] = names[order[i]];
            on[i] = true;
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.reminder_days)
                .setMultiChoiceItems(labels, on, (d, w, c) -> on[w] = c)
                .setPositiveButton(R.string.save, (d, w) -> {
                    StringBuilder days = new StringBuilder();
                    for (int i = 0; i < 7; i++) if (on[i]) days.append(order[i]);
                    if (days.length() == 0) {
                        toast(getString(R.string.reminder_no_days));
                        return;
                    }
                    ArrayList<String[]> all = Reminders.saved(this);
                    all.add(new String[]{time, text, days.length() == 7 ? "" : days.toString()});
                    Reminders.store(this, all);
                    renderReminders();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private String daysLabel(String days) {
        if (days.isEmpty()) return getString(R.string.every_day);
        String[] names = new java.text.DateFormatSymbols().getShortWeekdays();
        StringBuilder s = new StringBuilder();
        for (int d : weekOrder()) {
            if (days.indexOf((char) ('0' + d)) >= 0) s.append(s.length() > 0 ? ", " : "").append(names[d]);
        }
        return s.toString();
    }

    private Button themeButton, sizeButton;

    private void appearanceSection(LinearLayout root) {
        title(root, R.string.sec_look);
        hint(root, R.string.look_hint);
        button(root, R.string.theme, new View.OnClickListener() {
            public void onClick(View v) {
                pickOne(R.string.theme, R.array.themes, Theme.KEYS, "theme", "light");
            }
        });
        themeButton = (Button) root.getChildAt(root.getChildCount() - 1);
        button(root, R.string.text_size, new View.OnClickListener() {
            public void onClick(View v) {
                pickOne(R.string.text_size, R.array.text_sizes, null, "textSize", "0");
            }
        });
        sizeButton = (Button) root.getChildAt(root.getChildCount() - 1);
        showLook();
    }

    @android.annotation.SuppressLint("SetTextI18n") // label and value already translated
    private void showLook() {
        String[] themes = getResources().getStringArray(R.array.themes);
        String[] sizes = getResources().getStringArray(R.array.text_sizes);
        int t = java.util.Arrays.asList(Theme.KEYS).indexOf(Prefs.get(this, "theme", "light"));
        int s = Math.max(0, Math.min(sizes.length - 1, Prefs.getInt(this, "textSize", 0)));
        themeButton.setText(getString(R.string.theme) + ": " + themes[Math.max(0, t)]);
        sizeButton.setText(getString(R.string.text_size) + ": " + sizes[s]);
    }

    /** Single choice; keys == null stores the position as an int. */
    private void pickOne(int title, int labels, final String[] keys, final String pref, String def) {
        int current = keys == null ? Prefs.getInt(this, pref, 0)
                : java.util.Arrays.asList(keys).indexOf(Prefs.get(this, pref, def));
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setSingleChoiceItems(labels, current, (d, w) -> {
                    android.content.SharedPreferences.Editor e = Prefs.p(this).edit();
                    if (keys == null) e.putInt(pref, w);
                    else e.putString(pref, keys[w]);
                    e.apply();
                    showLook();
                    d.dismiss();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    // ---- apps for the home screen "Apps" button ----

    private static final int APPS_MAX = 6;
    private TextView appsSummary;

    private void appsSection(LinearLayout root) {
        title(root, R.string.apps);
        hint(root, R.string.apps_hint);
        toggle(root, R.string.torch_show, "torch", false, null);
        appsSummary = new TextView(this);
        appsSummary.setTextSize(15);
        root.addView(appsSummary);
        showApps();
        button(root, R.string.choose_apps, new View.OnClickListener() {
            public void onClick(View v) { chooseApps(); }
        });
    }

    private void showApps() {
        StringBuilder s = new StringBuilder();
        PackageManager pm = getPackageManager();
        for (String pkg : Prefs.get(this, "apps", "").split("\n")) {
            if (pkg.isEmpty()) continue;
            try {
                s.append(s.length() == 0 ? "" : ", ").append(pm.getApplicationInfo(pkg, 0).loadLabel(pm));
            } catch (PackageManager.NameNotFoundException ignored) {
            }
        }
        appsSummary.setText(s.length() == 0 ? getString(R.string.apps_none) : s.toString());
    }

    private void chooseApps() {
        PackageManager pm = getPackageManager();
        Intent main = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        final ArrayList<String> pkgs = new ArrayList<>();
        final ArrayList<String> labels = new ArrayList<>();
        java.util.TreeMap<String, String> sorted = new java.util.TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        for (android.content.pm.ResolveInfo r : pm.queryIntentActivities(main, 0)) {
            String pkg = r.activityInfo.packageName;
            if (!pkg.equals(getPackageName())) sorted.put(r.loadLabel(pm) + "\u0000" + pkg, pkg);
        }
        java.util.List<String> chosen = java.util.Arrays.asList(Prefs.get(this, "apps", "").split("\n"));
        final boolean[] checked = new boolean[sorted.size()];
        for (java.util.Map.Entry<String, String> e : sorted.entrySet()) {
            checked[pkgs.size()] = chosen.contains(e.getValue());
            pkgs.add(e.getValue());
            labels.add(e.getKey().substring(0, e.getKey().indexOf('\u0000')));
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.apps_dialog)
                .setMultiChoiceItems(labels.toArray(new String[0]), checked,
                        new android.content.DialogInterface.OnMultiChoiceClickListener() {
                            public void onClick(android.content.DialogInterface d, int w, boolean on) {
                                int n = 0;
                                for (boolean c : checked) if (c) n++;
                                if (on && n > APPS_MAX) {
                                    checked[w] = false;
                                    ((AlertDialog) d).getListView().setItemChecked(w, false);
                                    toast(getString(R.string.max_n, APPS_MAX));
                                }
                            }
                        })
                .setPositiveButton(R.string.save, new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int w) {
                        StringBuilder s = new StringBuilder();
                        for (int i = 0; i < checked.length; i++) {
                            if (checked[i]) s.append(s.length() == 0 ? "" : "\n").append(pkgs.get(i));
                        }
                        Prefs.p(MainActivity.this).edit().putString("apps", s.toString()).apply();
                        showApps();
                    }
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void button(LinearLayout root, int text, View.OnClickListener l) {
        Button x = new Button(this);
        x.setText(text);
        x.setOnClickListener(l);
        // A little space between buttons (the button's own shadow inset adds some more).
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, pad / 8, 0, pad / 8);
        root.addView(x, lp);
    }

    private int intOf(EditText e, int def, int min, int max) {
        try {
            return Math.max(min, Math.min(max, Integer.parseInt(e.getText().toString().trim())));
        } catch (Exception ex) {
            return def;
        }
    }

    private void save() {
        String p = pin.getText().toString().trim();
        android.content.SharedPreferences.Editor e = Prefs.p(this).edit();
        if (p.matches("[0-9]{4,}")) {
            e.putString("pin", p);
            pin.setError(null);
        } else if (!p.isEmpty()) {
            pin.setError(getString(R.string.pin_rule)); // a short PIN is not saved
        }
        String r = remotePin.getText().toString().trim();
        if (r.matches("[0-9]{4,}")) {
            e.putString("remotePin", r);
            remotePin.setError(null);
        } else if (!r.isEmpty()) {
            remotePin.setError(getString(R.string.pin_rule));
        }
        e.putString("name", name.getText().toString().trim()).apply();
        saveNumber(hours, "hours", 12, 1, 72);
        saveNumber(quietStart, "quietStart", 22, 0, 23);
        saveNumber(quietEnd, "quietEnd", 8, 0, 23);
        saveNumber(delay, "delay", 10, 0, 20);
    }

    /** Play "prominent disclosure": explain what is used and why before the system prompts. */
    private void askPermissions() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.disclosure_title)
                .setMessage(R.string.disclosure_text)
                .setPositiveButton(R.string.disclosure_ok, (d, w) -> requestPermissions(neededPermissions(), 1))
                .setNegativeButton(R.string.disclosure_later, null)
                .show();
    }

    private String[] neededPermissions() {
        ArrayList<String> need = new ArrayList<>();
        need.add(Manifest.permission.READ_PHONE_STATE);
        need.add(Manifest.permission.READ_CALL_LOG);
        need.add(Manifest.permission.ANSWER_PHONE_CALLS);
        need.add(Manifest.permission.SEND_SMS);
        need.add(Manifest.permission.CALL_PHONE);
        need.add(Manifest.permission.READ_CONTACTS);
        need.add(Manifest.permission.WRITE_CONTACTS);
        if (Build.VERSION.SDK_INT >= 33) need.add(Manifest.permission.POST_NOTIFICATIONS);
        return need.toArray(new String[0]);
    }

    private void batteryExemption() {
        // The app's page in settings (Battery > Unrestricted). The direct request requires a
        // Play Store exemption that a simple phone app does not have.
        startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:" + getPackageName())));
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        if (code == 2 && !has(Manifest.permission.RECEIVE_SMS)) remote.setChecked(false);
        refresh();
    }

    private boolean has(String p) {
        return checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED;
    }

    /** Status at the top: how many steps are left and a "Do it" button on each. */
    @android.annotation.SuppressLint("SetTextI18n") // number, symbols and texts already translated
    private void refresh() {
        steps.removeAllViews();
        int left = 0;
        left += step(R.string.step_pin, !Prefs.get(this, "pin", "").isEmpty(), new Runnable() {
            public void run() { pin.requestFocus(); }
        });
        boolean perms = true;
        for (String p : neededPermissions()) perms &= has(p);
        left += step(R.string.step_perms, perms, new Runnable() {
            public void run() { askPermissions(); }
        });
        left += step(R.string.step_battery, getSystemService(android.os.PowerManager.class)
                .isIgnoringBatteryOptimizations(getPackageName()), new Runnable() {
            public void run() { batteryExemption(); }
        });
        String listeners = Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
        left += step(R.string.step_notif, listeners != null && listeners.contains(getPackageName() + "/"), new Runnable() {
            public void run() { startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)); }
        });
        boolean isHome;
        if (Build.VERSION.SDK_INT >= 29) {
            isHome = getSystemService(android.app.role.RoleManager.class).isRoleHeld(android.app.role.RoleManager.ROLE_HOME);
        } else {
            android.content.pm.ResolveInfo home = getPackageManager().resolveActivity(
                    new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY);
            isHome = home != null && getPackageName().equals(home.activityInfo.packageName);
        }
        left += step(R.string.step_home, isHome, new Runnable() {
            public void run() { startActivity(new Intent(Settings.ACTION_HOME_SETTINGS)); }
        });
        left += step(R.string.step_dnd, getSystemService(android.app.NotificationManager.class)
                .isNotificationPolicyAccessGranted(), new Runnable() {
            public void run() { startActivity(new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)); }
        });
        if (Build.VERSION.SDK_INT >= 34 && Reminders.on(this) && !Reminders.saved(this).isEmpty()) {
            left += step(R.string.step_fullscreen, getSystemService(android.app.NotificationManager.class)
                    .canUseFullScreenIntent(), new Runnable() {
                public void run() {
                    startActivity(new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                            Uri.parse("package:" + getPackageName())));
                }
            });
        }
        if (sosNote != null) sosNote.setVisibility(Prefs.p(this).getBoolean("sos", true)
                && Prefs.people(this, "family").isEmpty() ? View.VISIBLE : View.GONE);
        summary.setText(left == 0 ? getString(R.string.st_all_ready)
                : getResources().getQuantityString(R.plurals.st_steps_left, left, left));
        summary.setTextColor(left == 0 ? 0xFF2E7D32 : 0xFFE65100);

        long last = Prefs.lastActivity(this);
        double idle = Monitor.awakeHours(this, last, System.currentTimeMillis());
        status.setText(getString(R.string.st_last, DateFormat.getDateTimeInstance().format(new Date(last)))
                + "\n" + getString(R.string.st_idle, String.format(Locale.ROOT, "%.1f", idle)));
    }

    /** One row per step: done shows a green tick; to do shows the button. Returns 1 if missing. */
    @android.annotation.SuppressLint("SetTextI18n") // number, symbols and texts already translated
    private int step(int label, boolean done, final Runnable action) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, pad / 4, 0, pad / 4);
        TextView t = new TextView(this);
        t.setText((done ? "\u2713  " : "\u2022  ") + getString(label));
        t.setTextSize(17);
        t.setTextColor(done ? 0xFF2E7D32 : 0xFF212121);
        row.addView(t, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        if (!done) {
            Button go = new Button(this);
            go.setText(R.string.do_it);
            go.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    save();
                    action.run();
                }
            });
            row.addView(go);
        }
        steps.addView(row);
        return done ? 0 : 1;
    }

    private void toast(String t) {
        Toast.makeText(this, t, Toast.LENGTH_SHORT).show();
    }

    /** Hides the settings until the PIN is right; a wrong PIN or Cancel closes the screen. */
    private void askPin() {
        final String pin = Prefs.get(this, "pin", "");
        if (pin.isEmpty()) {
            unlocked = true;
            return;
        }
        final View content = findViewById(android.R.id.content);
        content.setVisibility(View.INVISIBLE);
        final EditText e = new EditText(this);
        e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        new AlertDialog.Builder(this)
                .setTitle(R.string.pin_title)
                .setView(e)
                .setCancelable(false)
                .setPositiveButton(R.string.ok, new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int w) {
                        if (pin.equals(e.getText().toString().trim())) {
                            unlocked = true;
                            content.setVisibility(View.VISIBLE);
                        } else {
                            Toast.makeText(MainActivity.this, R.string.pin_wrong, Toast.LENGTH_SHORT).show();
                            finish();
                        }
                    }
                })
                .setNegativeButton(R.string.cancel, new android.content.DialogInterface.OnClickListener() {
                    public void onClick(android.content.DialogInterface d, int w) { finish(); }
                })
                .show();
    }
}
