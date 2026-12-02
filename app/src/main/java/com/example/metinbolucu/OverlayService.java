package com.example.metinbolucu;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.IBinder;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public class OverlayService extends Service {
    WindowManager wm;
    TextView bubble;
    LinearLayout panel;
    WindowManager.LayoutParams bp, pp;
    boolean panelOn = false;
    String curName, curText, status = "";
    List<int[]> parts = new ArrayList<>();
    int idx = 0;
    SharedPreferences sp;

    @Override public IBinder onBind(Intent i) { return null; }

    int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    @Override
    public int onStartCommand(Intent i, int f, int id) {
        if (wm != null) return START_STICKY;
        sp = getSharedPreferences("p", 0);
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("ov", "Baloncuk", NotificationManager.IMPORTANCE_LOW));
        Notification n = new Notification.Builder(this, "ov")
                .setContentTitle("Metin Bölücü çalışıyor")
                .setSmallIcon(android.R.drawable.ic_menu_edit).build();
        if (Build.VERSION.SDK_INT >= 34)
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        else startForeground(1, n);
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        makeBubble();
        makePanel();
        return START_STICKY;
    }

    WindowManager.LayoutParams lp(int w, int h) {
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(w, h,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.START;
        return p;
    }

    void makeBubble() {
        bubble = new TextView(this);
        bubble.setText("✂");
        bubble.setTextSize(22);
        bubble.setGravity(Gravity.CENTER);
        bubble.setTextColor(Color.WHITE);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(0xCC2F6FED);
        bubble.setBackground(g);
        bp = lp(dp(52), dp(52));
        bp.x = dp(8);
        bp.y = dp(200);
        bubble.setOnTouchListener(new View.OnTouchListener() {
            int sx, sy; float tx, ty; boolean moved;
            @Override public boolean onTouch(View v, MotionEvent e) {
                switch (e.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        sx = bp.x; sy = bp.y; tx = e.getRawX(); ty = e.getRawY(); moved = false;
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        float dx = e.getRawX() - tx, dy = e.getRawY() - ty;
                        if (Math.abs(dx) > dp(6) || Math.abs(dy) > dp(6)) moved = true;
                        if (moved) {
                            bp.x = sx + (int) dx; bp.y = sy + (int) dy;
                            wm.updateViewLayout(bubble, bp);
                            if (panelOn) place();
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                        if (!moved) toggle();
                        return true;
                }
                return false;
            }
        });
        wm.addView(bubble, bp);
    }

    void makePanel() {
        panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(10), dp(8), dp(10), dp(10));
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(14));
        g.setColor(0xF5FFFFFF);
        g.setStroke(dp(1), 0xFFCCCCCC);
        panel.setBackground(g);
        pp = lp(dp(290), dp(330));
    }

    void place() {
        int sw = getResources().getDisplayMetrics().widthPixels;
        int sh = getResources().getDisplayMetrics().heightPixels;
        int x = bp.x + dp(58);
        if (x + pp.width > sw) x = bp.x - pp.width - dp(6);
        pp.x = Math.max(0, x);
        pp.y = Math.max(0, Math.min(bp.y, sh - pp.height - dp(24)));
        wm.updateViewLayout(panel, pp);
    }

    void toggle() {
        if (panelOn) {
            wm.removeView(panel);
            panelOn = false;
        } else {
            fill();
            wm.addView(panel, pp);
            panelOn = true;
            place();
        }
    }

    Button btn(String t, View.OnClickListener c) {
        Button b = new Button(this);
        b.setText(t);
        b.setAllCaps(false);
        b.setOnClickListener(c);
        return b;
    }

    TextView tv(String t, int size) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTextSize(size);
        v.setTextColor(0xFF1C1C1A);
        return v;
    }

    void fill() {
        panel.removeAllViews();
        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(tv("Metin Bölücü", 16), new LinearLayout.LayoutParams(0, -2, 1));
        head.addView(btn("✕", v -> toggle()));
        panel.addView(head);
        if (curName == null) fillList(); else fillPart();
    }

    void fillList() {
        File[] fs = new File(getFilesDir(), "texts").listFiles();
        if (fs == null || fs.length == 0) {
            panel.addView(tv("Dosya yok. Uygulamayı açıp .txt ekle.", 14));
            return;
        }
        ScrollView sv = new ScrollView(this);
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        for (File f : fs) {
            l.addView(btn(f.getName() + " (" + (f.length() / 1024) + " KB)", v -> openFile(f)));
        }
        sv.addView(l);
        panel.addView(sv);
    }

    void openFile(File f) {
        try {
            byte[] b = new byte[(int) f.length()];
            try (DataInputStream in = new DataInputStream(new FileInputStream(f))) { in.readFully(b); }
            curText = new String(b, StandardCharsets.UTF_8);
        } catch (Exception e) {
            status = "Dosya okunamadı.";
            fill();
            return;
        }
        curName = f.getName();
        int chunk = sp.getInt("chunk", 30000);
        parts.clear();
        int len = curText.length(), s = 0;
        while (s < len) {
            int e = Math.min(s + chunk, len);
            if (e < len) {
                int lim = Math.max(s + 1, e - chunk / 10), k = e;
                while (k > lim && !Character.isWhitespace(curText.charAt(k - 1))) k--;
                if (k > lim) e = k;
                else if (e - s > 1 && Character.isHighSurrogate(curText.charAt(e - 1))) e--;
            }
            parts.add(new int[]{s, e});
            s = e;
        }
        idx = Math.min(sp.getInt("i_" + curName, 0), parts.size());
        status = "";
        fill();
    }

    void fillPart() {
        int n = parts.size();
        panel.addView(tv(curName, 13));
        String info = idx >= n ? "Hepsi bitti (" + n + " parça)"
                : "Sıradaki: parça " + (idx + 1) + " / " + n
                + " (" + (parts.get(idx)[1] - parts.get(idx)[0]) + " karakter)";
        panel.addView(tv(info, 15));
        Button c = btn("Kopyala", v -> copy());
        c.setTextSize(18);
        panel.addView(c, new LinearLayout.LayoutParams(-1, dp(72)));
        panel.addView(tv(status, 13));
        LinearLayout r = new LinearLayout(this);
        r.addView(btn("◀", v -> { idx = Math.max(0, idx - 1); saveIdx(); fill(); }), new LinearLayout.LayoutParams(0, -2, 1));
        r.addView(btn("▶", v -> { idx = Math.min(n, idx + 1); saveIdx(); fill(); }), new LinearLayout.LayoutParams(0, -2, 1));
        r.addView(btn("Başa", v -> { idx = 0; saveIdx(); status = ""; fill(); }), new LinearLayout.LayoutParams(0, -2, 1));
        panel.addView(r);
        panel.addView(btn("Dosyalar", v -> { curName = null; curText = null; parts.clear(); status = ""; fill(); }));
    }

    void saveIdx() { sp.edit().putInt("i_" + curName, idx).apply(); }

    void copy() {
        if (idx >= parts.size()) { status = "Bitti. 'Başa' ile yeniden başla."; fill(); return; }
        int[] p = parts.get(idx);
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("parca", curText.substring(p[0], p[1])));
            status = "Parça " + (idx + 1) + " kopyalandı. Sohbete yapıştır.";
            idx++;
            saveIdx();
        } catch (Exception e) {
            status = "Kopyalanamadı. Parça boyutunu küçült.";
        }
        fill();
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        try { if (panelOn) wm.removeView(panel); } catch (Exception e) {}
        try { if (bubble != null) wm.removeView(bubble); } catch (Exception e) {}
        wm = null;
    }
          }
