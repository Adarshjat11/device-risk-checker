package com.bugsmirror.riskchecker;

import android.graphics.drawable.Drawable;
import java.util.Collections;
import java.util.List;

public class AppInfo {
    public final String appName;
    public final String packageName;
    public final Drawable icon;
    public final List<String> matchedLabels;
    public final boolean isSystemApp;

    public AppInfo(String appName, String packageName, Drawable icon,
                   List<String> matchedLabels, boolean isSystemApp) {
        this.appName = appName;
        this.packageName = packageName;
        this.icon = icon;
        this.matchedLabels = matchedLabels != null
                ? Collections.unmodifiableList(matchedLabels)
                : Collections.emptyList();
        this.isSystemApp = isSystemApp;
    }
}
