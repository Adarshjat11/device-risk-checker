package com.bugsmirror.samplehost;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.bugsmirror.riskchecker.AppInfo;
import java.util.ArrayList;
import java.util.List;

public class AppAdapter extends RecyclerView.Adapter<AppAdapter.ViewHolder> {

    public interface OnAppClickListener {
        void onAppClick(AppInfo app);
    }

    private final List<AppInfo> items = new ArrayList<>();
    private final OnAppClickListener listener;

    public AppAdapter(OnAppClickListener listener) {
        this.listener = listener;
    }

    public void setItems(List<AppInfo> newItems) {
        items.clear();
        if (newItems != null) items.addAll(newItems);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_app, parent, false);
        return new ViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder h, int position) {
        AppInfo app = items.get(position);
        h.tvAppName.setText(app.appName);
        h.tvPackage.setText(app.packageName);
        h.tvMatched.setText("Matched: " + String.join(", ", app.matchedLabels));
        h.tvSystemTag.setVisibility(app.isSystemApp ? View.VISIBLE : View.GONE);
        if (app.icon != null) {
            h.ivIcon.setImageDrawable(app.icon);
        } else {
            h.ivIcon.setImageResource(android.R.drawable.sym_def_app_icon);
        }
        h.itemView.setOnClickListener(v -> listener.onAppClick(app));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        ImageView ivIcon;
        TextView tvAppName, tvSystemTag, tvPackage, tvMatched;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            ivIcon = itemView.findViewById(R.id.ivIcon);
            tvAppName = itemView.findViewById(R.id.tvAppName);
            tvSystemTag = itemView.findViewById(R.id.tvSystemTag);
            tvPackage = itemView.findViewById(R.id.tvPackage);
            tvMatched = itemView.findViewById(R.id.tvMatched);
        }
    }
}
