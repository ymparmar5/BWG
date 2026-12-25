package com.example.focus.ui;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.example.focus.R;
import com.example.focus.data.FocusPreferences;
import com.example.focus.engine.WebBlockerEngine;
import com.example.focus.util.ThemeHelper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Checkbox selector for user-chosen blocked websites (just like Manage Blocked Apps).
 * Normalizes any pasted URL/subdomain to its main canonical domain and automatically
 * blocks all subdomains & short/mirror domains (especially Instagram, Facebook, WhatsApp).
 */
public class BlockedSitesActivity extends AppCompatActivity {

    private FocusPreferences prefs;
    private int primaryColor;
    private int secondaryColor;
    private int dividerColor;
    private String searchQuery = "";

    private TextView tvSummary;
    private LinearLayout containerPopular;
    private LinearLayout containerCustom;
    private TextView tvCustomEmpty;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        prefs = new FocusPreferences(this);
        ThemeHelper.applyTheme(this, prefs.isDarkMode());
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_blocked_sites);

        primaryColor = resolveColor(android.R.attr.textColorPrimary, R.color.theme_text_dark);
        secondaryColor = resolveColor(android.R.attr.textColorSecondary, R.color.theme_subtext_dark);
        dividerColor = resolveColor(R.attr.focusDividerColor, R.color.theme_divider_dark);

        ImageView btnBack = findViewById(R.id.btn_sites_back);
        btnBack.setColorFilter(primaryColor);
        btnBack.setOnClickListener(v -> finish());

        findViewById(R.id.btn_sites_add).setOnClickListener(v -> showAddSiteDialog());

        EditText searchInput = findViewById(R.id.input_sites_search);
        searchInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                searchQuery = s != null ? s.toString().trim().toLowerCase(Locale.US) : "";
                renderLists();
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        tvSummary = findViewById(R.id.tv_sites_summary);
        containerPopular = findViewById(R.id.container_popular_sites);
        containerCustom = findViewById(R.id.container_custom_sites);
        tvCustomEmpty = findViewById(R.id.tv_custom_sites_empty);
    }

    @Override
    protected void onResume() {
        super.onResume();
        renderLists();
    }

    private void renderLists() {
        Set<String> rawBlocked = prefs.getCustomBlockedDomains();
        Set<String> normalizedBlocked = new HashSet<>();
        for (String s : rawBlocked) {
            normalizedBlocked.add(WebBlockerEngine.normalizeDomainInput(s));
        }

        tvSummary.setText(normalizedBlocked.size() + " site(s) blocked. Blocking a main domain also blocks subdomains & short links (m., web., ig.me, fb.watch, wa.me).");

        // 1. Popular site checklist
        containerPopular.removeAllViews();
        Set<String> popularDomains = new HashSet<>();
        List<String[]> visiblePopular = new ArrayList<>();
        for (String[] pair : WebBlockerEngine.POPULAR_SITES) {
            popularDomains.add(pair[1]);
            if (searchQuery.isEmpty()
                    || pair[0].toLowerCase(Locale.US).contains(searchQuery)
                    || pair[1].toLowerCase(Locale.US).contains(searchQuery)) {
                visiblePopular.add(pair);
            }
        }

        for (int i = 0; i < visiblePopular.size(); i++) {
            final String name = visiblePopular.get(i)[0];
            final String domain = visiblePopular.get(i)[1];
            Set<String> aliases = WebBlockerEngine.expandDomainAliases(domain);
            aliases.remove(domain);

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(10), 0, dp(10));

            CheckBox cb = new CheckBox(this);
            cb.setChecked(normalizedBlocked.contains(domain));
            cb.setOnCheckedChangeListener((b, checked) -> {
                if (checked) {
                    prefs.addCustomBlockedDomain(domain);
                } else {
                    prefs.removeCustomBlockedDomain(domain);
                }
                updateSummaryOnly();
            });
            row.addView(cb);

            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            cLp.setMarginStart(dp(6));
            col.setLayoutParams(cLp);

            TextView titleTv = new TextView(this);
            titleTv.setText(name);
            titleTv.setTextColor(primaryColor);
            titleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            titleTv.getPaint().setFakeBoldText(true);
            col.addView(titleTv);

            String sub = domain;
            if (!aliases.isEmpty()) {
                List<String> sortedAliases = new ArrayList<>(aliases);
                Collections.sort(sortedAliases);
                sub = domain + "  ·  also blocks " + TextUtils.join(", ", sortedAliases);
            }
            TextView subTv = new TextView(this);
            subTv.setText(sub);
            subTv.setTextColor(secondaryColor);
            subTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            col.addView(subTv);
            row.addView(col);

            row.setOnClickListener(v -> cb.setChecked(!cb.isChecked()));
            containerPopular.addView(row);

            if (i < visiblePopular.size() - 1) {
                View div = new View(this);
                div.setLayoutParams(new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        getResources().getDimensionPixelSize(R.dimen.divider_thickness)));
                div.setBackgroundColor(dividerColor);
                containerPopular.addView(div);
            }
        }

        // 2. Custom domains list
        containerCustom.removeAllViews();
        List<String> customList = new ArrayList<>();
        for (String domain : normalizedBlocked) {
            if (popularDomains.contains(domain)) continue;
            if (!searchQuery.isEmpty() && !domain.contains(searchQuery)) continue;
            customList.add(domain);
        }
        Collections.sort(customList);

        tvCustomEmpty.setVisibility(customList.isEmpty() ? View.VISIBLE : View.GONE);
        int pad = getResources().getDimensionPixelSize(R.dimen.space_md);
        int gap = getResources().getDimensionPixelSize(R.dimen.space_xs);

        for (String domain : customList) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackgroundResource(R.drawable.bg_list_row_glass);
            row.setPadding(pad, dp(10), dp(10), dp(10));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = gap;
            row.setLayoutParams(lp);

            TextView nameTv = new TextView(this);
            nameTv.setText(domain);
            nameTv.setTextColor(primaryColor);
            nameTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            nameTv.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(nameTv);

            TextView removeBtn = new TextView(this);
            removeBtn.setText("REMOVE");
            removeBtn.setTextColor(secondaryColor);
            removeBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            removeBtn.setPadding(dp(10), dp(6), dp(6), dp(6));
            removeBtn.setOnClickListener(v -> {
                prefs.removeCustomBlockedDomain(domain);
                renderLists();
                Toast.makeText(this, "Removed " + domain, Toast.LENGTH_SHORT).show();
            });
            row.addView(removeBtn);

            containerCustom.addView(row);
        }
    }

    private void updateSummaryOnly() {
        Set<String> normalized = new HashSet<>();
        for (String s : prefs.getCustomBlockedDomains()) {
            normalized.add(WebBlockerEngine.normalizeDomainInput(s));
        }
        tvSummary.setText(normalized.size() + " site(s) blocked. Blocking a main domain also blocks subdomains & short links (m., web., ig.me, fb.watch, wa.me).");
    }

    private void showAddSiteDialog() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = getResources().getDimensionPixelSize(R.dimen.space_lg);
        box.setPadding(pad, dp(12), pad, dp(4));

        EditText input = new EditText(this);
        input.setHint("Paste domain or URL (e.g. instagram.com)");
        input.setSingleLine(true);
        box.addView(input);

        new AlertDialog.Builder(this, R.style.Theme_Focus_Dialog)
                .setTitle("Add Blocked Site")
                .setMessage("Enter a main domain or paste any link — subdomains and short links are blocked automatically.")
                .setView(box)
                .setPositiveButton("Block", (d, w) -> {
                    String raw = input.getText() != null ? input.getText().toString().trim() : "";
                    String normalized = WebBlockerEngine.normalizeDomainInput(raw);
                    if (normalized.isEmpty()) {
                        Toast.makeText(this, "Enter a valid domain or keyword", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    prefs.addCustomBlockedDomain(normalized);
                    renderLists();
                    Toast.makeText(this, "Blocked " + normalized + " (and subdomains)", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private int resolveColor(int attrRes, int fallbackRes) {
        TypedValue tv = new TypedValue();
        if (getTheme().resolveAttribute(attrRes, tv, true)) {
            return tv.resourceId != 0 ? ContextCompat.getColor(this, tv.resourceId) : tv.data;
        }
        return ContextCompat.getColor(this, fallbackRes);
    }
}
