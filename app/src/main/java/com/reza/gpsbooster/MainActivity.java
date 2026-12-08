package com.reza.gpsbooster;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.location.GnssStatus;
import android.location.Location;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {

    private static final int REQ_BASIC = 100;
    private static final int REQ_BACKGROUND = 101;
    private static final String MAXIM_PACKAGE = "com.taxsee.driver";
    private static final String PREFS = "reza_prefs";
    private static final String KEY_AUTO = "auto_maxim";
    private static final String KEY_ALERT = "alert";

    private final Handler handler = new Handler(Looper.getMainLooper());

    private Button btnAction;
    private CheckBox chkAuto, chkAlert;

    private TextView tvQuality, tvAccuracy;
    private TextView tvScore, tvScoreLabel, tvAuthentic;
    private TextView tvSat, tvConst, tvCn0, tvProvider, tvFixAge;
    private TextView tvSpeed, tvMaxSpeed, tvAlt, tvBearing, tvCoord, tvNet;
    private TextView tvUptime, tvFixCount, tvAccStat, tvJump, tvMaxJump, tvGap;
    private TextView tvEvents;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            refresh();
            handler.postDelayed(this, 500);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        buildUi();
        requestBasicPermissions();
    }

    @Override
    protected void onResume() {
        super.onResume();
        handler.post(tick);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(tick);
    }

    // ---------------------------------------------------------------- UI

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.parseColor("#121212"));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(14), dp(18), dp(14), dp(24));
        scroll.addView(root, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView title = new TextView(this);
        title.setText("REZA ENGINE v10.0");
        title.setTextSize(22);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(Color.YELLOW);
        title.setGravity(Gravity.CENTER);
        root.addView(title);

        btnAction = makeButton("MULAI PENGUNCIAN", Color.DKGRAY);
        btnAction.setOnClickListener(v -> {
            if (!GpsState.running) startBooster();
            else stopBooster();
        });
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.setMargins(0, dp(12), 0, 0);
        root.addView(btnAction, blp);

        SharedPreferences sp = getSharedPreferences(PREFS, MODE_PRIVATE);

        chkAuto = new CheckBox(this);
        chkAuto.setText("Buka Maxim otomatis saat mulai");
        chkAuto.setTextColor(Color.WHITE);
        chkAuto.setChecked(sp.getBoolean(KEY_AUTO, true));
        chkAuto.setOnCheckedChangeListener((b, checked) ->
                getSharedPreferences(PREFS, MODE_PRIVATE).edit().putBoolean(KEY_AUTO, checked).apply());
        root.addView(chkAuto);

        chkAlert = new CheckBox(this);
        chkAlert.setText("Getar saat lompatan / sinyal putus");
        chkAlert.setTextColor(Color.WHITE);
        chkAlert.setChecked(sp.getBoolean(KEY_ALERT, true));
        chkAlert.setOnCheckedChangeListener((b, checked) ->
                getSharedPreferences(PREFS, MODE_PRIVATE).edit().putBoolean(KEY_ALERT, checked).apply());
        root.addView(chkAlert);

        // Kartu utama: akurasi
        LinearLayout top = addCard(root, "AKURASI GPS SAAT INI");
        tvAccuracy = new TextView(this);
        tvAccuracy.setText("-");
        tvAccuracy.setTextSize(42);
        tvAccuracy.setTypeface(Typeface.DEFAULT_BOLD);
        tvAccuracy.setTextColor(Color.WHITE);
        tvAccuracy.setGravity(Gravity.CENTER);
        top.addView(tvAccuracy);
        tvQuality = new TextView(this);
        tvQuality.setText("BOOSTER MATI");
        tvQuality.setTextSize(16);
        tvQuality.setTypeface(Typeface.DEFAULT_BOLD);
        tvQuality.setTextColor(Color.GRAY);
        tvQuality.setGravity(Gravity.CENTER);
        top.addView(tvQuality);

        // Skor kesehatan + keaslian
        LinearLayout health = addCard(root, "SKOR KESEHATAN GPS & KEASLIAN LOKASI");
        tvScore = new TextView(this);
        tvScore.setText("-");
        tvScore.setTextSize(34);
        tvScore.setTypeface(Typeface.DEFAULT_BOLD);
        tvScore.setTextColor(Color.WHITE);
        tvScore.setGravity(Gravity.CENTER);
        health.addView(tvScore);
        tvScoreLabel = new TextView(this);
        tvScoreLabel.setText("Menunggu data...");
        tvScoreLabel.setTextSize(14);
        tvScoreLabel.setTextColor(Color.GRAY);
        tvScoreLabel.setGravity(Gravity.CENTER);
        health.addView(tvScoreLabel);
        tvAuthentic = addRow(health, "Keaslian lokasi");

        // Satelit
        LinearLayout sat = addCard(root, "SATELIT");
        tvSat = addRow(sat, "Terkunci / terlihat");
        tvConst = addRow(sat, "Per konstelasi");
        tvCn0 = addRow(sat, "Kekuatan sinyal rata-rata");
        tvProvider = addRow(sat, "Sumber lokasi");
        tvFixAge = addRow(sat, "Umur data terakhir");

        // Posisi & gerak
        LinearLayout pos = addCard(root, "POSISI & GERAK");
        tvSpeed = addRow(pos, "Kecepatan");
        tvMaxSpeed = addRow(pos, "Kecepatan maks");
        tvAlt = addRow(pos, "Ketinggian");
        tvBearing = addRow(pos, "Arah");
        tvCoord = addRow(pos, "Koordinat");
        tvNet = addRow(pos, "Lokasi jaringan (BTS/Wi-Fi)");

        // Statistik
        LinearLayout st = addCard(root, "STATISTIK SESI");
        tvUptime = addRow(st, "Durasi berjalan");
        tvFixCount = addRow(st, "Jumlah update GPS");
        tvAccStat = addRow(st, "Akurasi min / rata2 / maks");
        tvJump = addRow(st, "Lompatan terdeteksi");
        tvMaxJump = addRow(st, "Lompatan terjauh");
        tvGap = addRow(st, "Sinyal terputus (>5 dtk)");

        // Log kejadian
        LinearLayout ev = addCard(root, "LOG KEJADIAN (10 TERAKHIR)");
        tvEvents = new TextView(this);
        tvEvents.setText("Belum ada kejadian.");
        tvEvents.setTextSize(12);
        tvEvents.setTextColor(Color.WHITE);
        ev.addView(tvEvents);

        TextView note = new TextView(this);
        note.setText("Akurasi = perkiraan radius kesalahan (±meter) yang dilaporkan Android. "
                + "Lompatan = perpindahan titik yang tidak masuk akal dibanding kecepatan. "
                + "Keaslian = ada tidaknya titik dari aplikasi mock location.");
        note.setTextColor(Color.GRAY);
        note.setTextSize(12);
        note.setPadding(dp(4), dp(8), dp(4), dp(4));
        root.addView(note);

        Button agps = makeButton("FORCE UPDATE A-GPS", Color.parseColor("#1565C0"));
        agps.setOnClickListener(v -> forceAgps());
        addFull(root, agps);

        Button share = makeButton("BAGIKAN LAPORAN BUKTI", Color.parseColor("#6A1B9A"));
        share.setOnClickListener(v -> shareReport());
        addFull(root, share);

        Button reset = makeButton("RESET STATISTIK", Color.parseColor("#37474F"));
        reset.setOnClickListener(v -> {
            GpsState.reset();
            Toast.makeText(this, "Statistik direset.", Toast.LENGTH_SHORT).show();
        });
        addFull(root, reset);

        Button maxim = makeButton("BUKA MAXIM", Color.parseColor("#2E7D32"));
        maxim.setOnClickListener(v -> launchMaxim());
        addFull(root, maxim);

        Button battery = makeButton("PENGATURAN BATERAI", Color.parseColor("#37474F"));
        battery.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
            } catch (Exception e) {
                Toast.makeText(this, "Tidak bisa membuka pengaturan baterai.", Toast.LENGTH_SHORT).show();
            }
        });
        addFull(root, battery);

        Button perm = makeButton("PENGATURAN IZIN LOKASI", Color.parseColor("#37474F"));
        perm.setOnClickListener(v -> {
            try {
                Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                i.setData(Uri.parse("package:" + getPackageName()));
                startActivity(i);
            } catch (Exception e) {
                Toast.makeText(this, "Tidak bisa membuka pengaturan.", Toast.LENGTH_SHORT).show();
            }
        });
        addFull(root, perm);

        setContentView(scroll);
    }

    private Button makeButton(String text, int color) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextColor(Color.WHITE);
        b.setTextSize(16);
        b.setBackgroundColor(color);
        return b;
    }

    private void addFull(LinearLayout parent, Button b) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(10), 0, 0);
        parent.addView(b, lp);
    }

    private LinearLayout addCard(LinearLayout parent, String title) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundColor(Color.parseColor("#1E1E1E"));
        card.setPadding(dp(14), dp(12), dp(14), dp(12));

        TextView t = new TextView(this);
        t.setText(title);
        t.setTextSize(12);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextColor(Color.YELLOW);
        t.setPadding(0, 0, 0, dp(6));
        card.addView(t);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(12), 0, 0);
        parent.addView(card, lp);
        return card;
    }

    private TextView addRow(LinearLayout parent, String label) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(4), 0, dp(4));

        TextView l = new TextView(this);
        l.setText(label);
        l.setTextSize(14);
        l.setTextColor(Color.parseColor("#AAAAAA"));
        row.addView(l, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView v = new TextView(this);
        v.setText("-");
        v.setTextSize(14);
        v.setTextColor(Color.WHITE);
        v.setGravity(Gravity.END);
        row.addView(v, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.2f));

        parent.addView(row);
        return v;
    }

    // ---------------------------------------------------------------- Refresh

    private String f(String fmt, Object... a) {
        return String.format(Locale.US, fmt, a);
    }

    private int healthScore(float acc) {
        int accPts;
        if (acc <= 5f) accPts = 40;
        else if (acc <= 10f) accPts = 34;
        else if (acc <= 20f) accPts = 24;
        else if (acc <= 40f) accPts = 12;
        else accPts = 0;

        int cnPts;
        float cn = GpsState.avgCn0;
        if (cn >= 35f) cnPts = 30;
        else if (cn >= 28f) cnPts = 20;
        else if (cn >= 20f) cnPts = 10;
        else cnPts = 0;

        float pct = GpsState.fixCount > 0 ? 100f * GpsState.jumpCount / GpsState.fixCount : 0f;
        int jumpPts;
        if (GpsState.jumpCount == 0) jumpPts = 20;
        else if (pct < 1f) jumpPts = 15;
        else if (pct < 5f) jumpPts = 8;
        else jumpPts = 0;

        int gapPts;
        if (GpsState.gapCount == 0) gapPts = 10;
        else if (GpsState.gapCount <= 2) gapPts = 6;
        else gapPts = 0;

        return accPts + cnPts + jumpPts + gapPts;
    }

    private void refresh() {
        boolean running = GpsState.running;
        btnAction.setText(running ? "STOP BOOSTER" : "MULAI PENGUNCIAN");
        btnAction.setBackgroundColor(running ? Color.RED : Color.DKGRAY);

        long now = SystemClock.elapsedRealtime();
        Location loc = GpsState.last;
        boolean fresh = loc != null && (now - GpsState.lastGpsRealtimeMs) <= 5000;

        // Kartu utama
        if (!running) {
            tvAccuracy.setText("-");
            setQuality("BOOSTER MATI", Color.GRAY);
        } else if (!GpsState.gpsEnabled) {
            tvAccuracy.setText("-");
            setQuality("GPS MATI - aktifkan Lokasi di HP", Color.RED);
        } else if (!fresh) {
            tvAccuracy.setText("-");
            setQuality("MENCARI SINYAL GPS...", Color.parseColor("#FFA000"));
        } else {
            float acc = loc.hasAccuracy() ? loc.getAccuracy() : 0f;
            tvAccuracy.setText(f("±%.1f m", acc));
            if (acc <= 5f) setQuality("SANGAT BAIK", Color.parseColor("#00E676"));
            else if (acc <= 10f) setQuality("BAIK", Color.parseColor("#69F0AE"));
            else if (acc <= 20f) setQuality("CUKUP", Color.YELLOW);
            else if (acc <= 40f) setQuality("LEMAH", Color.parseColor("#FFA000"));
            else setQuality("BURUK - sering loncat", Color.RED);
        }

        // Skor kesehatan
        if (running && fresh && GpsState.fixCount >= 5) {
            float acc = loc.hasAccuracy() ? loc.getAccuracy() : 99f;
            int score = healthScore(acc);
            tvScore.setText(score + " / 100");
            int c;
            String label;
            if (score >= 80) { c = Color.parseColor("#00E676"); label = "Sangat sehat - aman untuk narik"; }
            else if (score >= 60) { c = Color.YELLOW; label = "Cukup - pantau terus"; }
            else if (score >= 40) { c = Color.parseColor("#FFA000"); label = "Lemah - cari tempat lebih terbuka"; }
            else { c = Color.RED; label = "Buruk - GPS rawan loncat"; }
            tvScore.setTextColor(c);
            tvScoreLabel.setText(label);
            tvScoreLabel.setTextColor(c);
        } else {
            tvScore.setText("-");
            tvScore.setTextColor(Color.WHITE);
            tvScoreLabel.setText(running ? "Mengumpulkan data..." : "Booster mati");
            tvScoreLabel.setTextColor(Color.GRAY);
        }

        if (!running || GpsState.fixCount == 0) {
            tvAuthentic.setText("-");
            tvAuthentic.setTextColor(Color.WHITE);
        } else if (GpsState.mockCount == 0) {
            tvAuthentic.setText("ASLI (0 mock)");
            tvAuthentic.setTextColor(Color.parseColor("#00E676"));
        } else {
            tvAuthentic.setText("PERINGATAN: " + GpsState.mockCount + " titik mock");
            tvAuthentic.setTextColor(Color.RED);
        }

        // Satelit
        tvSat.setText(GpsState.satUsed + " / " + GpsState.satVisible);
        tvConst.setText(constText());
        tvCn0.setText(GpsState.avgCn0 > 0 ? f("%.1f dB-Hz (%s)", GpsState.avgCn0, cn0Label(GpsState.avgCn0)) : "-");
        tvProvider.setText(loc != null ? "GPS" : "-");
        tvFixAge.setText(GpsState.lastGpsRealtimeMs > 0
                ? f("%.1f detik", (now - GpsState.lastGpsRealtimeMs) / 1000f) : "-");

        // Posisi
        if (loc != null) {
            tvSpeed.setText(loc.hasSpeed() ? f("%.1f km/j", loc.getSpeed() * 3.6f) : "-");
            tvAlt.setText(loc.hasAltitude() ? f("%.0f m", loc.getAltitude()) : "-");
            tvBearing.setText(loc.hasBearing() ? f("%.0f° %s", loc.getBearing(), compass(loc.getBearing())) : "-");
            tvCoord.setText(f("%.6f, %.6f", loc.getLatitude(), loc.getLongitude()));
        } else {
            tvSpeed.setText("-");
            tvAlt.setText("-");
            tvBearing.setText("-");
            tvCoord.setText("-");
        }
        tvMaxSpeed.setText(f("%.1f km/j", GpsState.maxSpeedMs * 3.6f));

        Location net = GpsState.lastNetwork;
        tvNet.setText(net != null && net.hasAccuracy() ? f("±%.0f m", net.getAccuracy()) : "-");

        // Statistik
        long up = running && GpsState.startTimeMs > 0 ? (now - GpsState.startTimeMs) / 1000 : 0;
        tvUptime.setText(f("%02d:%02d:%02d", up / 3600, (up % 3600) / 60, up % 60));
        tvFixCount.setText(String.valueOf(GpsState.fixCount));
        if (GpsState.fixCount > 0) {
            tvAccStat.setText(f("%.1f / %.1f / %.1f m", GpsState.minAcc,
                    GpsState.sumAcc / GpsState.fixCount, GpsState.maxAcc));
            float pct = 100f * GpsState.jumpCount / GpsState.fixCount;
            tvJump.setText(f("%d kali (%.1f%%)", GpsState.jumpCount, pct));
        } else {
            tvAccStat.setText("-");
            tvJump.setText("-");
        }
        tvMaxJump.setText(GpsState.maxJumpM > 0 ? f("%.0f m", GpsState.maxJumpM) : "-");
        tvGap.setText(GpsState.gapCount + " kali");

        // Log kejadian
        List<String> ev = GpsState.events;
        if (ev.isEmpty()) {
            tvEvents.setText("Belum ada kejadian.");
        } else {
            StringBuilder sb = new StringBuilder();
            int from = Math.max(0, ev.size() - 10);
            for (int i = ev.size() - 1; i >= from; i--) {
                sb.append(ev.get(i)).append("\n");
            }
            tvEvents.setText(sb.toString().trim());
        }
    }

    private void setQuality(String text, int color) {
        tvQuality.setText(text);
        tvQuality.setTextColor(color);
        tvAccuracy.setTextColor(color == Color.GRAY ? Color.WHITE : color);
    }

    private String cn0Label(float cn) {
        if (cn >= 35f) return "kuat";
        if (cn >= 28f) return "sedang";
        return "lemah";
    }

    private String compass(float b) {
        String[] d = {"U", "TL", "T", "TG", "S", "BD", "B", "BL"};
        return d[(int) Math.round(b / 45.0) % 8];
    }

    private String constText() {
        int[] u = GpsState.usedByConst;
        int[] v = GpsState.visByConst;
        return "GPS " + u[GnssStatus.CONSTELLATION_GPS] + "/" + v[GnssStatus.CONSTELLATION_GPS]
                + "  GLO " + u[GnssStatus.CONSTELLATION_GLONASS] + "/" + v[GnssStatus.CONSTELLATION_GLONASS]
                + "\nBDS " + u[GnssStatus.CONSTELLATION_BEIDOU] + "/" + v[GnssStatus.CONSTELLATION_BEIDOU]
                + "  GAL " + u[GnssStatus.CONSTELLATION_GALILEO] + "/" + v[GnssStatus.CONSTELLATION_GALILEO];
    }

    // ---------------------------------------------------------------- Aksi

    private void forceAgps() {
        if (!hasFineLocation()) {
            Toast.makeText(this, "Izin lokasi presisi dibutuhkan!", Toast.LENGTH_LONG).show();
            requestBasicPermissions();
            return;
        }
        try {
            LocationManager lm = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
            boolean a = lm.sendExtraCommand(LocationManager.GPS_PROVIDER, "force_xtra_injection", null);
            boolean b = lm.sendExtraCommand(LocationManager.GPS_PROVIDER, "force_time_injection", null);
            if (a || b) {
                GpsState.addEvent("A-GPS: perintah update dikirim");
                Toast.makeText(this, "Update A-GPS dikirim. Pastikan data internet aktif, tunggu 1-2 menit.",
                        Toast.LENGTH_LONG).show();
            } else {
                Toast.makeText(this, "HP menolak perintah A-GPS. Coba nyalakan data internet dan Lokasi akurasi tinggi.",
                        Toast.LENGTH_LONG).show();
            }
        } catch (Exception e) {
            Toast.makeText(this, "A-GPS tidak didukung di HP ini.", Toast.LENGTH_LONG).show();
        }
    }

    private void shareReport() {
        StringBuilder sb = new StringBuilder();
        long now = SystemClock.elapsedRealtime();
        long up = GpsState.startTimeMs > 0 ? (now - GpsState.startTimeMs) / 1000 : 0;

        sb.append("LAPORAN KONDISI GPS - REZA ENGINE v10.0\n");
        sb.append("HP: ").append(Build.MANUFACTURER).append(" ").append(Build.MODEL)
                .append(" (Android ").append(Build.VERSION.RELEASE).append(")\n");
        sb.append(f("Durasi pemantauan: %02d:%02d:%02d\n", up / 3600, (up % 3600) / 60, up % 60));
        sb.append("Jumlah update GPS: ").append(GpsState.fixCount).append("\n");
        if (GpsState.fixCount > 0) {
            sb.append(f("Akurasi min/rata2/maks: %.1f / %.1f / %.1f m\n", GpsState.minAcc,
                    GpsState.sumAcc / GpsState.fixCount, GpsState.maxAcc));
        }
        sb.append(f("Sinyal satelit rata-rata: %.1f dB-Hz\n", GpsState.avgCn0));
        sb.append("Satelit terkunci/terlihat: ").append(GpsState.satUsed).append("/")
                .append(GpsState.satVisible).append("\n");
        sb.append("Lompatan titik terdeteksi: ").append(GpsState.jumpCount).append("\n");
        sb.append(f("Lompatan terjauh: %.0f m\n", GpsState.maxJumpM));
        sb.append("Sinyal terputus (>5 dtk): ").append(GpsState.gapCount).append("\n");
        sb.append("Titik mock location: ").append(GpsState.mockCount)
                .append(GpsState.mockCount == 0 ? " (lokasi asli dari chip GPS)" : " (PERINGATAN)")
                .append("\n\nLOG KEJADIAN:\n");

        List<String> ev = GpsState.events;
        if (ev.isEmpty()) {
            sb.append("(tidak ada kejadian)\n");
        } else {
            int from = Math.max(0, ev.size() - 40);
            for (int i = from; i < ev.size(); i++) {
                sb.append(ev.get(i)).append("\n");
            }
        }
        sb.append("\nData dibaca langsung dari sistem Android, tanpa modifikasi.");

        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(Intent.EXTRA_SUBJECT, "Laporan kondisi GPS driver");
        send.putExtra(Intent.EXTRA_TEXT, sb.toString());
        startActivity(Intent.createChooser(send, "Bagikan laporan"));
    }

    private boolean hasFineLocation() {
        return ContextCompat.checkSelfPermission(this,
                Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    private void requestBasicPermissions() {
        List<String> needed = new ArrayList<>();
        if (!hasFineLocation()) {
            needed.add(Manifest.permission.ACCESS_FINE_LOCATION);
            needed.add(Manifest.permission.ACCESS_COARSE_LOCATION);
        }
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this,
                Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            needed.add(Manifest.permission.POST_NOTIFICATIONS);
        }
        if (!needed.isEmpty()) {
            ActivityCompat.requestPermissions(this, needed.toArray(new String[0]), REQ_BASIC);
        } else {
            requestBackgroundPermission();
        }
    }

    private void requestBackgroundPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && hasFineLocation()
                && ContextCompat.checkSelfPermission(this,
                Manifest.permission.ACCESS_BACKGROUND_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.ACCESS_BACKGROUND_LOCATION}, REQ_BACKGROUND);
        }
    }

    private void startBooster() {
        if (!hasFineLocation()) {
            Toast.makeText(this, "Izin lokasi presisi dibutuhkan!", Toast.LENGTH_LONG).show();
            requestBasicPermissions();
            return;
        }
        GpsState.running = true;
        ContextCompat.startForegroundService(this, new Intent(this, GpsEngineService.class));
        Toast.makeText(this, "Booster Aktif!", Toast.LENGTH_SHORT).show();
        if (chkAuto.isChecked()) {
            launchMaxim();
        }
    }

    private void stopBooster() {
        GpsState.running = false;
        stopService(new Intent(this, GpsEngineService.class));
        Toast.makeText(this, "Booster Dimatikan.", Toast.LENGTH_SHORT).show();
    }

    private void launchMaxim() {
        Intent intent = getPackageManager().getLaunchIntentForPackage(MAXIM_PACKAGE);
        if (intent != null) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        } else {
            Toast.makeText(this, "Aplikasi Maxim Driver tidak ditemukan.", Toast.LENGTH_LONG).show();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_BASIC) {
            if (hasFineLocation()) {
                requestBackgroundPermission();
            } else {
                Toast.makeText(this, "Aplikasi membutuhkan izin lokasi presisi!",
                        Toast.LENGTH_LONG).show();
            }
        }
    }
}
