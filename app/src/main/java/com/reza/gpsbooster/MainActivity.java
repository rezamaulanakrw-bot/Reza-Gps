package com.reza.gpsbooster;

import android.Manifest;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.location.GnssStatus;
import android.location.Location;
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

    private final Handler handler = new Handler(Looper.getMainLooper());

    private Button btnAction;
    private CheckBox chkAuto;

    private TextView tvQuality, tvAccuracy;
    private TextView tvSat, tvConst, tvCn0, tvProvider, tvFixAge;
    private TextView tvSpeed, tvMaxSpeed, tvAlt, tvBearing, tvCoord, tvNet;
    private TextView tvUptime, tvFixCount, tvAccStat, tvJump, tvMaxJump, tvGap;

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

        chkAuto = new CheckBox(this);
        chkAuto.setText("Buka Maxim otomatis saat mulai");
        chkAuto.setTextColor(Color.WHITE);
        SharedPreferences sp = getSharedPreferences(PREFS, MODE_PRIVATE);
        chkAuto.setChecked(sp.getBoolean(KEY_AUTO, true));
        chkAuto.setOnCheckedChangeListener((b, checked) ->
                getSharedPreferences(PREFS, MODE_PRIVATE).edit().putBoolean(KEY_AUTO, checked).apply());
        root.addView(chkAuto);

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

        TextView note = new TextView(this);
        note.setText("Akurasi = perkiraan radius kesalahan (±meter) yang dilaporkan Android. "
                + "Lompatan = perpindahan titik yang tidak masuk akal dibanding kecepatan.");
        note.setTextColor(Color.GRAY);
        note.setTextSize(12);
        note.setPadding(dp(4), dp(8), dp(4), dp(4));
        root.addView(note);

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
