package io.virtualapp.ui;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;

/** Always reads current platform grants; only the first-request completion flag is persisted. */
public final class MediaPermissions {
    private MediaPermissions() { }

    public static String[] requestedPermissions() {
        if (Build.VERSION.SDK_INT >= 34) return new String[]{Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED};
        if (Build.VERSION.SDK_INT >= 33) return new String[]{Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO};
        return new String[]{Manifest.permission.READ_EXTERNAL_STORAGE};
    }
    private static boolean granted(Context context, String name) {
        return context.checkSelfPermission(name) == PackageManager.PERMISSION_GRANTED;
    }
    public static boolean hasAnyAccess(Context context) {
        if (Build.VERSION.SDK_INT >= 33) return granted(context, Manifest.permission.READ_MEDIA_IMAGES)
                || granted(context, Manifest.permission.READ_MEDIA_VIDEO)
                || (Build.VERSION.SDK_INT >= 34 && granted(context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED));
        return granted(context, Manifest.permission.READ_EXTERNAL_STORAGE);
    }
    public static String description(Context context) {
        if (Build.VERSION.SDK_INT < 33) return hasAnyAccess(context) ? "Allowed" : "Denied";
        boolean photos = granted(context, Manifest.permission.READ_MEDIA_IMAGES);
        boolean videos = granted(context, Manifest.permission.READ_MEDIA_VIDEO);
        if (photos && videos) return "All Photos & Videos";
        if (photos) return "All Photos";
        if (videos) return "All Videos";
        return hasAnyAccess(context) ? "Selected photos & videos only" : "Denied";
    }
    public static void request(Activity activity, int requestCode) {
        activity.requestPermissions(requestedPermissions(), requestCode);
    }
}
