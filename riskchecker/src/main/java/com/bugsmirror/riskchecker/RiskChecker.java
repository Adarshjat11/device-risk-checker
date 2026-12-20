package com.bugsmirror.riskchecker;

import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.KeyguardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.accessibility.AccessibilityManager;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class RiskChecker {

    private static final String PERM_PREFIX = "android.permission.";
    private static final Map<String, String> CANONICAL_NAMES = new LinkedHashMap<>();
    private static final Map<String, List<String>> FRIENDLY_MAP = new LinkedHashMap<>();

    static {
        register("Camera", Collections.singletonList("android.permission.CAMERA"));
        register("Microphone", Collections.singletonList("android.permission.RECORD_AUDIO"));
        register("Location", Arrays.asList(
                "android.permission.ACCESS_FINE_LOCATION",
                "android.permission.ACCESS_COARSE_LOCATION"));
        register("Contacts", Collections.singletonList("android.permission.READ_CONTACTS"));
        register("SMS", Arrays.asList(
                "android.permission.READ_SMS",
                "android.permission.RECEIVE_SMS",
                "android.permission.SEND_SMS"));
        register("Phone", Arrays.asList(
                "android.permission.READ_PHONE_STATE",
                "android.permission.CALL_PHONE"));
        register("Draw over other apps", Collections.singletonList("android.permission.SYSTEM_ALERT_WINDOW"));
    }

    private static void register(String canonical, List<String> permissions) {
        String key = normalize(canonical);
        CANONICAL_NAMES.put(key, canonical);
        FRIENDLY_MAP.put(key, permissions);
    }

    private static String normalize(String s) {
        return s.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }

    private final Context appContext;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public RiskChecker(Context context) {
        this.appContext = context != null ? context.getApplicationContext() : null;
    }

    public void scan(final ScanCallback callback) {
        if (callback == null) return;
        executor.execute(() -> {
            RiskReport report = runAllChecks();
            mainHandler.post(() -> {
                try {
                    callback.onResult(report);
                } catch (Throwable ignored) {
                }
            });
        });
    }

    private RiskReport runAllChecks() {
        List<Finding> findings = new ArrayList<>();
        long scannedAt = System.currentTimeMillis();

        if (appContext == null) {
            findings.add(new Finding("CHECK_FAILED", "LOW", "Context unavailable", "Device scan could not access Context"));
                    // Bonus Check 1: Root / su binary check (LOW)
        try {
            String[] suPaths = {"/system/bin/su", "/system/xbin/su", "/sbin/su", "/system/app/Superuser.apk"};
            boolean isRooted = false;
            for (String p : suPaths) {
                if (new java.io.File(p).exists()) {
                    isRooted = true;
                    break;
                }
            }
            if (isRooted || (android.os.Build.TAGS != null && android.os.Build.TAGS.contains("test-keys"))) {
                findings.add(new Finding("ROOT_DETECTED", "LOW", "Root Indicators Detected", "Device shows signs of root access (su binary or test-keys)."));
            }
        } catch (Throwable t) {
            findings.add(new Finding("CHECK_FAILED", "LOW", "Check Failed", "ROOT_DETECTED check failed: " + t.getMessage()));
        }

        // Bonus Check 2: Emulator check (LOW)
        try {
            boolean isEmulator = (android.os.Build.FINGERPRINT != null && (android.os.Build.FINGERPRINT.startsWith("generic") || android.os.Build.FINGERPRINT.contains("emulator")))
                    || (android.os.Build.MODEL != null && (android.os.Build.MODEL.contains("Emulator") || android.os.Build.MODEL.contains("Android SDK built for")))
                    || (android.os.Build.HARDWARE != null && (android.os.Build.HARDWARE.contains("goldfish") || android.os.Build.HARDWARE.contains("ranchu")));
            if (isEmulator) {
                findings.add(new Finding("EMULATOR_DETECTED", "LOW", "Emulator Environment", "Device appears to be running on an Android emulator."));
            }
        } catch (Throwable t) {
            findings.add(new Finding("CHECK_FAILED", "LOW", "Check Failed", "EMULATOR_DETECTED check failed: " + t.getMessage()));
        }

        return new RiskReport(calculateScore(findings), scannedAt, findings);
        }

        // 1. Developer Options
        try {
            int dev = Settings.Global.getInt(appContext.getContentResolver(),
                    Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0);
            if (dev == 1) {
                findings.add(new Finding(
                        "DEVELOPER_OPTIONS_ON",
                        "MEDIUM",
                        "Developer options are on",
                        "Settings > System > Developer options"));
            }
        } catch (Throwable t) {
            findings.add(new Finding("CHECK_FAILED", "LOW", "Check failed",
                    "DEVELOPER_OPTIONS_ON check failed: " + t.getMessage()));
        }

        // 2. USB Debugging
        try {
            int adb = Settings.Global.getInt(appContext.getContentResolver(),
                    Settings.Global.ADB_ENABLED, 0);
            if (adb == 1) {
                findings.add(new Finding(
                        "USB_DEBUGGING_ON",
                        "MEDIUM",
                        "USB debugging is on",
                        "Settings > Developer options > USB debugging"));
            }
        } catch (Throwable t) {
            findings.add(new Finding("CHECK_FAILED", "LOW", "Check failed",
                    "USB_DEBUGGING_ON check failed: " + t.getMessage()));
        }

        // 3. Screen Lock
        try {
            KeyguardManager km = (KeyguardManager) appContext.getSystemService(Context.KEYGUARD_SERVICE);
            if (km == null) {
                throw new IllegalStateException("KeyguardManager unavailable");
            }
            if (!km.isDeviceSecure()) {
                findings.add(new Finding(
                        "NO_SCREEN_LOCK",
                        "MEDIUM",
                        "No screen lock set",
                        "Device has no PIN, pattern, or password"));
            }
        } catch (Throwable t) {
            findings.add(new Finding("CHECK_FAILED", "LOW", "Check failed",
                    "NO_SCREEN_LOCK check failed: " + t.getMessage()));
        }

        // 4. Accessibility Apps (ignore system apps & host app)
        try {
            AccessibilityManager am = (AccessibilityManager) appContext.getSystemService(Context.ACCESSIBILITY_SERVICE);
            PackageManager pm = appContext.getPackageManager();
            String hostPkg = appContext.getPackageName();
            if (am == null) {
                throw new IllegalStateException("AccessibilityManager unavailable");
            }
            List<AccessibilityServiceInfo> services = am.getEnabledAccessibilityServiceList(
                    AccessibilityServiceInfo.FEEDBACK_ALL_MASK);
            Set<String> appNames = new LinkedHashSet<>();
            if (services != null) {
                for (AccessibilityServiceInfo info : services) {
                    if (info.getResolveInfo() == null || info.getResolveInfo().serviceInfo == null) continue;
                    ServiceInfo si = info.getResolveInfo().serviceInfo;
                    ApplicationInfo ai = si.applicationInfo;
                    if (ai == null) continue;
                    if (hostPkg.equals(ai.packageName) || isSystemApp(ai)) continue;
                    CharSequence label = pm.getApplicationLabel(ai);
                    appNames.add(label != null ? label.toString() : ai.packageName);
                }
            }
            if (!appNames.isEmpty()) {
                findings.add(new Finding(
                        "ACCESSIBILITY_APPS",
                        "HIGH",
                        "Apps with accessibility service enabled",
                        String.join(", ", appNames)));
            }
        } catch (Throwable t) {
            findings.add(new Finding("CHECK_FAILED", "LOW", "Check failed",
                    "ACCESSIBILITY_APPS check failed: " + t.getMessage()));
        }

        // 5. Overlay Apps (ignore system apps & host app)
        try {
            PackageManager pm = appContext.getPackageManager();
            String hostPkg = appContext.getPackageName();
            List<PackageInfo> packages = pm.getInstalledPackages(PackageManager.GET_PERMISSIONS);
            Set<String> overlayApps = new LinkedHashSet<>();
            if (packages != null) {
                for (PackageInfo pi : packages) {
                    ApplicationInfo ai = pi.applicationInfo;
                    if (ai == null || hostPkg.equals(pi.packageName) || isSystemApp(ai)) continue;
                    if (pi.requestedPermissions == null) continue;
                    for (String perm : pi.requestedPermissions) {
                        if ("android.permission.SYSTEM_ALERT_WINDOW".equals(perm)) {
                            CharSequence label = pm.getApplicationLabel(ai);
                            overlayApps.add(label != null ? label.toString() : pi.packageName);
                            break;
                        }
                    }
                }
            }
            if (!overlayApps.isEmpty()) {
                findings.add(new Finding(
                        "OVERLAY_APPS",
                        "MEDIUM",
                        "Apps can draw over other apps",
                        String.join(", ", overlayApps)));
            }
        } catch (Throwable t) {
            findings.add(new Finding("CHECK_FAILED", "LOW", "Check failed",
                    "OVERLAY_APPS check failed: " + t.getMessage()));
        }

                // Bonus Check 1: Root / su binary check (LOW)
        try {
            String[] suPaths = {"/system/bin/su", "/system/xbin/su", "/sbin/su", "/system/app/Superuser.apk"};
            boolean isRooted = false;
            for (String p : suPaths) {
                if (new java.io.File(p).exists()) {
                    isRooted = true;
                    break;
                }
            }
            if (isRooted || (android.os.Build.TAGS != null && android.os.Build.TAGS.contains("test-keys"))) {
                findings.add(new Finding("ROOT_DETECTED", "LOW", "Root Indicators Detected", "Device shows signs of root access (su binary or test-keys)."));
            }
        } catch (Throwable t) {
            findings.add(new Finding("CHECK_FAILED", "LOW", "Check Failed", "ROOT_DETECTED check failed: " + t.getMessage()));
        }

        // Bonus Check 2: Emulator check (LOW)
        try {
            boolean isEmulator = (android.os.Build.FINGERPRINT != null && (android.os.Build.FINGERPRINT.startsWith("generic") || android.os.Build.FINGERPRINT.contains("emulator")))
                    || (android.os.Build.MODEL != null && (android.os.Build.MODEL.contains("Emulator") || android.os.Build.MODEL.contains("Android SDK built for")))
                    || (android.os.Build.HARDWARE != null && (android.os.Build.HARDWARE.contains("goldfish") || android.os.Build.HARDWARE.contains("ranchu")));
            if (isEmulator) {
                findings.add(new Finding("EMULATOR_DETECTED", "LOW", "Emulator Environment", "Device appears to be running on an Android emulator."));
            }
        } catch (Throwable t) {
            findings.add(new Finding("CHECK_FAILED", "LOW", "Check Failed", "EMULATOR_DETECTED check failed: " + t.getMessage()));
        }

        return new RiskReport(calculateScore(findings), scannedAt, findings);
    }

    public static int calculateScore(List<Finding> findings) {
        int score = 100;
        if (findings != null) {
            for (Finding f : findings) {
                if ("HIGH".equals(f.severity)) score -= 30;
                else if ("MEDIUM".equals(f.severity)) score -= 15;
                else if ("LOW".equals(f.severity)) score -= 5;
            }
        }
        return Math.max(0, score);
    }

    public PermissionResult getAppsByPermissions(List<String> labels) {
        try {
            if (appContext == null || labels == null || labels.isEmpty()) {
                return new PermissionResult(Collections.emptyList(), Collections.emptyList());
            }

            // Map each canonical/full label -> set of permissions
            Map<String, List<String>> targetLabels = new LinkedHashMap<>();
            List<String> unknownLabels = new ArrayList<>();

            for (String raw : labels) {
                if (raw == null) continue;
                String trimmed = raw.trim();
                if (trimmed.isEmpty()) continue;

                String norm = normalize(trimmed);
                if (FRIENDLY_MAP.containsKey(norm)) {
                    String canonical = CANONICAL_NAMES.get(norm);
                    targetLabels.put(canonical, FRIENDLY_MAP.get(norm));
                } else if (trimmed.startsWith(PERM_PREFIX) && trimmed.length() > PERM_PREFIX.length()) {
                    targetLabels.put(trimmed, Collections.singletonList(trimmed));
                } else {
                    unknownLabels.add(trimmed);
                }
            }

            if (targetLabels.isEmpty()) {
                return new PermissionResult(Collections.emptyList(), unknownLabels);
            }

            PackageManager pm = appContext.getPackageManager();
            List<PackageInfo> packages = pm.getInstalledPackages(PackageManager.GET_PERMISSIONS);
            List<AppInfo> matchedApps = new ArrayList<>();

            if (packages != null) {
                for (PackageInfo pi : packages) {
                    if (pi.requestedPermissions == null || pi.requestedPermissions.length == 0) continue;
                    Set<String> reqSet = new LinkedHashSet<>(Arrays.asList(pi.requestedPermissions));
                    List<String> matchedForApp = new ArrayList<>();

                    for (Map.Entry<String, List<String>> entry : targetLabels.entrySet()) {
                        for (String perm : entry.getValue()) {
                            if (reqSet.contains(perm)) {
                                matchedForApp.add(entry.getKey());
                                break;
                            }
                        }
                    }

                    if (!matchedForApp.isEmpty()) {
                        ApplicationInfo ai = pi.applicationInfo;
                        String name = (ai != null) ? pm.getApplicationLabel(ai).toString() : pi.packageName;
                        Drawable icon = null;
                        try {
                            if (ai != null) icon = pm.getApplicationIcon(ai);
                        } catch (Throwable ignored) {
                        }
                        boolean sys = (ai != null) && isSystemApp(ai);
                        matchedApps.add(new AppInfo(name, pi.packageName, icon, matchedForApp, sys));
                    }
                }
            }

            return new PermissionResult(matchedApps, unknownLabels);
        } catch (Throwable t) {
            return new PermissionResult(Collections.emptyList(), Collections.emptyList());
        }
    }

    public boolean openAppSettings(String packageName) {
        try {
            if (appContext == null || packageName == null || packageName.trim().isEmpty()) {
                return false;
            }
            // Verify package exists
            appContext.getPackageManager().getPackageInfo(packageName.trim(), 0);
            Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            intent.setData(Uri.fromParts("package", packageName.trim(), null));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            appContext.startActivity(intent);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private boolean isSystemApp(ApplicationInfo ai) {
        return (ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0
                || (ai.flags & ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0;
    }
}
