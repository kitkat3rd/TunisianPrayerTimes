package com.tunisianprayertimes.mosquefixture;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.location.Location;
import android.location.LocationManager;
import android.location.provider.ProviderProperties;
import android.os.SystemClock;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.tasks.Tasks;
import java.util.concurrent.TimeUnit;

/**
 * Separate UID so the fused route survives death or replacement of the application under test.
 * With the boolean extra "platform", "on" and "fix" also fake the phone's own gps and network providers,
 * for apps that read them besides the fused location; "off" always removes those test providers.
 */
public final class RouteReceiver extends BroadcastReceiver {
    private static final String[] PLATFORM = { LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER };

    @Override public void onReceive(Context context, Intent intent) {
        PendingResult result = goAsync();
        new Thread(() -> {
            try {
                FusedLocationProviderClient fused = LocationServices.getFusedLocationProviderClient(context);
                LocationManager manager = context.getSystemService(LocationManager.class);
                boolean platform = intent.getBooleanExtra("platform", false);
                String action = intent.getAction();
                if ("fix".equals(action)) {
                    double latitude = Double.parseDouble(intent.getStringExtra("lat"));
                    double longitude = Double.parseDouble(intent.getStringExtra("lon"));
                    float radius = intent.getFloatExtra("radius", 5f);
                    Tasks.await(fused.setMockLocation(fix("fused", latitude, longitude, radius)), 6, TimeUnit.SECONDS);
                    if (platform) {
                        for (String provider : PLATFORM) manager.setTestProviderLocation(provider, fix(provider, latitude, longitude, radius));
                    }
                } else if ("on".equals(action)) {
                    Tasks.await(fused.setMockMode(true), 6, TimeUnit.SECONDS);
                    if (platform) {
                        for (String provider : PLATFORM) {
                            manager.addTestProvider(provider, new ProviderProperties.Builder()
                                .setHasSatelliteRequirement(LocationManager.GPS_PROVIDER.equals(provider))
                                .setPowerUsage(ProviderProperties.POWER_USAGE_LOW)
                                .setAccuracy(ProviderProperties.ACCURACY_FINE)
                                .build());
                            manager.setTestProviderEnabled(provider, true);
                        }
                    }
                } else if ("off".equals(action)) {
                    Tasks.await(fused.setMockMode(false), 6, TimeUnit.SECONDS);
                    for (String provider : PLATFORM) {
                        try {
                            manager.removeTestProvider(provider);
                        } catch (IllegalArgumentException notATestProvider) {
                            // Never added: nothing to remove.
                        }
                    }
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

    private static Location fix(String provider, double latitude, double longitude, float radius) {
        Location fix = new Location(provider);
        fix.setLatitude(latitude);
        fix.setLongitude(longitude);
        fix.setAccuracy(radius);
        fix.setTime(System.currentTimeMillis());
        fix.setElapsedRealtimeNanos(SystemClock.elapsedRealtimeNanos());
        return fix;
    }
}
