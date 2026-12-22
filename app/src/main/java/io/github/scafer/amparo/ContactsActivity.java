package io.github.scafer.amparo;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Color;
import android.os.Bundle;
import android.content.ContentProviderOperation;
import android.provider.ContactsContract;
import android.provider.ContactsContract.CommonDataKinds.Phone;
import android.provider.ContactsContract.CommonDataKinds.StructuredName;
import android.text.InputType;
import android.widget.EditText;
import android.widget.Toast;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.HashSet;

/** Contact list in large print: tapping a name asks how to call. Read-only. */
public class ContactsActivity extends Activity {

    private final ArrayList<String> names = new ArrayList<>();
    private final ArrayList<String> numbers = new ArrayList<>();

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        int px = (int) (12 * getResources().getDisplayMetrics().density);
        final Theme th = Theme.of(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(th.bg);
        root.setPadding(px, px, px, px);

        load();

        ListView list = new ListView(this);
        list.setDivider(new android.graphics.drawable.ColorDrawable(th.stroke));
        list.setDividerHeight(Math.max(2, px / 6));
        list.setAdapter(new ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, names) {
            @Override
            public View getView(int pos, View v, ViewGroup parent) {
                TextView t = (TextView) super.getView(pos, v, parent);
                t.setTextSize(th.sp(30));
                t.setTextColor(th.text);
                t.setPadding(px, px * 2, px, px * 2);
                return t;
            }
        });
        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> p, View v, final int pos, long id) {
                LauncherActivity.choose(ContactsActivity.this, names.get(pos), numbers.get(pos));
            }
        });
        TextView empty = new TextView(this);
        empty.setText(granted() ? R.string.no_contacts : R.string.no_contacts_perm);
        empty.setTextSize(th.sp(26));
        empty.setTextColor(th.text);
        empty.setGravity(Gravity.CENTER);
        root.addView(empty, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, names.isEmpty() ? 1f : 0f));
        if (!names.isEmpty()) empty.setVisibility(View.GONE);
        root.addView(list, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, names.isEmpty() ? 0f : 1f));

        TextView add = LauncherActivity.bigButton(this, getString(R.string.new_contact), th.ok);
        add.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { newContact(); }
        });
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Math.round(px * 7 * th.scale));
        alp.setMargins(0, px, 0, 0);
        root.addView(add, alp);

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
        finish();
    }

    @Override
    public void onUserInteraction() {
        super.onUserInteraction();
        Prefs.touchSoon(this);
    }

    /** Simple screen: just name and number, in large print. Saves to the phone's contacts. */
    private void newContact() {
        final android.app.Dialog d = new android.app.Dialog(this);
        int px = (int) (16 * getResources().getDisplayMetrics().density);
        Theme th = Theme.of(this);
        LinearLayout box = LauncherActivity.dialogBox(this, getString(R.string.new_contact));

        final EditText name = bigField(box, R.string.name, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        final EditText number = bigField(box, R.string.number, InputType.TYPE_CLASS_PHONE);

        TextView save = LauncherActivity.bigButton(this, getString(R.string.save), th.ok);
        TextView cancel = LauncherActivity.bigButton(this, getString(R.string.cancel), th.neutral);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, px * 5);
        lp.setMargins(0, px / 2, 0, px / 2);
        box.addView(save, lp);
        box.addView(cancel, new LinearLayout.LayoutParams(lp));
        save.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                String n = name.getText().toString().trim();
                String num = number.getText().toString().trim();
                if (n.isEmpty() || Prefs.digits(num).length() < 9) {
                    Toast.makeText(ContactsActivity.this, R.string.write_name_number, Toast.LENGTH_LONG).show();
                    return;
                }
                if (save(n, num)) {
                    d.dismiss();
                    recreate();
                } else {
                    Toast.makeText(ContactsActivity.this, R.string.cant_save, Toast.LENGTH_LONG).show();
                }
            }
        });
        cancel.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { d.dismiss(); }
        });
        LauncherActivity.showDialog(d, box);
    }

    private EditText bigField(LinearLayout box, int label, int type) {
        TextView t = new TextView(this);
        t.setText(label);
        Theme th = Theme.of(this);
        t.setTextSize(th.sp(24));
        t.setTextColor(th.text);
        box.addView(t);
        EditText e = new EditText(this);
        e.setInputType(type);
        e.setTextSize(th.sp(28));
        e.setTextColor(th.text);
        e.setBackgroundTintList(android.content.res.ColorStateList.valueOf(th.sub));
        box.addView(e);
        return e;
    }

    private boolean save(String name, String number) {
        try {
            ArrayList<ContentProviderOperation> ops = new ArrayList<>();
            // Null account = contact stored on the phone.
            ops.add(ContentProviderOperation.newInsert(ContactsContract.RawContacts.CONTENT_URI)
                    .withValue(ContactsContract.RawContacts.ACCOUNT_TYPE, null)
                    .withValue(ContactsContract.RawContacts.ACCOUNT_NAME, null).build());
            ops.add(ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                    .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                    .withValue(ContactsContract.Data.MIMETYPE, StructuredName.CONTENT_ITEM_TYPE)
                    .withValue(StructuredName.DISPLAY_NAME, name).build());
            ops.add(ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                    .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                    .withValue(ContactsContract.Data.MIMETYPE, Phone.CONTENT_ITEM_TYPE)
                    .withValue(Phone.NUMBER, number)
                    .withValue(Phone.TYPE, Phone.TYPE_MOBILE).build());
            getContentResolver().applyBatch(ContactsContract.AUTHORITY, ops);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private boolean granted() {
        return checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED;
    }

    /** One number per name (the first), in alphabetical order. */
    private void load() {
        if (!granted()) return;
        HashSet<String> seen = new HashSet<>();
        try (Cursor c = getContentResolver().query(Phone.CONTENT_URI,
                new String[]{Phone.DISPLAY_NAME, Phone.NUMBER}, null, null,
                Phone.DISPLAY_NAME + " COLLATE LOCALIZED ASC")) {
            while (c != null && c.moveToNext()) {
                String name = c.getString(0), number = c.getString(1);
                if (name == null || number == null || !seen.add(name)) continue;
                names.add(name);
                numbers.add(number);
            }
        } catch (Exception ignored) {
        }
    }
}
