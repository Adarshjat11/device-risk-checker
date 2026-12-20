package com.bugsmirror.riskchecker;

public class Finding {
    public final String id;
    public final String severity;
    public final String title;
    public final String details;

    public Finding(String id, String severity, String title, String details) {
        this.id = id;
        this.severity = severity;
        this.title = title;
        this.details = details;
    }
}
