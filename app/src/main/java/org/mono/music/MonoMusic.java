package org.mono.music;

import android.app.*;
import android.content.*;
import android.database.Cursor;
import android.graphics.PixelFormat;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.*;
import android.widget.Button;
import java.io.*;
import java.util.Arrays;

public class MonoMusic extends ContentProvider {
    static MediaPlayer player;
    static int index;
    static boolean loop, resume;
    static float speed = 1f;
    static View button;
    static Activity owner;

    static boolean game(Activity a) { return a.getClass().getName().contains("MinecraftActivity"); }

    static File[] songs(Context c) {
        File d = new File(c.getFilesDir(), "mono_music");
        d.mkdirs();
        File[] f = d.listFiles();
        Arrays.sort(f);
        return f;
    }

    static void play(Activity a, int i) {
        File[] s = songs(a);
        if (s.length == 0) return;
        index = i % s.length;
        try {
            if (player != null) player.release();
            player = new MediaPlayer();
            player.setDataSource(s[index].getPath());
            player.prepare();
            player.setLooping(loop);
            player.setOnCompletionListener(p -> play(a, index + 1));
            player.start();
            player.setPlaybackParams(player.getPlaybackParams().setSpeed(speed));
        } catch (Exception e) { e.printStackTrace(); }
    }

    static void menu(Activity a) {
        File[] s = songs(a);
        String[] items = new String[5 + s.length];
        items[0] = "➕ أضف أغاني";
        items[1] = "⏯ تشغيل / إيقاف";
        items[2] = "⏭ التالي";
        items[3] = "🔁 التكرار: " + (loop ? "شغال" : "طافي");
        items[4] = "⚡ السرعة: " + speed + "x";
        for (int i = 0; i < s.length; i++) items[5 + i] = "🎵 " + s[i].getName();
        new AlertDialog.Builder(a, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("MONO Music")
            .setItems(items, (d, w) -> {
                if (w == 0) a.startActivity(new Intent(a, Picker.class));
                else if (w == 1) {
                    if (player == null) play(a, index);
                    else if (player.isPlaying()) player.pause();
                    else player.start();
                } else if (w == 2) play(a, index + 1);
                else if (w == 3) {
                    loop = !loop;
                    if (player != null) player.setLooping(loop);
                } else if (w == 4) {
                    speed = speed >= 2f ? 1f : speed + 0.25f;
                    if (player != null && player.isPlaying())
                        player.setPlaybackParams(player.getPlaybackParams().setSpeed(speed));
                } else play(a, w - 5);
            }).show();
    }

    static void show(Activity a) {
        if (owner == a || a.isFinishing() || a.isDestroyed()) return;
        Button b = new Button(a);
        b.setText("♫");
        b.setBackgroundColor(0xCC2E0A52);
        b.setTextColor(0xFFF2E9FF);
        b.setOnClickListener(v -> menu(a));
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(130, 130,
            WindowManager.LayoutParams.TYPE_APPLICATION_PANEL,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT);
        p.token = a.getWindow().getDecorView().getWindowToken();
        p.gravity = Gravity.TOP | Gravity.LEFT;
        p.y = 250;
        try {
            a.getWindowManager().addView(b, p);
            button = b;
            owner = a;
        } catch (Exception e) { e.printStackTrace(); }
    }

    public boolean onCreate() {
        Application app = (Application) getContext().getApplicationContext();
        app.registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
            public void onActivityResumed(Activity a) {
                if (!game(a)) return;
                if (resume && player != null) player.start();
                resume = false;
                a.getWindow().getDecorView().postDelayed(() -> show(a), 2000);
            }
            public void onActivityPaused(Activity a) {
                if (game(a) && player != null && player.isPlaying()) {
                    player.pause();
                    resume = true;
                }
            }
            public void onActivityDestroyed(Activity a) {
                if (a != owner) return;
                try { a.getWindowManager().removeViewImmediate(button); } catch (Exception e) {}
                if (player != null) player.release();
                player = null;
                owner = null;
            }
            public void onActivityCreated(Activity a, Bundle b) {}
            public void onActivityStarted(Activity a) {}
            public void onActivityStopped(Activity a) {}
            public void onActivitySaveInstanceState(Activity a, Bundle b) {}
        });
        return true;
    }

    public Cursor query(Uri u, String[] a, String b, String[] c, String d) { return null; }
    public String getType(Uri u) { return null; }
    public Uri insert(Uri u, ContentValues v) { return null; }
    public int delete(Uri u, String s, String[] a) { return 0; }
    public int update(Uri u, ContentValues v, String s, String[] a) { return 0; }

    public static class Picker extends Activity {
        protected void onCreate(Bundle state) {
            super.onCreate(state);
            if (state != null) return;
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("audio/*");
            i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
            startActivityForResult(i, 1);
        }

        protected void onActivityResult(int req, int res, Intent data) {
            if (data != null) {
                ClipData c = data.getClipData();
                if (c == null) copy(data.getData());
                else for (int i = 0; i < c.getItemCount(); i++) copy(c.getItemAt(i).getUri());
            }
            finish();
        }

        void copy(Uri u) {
            String name = "song" + System.currentTimeMillis();
            try (Cursor q = getContentResolver().query(u, null, null, null, null)) {
                if (q != null && q.moveToFirst())
                    name = q.getString(q.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME)).replace("/", "_");
            }
            songs(this);
            File out = new File(new File(getFilesDir(), "mono_music"), name);
            try (InputStream in = getContentResolver().openInputStream(u);
                 OutputStream os = new FileOutputStream(out)) {
                byte[] buf = new byte[65536];
                int n;
                while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
            } catch (Exception e) { e.printStackTrace(); }
        }
    }
}
