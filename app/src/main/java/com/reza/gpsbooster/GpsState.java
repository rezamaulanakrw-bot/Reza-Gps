package com.reza.gpsbooster;

import android.location.Location;

public final class GpsState {

    private GpsState() {}

    public static boolean running = false;
    public static boolean gpsEnabled = true;

    public static Location last = null;
    public static Location lastNetwork = null;
    public static long lastGpsRealtimeMs = 0;
    public static long startTimeMs = 0;

    public static int satUsed = 0;
    public static int satVisible = 0;
    public static float avgCn0 = 0f;
    public static int[] usedByConst = new int[8];
    public static int[] visByConst = new int[8];

    public static int fixCount = 0;
    public static int jumpCount = 0;
    public static int gapCount = 0;
    public static float maxJumpM = 0f;
    public static float lastJumpM = 0f;
    public static float minAcc = -1f;
    public static float maxAcc = 0f;
    public static float sumAcc = 0f;
    public static float maxSpeedMs = 0f;

    public static void reset() {
        last = null;
        lastNetwork = null;
        lastGpsRealtimeMs = 0;
        startTimeMs = android.os.SystemClock.elapsedRealtime();
        satUsed = 0;
        satVisible = 0;
        avgCn0 = 0f;
        usedByConst = new int[8];
        visByConst = new int[8];
        fixCount = 0;
        jumpCount = 0;
        gapCount = 0;
        maxJumpM = 0f;
        lastJumpM = 0f;
        minAcc = -1f;
        maxAcc = 0f;
        sumAcc = 0f;
        maxSpeedMs = 0f;
    }
}
