package com.darkangel.piratormenu;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

public class SetupActivity extends Activity {
    private static final int REQ_TREE = 11;
    private SharedPreferences p;
    private TextView status;
    private CheckBox root, relaunch;
    private EditText rootDir, pkg, delay;

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private Button btn(LinearLayout parent, String text, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(text); b.setAllCaps(false); b.setOnClickListener(l);
        parent.addView(b);
        return b;
    }
    private TextView label(LinearLayout parent, String text, int size) {
        TextView t = new TextView(this);
        t.setText(text); t.setTextSize(size); t.setTextColor(0xFFEAF6FF);
        t.setPadding(0, dp(10), 0, dp(4));
        parent.addView(t);
        return t;
    }
    private EditText field(LinearLayout parent, String hint, String value) {
        EditText e = new EditText(this);
        e.setHint(hint); e.setText(value); e.setTextColor(Color_WHITE); e.setHintTextColor(0xFF7C8288);
        e.setSingleLine(true);
        parent.addView(e);
        return e;
    }
    private static final int Color_WHITE = 0xFFFFFFFF;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        p = getSharedPreferences("pm", 0);
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(0xFF0A141D);
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(18), dp(40), dp(18), dp(30));
        sv.addView(c);
        setContentView(sv);

        label(c, "PROJECT PIRATOR \u2013 Mod Menu", 22);
        status = label(c, "", 14);

        label(c, "1. Permissions", 17);
        btn(c, "Allow \"Display over other apps\"", v -> startActivity(new Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()))));
        btn(c, "Turn ON auto-click service (Accessibility)", v ->
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));

        label(c, "2. Game folder (where the file gets replaced)", 17);
        btn(c, "Pick folder  \u2192  \"Use this folder\"", v -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                    | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION | Intent.FLAG_GRANT_PREFIX_URI_PERMISSION);
            startActivityForResult(i, REQ_TREE);
        });
        btn(c, "Open ZArchiver (find folder manually)", v -> openZArchiver());
        label(c, "ZArchiver cannot return its folder permission to this app. For folders Android blocks in the picker, enable root above and enter the folder path below.", 13);

        label(c, "Rooted phone? (optional, most reliable)", 17);
        root = new CheckBox(this);
        root.setText("Use root: write by path + force-stop the game"); root.setTextColor(Color_WHITE);
        root.setChecked(p.getBoolean("root", false));
        c.addView(root);
        rootDir = field(c, "Game save folder path", p.getString("rootDir", ""));
        pkg = field(c, "Game package name", p.getString("pkg", ""));
        relaunch = new CheckBox(this);
        relaunch.setText("Re-open the game after replacing"); relaunch.setTextColor(Color_WHITE);
        relaunch.setChecked(p.getBoolean("relaunch", true));
        c.addView(relaunch);

        label(c, "3. Auto-click timing (ms between Exit tap and file replace)", 17);
        delay = field(c, "1500", String.valueOf(p.getInt("delay", 1500)));
        delay.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);

        label(c, "4. Run", 17);
        btn(c, "Show floating icon over the game", v -> startIcon());
        btn(c, "Remove floating icon", v -> startService(new Intent(this, FloatingService.class).setAction("STOP")));
        btn(c, "Open editor here (no overlay)", v -> { save(); startActivity(new Intent(this, EditorActivity.class)); });

        label(c, "Set the Exit/Re-enter tap positions from the game: long-press the floating icon.", 13);
    }

    private void save() {
        int d = 1500;
        try { d = Integer.parseInt(delay.getText().toString().trim()); } catch (Exception ignored) { }
        p.edit().putBoolean("root", root.isChecked()).putString("rootDir", rootDir.getText().toString().trim())
                .putString("pkg", pkg.getText().toString().trim()).putBoolean("relaunch", relaunch.isChecked())
                .putInt("delay", Math.max(200, d)).apply();
    }

    private void openZArchiver() {
        Intent launch = getPackageManager().getLaunchIntentForPackage("ru.zdevs.zarchiver");
        if (launch == null) launch = getPackageManager().getLaunchIntentForPackage("ru.zdevs.zarchiver.pro");
        if (launch == null) {
            Toast.makeText(this, "ZArchiver is not installed", Toast.LENGTH_LONG).show();
            return;
        }
        startActivity(launch);
    }

    private void startIcon() {
        save();
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Allow \"Display over other apps\" first", Toast.LENGTH_LONG).show();
            return;
        }
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 5);
        Intent i = new Intent(this, FloatingService.class);
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(i); else startService(i);
        Toast.makeText(this, "Icon is on. Open your game.", Toast.LENGTH_LONG).show();
        moveTaskToBack(true);
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        if (req == REQ_TREE && res == RESULT_OK && data != null && data.getData() != null) {
            Uri u = data.getData();
            getContentResolver().takePersistableUriPermission(u,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            p.edit().putString("tree", u.toString()).apply();
        }
        super.onActivityResult(req, res, data);
    }

    @Override protected void onResume() {
        super.onResume();
        status.setText("Overlay permission: " + (Settings.canDrawOverlays(this) ? "OK" : "NOT allowed")
                + "\nAuto-click service: " + (AutoClickService.inst != null ? "ON" : "OFF")
                + "\nGame folder: " + (p.getString("tree", "").isEmpty() ? "not picked" : "picked")
                + "\nExit tap: " + (p.getInt("exitX", -1) < 0 ? "not set" : p.getInt("exitX", 0) + "," + p.getInt("exitY", 0))
                + "\nIcon: " + (FloatingService.running ? "running" : "stopped"));
    }

    @Override protected void onPause() { save(); super.onPause(); }
}
