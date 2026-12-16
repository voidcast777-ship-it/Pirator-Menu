package com.darkangel.piratormenu;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;
import android.widget.Toast;

import androidx.documentfile.provider.DocumentFile;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;

/**
 * Called when an editor tool "downloads" a file.
 * 1) hide the editor  2) leave the slot (root force-stop OR tap your Exit position)
 * 3) replace the file in the chosen game folder  4) optionally re-open / tap Enter.
 */
final class ExportHandler {
    static final Handler UI = new Handler(Looper.getMainLooper());
    private static final Object LOCK = new Object();
    private static long lastExit = 0;

    static void toast(Context c, String m) {
        UI.post(() -> Toast.makeText(c.getApplicationContext(), m, Toast.LENGTH_LONG).show());
    }

    static void handle(Context c, String rawName, String b64, Runnable hidePanel) {
        new Thread(() -> {
            synchronized (LOCK) {
                try {
                    String name = rawName.replaceAll("[^A-Za-z0-9._-]", "_");
                    byte[] data = Base64.decode(b64, Base64.DEFAULT);
                    SharedPreferences p = c.getSharedPreferences("pm", 0);
                    boolean root = p.getBoolean("root", false);
                    String pkg = p.getString("pkg", "").trim();
                    int delay = p.getInt("delay", 1500);
                    boolean first = System.currentTimeMillis() - lastExit > 8000;

                    if (hidePanel != null) { UI.post(hidePanel); Thread.sleep(450); }

                    if (first) {
                        if (root && !pkg.isEmpty()) {
                            su("am force-stop " + pkg, true);
                            Thread.sleep(600);
                        } else if (p.getInt("exitX", -1) >= 0) {
                            if (!AutoClickService.tap(p.getInt("exitX", 0), p.getInt("exitY", 0)))
                                toast(c, "Auto-click service is OFF - turn it on in the app");
                            Thread.sleep(delay);
                        }
                        lastExit = System.currentTimeMillis();
                    }

                    write(c, p, name, data);

                    if (first) {
                        if (root && !pkg.isEmpty() && p.getBoolean("relaunch", true)) {
                            su("monkey -p " + pkg + " -c android.intent.category.LAUNCHER 1", false);
                        } else if (p.getInt("enterX", -1) >= 0) {
                            Thread.sleep(delay);
                            AutoClickService.tap(p.getInt("enterX", 0), p.getInt("enterY", 0));
                        }
                    }
                    toast(c, "Replaced: " + name);
                } catch (Exception e) {
                    toast(c, "Failed: " + e.getMessage());
                }
            }
        }).start();
    }

    private static void write(Context c, SharedPreferences p, String name, byte[] data) throws Exception {
        if (p.getBoolean("root", false)) {
            String dir = p.getString("rootDir", "").trim();
            if (dir.isEmpty()) throw new Exception("Type the game folder path in the app");
            File tmp = new File(c.getCacheDir(), "export.tmp");
            try (FileOutputStream o = new FileOutputStream(tmp)) { o.write(data); }
            // 'cat >' keeps the game's own owner/permissions on the existing file
            su("cat '" + tmp.getAbsolutePath() + "' > '" + dir + "/" + name + "'", true);
            return;
        }
        String u = p.getString("tree", "");
        if (u.isEmpty()) throw new Exception("Pick the game folder in the app first");
        DocumentFile dir = DocumentFile.fromTreeUri(c, Uri.parse(u));
        if (dir == null) throw new Exception("Folder not available");
        DocumentFile f = dir.findFile(name);
        if (f == null) f = dir.createFile("application/octet-stream", name);
        if (f == null) throw new Exception("Can't write in that folder");
        try (OutputStream o = c.getContentResolver().openOutputStream(f.getUri(), "wt")) {
            o.write(data);
        }
    }

    static void su(String cmd, boolean check) throws Exception {
        Process pr = Runtime.getRuntime().exec(new String[]{"su", "-c", cmd});
        int code = pr.waitFor();
        if (check && code != 0) throw new Exception("root command failed (is root granted?)");
    }
}
