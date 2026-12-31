package com.local.nightlauncher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.BatteryManager;
import android.os.Bundle;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Ultra-lightweight, dark/low-glare Android 4.4 (API 19) launcher
 * built for the 2013 Kindle Fire HD 7" (1280x800, 1 GB RAM).
 * Zero external dependencies. Zero background services.
 */
public class MainActivity extends Activity {

    private static final String PREFS_NAME = "night_launcher_prefs";
    private static final String KEY_PINNED = "pinned_packages";

    // Low-glare night palette
    private static final int BG_COLOR = Color.parseColor("#0A0D12");
    private static final int TILE_BG = Color.parseColor("#141B24");
    private static final int TILE_PRIMARY_BG = Color.parseColor("#162338");
    private static final int TILE_BORDER = Color.parseColor("#243041");
    private static final int TILE_PRIMARY_BORDER = Color.parseColor("#3B82F6");
    private static final int TEXT_PRIMARY = Color.parseColor("#E2E8F0");
    private static final int TEXT_MUTED = Color.parseColor("#8A99AD");
    private static final int ACCENT = Color.parseColor("#60A5FA");

    // Known KOReader package IDs (F-Droid & GitHub builds)
    private static final String[] KOREADER_PACKAGES = {
            "org.koreader.launcher.fdroid",
            "org.koreader.launcher"
    };

    private TextView clockView;
    private TextView dateView;
    private TextView batteryView;
    private LinearLayout pinnedContainer;

