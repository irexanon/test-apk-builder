package io.virtualapp.settings;

import android.Manifest;
import android.app.Activity;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.lody.virtual.client.core.VirtualCore;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import io.virtualapp.BuildConfig;
import io.virtualapp.backup.BackupManager;
import io.virtualapp.location.AppLocationStore;
import io.virtualapp.location.LocationPickerActivity;
import io.virtualapp.ui.KIconView;
import io.virtualapp.ui.KSheet;
import io.virtualapp.ui.UiKit;
import io.virtualapp.ui.UsageGuideSheet;
import io.virtualapp.update.AppUpdateManager;
import io.virtualapp.update.UpdateDialogHelper;
import io.virtualapp.update.UpdateHistoryActivity;

/**
 * Clean Unified Horizontal-Card Settings Screen (v0.9.0):
 * - Day / Night / System Appearance Mode (with dynamic Option D Dark #151827 / Pure White #FFFFFF launcher icon)
 * - Local SAF File Backup & Restore + WebDAV Cloud Backup & Restore
 * - Default Virtual Location, Saved Places, Notification Red Dots, Keep-Alive, Cleanup & Concise Guide
 */
public final class KongyeSettingsActivity extends Activity {

    private static final int REQ_PICK_GLOBAL_LOC = 301;
    private static final int REQ_LOCAL_BACKUP_EXPORT = 302;
    private static final int REQ_LOCAL_BACKUP_IMPORT = 303;
    private static final int REQ_LOCAL_BACKUP_DELETE = 304;
    private static final int REQ_LOCATION_DIAGNOSTIC_EXPORT = 305;
    private static final int REQ_MEDIA_PERMISSION = 306;
    private static final int REQ_BATTERY_WHITELIST = 307;

    private final ExecutorService bgWorker = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Runnable batteryRecheck = this::refreshBatteryStatus;

