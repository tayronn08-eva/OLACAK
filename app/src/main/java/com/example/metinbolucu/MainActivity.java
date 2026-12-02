package com.example.metinbolucu;

import android.app.Activity;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.provider.Settings;
import android.view.View;
import android.widget.*;
import java.io.*;

public class MainActivity extends Activity {
    EditText chunk;
    LinearLayout list;
    TextView status;

    int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    File dir() {
        File d = new File(getFilesDir(), "texts");
        d.mkdirs();
        return d;
    }

    Button btn(String t, View.OnClickListener c) {
        Button b = new Button(this);
        b.setText(t);
        b.setAllCaps(false);
        b.setOnClickListener(c);
        return b;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        ScrollView sv = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(40), dp(16), dp(24));
        sv.addView(root);

        TextView h = new TextView(this);
        h.setText("Metin Bölücü");
        h.setTextSize(24);
        root.addView(h);

        TextView s = new TextView(this);
        s.setText("1) Üstte gösterme iznini ver\n2) .txt dosyalarını ekle\n3) Baloncuğu başlat, oyuna geç, ✂ simgesine dokun.");
        s.setPadding(0, dp(8), 0, dp(12));
        root.addView(s);

        root.addView(btn("Üstte gösterme izni ver", v -> {
            startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName())));
        }));
        root.addView(btn(".txt dosyası ekle", v -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("text/*");
            i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
            startActivityForResult(i, 1);
        }));

        TextView cl = new TextView(this);
        cl.setText("Parça boyutu (karakter):");
        cl.setPadding(0, dp(12), 0, 0);
        root.addView(cl);
        chunk = new EditText(this);
        chunk.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        chunk.setText(String.valueOf(getSharedPreferences("p", 0).getInt("chunk", 30000)));
        root.addView(chunk);

        root.addView(btn("Baloncuğu başlat", v -> {
            if (!Settings.canDrawOverlays(this)) {
                status.setText("Önce üstte gösterme iznini ver.");
                return;
            }
            saveChunk();
            Intent i = new Intent(this, OverlayService.class);
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(i); else startService(i);
            status.setText("Baloncuk başladı. Oyuna geçebilirsin.");
        }));
        root.addView(btn("Baloncuğu durdur", v -> {
            stopService(new Intent(this, OverlayService.class));
            status.setText("Baloncuk durdu.");
        }));

        status = new TextView(this);
        status.setPadding(0, dp(8), 0, dp(8));
        root.addView(status);

        TextView fl = new TextView(this);
        fl.setText("Kayıtlı dosyalar:");
        fl.setTextSize(18);
        root.addView(fl);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        root.addView(list);

        setContentView(sv);
        if (Build.VERSION.SDK_INT >= 33)
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 2);
        refreshList();
    }

    void saveChunk() {
        int c = 30000;
        try { c = Integer.parseInt(chunk.getText().toString().trim()); } catch (Exception e) {}
        if (c < 100) c = 100;
        getSharedPreferences("p", 0).edit().putInt("chunk", c).apply();
    }

    @Override
    protected void onPause() {
        super.onPause();
        saveChunk();
    }

    void refreshList() {
        list.removeAllViews();
        File[] fs = dir().listFiles();
        if (fs == null || fs.length == 0) {
            TextView t = new TextView(this);
            t.setText("Henüz dosya yok.");
            list.addView(t);
            return;
        }
        for (File f : fs) {
            LinearLayout r = new LinearLayout(this);
            r.setGravity(android.view.Gravity.CENTER_VERTICAL);
            TextView t = new TextView(this);
            t.setText(f.getName() + "\n" + (f.length() / 1024) + " KB");
            r.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
            r.addView(btn("Sil", v -> { f.delete(); refreshList(); }));
            list.addView(r);
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != 1 || res != RESULT_OK || data == null) return;
        try {
            if (data.getClipData() != null) {
                for (int i = 0; i < data.getClipData().getItemCount(); i++)
                    importFile(data.getClipData().getItemAt(i).getUri());
            } else if (data.getData() != null) {
                importFile(data.getData());
            }
            status.setText("Dosya eklendi.");
        } catch (Exception e) {
            status.setText("Dosya eklenemedi: " + e.getMessage());
        }
        refreshList();
    }

    void importFile(Uri u) throws IOException {
        String name = "metin.txt";
        try (Cursor c = getContentResolver().query(u, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (i >= 0) name = c.getString(i);
            }
        }
        name = name.replaceAll("[/\\\\]", "_");
        try (InputStream in = getContentResolver().openInputStream(u);
             OutputStream out = new FileOutputStream(new File(dir(), name))) {
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        }
    }
          }
