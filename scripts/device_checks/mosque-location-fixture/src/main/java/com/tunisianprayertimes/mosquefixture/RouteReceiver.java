package com.tunisianprayertimes.mosquefixture;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.location.Location;
import android.os.SystemClock;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.tasks.Tasks;
import java.util.concurrent.TimeUnit;

/** Separate UID so the fused route survives death or replacement of the application under test. */
public final class RouteReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        PendingResult result = goAsync();
        new Thread(() -> {
            try {
                FusedLocationProviderClient fused = LocationServices.getFusedLocationProviderClient(context);
                String action = intent.getAction();
                if ("fix".equals(action)) {
                    Location fix = new Location("fused");
                    fix.setLatitude(Double.parseDouble(intent.getStringExtra("lat")));
                    fix.setLongitude(Double.parseDouble(intent.getStringExtra("lon")));
                    fix.setAccuracy(intent.getFloatExtra("radius", 5f));
                    fix.setTime(System.currentTimeMillis());
                    fix.setElapsedRealtimeNanos(SystemClock.elapsedRealtimeNanos());
                    Tasks.await(fused.setMockLocation(fix), 6, TimeUnit.SECONDS);
                } else if ("on".equals(action) || "off".equals(action)) {
                    Tasks.await(fused.setMockMode("on".equals(action)), 6, TimeUnit.SECONDS);
                } else throw new IllegalArgumentException("Expected on, fix or off");
                result.setResultCode(1);
            } catch (Exception e) {
                result.setResultCode(-1);
                result.setResultData(e.toString());
            } finally {
                result.finish();
            }
        }, "mosque-route-fix").start();
    }
}