    private TextView defaultLocValueView;
    private TextView favCountValueView;
    private TextView localBackupValueView;
    private TextView webdavValueView;
    private TextView notifyValueView;
    private TextView batteryValueView;
    private TextView updateValueView;
    private TextView mediaPermissionValueView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        UiKit.syncTheme(this);
        UiKit.applySystemBars(this, false);
        final boolean dark = UiKit.isDark();

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(UiKit.BG);

        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            root.setOnApplyWindowInsetsListener((v, insets) -> {
                android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars());
                v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
                return insets;
            });
        }

        // 1. Minimalist Top Navigation Bar
        FrameLayout navBar = new FrameLayout(this);
        navBar.setPadding(dp(20), dp(10), dp(20), dp(8));
        root.addView(navBar, new LinearLayout.LayoutParams(-1, dp(54)));

        FrameLayout backBtn = new FrameLayout(this);
        backBtn.setContentDescription("Back");
        backBtn.setBackground(UiKit.squircleBorder(UiKit.CARD_GRAY, UiKit.LINE, 1f, dp(13)));
        KIconView backIco = new KIconView(this, KIconView.Type.BACK, UiKit.INK);
        backBtn.addView(backIco, new FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER));
        UiKit.bindPressScale(backBtn, 0.92f, this::finish, null);
        navBar.addView(backBtn, new FrameLayout.LayoutParams(dp(36), dp(36), Gravity.START | Gravity.CENTER_VERTICAL));

        TextView navTitle = new TextView(this);
        navTitle.setText("Settings");
        navTitle.setTextSize(17.5f);
        navTitle.setTypeface(null, Typeface.BOLD);
        navTitle.setLetterSpacing(0.04f);
        navTitle.setTextColor(UiKit.INK);
        navBar.addView(navTitle, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));

        // 2. Scrollable Minimalist Grouped Settings
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(18), dp(6), dp(18), dp(32));
        scroll.addView(body, new ViewGroup.LayoutParams(-1, -2));

        // Section 0: Inline 3-Segment Appearance Switcher (Zero extra click!)
        addSectionHeader(body, "Appearance", false);
        body.addView(buildThemeSegmentedControl(dark), new LinearLayout.LayoutParams(-1, -2));

        TextView themeHint = new TextView(this);
        themeHint.setText("Theme applies immediately and updates launcher icon");
        themeHint.setTextSize(11.5f);
        themeHint.setTextColor(UiKit.TEXT_3);
        LinearLayout.LayoutParams thLp = new LinearLayout.LayoutParams(-1, -2);
        thLp.topMargin = dp(7);
        thLp.leftMargin = dp(6);
        body.addView(themeHint, thLp);

        // Section 1: 定位与收藏
        addSectionHeader(body, "Location & Favorites", true);
        LinearLayout locGroup = createGroupContainer(dark);
        defaultLocValueView = addGroupRow(locGroup, KIconView.Type.PORTAL, "Default Virtual Location",
                "Not Set", true, this::openGlobalLocationPicker);
        favCountValueView = addGroupRow(locGroup, KIconView.Type.HEART, "Favorite Places",
                "0", false, this::showFavoritesSheet);
        body.addView(locGroup, new LinearLayout.LayoutParams(-1, -2));

        // Section 2: 备份与同步
        addSectionHeader(body, "Backup & Sync", true);
        LinearLayout backupGroup = createGroupContainer(dark);
        localBackupValueView = addGroupRow(backupGroup, KIconView.Type.FOLDER, "Local Backup",
                "Export / Restore", true, this::showLocalBackupSheet);
        webdavValueView = addGroupRow(backupGroup, KIconView.Type.CLOUD, "WebDAV Cloud Backup",
                "Not Configured", false, this::showWebDavSheet);
        body.addView(backupGroup, new LinearLayout.LayoutParams(-1, -2));

        // Section 3: 通知与运行
        addSectionHeader(body, "Notifications & Runtime", true);
        LinearLayout runtimeGroup = createGroupContainer(dark);
        mediaPermissionValueView = addGroupRow(runtimeGroup, KIconView.Type.FOLDER, "Photos & Videos",
                "Checking", true, this::showMediaPermissions);
        notifyValueView = addGroupRow(runtimeGroup, KIconView.Type.BELL, "Notifications & Badges",
                "New messages only", true, this::openNotificationSettings);
        batteryValueView = addGroupRow(runtimeGroup, KIconView.Type.SHIELD, "Keep Alive in Background",
                "Checking", true, this::requestBatteryWhitelist);
        addGroupRow(runtimeGroup, KIconView.Type.REFRESH, "Stop Background Apps",
                "Free RAM", true, () -> {
                    if (VirtualCore.get().isStartup()) {
                        VirtualCore.get().killAllApps();
                        Toast.makeText(this, "Cleared background space processes", Toast.LENGTH_SHORT).show();
                    }
                });
        addGroupRow(runtimeGroup, KIconView.Type.INFO, "Location Diagnostics",
                "Log / Mark / Export", false, this::showLocationDiagnostics);
        body.addView(runtimeGroup, new LinearLayout.LayoutParams(-1, -2));

        // Section 4: 关于与更新
        addSectionHeader(body, "About & Updates", true);
        LinearLayout aboutGroup = createGroupContainer(dark);
        updateValueView = addGroupRow(aboutGroup, KIconView.Type.DOWNLOAD, "Check for Updates",
                "v" + BuildConfig.VERSION_NAME, true,
                () -> UpdateDialogHelper.showCheckUpdateDialog(this, null));
        addGroupRow(aboutGroup, KIconView.Type.HISTORY, "Update History",
                "", true,
                () -> startActivity(new Intent(this, UpdateHistoryActivity.class)));
        addGroupRow(aboutGroup, KIconView.Type.INFO, "User Guide",
                "", false, () -> UsageGuideSheet.show(this, false, null));
        body.addView(aboutGroup, new LinearLayout.LayoutParams(-1, -2));

        // Subtle Brand Footer with clickable GitHub Octocat Icon
        LinearLayout footer = new LinearLayout(this);
        footer.setOrientation(LinearLayout.HORIZONTAL);
        footer.setGravity(Gravity.CENTER);
        footer.setPadding(dp(12), dp(22), dp(12), dp(6));

        TextView footVer = new TextView(this);
        footVer.setText("Kongye Space · v" + BuildConfig.VERSION_NAME);
        footVer.setTextSize(12f);
        footVer.setTextColor(UiKit.TEXT_3);
        footer.addView(footVer);

        View footDot = new View(this);
        footDot.setBackground(UiKit.squircle(UiKit.TEXT_3, dp(2)));
        LinearLayout.LayoutParams fdLp = new LinearLayout.LayoutParams(dp(3), dp(3));
        fdLp.leftMargin = dp(10);
        fdLp.rightMargin = dp(10);
        footer.addView(footDot, fdLp);

        LinearLayout footGh = new LinearLayout(this);
        footGh.setOrientation(LinearLayout.HORIZONTAL);
        footGh.setGravity(Gravity.CENTER_VERTICAL);
        footGh.setContentDescription("GitHub Repo");
        footGh.setPadding(dp(6), dp(4), dp(6), dp(4));
        KIconView footGhIco = new KIconView(this, KIconView.Type.GITHUB, UiKit.TEXT_2);
        footGh.addView(footGhIco, new LinearLayout.LayoutParams(dp(16), dp(16)));
        UiKit.bindPressScale(footGh, 0.90f, () ->
                AppUpdateManager.openUrl(this, AppUpdateManager.REPO_URL), null);
        footer.addView(footGh);

        body.addView(footer, new LinearLayout.LayoutParams(-1, -2));

        setContentView(root);
        refreshValues();
        AppUpdateManager.checkSilentlyIfDue(this, false, (latest, err) -> {
            if (!isFinishing() && !isDestroyed()) {
                refreshUpdateCard();
            }
        });
    }

    private View buildThemeSegmentedControl(boolean dark) {
        int curMode = UiKit.getThemeMode(this);
        LinearLayout track = new LinearLayout(this);
        track.setOrientation(LinearLayout.HORIZONTAL);
        track.setPadding(dp(4), dp(4), dp(4), dp(4));
        int trackBg = dark ? 0xFF1A1D28 : 0xFFF2F4F8;
        track.setBackground(UiKit.squircle(trackBg, dp(16)));

        addThemeSegment(track, KIconView.Type.MOON, "Dark", UiKit.MODE_DARK, curMode == UiKit.MODE_DARK, dark);
        addThemeSegment(track, KIconView.Type.SUN, "Light", UiKit.MODE_LIGHT, curMode == UiKit.MODE_LIGHT, dark);
        addThemeSegment(track, KIconView.Type.SPARK, "Follow System", UiKit.MODE_SYSTEM, curMode == UiKit.MODE_SYSTEM, dark);
        return track;
    }

    private void addThemeSegment(LinearLayout track, KIconView.Type icon, String label,
                                 final int mode, boolean selected, boolean dark) {
        LinearLayout seg = new LinearLayout(this);
        seg.setOrientation(LinearLayout.HORIZONTAL);
        seg.setGravity(Gravity.CENTER);
        seg.setPadding(dp(8), dp(11), dp(8), dp(11));

        if (selected) {
            int activeBg = dark ? 0xFF282D3F : 0xFFFFFFFF;
            int activeBorder = dark ? 0xFF394058 : 0xFFE5E8F0;
            seg.setBackground(UiKit.squircleBorder(activeBg, activeBorder, 1f, dp(12.5f)));
            if (!dark) {
                UiKit.applySoftShadow(seg, dp(12.5f), dp(2));
            }
        }

        int icoTint;
        if (selected) {
            if (mode == UiKit.MODE_LIGHT) icoTint = 0xFFE68A2E;
            else if (mode == UiKit.MODE_DARK) icoTint = dark ? 0xFFFFDF9E : UiKit.INK;
            else icoTint = UiKit.ROSE;
        } else {
            icoTint = UiKit.TEXT_2;
        }
        KIconView ico = new KIconView(this, icon, icoTint);
        LinearLayout.LayoutParams iLp = new LinearLayout.LayoutParams(dp(15), dp(15));
        iLp.rightMargin = dp(6);
        seg.addView(ico, iLp);

        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(13.5f);
        tv.setTypeface(null, selected ? Typeface.BOLD : Typeface.NORMAL);
        tv.setTextColor(selected ? UiKit.INK : UiKit.TEXT_2);
        seg.addView(tv);

        UiKit.bindPressScale(seg, 0.96f, () -> {
            if (UiKit.getThemeMode(this) != mode) {
                applyThemeChoice(mode);
            }
        }, null);
        track.addView(seg, new LinearLayout.LayoutParams(0, -2, 1f));
    }

    private LinearLayout createGroupContainer(boolean dark) {
        LinearLayout group = new LinearLayout(this);
        group.setOrientation(LinearLayout.VERTICAL);
        int groupBg = dark ? 0xFF1B1E2A : 0xFFF7F8FA;
        int groupBorder = dark ? 0xFF282D3E : 0xFFECEFF5;
        group.setBackground(UiKit.squircleBorder(groupBg, groupBorder, 0.8f, dp(18)));
        return group;
    }

    private void addSectionHeader(LinearLayout parent, String text, boolean topMargin) {
        TextView label = new TextView(this);
        label.setText(text);
        label.setTextSize(12f);
        label.setTypeface(null, Typeface.BOLD);
        label.setLetterSpacing(0.06f);
        label.setTextColor(UiKit.TEXT_3);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        if (topMargin) lp.topMargin = dp(20);
        lp.bottomMargin = dp(8);
        lp.leftMargin = dp(6);
        parent.addView(label, lp);
    }

    private TextView addGroupRow(LinearLayout group, KIconView.Type icon, String title,
                                 String initialValue, boolean showDivider, Runnable onClick) {
        return addGroupRowInternal(group, icon, title, initialValue, null, showDivider, onClick);
    }

    private void addGroupRowWithTrailingIcon(LinearLayout group, KIconView.Type icon, String title,
                                             KIconView.Type trailingIcon, boolean showDivider, Runnable onClick) {
        addGroupRowInternal(group, icon, title, "", trailingIcon, showDivider, onClick);
    }

    private TextView addGroupRowInternal(LinearLayout group, KIconView.Type icon, String title,
                                         String initialValue, KIconView.Type trailingIcon,
                                         boolean showDivider, Runnable onClick) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), dp(14.5f), dp(14), dp(14.5f));

        KIconView ico = new KIconView(this, icon, UiKit.isDark() ? 0xFFDAD5CE : 0xFF3E4350);
        ico.setStrokeWidthDp(1.9f);
        LinearLayout.LayoutParams iLp = new LinearLayout.LayoutParams(dp(19), dp(19));
        iLp.rightMargin = dp(14);
        row.addView(ico, iLp);

        TextView tv = new TextView(this);
        tv.setText(title);
        tv.setTextSize(15f);
        tv.setTextColor(UiKit.INK);
        row.addView(tv, new LinearLayout.LayoutParams(0, -2, 1f));

        TextView valView = new TextView(this);
        valView.setText(initialValue != null ? initialValue : "");
        valView.setTextSize(13f);
        valView.setTextColor(UiKit.TEXT_2);
        valView.setMaxWidth(dp(145));
        valView.setSingleLine(true);
        valView.setEllipsize(TextUtils.TruncateAt.END);
        valView.setVisibility(TextUtils.isEmpty(initialValue) ? View.GONE : View.VISIBLE);
        LinearLayout.LayoutParams vLp = new LinearLayout.LayoutParams(-2, -2);
        vLp.leftMargin = dp(8);
        row.addView(valView, vLp);

        if (trailingIcon != null) {
            KIconView tIco = new KIconView(this, trailingIcon, UiKit.TEXT_2);
            LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(dp(17), dp(17));
            tLp.leftMargin = dp(8);
            row.addView(tIco, tLp);
        }

        KIconView chev = new KIconView(this, KIconView.Type.CHEVRON_RIGHT, UiKit.TEXT_3);
        chev.setStrokeWidthDp(1.8f);
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(dp(14), dp(14));
        cLp.leftMargin = dp(6);
        row.addView(chev, cLp);

        UiKit.bindPressScale(row, 0.985f, onClick, null);
        group.addView(row, new LinearLayout.LayoutParams(-1, -2));

        if (showDivider) {
            View div = new View(this);
            div.setBackgroundColor(UiKit.isDark() ? 0xFF262A3A : 0xFFEAEDF4);
            LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(-1, Math.max(1, dp(0.6f)));
            dLp.leftMargin = dp(49);
            dLp.rightMargin = dp(14);
            group.addView(div, dLp);
        }
        return valView;
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshValues();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        // Some system confirmation dialogs only return window focus.
        if (hasFocus && batteryValueView != null) refreshBatteryStatus();
    }

    @Override
    protected void onPause() {
        mainHandler.removeCallbacks(batteryRecheck);
        super.onPause();
    }

    private void refreshValues() {
        mediaPermissionValueView.setText(io.virtualapp.ui.MediaPermissions.description(this));
        AppLocationStore.LocationConfig globalCfg = AppLocationStore.getGlobalConfig(this);
        if (globalCfg.mode == AppLocationStore.MODE_GLOBAL && globalCfg.point != null) {
            String label = !globalCfg.name.isEmpty() ? globalCfg.name : globalCfg.point.formatShort();
            defaultLocValueView.setText(label);
            defaultLocValueView.setTextColor(UiKit.TEXT_2);
            defaultLocValueView.setVisibility(View.VISIBLE);
        } else {
            defaultLocValueView.setText("Not Set");
            defaultLocValueView.setTextColor(UiKit.TEXT_2);
            defaultLocValueView.setVisibility(View.VISIBLE);
        }

        int favCount = AppLocationStore.getFavorites(this).size();
        favCountValueView.setText(favCount > 0 ? (favCount + "") : "Not Added");
        favCountValueView.setTextColor(UiKit.TEXT_2);
        favCountValueView.setVisibility(View.VISIBLE);

        String lastLocal = BackupManager.getLastLocalBackupStatus(this);
        localBackupValueView.setText(lastLocal.isEmpty() ? "Export / Restore" : lastLocal);
        localBackupValueView.setTextColor(UiKit.TEXT_2);
        localBackupValueView.setVisibility(View.VISIBLE);

        BackupManager.WebDavConfig dav = BackupManager.getWebDavConfig(this);
        String lastDav = BackupManager.getLastWebDavSyncStatus(this);
        if (dav.isConfigured()) {
            webdavValueView.setText(lastDav.isEmpty() ? "Configured" : lastDav);
        } else {
            webdavValueView.setText("Not Configured");
        }
        webdavValueView.setTextColor(UiKit.TEXT_2);
        webdavValueView.setVisibility(View.VISIBLE);

        boolean notifyOk = areNotificationsAllowed();
        notifyValueView.setText(notifyOk ? "New messages only" : "Enable");
        notifyValueView.setTextColor(notifyOk ? UiKit.TEXT_2 : UiKit.ROSE_DARK);
        notifyValueView.setVisibility(View.VISIBLE);

        refreshBatteryStatus();
        refreshUpdateCard();
    }

    private void refreshUpdateCard() {
        if (updateValueView == null) return;
        AppUpdateManager.ReleaseInfo cached = AppUpdateManager.getCachedLatest(this);
        if (cached != null && cached.isNewerThanCurrent()) {
            updateValueView.setText("Update v" + cached.versionName);
            updateValueView.setTextSize(11.5f);
            updateValueView.setTypeface(null, Typeface.BOLD);
            updateValueView.setTextColor(0xFFFAF4EC);
            updateValueView.setPadding(dp(9), dp(3.5f), dp(9), dp(3.5f));
            updateValueView.setBackground(UiKit.squircle(UiKit.ROSE, dp(9)));
        } else {
            updateValueView.setText("v" + BuildConfig.VERSION_NAME);
            updateValueView.setTextSize(13f);
            updateValueView.setTypeface(null, Typeface.NORMAL);
            updateValueView.setTextColor(UiKit.TEXT_2);
            updateValueView.setPadding(0, 0, 0, 0);
            updateValueView.setBackground(null);
        }
        updateValueView.setVisibility(View.VISIBLE);
    }

    private void showThemeModeSheet() {
        int cur = UiKit.getThemeMode(this);
        KSheet sheet = new KSheet(this, "Theme Mode", "UI theme and launcher icon update together");
        sheet.addOption(
                KIconView.Type.MOON,
                cur == UiKit.MODE_DARK ? "Dark Mode (Current)" : "Dark Mode",
                "Dark slate UI with dark launcher icon",
                false,
                () -> applyThemeChoice(UiKit.MODE_DARK));
        sheet.addOption(
                KIconView.Type.SUN,
                cur == UiKit.MODE_LIGHT ? "Light Mode (Current)" : "Light Mode",
                "Pure white UI with light launcher icon",
                false,
                () -> applyThemeChoice(UiKit.MODE_LIGHT));
        sheet.addOption(
                KIconView.Type.SPARK,
                cur == UiKit.MODE_SYSTEM ? "Follow System (Current)" : "Follow System",
                "Matches system light/dark mode automatically",
                false,
                () -> applyThemeChoice(UiKit.MODE_SYSTEM));
        sheet.show();
    }

    private void applyThemeChoice(int mode) {
        UiKit.setThemeMode(this, mode);
        setResult(RESULT_OK);
        recreate();
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
    }

    private void showLocalBackupSheet() {
        final KSheet sheet = new KSheet(
                this,
                "Local Backup & Restore",
                "Includes all app location configs, default place & favorites");
        sheet.addOption(
                KIconView.Type.FOLDER,
                "Export Local Backup",
                "Export JSON backup file to Downloads or Documents",
                false,
                () -> {
                    try {
                        startActivityForResult(BackupManager.createLocalExportIntent(), REQ_LOCAL_BACKUP_EXPORT);
                    } catch (Throwable e) {
                        Toast.makeText(this, "Cannot open file saver", Toast.LENGTH_SHORT).show();
                    }
                });
        sheet.addOption(
                KIconView.Type.REFRESH,
                "Import & Restore Local Backup",
                "Pick an exported Kongye Space JSON backup to restore",
                false,
                () -> {
                    try {
                        startActivityForResult(BackupManager.createLocalImportIntent(), REQ_LOCAL_BACKUP_IMPORT);
                    } catch (Throwable e) {
                        Toast.makeText(this, "Cannot open file picker", Toast.LENGTH_SHORT).show();
                    }
                });

        List<BackupManager.LocalBackupRecord> localRecords = BackupManager.listLocalBackups(this);
        if (!localRecords.isEmpty()) {
            TextView recHeader = new TextView(this);
            recHeader.setText("Local backups (tap to restore or delete)");
            recHeader.setTextSize(12f);
            recHeader.setTypeface(null, Typeface.BOLD);
            recHeader.setTextColor(UiKit.TEXT_2);
            LinearLayout.LayoutParams rhLp = new LinearLayout.LayoutParams(-1, -2);
            rhLp.topMargin = dp(8);
            rhLp.bottomMargin = dp(8);
            rhLp.leftMargin = dp(4);
            sheet.getBody().addView(recHeader, rhLp);

            for (final BackupManager.LocalBackupRecord rec : localRecords) {
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(13), dp(11), dp(10), dp(11));
                row.setBackground(UiKit.squircleBorder(UiKit.CARD_GRAY, UiKit.LINE, 1f, dp(15)));

                LinearLayout infoCol = new LinearLayout(this);
                infoCol.setOrientation(LinearLayout.VERTICAL);

                TextView nameTv = new TextView(this);
                nameTv.setText(rec.displayName);
                nameTv.setTextSize(13.5f);
                nameTv.setTypeface(null, Typeface.BOLD);
                nameTv.setTextColor(UiKit.INK);
                nameTv.setSingleLine(true);
                nameTv.setEllipsize(TextUtils.TruncateAt.MIDDLE);
                infoCol.addView(nameTv);

                String meta = rec.exportedAt
                        + (rec.sizeBytes > 0L ? (" · " + AppUpdateManager.formatBytes(rec.sizeBytes)) : "");
                TextView metaTv = new TextView(this);
                metaTv.setText(meta);
                metaTv.setTextSize(11f);
                metaTv.setTextColor(UiKit.TEXT_2);
                LinearLayout.LayoutParams mLp = new LinearLayout.LayoutParams(-2, -2);
                mLp.topMargin = dp(2);
                infoCol.addView(metaTv, mLp);

                row.addView(infoCol, new LinearLayout.LayoutParams(0, -2, 1f));

                TextView restorePill = new TextView(this);
                restorePill.setText("Restore");
                restorePill.setTextSize(11.5f);
                restorePill.setTypeface(null, Typeface.BOLD);
                restorePill.setTextColor(UiKit.ROSE_DARK);
                restorePill.setPadding(dp(10), dp(5.5f), dp(10), dp(5.5f));
                restorePill.setBackground(UiKit.squircle(UiKit.ROSE_SOFT, dp(9)));
                LinearLayout.LayoutParams rpLp = new LinearLayout.LayoutParams(-2, -2);
                rpLp.leftMargin = dp(8);
                row.addView(restorePill, rpLp);

                FrameLayout delBtn = new FrameLayout(this);
                delBtn.setContentDescription("Delete This Backup");
                delBtn.setBackground(UiKit.squircle(UiKit.isDark() ? 0xFF332025 : 0xFFFFECEE, dp(9)));
                KIconView trashIco = new KIconView(this, KIconView.Type.TRASH, 0xFFD94850);
                delBtn.addView(trashIco, new FrameLayout.LayoutParams(dp(15), dp(15), Gravity.CENTER));
                LinearLayout.LayoutParams dbLp = new LinearLayout.LayoutParams(dp(30), dp(28));
                dbLp.leftMargin = dp(6);
                row.addView(delBtn, dbLp);

                UiKit.bindPressScale(restorePill, 0.94f, () -> {
                    sheet.dismiss();
                    restoreLocalBackupUri(Uri.parse(rec.uriString));
                }, null);
                UiKit.bindPressScale(delBtn, 0.92f, () -> {
                    sheet.dismiss();
                    confirmDeleteLocalBackup(Uri.parse(rec.uriString), rec.displayName);
                }, null);

                LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(-1, -2);
                rLp.bottomMargin = dp(8);
                sheet.getBody().addView(row, rLp);
            }
        }

        sheet.addOption(
                KIconView.Type.TRASH,
                "Delete Local Backup File",
                "Choose a JSON backup file from storage to delete",
                true,
                () -> {
                    try {
                        startActivityForResult(BackupManager.createLocalDeleteIntent(), REQ_LOCAL_BACKUP_DELETE);
                    } catch (Throwable e) {
                        Toast.makeText(this, "Cannot open file picker", Toast.LENGTH_SHORT).show();
                    }
                });
        sheet.show();
    }

    private void confirmDeleteLocalBackup(final Uri targetUri, final String displayName) {
        KSheet confirm = new KSheet(
                this,
                "Delete Local Backup?",
                "Will delete from storage: \"" + displayName + "\" — cannot be undone");
        confirm.addOption(KIconView.Type.TRASH, "Delete Local Backup", null, true, () -> {
            bgWorker.execute(() -> {
                try {
                    final String msg = BackupManager.deleteLocalBackup(getApplicationContext(), targetUri);
                    mainHandler.post(() -> {
                        if (isFinishing() || isDestroyed()) return;
                        refreshValues();
                        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
                    });
                } catch (Throwable e) {
                    final String err = e.getMessage() != null ? e.getMessage() : "Delete failed";
                    mainHandler.post(() -> {
                        if (isFinishing() || isDestroyed()) return;
                        refreshValues();
                        Toast.makeText(this, err, Toast.LENGTH_LONG).show();
                    });
                }
            });
        });
        confirm.show();
    }

    private void restoreLocalBackupUri(final Uri srcUri) {
        final boolean wasDark = UiKit.isDark();
        bgWorker.execute(() -> {
            try {
                final BackupManager.RestoreSummary sum =
                        BackupManager.restoreBackupFromUri(getApplicationContext(), srcUri);
                mainHandler.post(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    setResult(RESULT_OK);
                    refreshValues();
                    Toast.makeText(this, sum.toDisplayMessage(), Toast.LENGTH_LONG).show();
                    if (UiKit.isDark() != wasDark) {
                        recreate();
                    }
                });
            } catch (Throwable e) {
                mainHandler.post(() -> Toast.makeText(
                        this, "Import failed: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        });
    }

    private void showWebDavSheet() {
        final BackupManager.WebDavConfig cur = BackupManager.getWebDavConfig(this);
        final KSheet sheet = new KSheet(
                this,
                "WebDAV Cloud Backup",
                "如使用坚果云，请填入 https://dav.jianguoyun.com/dav/ 与应用密码");
        LinearLayout body = sheet.getBody();

        final EditText urlEdit = buildStyledInput(
                "服务器地址 (如 https://dav.jianguoyun.com/dav/)",
                cur.serverUrl,
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        body.addView(urlEdit, new LinearLayout.LayoutParams(-1, -2));

        final EditText userEdit = buildStyledInput(
                "Username",
                cur.username,
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        LinearLayout.LayoutParams uLp = new LinearLayout.LayoutParams(-1, -2);
        uLp.topMargin = dp(8);
        body.addView(userEdit, uLp);

        final EditText passEdit = buildStyledInput(
                "App Password / Token",
                cur.password,
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(-1, -2);
        pLp.topMargin = dp(8);
        body.addView(passEdit, pLp);

        final EditText dirEdit = buildStyledInput(
                "Remote Folder (default /KongyeLocation/)",
                cur.remoteDir,
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(-1, -2);
        dLp.topMargin = dp(8);
        body.addView(dirEdit, dLp);

        final TextView statusView = new TextView(this);
        String lastSync = BackupManager.getLastWebDavSyncStatus(this);
        statusView.setText(lastSync.isEmpty() ? "Tip: Save first to upload or restore via cloud" : ("Last sync: " + lastSync));
        statusView.setTextSize(12f);
        statusView.setTextColor(UiKit.TEXT_2);
        LinearLayout.LayoutParams stLp = new LinearLayout.LayoutParams(-1, -2);
        stLp.topMargin = dp(8);
        stLp.leftMargin = dp(4);
        body.addView(statusView, stLp);

        // Action Row: Test Connection & Restore from Cloud
        LinearLayout actionRow = new LinearLayout(this);
        actionRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams arLp = new LinearLayout.LayoutParams(-1, dp(44));
        arLp.topMargin = dp(12);
        body.addView(actionRow, arLp);

        final TextView testBtn = buildSecondaryActionBtn("Test Connection & Save");
        LinearLayout.LayoutParams tbLp = new LinearLayout.LayoutParams(0, -1, 1f);
        tbLp.rightMargin = dp(6);
        actionRow.addView(testBtn, tbLp);

        final TextView restoreBtn = buildSecondaryActionBtn("Restore from Cloud");
        LinearLayout.LayoutParams rbLp = new LinearLayout.LayoutParams(0, -1, 1f);
        rbLp.leftMargin = dp(6);
        actionRow.addView(restoreBtn, rbLp);

        final TextView uploadBtn = new TextView(this);
        uploadBtn.setText("Upload Backup Now");
        uploadBtn.setTextSize(15f);
        uploadBtn.setTypeface(null, Typeface.BOLD);
        uploadBtn.setTextColor(Color.WHITE);
        uploadBtn.setGravity(Gravity.CENTER);
        uploadBtn.setBackground(UiKit.squircle(UiKit.ROSE, dp(15)));
        LinearLayout.LayoutParams upLp = new LinearLayout.LayoutParams(-1, dp(48));
        upLp.topMargin = dp(10);
        body.addView(uploadBtn, upLp);

        // Destructive Row: Delete Remote Cloud Backup & Clear Saved WebDAV Config
        LinearLayout dangerRow = new LinearLayout(this);
        dangerRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams drLp = new LinearLayout.LayoutParams(-1, dp(42));
        drLp.topMargin = dp(10);
        body.addView(dangerRow, drLp);

        final TextView deleteCloudBtn = buildDestructiveActionBtn("Delete Cloud Backup");
        LinearLayout.LayoutParams dcLp = new LinearLayout.LayoutParams(0, -1, 1f);
        dcLp.rightMargin = dp(6);
        dangerRow.addView(deleteCloudBtn, dcLp);

        final TextView clearCfgBtn = buildDestructiveActionBtn("Clear Cloud Config");
        LinearLayout.LayoutParams ccLp = new LinearLayout.LayoutParams(0, -1, 1f);
        ccLp.leftMargin = dp(6);
        dangerRow.addView(clearCfgBtn, ccLp);

        UiKit.bindPressScale(testBtn, 0.96f, () -> {
            final BackupManager.WebDavConfig cfg = readWebDavInputs(urlEdit, userEdit, passEdit, dirEdit);
            BackupManager.saveWebDavConfig(this, cfg);
            refreshValues();
            statusView.setText("Verifying WebDAV connection…");
            statusView.setTextColor(UiKit.TEXT_2);
            bgWorker.execute(() -> {
                try {
                    final String ok = BackupManager.testWebDavConnection(cfg);
                    mainHandler.post(() -> {
                        statusView.setText(ok);
                        statusView.setTextColor(UiKit.isDark() ? 0xFF8CD4C4 : 0xFF1F9A7E);
                        Toast.makeText(this, ok, Toast.LENGTH_SHORT).show();
                    });
                } catch (Throwable e) {
                    final String err = e.getMessage() != null ? e.getMessage() : "Connection failed";
                    mainHandler.post(() -> {
                        statusView.setText(err);
                        statusView.setTextColor(0xFFD94850);
                    });
                }
            });
        }, null);

        UiKit.bindPressScale(uploadBtn, 0.97f, () -> {
            final BackupManager.WebDavConfig cfg = readWebDavInputs(urlEdit, userEdit, passEdit, dirEdit);
            BackupManager.saveWebDavConfig(this, cfg);
            statusView.setText("Uploading backup to WebDAV…");
            statusView.setTextColor(UiKit.TEXT_2);
            bgWorker.execute(() -> {
                try {
                    final String msg = BackupManager.uploadToWebDav(getApplicationContext(), cfg);
                    mainHandler.post(() -> {
                        if (isFinishing() || isDestroyed()) return;
                        statusView.setText(msg);
                        statusView.setTextColor(UiKit.isDark() ? 0xFF8CD4C4 : 0xFF1F9A7E);
                        refreshValues();
                        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
                    });
                } catch (Throwable e) {
                    final String err = e.getMessage() != null ? e.getMessage() : "Upload failed";
                    mainHandler.post(() -> {
                        statusView.setText(err);
                        statusView.setTextColor(0xFFD94850);
                    });
                }
            });
        }, null);

        UiKit.bindPressScale(restoreBtn, 0.96f, () -> {
            final BackupManager.WebDavConfig cfg = readWebDavInputs(urlEdit, userEdit, passEdit, dirEdit);
            BackupManager.saveWebDavConfig(this, cfg);
            statusView.setText("Downloading & restoring from WebDAV…");
            statusView.setTextColor(UiKit.TEXT_2);
            final boolean wasDark = UiKit.isDark();
            bgWorker.execute(() -> {
                try {
                    final BackupManager.RestoreSummary sum =
                            BackupManager.restoreFromWebDav(getApplicationContext(), cfg);
                    mainHandler.post(() -> {
                        if (isFinishing() || isDestroyed()) return;
                        setResult(RESULT_OK);
                        Toast.makeText(this, sum.toDisplayMessage(), Toast.LENGTH_LONG).show();
                        statusView.setText(sum.toDisplayMessage());
                        statusView.setTextColor(UiKit.isDark() ? 0xFF8CD4C4 : 0xFF1F9A7E);
                        refreshValues();
                        if (UiKit.isDark() != wasDark) {
                            recreate();
                        }
                    });
                } catch (Throwable e) {
                    final String err = e.getMessage() != null ? e.getMessage() : "Restore failed";
                    mainHandler.post(() -> {
                        statusView.setText(err);
                        statusView.setTextColor(0xFFD94850);
                    });
                }
            });
        }, null);

        UiKit.bindPressScale(deleteCloudBtn, 0.96f, () -> {
            final BackupManager.WebDavConfig cfg = readWebDavInputs(urlEdit, userEdit, passEdit, dirEdit);
            KSheet confirm = new KSheet(
                    this,
                    "Delete Cloud Backup?",
                    "Will delete from WebDAV server: " + cfg.remoteDir + "kongye_location_backup.json file");
            confirm.addOption(KIconView.Type.TRASH, "Delete Cloud Backup", null, true, () -> {
                statusView.setText("Deleting WebDAV backup…");
                statusView.setTextColor(UiKit.TEXT_2);
                bgWorker.execute(() -> {
                    try {
                        final String msg = BackupManager.deleteFromWebDav(getApplicationContext(), cfg);
                        mainHandler.post(() -> {
                            if (isFinishing() || isDestroyed()) return;
                            statusView.setText(msg);
                            statusView.setTextColor(UiKit.isDark() ? 0xFF8CD4C4 : 0xFF1F9A7E);
                            refreshValues();
                            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
                        });
                    } catch (Throwable e) {
                        final String err = e.getMessage() != null ? e.getMessage() : "Delete failed";
                        mainHandler.post(() -> {
                            statusView.setText(err);
                            statusView.setTextColor(0xFFD94850);
                        });
                    }
                });
            });
            confirm.show();
        }, null);

        UiKit.bindPressScale(clearCfgBtn, 0.96f, () -> {
            KSheet confirm = new KSheet(
                    this,
                    "Clear WebDAV Config?",
                    "Clears only local server credentials; cloud files remain intact");
            confirm.addOption(KIconView.Type.TRASH, "Clear Local Config", null, true, () -> {
                BackupManager.clearWebDavConfig(this);
                urlEdit.setText("");
                userEdit.setText("");
                passEdit.setText("");
                dirEdit.setText("/KongyeLocation/");
                statusView.setText("Cleared local WebDAV config");
                statusView.setTextColor(UiKit.TEXT_2);
                refreshValues();
                Toast.makeText(this, "Cleared WebDAV config", Toast.LENGTH_SHORT).show();
            });
            confirm.show();
        }, null);

        sheet.show();
    }

    private BackupManager.WebDavConfig readWebDavInputs(EditText url, EditText user, EditText pass, EditText dir) {
        return new BackupManager.WebDavConfig(
                url.getText().toString(),
                user.getText().toString(),
                pass.getText().toString(),
                dir.getText().toString());
    }

    private EditText buildStyledInput(String hint, String initialText, int inputType) {
        EditText edit = new EditText(this);
        edit.setSingleLine(true);
        edit.setInputType(inputType);
        edit.setHint(hint);
        edit.setText(initialText != null ? initialText : "");
        edit.setTextSize(14f);
        edit.setTextColor(UiKit.INK);
        edit.setHintTextColor(UiKit.TEXT_3);
        edit.setPadding(dp(14), dp(11), dp(14), dp(11));
        edit.setBackground(UiKit.squircleBorder(UiKit.CARD_GRAY, UiKit.LINE, 1f, dp(13)));
        return edit;
    }

    private TextView buildSecondaryActionBtn(String text) {
        TextView btn = new TextView(this);
        btn.setText(text);
        btn.setTextSize(13.5f);
        btn.setTypeface(null, Typeface.BOLD);
        btn.setTextColor(UiKit.INK);
        btn.setGravity(Gravity.CENTER);
        btn.setBackground(UiKit.squircleBorder(UiKit.CARD_GRAY, UiKit.LINE, 1f, dp(13)));
        return btn;
    }

    private TextView buildDestructiveActionBtn(String text) {
        TextView btn = new TextView(this);
        btn.setText(text);
        btn.setTextSize(13f);
        btn.setTypeface(null, Typeface.BOLD);
        btn.setTextColor(0xFFD94850);
        btn.setGravity(Gravity.CENTER);
        btn.setBackground(UiKit.squircleBorder(
                UiKit.isDark() ? 0xFF2D1D23 : 0xFFFFF2F3,
                UiKit.isDark() ? 0xFF512D35 : 0xFFF6CFD3,
                1f,
                dp(13)));
        return btn;
    }

    private boolean areNotificationsAllowed() {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            return false;
        }
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        return nm == null || nm.areNotificationsEnabled();
    }

    private void openGlobalLocationPicker() {
        Intent intent = new Intent(this, LocationPickerActivity.class);
        intent.putExtra(LocationPickerActivity.EXTRA_IS_GLOBAL, true);
        intent.putExtra(LocationPickerActivity.EXTRA_APP_LABEL, "Default Location");
        startActivityForResult(intent, REQ_PICK_GLOBAL_LOC);
    }

    private void openNotificationSettings() {
        try {
            Intent intent = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS);
            intent.putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
            startActivity(intent);
        } catch (Throwable e) {
            try {
                Intent fallback = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                fallback.setData(Uri.fromParts("package", getPackageName(), null));
                startActivity(fallback);
            } catch (Throwable ignored) {
            }
        }
    }

    private boolean refreshBatteryStatus() {
        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        boolean allowed = pm != null && pm.isIgnoringBatteryOptimizations(getPackageName());
        batteryValueView.setText(allowed ? "Active" : "Enable");
        batteryValueView.setTextColor(allowed ? UiKit.TEXT_2 : UiKit.ROSE_DARK);
        if (allowed) mainHandler.removeCallbacks(batteryRecheck);
        return allowed;
    }

    private void requestBatteryWhitelist() {
        if (refreshBatteryStatus()) {
            Toast.makeText(this, "Unrestricted background execution enabled", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            Intent intent = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
            intent.setData(Uri.parse("package:" + getPackageName()));
            startActivityForResult(intent, REQ_BATTERY_WHITELIST);
        } catch (RuntimeException e) {
            try {
                startActivityForResult(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
                        REQ_BATTERY_WHITELIST);
            } catch (RuntimeException unavailable) {
                Toast.makeText(this, "Cannot open battery optimization settings", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void showFavoritesSheet() {
        final List<AppLocationStore.SavedPlace> favs = AppLocationStore.getFavorites(this);
        KSheet sheet = new KSheet(
                this,
                "Saved Places",
                favs.isEmpty() ? "No saved places yet; save one from the map" : ("Saved " + favs.size() + " place(s), tap to edit or delete"));
        for (int i = 0; i < favs.size(); i++) {
            final int idx = i;
            final AppLocationStore.SavedPlace sp = favs.get(i);
            sheet.addOption(KIconView.Type.HEART_FILLED, sp.name, sp.address, false, () -> {
                KSheet sub = new KSheet(this, sp.name, sp.address);
                sub.addOption(KIconView.Type.PIN_FILLED, "Set as Default Virtual Location", null, false, () -> {
                    AppLocationStore.setGlobalLocation(this, sp.point, sp.name, sp.address);
                    AppLocationStore.syncAll(this);
                    refreshValues();
                    setResult(RESULT_OK);
                    Toast.makeText(this, "Default location set to: " + sp.name, Toast.LENGTH_SHORT).show();
                });
                sub.addOption(KIconView.Type.EDIT, "Edit Label", null, false, () -> {
                    KSheet editSheet = new KSheet(this, "Rename", sp.address);
                    final EditText edit = buildStyledInput("Label", sp.name, InputType.TYPE_CLASS_TEXT);
                    edit.setSelection(edit.getText().length());
                    editSheet.getBody().addView(edit, new LinearLayout.LayoutParams(-1, -2));
                    editSheet.addPrimaryButton("Save", () -> {
                        String n = edit.getText().toString().trim();
                        if (!n.isEmpty()) {
                            AppLocationStore.renameFavorite(this, idx, n);
                            refreshValues();
                            setResult(RESULT_OK);
                        }
                    });
                    editSheet.show();
                });
                sub.addOption(KIconView.Type.TRASH, "Delete Favorite", null, true, () -> {
                    AppLocationStore.removeFavorite(this, idx);
                    refreshValues();
                    setResult(RESULT_OK);
                });
                sub.show();
            });
        }
        sheet.addPrimaryButton("Add Favorite on Map", () -> {
            Intent intent = new Intent(this, LocationPickerActivity.class);
            intent.putExtra(LocationPickerActivity.EXTRA_IS_GLOBAL, true);
            intent.putExtra(LocationPickerActivity.EXTRA_APP_LABEL, "Save Pin");
            startActivityForResult(intent, REQ_PICK_GLOBAL_LOC);
        });
        sheet.show();
    }

    private void showMediaPermissions() {
        KSheet sheet = new KSheet(this, "Photos & Videos", "Current: " + io.virtualapp.ui.MediaPermissions.description(this)
                + "\nSpace apps can only read photos & videos you allow. Choose All for full gallery access, or pick specific items.");
        sheet.addOption(KIconView.Type.FOLDER, "Grant or Reselect Photos", "System displays available permission options", false,
                () -> io.virtualapp.ui.MediaPermissions.request(this, REQ_MEDIA_PERMISSION));
        sheet.addOption(KIconView.Type.SHIELD, "Open System Permissions", "Change photo access or re-enable denied permissions", false,
                () -> startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()))));
        sheet.show();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_MEDIA_PERMISSION) {
            refreshValues();
            Toast.makeText(this, "Photos & Videos: " + io.virtualapp.ui.MediaPermissions.description(this), Toast.LENGTH_LONG).show();
        }
    }

    private void showLocationDiagnostics() {
        boolean enabled = com.lody.virtual.helper.utils.LocationDiagnosticLog.isEnabled();
        String status = enabled ? "Recording, " + new java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.CHINA)
                .format(new java.util.Date(com.lody.virtual.helper.utils.LocationDiagnosticLog.enabledUntil())) + " auto-stop" : "Not recording";
        KSheet sheet = new KSheet(this, "Location Diagnostics", status
                + "\nStores only local timestamps, permissions, and coordinates (up to ~2 MB). No chats or rosters. Exported file contains location data.");
        sheet.addOption(KIconView.Type.PIN_FILLED, enabled ? "Stop Recording" : "Start 24h Logging",
                enabled ? "Keep existing logs for export" : "Reopen app after enabling; no PC required", false, () -> {
                    bgWorker.execute(() -> {
                        try {
                            com.lody.virtual.helper.utils.LocationDiagnosticLog.setEnabled(!enabled);
                            if (!enabled) {
                                org.json.JSONObject event = new org.json.JSONObject();
                                event.put("event", "recording_started");
                                event.put("version", BuildConfig.VERSION_NAME);
                                com.lody.virtual.helper.utils.LocationDiagnosticLog.record(event);
                            }
                            mainHandler.post(() -> Toast.makeText(this, enabled ? "Recording stopped" : "Enabled; reopen the app", Toast.LENGTH_LONG).show());
                        } catch (Exception error) {
                            mainHandler.post(() -> Toast.makeText(this, "Cannot change logging state", Toast.LENGTH_LONG).show());
                        }
                    });
                });
        sheet.addOption(KIconView.Type.HISTORY, "Mark Issue",
                "Tap once when an issue occurs", false, () -> {
                    if (!com.lody.virtual.helper.utils.LocationDiagnosticLog.isEnabled()) {
                        Toast.makeText(this, "Start logging first", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    try {
                        org.json.JSONObject event = new org.json.JSONObject();
                        event.put("event", "user_problem_marker");
                        event.put("version", BuildConfig.VERSION_NAME);
                        com.lody.virtual.helper.utils.LocationDiagnosticLog.record(event);
                        Toast.makeText(this, "Timestamp marked", Toast.LENGTH_LONG).show();
                    } catch (org.json.JSONException ignored) { }
                });
        sheet.addOption(KIconView.Type.DOWNLOAD, "Export Diagnostics",
                "Save as TXT log file", false, () -> {
                    Intent create = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                    create.addCategory(Intent.CATEGORY_OPENABLE);
                    create.setType("text/plain");
                    create.putExtra(Intent.EXTRA_TITLE, "kongye-diag-" + new java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.CHINA)
                            .format(new java.util.Date()) + ".txt");
                    startActivityForResult(create, REQ_LOCATION_DIAGNOSTIC_EXPORT);
                });
        sheet.addOption(KIconView.Type.TRASH, "Clear Diagnostics",
                "Stop recording and delete local diagnostic logs", true, () -> {
                    bgWorker.execute(() -> {
                        try {
                            com.lody.virtual.helper.utils.LocationDiagnosticLog.clear();
                            mainHandler.post(() -> Toast.makeText(this, "Diagnostics cleared", Toast.LENGTH_SHORT).show());
                        } catch (java.io.IOException error) {
                            mainHandler.post(() -> Toast.makeText(this, "Failed to clear; please retry", Toast.LENGTH_LONG).show());
                        }
                    });
                });
        sheet.show();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_BATTERY_WHITELIST) {
            // Settings may return RESULT_CANCELED even after granting the exemption.
            // Only trust PowerManager, allowing for a short delay in applying the change.
            mainHandler.removeCallbacks(batteryRecheck);
            if (!refreshBatteryStatus()) {
                for (long delay : new long[]{150, 500, 1500, 3000}) {
                    mainHandler.postDelayed(batteryRecheck, delay);
                }
            }
            return;
        }
        if (requestCode == REQ_LOCATION_DIAGNOSTIC_EXPORT && resultCode == RESULT_OK && data != null && data.getData() != null) {
            Uri uri = data.getData();
            bgWorker.execute(() -> {
                try (java.io.OutputStream output = getContentResolver().openOutputStream(uri, "wt")) {
                    if (output == null) throw new java.io.IOException("Cannot open target file");
                    String header = "Kongye Space Diagnostics v" + BuildConfig.VERSION_NAME + "\n"
                            + "Exported: " + new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", java.util.Locale.CHINA).format(new java.util.Date()) + "\n"
                            + "Device: " + Build.MANUFACTURER + " " + Build.MODEL + " / Android " + Build.VERSION.RELEASE + "\n"
                            + "Local permissions and location logs only; no chats or server records.\n"
                            + "Matching coordinates alone do not guarantee server range validation.\n\n";
                    com.lody.virtual.helper.utils.LocationDiagnosticLog.exportTo(output, header);
                    mainHandler.post(() -> Toast.makeText(this, "Diagnostics exported", Toast.LENGTH_SHORT).show());
                } catch (Exception error) {
                    mainHandler.post(() -> Toast.makeText(this, "Export failed; pick another save location", Toast.LENGTH_LONG).show());
                }
            });
        } else if (requestCode == REQ_PICK_GLOBAL_LOC && resultCode == RESULT_OK) {
            refreshValues();
            setResult(RESULT_OK);
        } else if (requestCode == REQ_LOCAL_BACKUP_EXPORT && resultCode == RESULT_OK && data != null && data.getData() != null) {
            final Uri targetUri = data.getData();
            bgWorker.execute(() -> {
                try {
                    BackupManager.writeBackupToUri(getApplicationContext(), targetUri);
                    mainHandler.post(() -> {
                        if (isFinishing() || isDestroyed()) return;
                        refreshValues();
                        Toast.makeText(this, "Local backup exported", Toast.LENGTH_SHORT).show();
                    });
                } catch (Throwable e) {
                    mainHandler.post(() -> Toast.makeText(
                            this, "Export failed: " + e.getMessage(), Toast.LENGTH_LONG).show());
                }
            });
        } else if (requestCode == REQ_LOCAL_BACKUP_IMPORT && resultCode == RESULT_OK && data != null && data.getData() != null) {
            restoreLocalBackupUri(data.getData());
        } else if (requestCode == REQ_LOCAL_BACKUP_DELETE && resultCode == RESULT_OK && data != null && data.getData() != null) {
            final Uri targetUri = data.getData();
            final String displayName = BackupManager.queryUriDisplayName(this, targetUri);
            confirmDeleteLocalBackup(targetUri, displayName);
        }
    }

    @Override
    protected void onDestroy() {
        bgWorker.shutdownNow();
        mainHandler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    private int dp(float v) {
        return UiKit.dp(this, v);
    }
}
