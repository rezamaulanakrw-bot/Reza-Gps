package com.reza.gpsbooster;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.location.GnssStatus;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.os.VibrationEffect;
import android.os.Vibrator;

import androidx.core.app.NotificationCompat;

public class GpsEngineService extends Service implements LocationListener {

    private static final String CHANNEL_ID = "RezaGpsChannel";
    private static final int NOTIF_ID = 99;
    private static final long WAKELOCK_TIMEOUT_MS = 10L * 60 * 60 * 1000; // 10 jam

    private LocationManager locationManager;
    private PowerManager.WakeLock wakeLock;
    private GnssStatus.Callback gnssCallback;
    private boolean started = false;

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (!started) {
            started = true;
            GpsState.reset();
            GpsState.running = true;
            GpsState.addEvent("Booster dimulai");
            startAsForeground();
            acquireWakeLock();
            initGpsEngine();
        }
        return START_STICKY;
    }

    private void startAsForeground() {
        createNotificationChannel();

        Intent open = new Intent(this, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int piFlags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            piFlags |= PendingIntent.FLAG_IMMUTABLE;
        }
        PendingIntent pi = PendingIntent.getActivity(this, 0, open, piFlags);

        Notification notification = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle("Reza Engine aktif")
                .setContentText("Menjaga GPS tetap aktif. Ketuk untuk melihat dasbor.")
                .setSmallIcon(android.R.drawable.ic_menu_compass)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setContentIntent(pi)
                .setOngoing(true)
                .build();

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID, notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION);
        } else {
            startForeground(NOTIF_ID, notification);
        }
    }

    private void acquireWakeLock() {
        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        if (pm != null) {
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "RezaGps::EngineWake");
            wakeLock.acquire(WAKELOCK_TIMEOUT_MS);
        }
    }

    private void initGpsEngine() {
        locationManager = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
        if (locationManager == null) return;

        GpsState.gpsEnabled = locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER);

        try {
            if (GpsState.gpsEnabled) {
                locationManager.requestLocationUpdates(
                        LocationManager.GPS_PROVIDER, 1000, 0, this, Looper.getMainLooper());
            }
            if (locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                locationManager.requestLocationUpdates(
                        LocationManager.NETWORK_PROVIDER, 1000, 0, this, Looper.getMainLooper());
            }

            gnssCallback = new GnssStatus.Callback() {
                @Override
                public void onSatelliteStatusChanged(GnssStatus status) {
                    int total = status.getSatelliteCount();
                    int used = 0;
                    int cnCount = 0;
                    float cnSum = 0f;
                    int[] usedC = new int[8];
                    int[] visC = new int[8];

                    for (int i = 0; i < total; i++) {
                        int type = status.getConstellationType(i);
                        if (type < 0 || type > 7) type = 0;
                        visC[type]++;
                        if (status.usedInFix(i)) {
                            used++;
                            usedC[type]++;
                            float cn = status.getCn0DbHz(i);
                            if (cn > 0f) {
                                cnSum += cn;
                                cnCount++;
                            }
                        }
                    }
                    GpsState.satVisible = total;
                    GpsState.satUsed = used;
                    GpsState.avgCn0 = cnCount > 0 ? cnSum / cnCount : 0f;
                    GpsState.usedByConst = usedC;
                    GpsState.visByConst = visC;
                }
            };
            locationManager.registerGnssStatusCallback(gnssCallback, new Handler(Looper.getMainLooper()));
        } catch (SecurityException | IllegalArgumentException e) {
            e.printStackTrace();
        }
    }

    @Override
    public void onLocationChanged(Location loc) {
        if (loc == null) return;

        if (LocationManager.GPS_PROVIDER.equals(loc.getProvider())) {
            handleGps(loc);
        } else {
            GpsState.lastNetwork = loc;
        }
    }

    private boolean isMock(Location loc) {
        if (Build.VERSION.SDK_INT >= 31) {
            return loc.isMock();
        }
        return loc.isFromMockProvider();
    }

    private void alertDriver() {
        boolean on = getSharedPreferences("reza_prefs", MODE_PRIVATE).getBoolean("alert", true);
        if (!on) return;
        try {
            Vibrator v = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
            if (v != null) {
                v.vibrate(VibrationEffect.createOneShot(300, VibrationEffect.DEFAULT_AMPLITUDE));
            }
        } catch (Exception ignored) {
        }
    }

    private void handleGps(Location loc) {
        Location prev = GpsState.last;
        float acc = loc.hasAccuracy() ? loc.getAccuracy() : 0f;

        GpsState.fixCount++;
        GpsState.sumAcc += acc;
        if (GpsState.minAcc < 0f || acc < GpsState.minAcc) GpsState.minAcc = acc;
        if (acc > GpsState.maxAcc) GpsState.maxAcc = acc;
        if (loc.hasSpeed() && loc.getSpeed() > GpsState.maxSpeedMs) {
            GpsState.maxSpeedMs = loc.getSpeed();
        }

        if (isMock(loc)) {
            GpsState.mockCount++;
            if (GpsState.mockCount == 1) {
                GpsState.addEvent("PERINGATAN: titik dari mock location terdeteksi");
            }
        }

        if (prev != null) {
            float dt = (loc.getElapsedRealtimeNanos() - prev.getElapsedRealtimeNanos()) / 1e9f;
            if (dt > 5f) {
                GpsState.gapCount++;
                GpsState.addEvent(String.format(Locale_US(), "PUTUS sinyal %.0f detik", dt));
                alertDriver();
            } else if (dt > 0f) {
                float dist = prev.distanceTo(loc);
                float vmax = Math.max(prev.hasSpeed() ? prev.getSpeed() : 0f,
                        loc.hasSpeed() ? loc.getSpeed() : 0f);
                float allowed = vmax * dt + acc + (prev.hasAccuracy() ? prev.getAccuracy() : 0f) + 10f;
                GpsState.lastJumpM = dist;
                if (dist > allowed) {
                    GpsState.jumpCount++;
                    if (dist > GpsState.maxJumpM) GpsState.maxJumpM = dist;
                    GpsState.addEvent(String.format(Locale_US(),
                            "LOMPAT %.0f m dalam %.1f dtk (akurasi %.0f m, sat %d)",
                            dist, dt, acc, GpsState.satUsed));
                    alertDriver();
                }
            }
        }

        GpsState.last = loc;
        GpsState.lastGpsRealtimeMs = SystemClock.elapsedRealtime();
    }

    private static java.util.Locale Locale_US() {
        return java.util.Locale.US;
    }

    @Override
    public void onStatusChanged(String provider, int status, Bundle extras) {}

    @Override
    public void onProviderEnabled(String provider) {
        if (LocationManager.GPS_PROVIDER.equals(provider)) {
            GpsState.gpsEnabled = true;
            GpsState.addEvent("GPS dinyalakan");
            try {
                locationManager.requestLocationUpdates(
                        LocationManager.GPS_PROVIDER, 1000, 0, this, Looper.getMainLooper());
            } catch (SecurityException | IllegalArgumentException e) {
                e.printStackTrace();
            }
        }
    }

    @Override
    public void onProviderDisabled(String provider) {
        if (LocationManager.GPS_PROVIDER.equals(provider)) {
            GpsState.gpsEnabled = false;
            GpsState.addEvent("GPS dimatikan");
            alertDriver();
        }
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        GpsState.running = false;
        GpsState.addEvent("Booster dihentikan");
        if (locationManager != null) {
            locationManager.removeUpdates(this);
            if (gnssCallback != null) {
                locationManager.unregisterGnssStatusCallback(gnssCallback);
            }
        }
        if (wakeLock != null && wakeLock.isHeld()) {
            wakeLock.release();
        }
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, "Reza Gps Engine", NotificationManager.IMPORTANCE_LOW);
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }
    }
}
