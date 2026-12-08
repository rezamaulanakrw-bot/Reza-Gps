package com.reza.gpsbooster;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends AppCompatActivity {

    private static final int REQ_BASIC = 100;
    private static final int REQ_BACKGROUND = 101;
    private static final String MAXIM_PACKAGE = "com.taxsee.driver";

    private boolean isRunning = false;
    private Button btnAction;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setGravity(Gravity.CENTER);
        layout.setBackgroundColor(Color.parseColor("#121212"));

        TextView tvTitle = new TextView(this);
        tvTitle.setText("REZA ENGINE v1.0");
        tvTitle.setTextSize(24);
        tvTitle.setTextColor(Color.YELLOW);
        tvTitle.setPadding(0, 0, 0, 50);
        layout.addView(tvTitle);

        btnAction = new Button(this);
        btnAction.setText("MULAI PENGUNCIAN");
        btnAction.setBackgroundColor(Color.DKGRAY);
        btnAction.setTextColor(Color.WHITE);
        btnAction.setTextSize(18);
        layout.addView(btnAction);

        setContentView(layout);

        requestBasicPermissions();

        btnAction.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!isRunning) {
                    startBooster();
                } else {
                    stopBooster();
                }
            }
        });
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
            ActivityCompat.requestPermissions(this,
                    needed.toArray(new String[0]), REQ_BASIC);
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

        Intent serviceIntent = new Intent(this, GpsEngineService.class);
        ContextCompat.startForegroundService(this, serviceIntent);

        btnAction.setText("STOP BOOSTER");
        btnAction.setBackgroundColor(Color.RED);
        isRunning = true;
        Toast.makeText(this, "Booster Aktif!", Toast.LENGTH_SHORT).show();

        launchMaxim();
    }

    private void stopBooster() {
        stopService(new Intent(this, GpsEngineService.class));
        btnAction.setText("MULAI PENGUNCIAN");
        btnAction.setBackgroundColor(Color.DKGRAY);
        isRunning = false;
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