    private final BroadcastReceiver statusReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            String action = intent.getAction();
            if (Intent.ACTION_TIME_TICK.equals(action) || Intent.ACTION_TIME_CHANGED.equals(action)) {
                updateClock();
            } else if (Intent.ACTION_BATTERY_CHANGED.equals(action)) {
                int level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
                int scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
                int status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
                boolean charging = status == BatteryManager.BATTERY_STATUS_CHARGING
                        || status == BatteryManager.BATTERY_STATUS_FULL;
                if (level >= 0 && scale > 0) {
                    int pct = Math.round((level * 100f) / scale);
                    batteryView.setText((charging ? "⚡ " : "") + pct + "%");
                }
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        buildUi();
        updateClock();
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateClock();
        refreshPinnedApps();
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_TIME_TICK);
        filter.addAction(Intent.ACTION_TIME_CHANGED);
        filter.addAction(Intent.ACTION_BATTERY_CHANGED);
        registerReceiver(statusReceiver, filter);
    }

    @Override
    protected void onPause() {
        super.onPause();
        try {
            unregisterReceiver(statusReceiver);
        } catch (IllegalArgumentException ignored) {
        }
    }

    @Override
    public void onBackPressed() {
        // Stay on the home screen
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG_COLOR);
        scroll.setFillViewport(true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG_COLOR);
        int pad = dp(28);
        root.setPadding(pad, dp(24), pad, dp(24));

        // Top status row: clock/date left, battery right
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout clockCol = new LinearLayout(this);
        clockCol.setOrientation(LinearLayout.VERTICAL);
        clockCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        clockView = new TextView(this);
        clockView.setTextColor(TEXT_PRIMARY);
        clockView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 44);
        clockView.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);

        dateView = new TextView(this);
        dateView.setTextColor(TEXT_MUTED);
        dateView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);

        clockCol.addView(clockView);
        clockCol.addView(dateView);

        batteryView = new TextView(this);
        batteryView.setTextColor(TEXT_MUTED);
        batteryView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        batteryView.setTypeface(Typeface.MONOSPACE, Typeface.NORMAL);
        batteryView.setText("--%");

        topBar.addView(clockCol);
        topBar.addView(batteryView);
        root.addView(topBar);

        addSpacer(root, 32);

        // Primary hero tile: KOReader
        TextView koreaderTile = makeTile(
                "KOReader",
                "Open manga & ebook library",
                true,
                dp(120)
        );
        koreaderTile.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                launchKoReader();
            }
        });
        root.addView(koreaderTile);

        addSpacer(root, 18);

        // Dynamic pinned apps container (populated from SharedPreferences)
        pinnedContainer = new LinearLayout(this);
        pinnedContainer.setOrientation(LinearLayout.VERTICAL);
        root.addView(pinnedContainer);

        addSpacer(root, 24);

        // Subtle utility row: Wi-Fi, Display, All Apps
        LinearLayout utilRow = new LinearLayout(this);
        utilRow.setOrientation(LinearLayout.HORIZONTAL);

        utilRow.addView(makeSmallTile("Wi-Fi", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openIntent(new Intent(Settings.ACTION_WIFI_SETTINGS), "Wi-Fi settings unavailable");
            }
        }), weightedParams(1f, 0, dp(8)));

        utilRow.addView(makeSmallTile("Display", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openIntent(new Intent(Settings.ACTION_DISPLAY_SETTINGS), "Display settings unavailable");
            }
        }), weightedParams(1f, dp(4), dp(4)));

        utilRow.addView(makeSmallTile("All Apps", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showAllAppsDialog();
            }
        }), weightedParams(1f, dp(8), 0));

        root.addView(utilRow);

        addSpacer(root, 14);

        TextView hint = new TextView(this);
        hint.setText("Tip: Open All Apps to launch or pin more apps here.");
        hint.setTextColor(TEXT_MUTED);
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        hint.setGravity(Gravity.CENTER_HORIZONTAL);
        root.addView(hint);

        scroll.addView(root);
        setContentView(scroll);
    }

    private void updateClock() {
        Date now = new Date();
        clockView.setText(new SimpleDateFormat("h:mm", Locale.getDefault()).format(now));
        dateView.setText(new SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(now));
    }

    private void launchKoReader() {
        PackageManager pm = getPackageManager();
        for (String pkg : KOREADER_PACKAGES) {
            Intent launch = pm.getLaunchIntentForPackage(pkg);
            if (launch != null) {
                startActivity(launch);
                return;
            }
        }
        Toast.makeText(this, "KOReader is not installed yet.", Toast.LENGTH_LONG).show();
    }

    private void refreshPinnedApps() {
        pinnedContainer.removeAllViews();
        Set<String> pinned = getPinnedPackages();
        if (pinned.isEmpty()) {
            return;
        }

        PackageManager pm = getPackageManager();
        List<AppEntry> entries = new ArrayList<AppEntry>();
        for (String pkg : pinned) {
            try {
                Intent launch = pm.getLaunchIntentForPackage(pkg);
                if (launch != null) {
                    String label = pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString();
                    entries.add(new AppEntry(label, pkg));
                }
            } catch (PackageManager.NameNotFoundException ignored) {
            }
        }

        Collections.sort(entries, new Comparator<AppEntry>() {
            @Override
            public int compare(AppEntry a, AppEntry b) {
                return a.label.compareToIgnoreCase(b.label);
            }
        });

        for (final AppEntry entry : entries) {
            TextView tile = makeTile(entry.label, "Tap to open · Hold to unpin", false, dp(72));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(72));
            lp.bottomMargin = dp(10);
            tile.setLayoutParams(lp);
            tile.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Intent launch = getPackageManager().getLaunchIntentForPackage(entry.pkg);
                    if (launch != null) {
                        startActivity(launch);
                    }
                }
            });
            tile.setOnLongClickListener(new View.OnLongClickListener() {
                @Override
                public boolean onLongClick(View v) {
                    togglePin(entry.pkg, entry.label, false);
                    return true;
                }
            });
            pinnedContainer.addView(tile);
        }
    }

    private void showAllAppsDialog() {
        final PackageManager pm = getPackageManager();
        Intent mainIntent = new Intent(Intent.ACTION_MAIN, null);
        mainIntent.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> resolved = pm.queryIntentActivities(mainIntent, 0);

        final List<AppEntry> apps = new ArrayList<AppEntry>();
        final Set<String> pinned = getPinnedPackages();
        String selfPkg = getPackageName();

        for (ResolveInfo ri : resolved) {
            String pkg = ri.activityInfo.packageName;
            if (pkg.equals(selfPkg)) continue;
            String label = ri.loadLabel(pm).toString();
            apps.add(new AppEntry(label, pkg));
        }

        Collections.sort(apps, new Comparator<AppEntry>() {
            @Override
            public int compare(AppEntry a, AppEntry b) {
                return a.label.compareToIgnoreCase(b.label);
            }
        });

        final String[] labels = new String[apps.size()];
        for (int i = 0; i < apps.size(); i++) {
            AppEntry e = apps.get(i);
            labels[i] = pinned.contains(e.pkg) ? "★ " + e.label : e.label;
        }

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("All Apps (★ = pinned)");
        builder.setItems(labels, new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                final AppEntry chosen = apps.get(which);
                final boolean isPinned = pinned.contains(chosen.pkg);
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle(chosen.label)
                        .setItems(new String[]{
                                "Open app",
                                isPinned ? "Unpin from Home" : "Pin to Home"
                        }, new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface d, int action) {
                                if (action == 0) {
                                    Intent launch = pm.getLaunchIntentForPackage(chosen.pkg);
                                    if (launch != null) {
                                        startActivity(launch);
                                    }
                                } else {
                                    togglePin(chosen.pkg, chosen.label, !isPinned);
                                }
                            }
                        })
                        .show();
            }
        });
        builder.setNegativeButton("Close", null);
        builder.show();
    }

    private Set<String> getPinnedPackages() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        Set<String> saved = prefs.getStringSet(KEY_PINNED, null);
        return saved == null ? new HashSet<String>() : new HashSet<String>(saved);
    }

    private void togglePin(String pkg, String label, boolean pin) {
        Set<String> pinned = getPinnedPackages();
        if (pin) {
            pinned.add(pkg);
            Toast.makeText(this, "Pinned " + label, Toast.LENGTH_SHORT).show();
        } else {
            pinned.remove(pkg);
            Toast.makeText(this, "Unpinned " + label, Toast.LENGTH_SHORT).show();
        }
        getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                .edit()
                .putStringSet(KEY_PINNED, pinned)
                .apply();
        refreshPinnedApps();
    }

    private void openIntent(Intent intent, String fallbackMsg) {
        try {
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(this, fallbackMsg, Toast.LENGTH_SHORT).show();
        }
    }

    private TextView makeTile(String title, String subtitle, boolean primary, int heightPx) {
        TextView tv = new TextView(this);
        tv.setText(title + "\n" + subtitle);
        tv.setTextColor(TEXT_PRIMARY);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, primary ? 22 : 16);
        tv.setLineSpacing(dp(4), 1.0f);
        tv.setGravity(Gravity.CENTER_VERTICAL);
        tv.setPadding(dp(24), dp(14), dp(24), dp(14));

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(primary ? TILE_PRIMARY_BG : TILE_BG);
        bg.setCornerRadius(dp(10));
        bg.setStroke(dp(primary ? 2 : 1), primary ? TILE_PRIMARY_BORDER : TILE_BORDER);
        tv.setBackground(bg);

        tv.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, heightPx));
        return tv;
    }

    private TextView makeSmallTile(String label, View.OnClickListener listener) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(ACCENT);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        tv.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(12), dp(18), dp(12), dp(18));

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(TILE_BG);
        bg.setCornerRadius(dp(8));
        bg.setStroke(dp(1), TILE_BORDER);
        tv.setBackground(bg);
        tv.setOnClickListener(listener);
        return tv;
    }

    private LinearLayout.LayoutParams weightedParams(float weight, int left, int right) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, weight);
        lp.leftMargin = left;
        lp.rightMargin = right;
        return lp;
    }

    private void addSpacer(LinearLayout parent, int heightDp) {
        View spacer = new View(this);
        spacer.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(heightDp)));
        parent.addView(spacer);
    }

    private int dp(int value) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, value, getResources().getDisplayMetrics()));
    }

    private static class AppEntry {
        final String label;
        final String pkg;

        AppEntry(String label, String pkg) {
            this.label = label;
            this.pkg = pkg;
        }
    }
}
