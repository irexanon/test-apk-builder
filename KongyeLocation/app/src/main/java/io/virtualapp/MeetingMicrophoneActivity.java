package io.virtualapp;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.widget.Toast;

/** The system request belongs to the host and leaves the meeting mute state alone. */
public final class MeetingMicrophoneActivity extends Activity {
    private static final int REQUEST = 1;
    private boolean requesting;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            finish();
            return;
        }
        requesting = state != null && state.getBoolean("requesting");
        if (requesting) return;
        new AlertDialog.Builder(this)
                .setTitle("Meeting Microphone Permission")
                .setMessage("Microphone permission is required to speak in meetings. You can unmute manually or skip to listen only.")
                .setNegativeButton("Not Now", (dialog, which) -> finish())
                .setOnCancelListener(dialog -> finish())
                .setPositiveButton("Request Permission", (dialog, which) -> {
                    requesting = true;
                    requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQUEST);
                }).show();
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putBoolean("requesting", requesting);
    }

    @Override public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(code, permissions, results);
        if (code != REQUEST) return;
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, "Microphone not granted. Long-press the app card for Camera & Meeting Permissions.",
                    Toast.LENGTH_LONG).show();
        }
        finish();
    }
}
