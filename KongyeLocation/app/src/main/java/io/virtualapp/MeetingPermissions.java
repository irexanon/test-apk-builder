package io.virtualapp;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.net.Uri;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import io.virtualapp.ui.KSheet;
import io.virtualapp.ui.UiKit;

/** Check the host's grants. Only a tap on an individual row may ask for access. */
final class MeetingPermissions {
    static final String WECOM = "com.tencent.wework";
    static final int REQUEST_CODE = 108;
    private static final String SEEN = "wecom_meeting_permissions_seen";
    private static final String ASKED = "wecom_meeting_asked_";

    private final Activity host;
    private KSheet sheet;
    private LinearLayout rows;

    MeetingPermissions(Activity host) {
        this.host = host;
    }

    private SharedPreferences prefs() {
        return host.getSharedPreferences(UiKit.UI_PREFS, Context.MODE_PRIVATE);
    }

    private boolean granted(String permission) {
        return host.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED;
    }

    boolean offerOnce(Runnable launch) {
        if (sheet != null) return true;
        if (prefs().getBoolean(SEEN, false)) return false;
        if (granted(Manifest.permission.RECORD_AUDIO) && granted(Manifest.permission.CAMERA)
                && Settings.canDrawOverlays(host)) return false;
        show(launch);
        return true;
    }

    void show(Runnable launch) {
        if (sheet != null || host.isFinishing() || host.isDestroyed()) return;
        prefs().edit().putBoolean(SEEN, true).apply();
        sheet = new KSheet(host, "Meeting & Camera Permissions",
                "Grant permissions as needed for \"" + host.getApplicationInfo().loadLabel(host.getPackageManager())
                        + "\" permission. Mic/camera won't auto-enable. You can skip and check later.");
        rows = new LinearLayout(host);
        rows.setOrientation(LinearLayout.VERTICAL);
        sheet.getBody().addView(rows, new LinearLayout.LayoutParams(-1, -2));
        refresh();
        sheet.addPrimaryButton(launch == null ? "Done" : "Continue Launching", launch);
        sheet.setOnDismissListener(() -> {
            sheet = null;
            rows = null;
        });
        sheet.show();
    }

    void refresh() {
        if (rows == null || host.isFinishing() || host.isDestroyed()) return;
        rows.removeAllViews();
        addRuntime("Microphone", "Unmute to speak", Manifest.permission.RECORD_AUDIO);
        addRuntime("Camera", "Face ID, photos, QR scan & video", Manifest.permission.CAMERA);
        addRow("Overlay", "Select \"Kongye Space\" in the list", Settings.canDrawOverlays(host), true,
                this::openOverlaySettings);
        if (MeetingWindow.supported(host)) {
            boolean enabled = MeetingWindow.enabled(host);
            addRow("Picture-in-Picture", "Keep meeting visible when minimized", enabled,
                    enabled ? "Enabled · Disable" : "Optional · Enable", () -> {
                        if (!MeetingWindow.setEnabled(host, !enabled)) {
                            Toast.makeText(host, "Failed to save PiP setting", Toast.LENGTH_SHORT).show();
                        }
                        refresh();
                    });
        }
    }

    private void addRuntime(String title, String purpose, String permission) {
        boolean allowed = granted(permission);
        boolean settings = allowed || (prefs().getBoolean(ASKED + permission, false)
                && !host.shouldShowRequestPermissionRationale(permission));
        addRow(title, purpose, allowed, settings, () -> {
            if (settings) {
                openSettings(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                return;
            }
            prefs().edit().putBoolean(ASKED + permission, true).apply();
            host.requestPermissions(new String[]{permission}, REQUEST_CODE);
        });
    }

    private void openOverlaySettings() {
        openSettings(Settings.ACTION_MANAGE_OVERLAY_PERMISSION);
    }

    private void openSettings(String action) {
        try {
            host.startActivity(new Intent(action, Uri.fromParts("package", host.getPackageName(), null)));
        } catch (RuntimeException unavailable) {
            Toast.makeText(host, "Manage permissions in system settings", Toast.LENGTH_LONG).show();
        }
    }

    // KSheet.addOption dismisses the sheet on every tap. Keep these rows visible across prompts.
    private void addRow(String title, String purpose, boolean allowed, boolean settings, Runnable click) {
        addRow(title, purpose, allowed, allowed ? "Allowed" : settings ? "Denied · Settings" : "Denied · Request", click);
    }

    private void addRow(String title, String purpose, boolean allowed, String status, Runnable click) {
        LinearLayout row = new LinearLayout(host);
        row.setGravity(Gravity.CENTER_VERTICAL);
        int pad = UiKit.dp(host, 14);
        row.setPadding(pad, pad, pad, pad);
        row.setBackground(UiKit.squircleBorder(UiKit.CARD_GRAY, UiKit.LINE, 1f, UiKit.dp(host, 16)));
        LinearLayout labels = new LinearLayout(host);
        labels.setOrientation(LinearLayout.VERTICAL);
        labels.addView(text(title, 15, UiKit.INK, true));
        labels.addView(text(purpose, 12, UiKit.TEXT_2, false));
        row.addView(labels, new LinearLayout.LayoutParams(0, -2, 1f));
        row.addView(text(status, 13, allowed ? UiKit.TEXT_2 : UiKit.ROSE_DARK, true));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        if (rows.getChildCount() > 0) lp.topMargin = UiKit.dp(host, 8);
        rows.addView(row, lp);
        UiKit.bindPressScale(row, 0.97f, click, null);
    }

    private TextView text(String label, int size, int color, boolean bold) {
        TextView view = new TextView(host);
        view.setText(label);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(null, Typeface.BOLD);
        return view;
    }

    void dismiss() {
        if (sheet != null) sheet.dismiss();
    }
}
