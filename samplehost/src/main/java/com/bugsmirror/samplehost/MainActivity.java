package com.bugsmirror.samplehost;

import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bugsmirror.riskchecker.Finding;
import com.bugsmirror.riskchecker.PermissionResult;
import com.bugsmirror.riskchecker.RiskChecker;
import com.bugsmirror.riskchecker.RiskReport;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {

    private RiskChecker riskChecker;
    private final ExecutorService searchExecutor = Executors.newSingleThreadExecutor();
    private TextView tvScore, tvSearchStatus;
    private LinearLayout findingsContainer;
    private EditText etPermissions;
    private AppAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        riskChecker = new RiskChecker(this);

        Button btnScan = findViewById(R.id.btnScan);
        Button btnSearch = findViewById(R.id.btnSearch);
        tvScore = findViewById(R.id.tvScore);
        tvSearchStatus = findViewById(R.id.tvSearchStatus);
        findingsContainer = findViewById(R.id.findingsContainer);
        etPermissions = findViewById(R.id.etPermissions);
        RecyclerView rvApps = findViewById(R.id.rvApps);

        adapter = new AppAdapter(app -> {
            boolean opened = riskChecker.openAppSettings(app.packageName);
            if (!opened) {
                Toast.makeText(this, "Could not open settings for " + app.appName, Toast.LENGTH_SHORT).show();
            }
        });
        rvApps.setLayoutManager(new LinearLayoutManager(this));
        rvApps.setAdapter(adapter);

        btnScan.setOnClickListener(v -> {
            tvScore.setText("Scanning...");
            findingsContainer.removeAllViews();
            riskChecker.scan(this::displayReport);
        });

        btnSearch.setOnClickListener(v -> performSearch());
    }

    private void displayReport(RiskReport report) {
        tvScore.setText("Security Score: " + report.score + " / 100");
        findingsContainer.removeAllViews();

        if (report.findings.isEmpty()) {
            TextView tv = new TextView(this);
            tv.setText("No risks found.");
            tv.setTextColor(Color.parseColor("#2E7D32"));
            tv.setPadding(0, 6, 0, 6);
            findingsContainer.addView(tv);
            return;
        }

        for (Finding f : report.findings) {
            TextView tv = new TextView(this);
            tv.setText("[" + f.severity + "] " + f.title + "\n" + f.details);
            tv.setPadding(12, 8, 12, 8);
            if ("HIGH".equals(f.severity)) {
                tv.setTextColor(Color.parseColor("#C62828"));
            } else if ("MEDIUM".equals(f.severity)) {
                tv.setTextColor(Color.parseColor("#EF6C00"));
            } else {
                tv.setTextColor(Color.parseColor("#455A64"));
            }
            findingsContainer.addView(tv);
        }
    }

    private void performSearch() {
        String input = etPermissions.getText().toString().trim();
        if (input.isEmpty()) {
            adapter.setItems(new ArrayList<>());
            tvSearchStatus.setVisibility(View.VISIBLE);
            tvSearchStatus.setText("Please enter at least one permission (e.g., Camera, SMS).");
            return;
        }

        String[] parts = input.split(",");
        List<String> labels = new ArrayList<>();
        for (String p : parts) {
            if (!p.trim().isEmpty()) labels.add(p.trim());
        }

        tvSearchStatus.setVisibility(View.VISIBLE);
        tvSearchStatus.setText("Searching apps...");

        searchExecutor.execute(() -> {
            PermissionResult result = riskChecker.getAppsByPermissions(labels);
            runOnUiThread(() -> {
                adapter.setItems(result.apps);
                if (!result.unknownLabels.isEmpty()) {
                    tvSearchStatus.setVisibility(View.VISIBLE);
                    tvSearchStatus.setText("Not recognised: " + String.join(", ", result.unknownLabels));
                } else if (result.apps.isEmpty()) {
                    tvSearchStatus.setVisibility(View.VISIBLE);
                    tvSearchStatus.setText("No matching apps found.");
                } else {
                    tvSearchStatus.setVisibility(View.GONE);
                }
            });
        });
    }
}
