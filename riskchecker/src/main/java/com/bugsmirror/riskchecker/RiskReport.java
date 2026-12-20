package com.bugsmirror.riskchecker;

import org.json.JSONArray;
import org.json.JSONObject;
import java.util.Collections;
import java.util.List;

public class RiskReport {
    public final int score;
    public final long scannedAt;
    public final List<Finding> findings;

    public RiskReport(int score, long scannedAt, List<Finding> findings) {
        this.score = score;
        this.scannedAt = scannedAt;
        this.findings = findings != null ? Collections.unmodifiableList(findings) : Collections.emptyList();
    }

    public String toJson() {
        try {
            JSONObject root = new JSONObject();
            root.put("score", score);
            root.put("scannedAt", scannedAt);

            JSONArray arr = new JSONArray();
            for (Finding f : findings) {
                JSONObject obj = new JSONObject();
                obj.put("id", f.id);
                obj.put("severity", f.severity);
                obj.put("title", f.title);
                obj.put("details", f.details);
                arr.put(obj);
            }
            root.put("findings", arr);
            return root.toString();
        } catch (Throwable t) {
            return "{\"score\":" + score + ",\"scannedAt\":" + scannedAt + ",\"findings\":[]}";
        }
    }
}
