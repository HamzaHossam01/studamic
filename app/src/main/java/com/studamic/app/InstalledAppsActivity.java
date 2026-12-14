package com.studamic.app;

import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.studamic.app.data.Prefs;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class InstalledAppsActivity extends com.studamic.app.ui.StudamicActivity {

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(com.studamic.app.util.AppLocale.wrap(base));
    }

    public static final String EXTRA_MODE = "mode";
    public static final String MODE_BLOCK = "block";
    public static final String MODE_ALLOW = "allow";

    private static class AppEntry {
        String label;
        String pkg;
    }

    private final List<AppEntry> all = new ArrayList<>();
    private final List<AppEntry> shown = new ArrayList<>();
    private Set<String> selected;
    private Prefs prefs;
    private String mode = MODE_BLOCK;
    private Adapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_installed_apps);
        com.studamic.app.ui.Ui.padForSystemBar(findViewById(R.id.apps_list));
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        prefs = new Prefs(this);
        if (getIntent() != null && MODE_ALLOW.equals(getIntent().getStringExtra(EXTRA_MODE))) {
            mode = MODE_ALLOW;
        }
        findViewById(R.id.screen_back).setOnClickListener(v -> finish());
        ((TextView) findViewById(R.id.apps_screen_title)).setText(MODE_ALLOW.equals(mode)
                ? R.string.apps_title_allow
                : R.string.apps_title_block);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle(MODE_ALLOW.equals(mode)
                    ? R.string.apps_title_allow
                    : R.string.apps_title_block);
        }
        selected = new LinkedHashSet<>(MODE_ALLOW.equals(mode)
                ? prefs.allowedPackages()
                : prefs.blockedPackages());
        loadApps();

        RecyclerView list = findViewById(R.id.apps_list);
        list.setLayoutManager(new LinearLayoutManager(this));
        adapter = new Adapter();
        list.setAdapter(adapter);

        EditText search = findViewById(R.id.app_search);
        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                filter(s.toString());
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
        filter("");
    }

    private void loadApps() {
        PackageManager pm = getPackageManager();
        Intent intent = new Intent(Intent.ACTION_MAIN);
        intent.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> resolved = pm.queryIntentActivities(intent, 0);
        for (ResolveInfo info : resolved) {
            String pkg = info.activityInfo.packageName;
            if (pkg.equals(getPackageName())) {
                continue;
            }
            AppEntry e = new AppEntry();
            e.label = info.loadLabel(pm).toString();
            e.pkg = pkg;
            boolean duplicate = false;
            for (AppEntry existing : all) {
                if (existing.pkg.equals(pkg)) {
                    duplicate = true;
                    break;
                }
            }
            if (!duplicate) {
                all.add(e);
            }
        }
        Collections.sort(all, new Comparator<AppEntry>() {
            @Override
            public int compare(AppEntry a, AppEntry b) {
                return a.label.compareToIgnoreCase(b.label);
            }
        });
    }

    private void filter(String query) {
        shown.clear();
        String q = query.trim().toLowerCase();
        for (AppEntry e : all) {
            if (q.isEmpty() || e.label.toLowerCase().contains(q) || e.pkg.toLowerCase().contains(q)) {
                shown.add(e);
            }
        }
        if (adapter != null) {
            adapter.notifyDataSetChanged();
        }
        findViewById(R.id.apps_empty).setVisibility(shown.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void persist() {
        if (MODE_ALLOW.equals(mode)) {
            prefs.setAllowedPackages(selected);
        } else {
            prefs.setBlockedPackages(selected);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        persist();
    }

    @Override
    public boolean onSupportNavigateUp() {
        persist();
        finish();
        return true;
    }

    private class Adapter extends RecyclerView.Adapter<Adapter.Holder> {

        class Holder extends RecyclerView.ViewHolder {
            final CheckBox check;
            final TextView label;
            final TextView pkg;

            Holder(View v) {
                super(v);
                check = v.findViewById(R.id.app_check);
                label = v.findViewById(R.id.app_label);
                pkg = v.findViewById(R.id.app_package);
            }
        }

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_app, parent, false);
            return new Holder(v);
        }

        @Override
        public void onBindViewHolder(@NonNull Holder holder, int position) {
            final AppEntry e = shown.get(position);
            holder.label.setText(e.label);
            holder.pkg.setText(e.pkg);
            holder.check.setOnCheckedChangeListener(null);
            holder.check.setChecked(selected.contains(e.pkg));
            holder.check.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (isChecked) {
                    selected.add(e.pkg);
                } else {
                    selected.remove(e.pkg);
                }
                persist();
            });
            holder.itemView.setOnClickListener(v -> holder.check.setChecked(!holder.check.isChecked()));
        }

        @Override
        public int getItemCount() {
            return shown.size();
        }
    }
}
