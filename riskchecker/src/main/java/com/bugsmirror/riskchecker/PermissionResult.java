package com.bugsmirror.riskchecker;

import java.util.Collections;
import java.util.List;

public class PermissionResult {
    public final List<AppInfo> apps;
    public final List<String> unknownLabels;

    public PermissionResult(List<AppInfo> apps, List<String> unknownLabels) {
        this.apps = apps != null ? Collections.unmodifiableList(apps) : Collections.emptyList();
        this.unknownLabels = unknownLabels != null ? Collections.unmodifiableList(unknownLabels) : Collections.emptyList();
    }
}
