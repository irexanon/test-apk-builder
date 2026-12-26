package io.virtualapp.location;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.widget.CheckBox;
import android.widget.TextView;
import android.widget.Toast;

import com.lody.virtual.client.core.VirtualCore;
import com.lody.virtual.client.ipc.VirtualLocationManager;
import com.lody.virtual.helper.utils.LocationDiagnosticLog;

import org.json.JSONObject;
import java.util.concurrent.Executor;

import io.virtualapp.ui.KIconView;
import io.virtualapp.ui.KSheet;
import io.virtualapp.ui.UiKit;

/** Foreground-only system location check. Never sends a position or invokes attendance. */
public final class ClassroomLocationCheck implements LocationListener {
    private final Activity owner;
    private final int user;
    private final Executor worker;
    private final Runnable open;
    private final LocationManager manager;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private KSheet sheet;
    private TextView status;
    private ClassroomFix fix;
    private boolean checking;
    private volatile boolean cancelled;
    private static final String PACKAGE = XiqueLocationDiagnostics.PACKAGE;

    public ClassroomLocationCheck(Activity owner, int user, Executor worker, Runnable open) {
        this.owner = owner;
        this.user = user;
        this.worker = worker;
        this.open = open;
        this.manager = owner.getSystemService(LocationManager.class);
    }

    private boolean fine() {
        return owner.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    private boolean enabled() {
        if (manager == null) return false;
        if (Build.VERSION.SDK_INT >= 28) return manager.isLocationEnabled();
        return manager.isProviderEnabled(LocationManager.GPS_PROVIDER)
                || manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER);
    }

    public void start() {
        if (cancelled || owner.isFinishing() || owner.isDestroyed()) return;
        if (!fine() || !enabled()) {
            boolean permission = !fine();
            sheet = new KSheet(owner, "Location Check", permission
                    ? "Allow Precise Location for Kongye Space in system settings."
                    : "Turn on Location Services and try again.");
            sheet.addOption(KIconView.Type.SETTINGS, "Open System Settings", null, false, () ->
                    owner.startActivity(permission
                            ? new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + owner.getPackageName()))
                            : new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)));
            sheet.show();
            return;
        }
        fix = new ClassroomFix(SystemClock.elapsedRealtimeNanos());
        checking = true;
        KSheet progress = new KSheet(owner, "Location Check", "Fetching GPS fix (up to 15s). Canceling keeps current settings.");
        sheet = progress;
        progress.addOption(KIconView.Type.CLOSE, "Cancel Check", null, false, this::stop);
        progress.setOnDismissListener(() -> { if (sheet == progress) stop(); });
        progress.show();
        boolean requested = false;
        for (String provider : new String[]{"fused", LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER}) {
            try {
                if (!manager.isProviderEnabled(provider)) continue;
                manager.requestLocationUpdates(provider, 1000L, 0f, this, Looper.getMainLooper());
                requested = true;
            } catch (IllegalArgumentException | SecurityException ignored) { }
        }
        if (requested) handler.postDelayed(this::finishCheck, 15000);
        else finishCheck();
    }

    @Override public void onLocationChanged(Location location) {
        if (!checking || !location.hasAccuracy()) return;
        if (fix.accept(location.getElapsedRealtimeNanos(), SystemClock.elapsedRealtimeNanos(),
                location.getAccuracy(), location.isFromMockProvider())) {
            // Let the other providers report too. The 15-second deadline still applies.
            if (status == null) {
                status = new TextView(owner);
                status.setTextColor(UiKit.INK);
                status.setTextSize(15);
                sheet.getBody().addView(status, 0);
                handler.postDelayed(this::finishCheck, 2500);
            }
            status.setText("Estimated accuracy ~" + fix.metres() + " m, verifying…");
        }
    }

    private void stop() {
        checking = false;
        status = null;
        handler.removeCallbacksAndMessages(null);
        if (manager != null) try { manager.removeUpdates(this); } catch (SecurityException ignored) { }
    }

    public void cancel() {
        cancelled = true;
        stop();
        if (sheet != null) sheet.dismiss();
    }

    private void finishCheck() {
        if (!checking) return;
        stop();
        sheet.dismiss();
        if (cancelled || owner.isFinishing() || owner.isDestroyed()) return;
        if (!fix.fresh(SystemClock.elapsedRealtimeNanos())) {
            sheet = new KSheet(owner, "No new location fix yet", "No fresh fix acquired. Enable precise location and try again.");
            sheet.addOption(KIconView.Type.REFRESH, "Recheck", null, false, this::start);
            sheet.show();
            return;
        }
        sheet = new KSheet(owner, "Device GPS accuracy ~" + fix.metres() + " m",
                "Estimated GPS error. Continuing switches to real location and reopens the app while preserving data.");
        CheckBox record = new CheckBox(owner);
        record.setTextColor(UiKit.INK);
        record.setTextSize(13);
        boolean enabled = LocationDiagnosticLog.isEnabled();
        record.setChecked(enabled);
        record.setEnabled(!enabled);
        record.setText(enabled ? "Local diagnostics enabled"
                : "Start 24h local diagnostics");
        sheet.getBody().addView(record);
        sheet.addOption(KIconView.Type.REFRESH, "Recheck", null, false, this::start);
        sheet.addPrimaryButton("Use Real Location & Reopen", () -> apply(!enabled && record.isChecked()));
        sheet.show();
    }

    private void apply(boolean record) {
        if (cancelled) return;
        if (!fine() || !enabled() || !fix.fresh(SystemClock.elapsedRealtimeNanos())) {
            Toast.makeText(owner, "Location expired or permission changed; please confirm again", Toast.LENGTH_SHORT).show();
            start();
            return;
        }
        worker.execute(() -> {
            try {
                if (cancelled) return;
                if (record) LocationDiagnosticLog.setEnabled(true);
                AppLocationStore.setAppRealLocation(owner, PACKAGE, user);
                if (VirtualLocationManager.get().getMode(user, PACKAGE) != VirtualLocationManager.MODE_CLOSE) {
                    throw new IllegalStateException("Real location not confirmed");
                }
                if (LocationDiagnosticLog.isEnabled()) {
                    JSONObject row = new JSONObject();
                    row.put("event", "classroom_real_location");
                    row.put("user", user);
                    row.put("accuracyMetres", fix.metres());
                    row.put("ageMillis", fix.ageMs(SystemClock.elapsedRealtimeNanos()));
                    LocationDiagnosticLog.record(row);
                }
                if (VirtualCore.get().isAppRunning(PACKAGE, user)) VirtualCore.get().killApp(PACKAGE, user);
                owner.runOnUiThread(() -> { if (!cancelled && !owner.isDestroyed() && !owner.isFinishing()) open.run(); });
            } catch (Exception failure) {
                owner.runOnUiThread(() -> {
                    if (!cancelled) Toast.makeText(owner, "Could not verify real location; check settings", Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    @Override public void onStatusChanged(String provider, int status, Bundle extras) {}
    @Override public void onProviderEnabled(String provider) {}
    @Override public void onProviderDisabled(String provider) {}
}
