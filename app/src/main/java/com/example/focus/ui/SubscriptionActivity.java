package com.example.focus.ui;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.example.focus.R;
import com.example.focus.data.FocusPreferences;
import com.example.focus.engine.SubscriptionEngine;
import com.example.focus.engine.SubscriptionEngine.PlanOption;
import com.example.focus.engine.SubscriptionEngine.SubscriptionState;
import com.example.focus.util.ThemeHelper;

import java.util.List;
import java.util.Random;

/**
 * Static subscription checkout & username viewer.
 * Tapping "Complete Payment (Demo)" immediately marks the user as Paid locally
 * and generates a friendly unique username (ready to swap to backend + billing later).
 */
public class SubscriptionActivity extends AppCompatActivity {

    private FocusPreferences prefs;
    private boolean isDarkMode;
    private String selectedPlanId = SubscriptionEngine.PLAN_YEARLY;
    private int colorPrimary;
    private int colorSecondary;
    private int colorDivider;

    private TextView tvStatusTitle;
    private TextView tvStatusSubtitle;
    private View sectionPaid;
    private View sectionPlans;
    private TextView tvUsername;
    private TextView tvValidity;
    private LinearLayout containerPlans;
    private Button btnComplete;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        prefs = new FocusPreferences(this);
        isDarkMode = prefs.isDarkMode();
        ThemeHelper.applyTheme(this, isDarkMode);
        super.onCreate(savedInstanceState);

        PageLayoutHelper.bind(this, R.layout.activity_subscription, "Subscription", null, null);

        colorPrimary = resolveColor(android.R.attr.textColorPrimary, R.color.theme_text_dark);
        colorSecondary = resolveColor(android.R.attr.textColorSecondary, R.color.theme_subtext_dark);
        colorDivider = resolveColor(R.attr.focusDividerColor, R.color.theme_divider_dark);

        tvStatusTitle = findViewById(R.id.tv_sub_status_title);
        tvStatusSubtitle = findViewById(R.id.tv_sub_status_subtitle);
        sectionPaid = findViewById(R.id.section_sub_paid);
        sectionPlans = findViewById(R.id.section_sub_plans);
        tvUsername = findViewById(R.id.tv_sub_username);
        tvValidity = findViewById(R.id.tv_sub_validity);
        containerPlans = findViewById(R.id.container_sub_plan_rows);
        btnComplete = findViewById(R.id.btn_sub_complete_payment);

        tvUsername.setOnClickListener(v -> copyUsername());
        btnComplete.setOnClickListener(v -> completeDemoPayment());
        findViewById(R.id.btn_sub_reset_free).setOnClickListener(v -> confirmResetToFree());
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (isDarkMode != prefs.isDarkMode()) {
            recreate();
            return;
        }
        render();
    }

    private void render() {
        long now = System.currentTimeMillis();
        SubscriptionState state = prefs.getSubscriptionState();
        boolean active = state.isActive(now);

        if (active) {
            tvStatusTitle.setText("Paid · " + state.planName);
            tvStatusSubtitle.setText("Payment completed (static demo mode).");
            sectionPaid.setVisibility(View.VISIBLE);
            sectionPlans.setVisibility(View.GONE);
            tvUsername.setText(state.getDisplayHandle());
            tvValidity.setText(state.getFormattedExpiry());
        } else {
            tvStatusTitle.setText("Free Plan");
            tvStatusSubtitle.setText("Select a plan and complete payment to unlock Paid status and generate your unique username.");
            sectionPaid.setVisibility(View.GONE);
            sectionPlans.setVisibility(View.VISIBLE);
            renderPlanRows();
            PlanOption chosen = SubscriptionEngine.findPlan(selectedPlanId);
            btnComplete.setText("Pay " + chosen.priceLabel + " (Demo)");
        }
    }

    private void renderPlanRows() {
        containerPlans.removeAllViews();
        List<PlanOption> plans = SubscriptionEngine.getPlans();
        int padV = dimenPx(R.dimen.space_md);

        for (int i = 0; i < plans.size(); i++) {
            final PlanOption plan = plans.get(i);
            boolean selected = plan.id.equals(selectedPlanId);

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackgroundResource(R.drawable.bg_flat_row_press);
            row.setPadding(0, padV, 0, padV);
            row.setClickable(true);
            row.setFocusable(true);
            row.setOnClickListener(v -> {
                selectedPlanId = plan.id;
                render();
            });

            TextView marker = new TextView(this);
            marker.setText(selected ? "●" : "○");
            marker.setTextColor(selected ? colorPrimary : colorSecondary);
            marker.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            marker.setPadding(0, 0, dimenPx(R.dimen.space_md), 0);
            row.addView(marker);

            LinearLayout textCol = new LinearLayout(this);
            textCol.setOrientation(LinearLayout.VERTICAL);
            textCol.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            TextView nameTv = new TextView(this);
            nameTv.setText(plan.name);
            nameTv.setTextColor(colorPrimary);
            nameTv.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_body));
            nameTv.getPaint().setFakeBoldText(selected);
            textCol.addView(nameTv);

            TextView subTv = new TextView(this);
            subTv.setText(plan.subtitle);
            subTv.setTextColor(colorSecondary);
            subTv.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_caption));
            textCol.addView(subTv);
            row.addView(textCol);

            TextView priceTv = new TextView(this);
            priceTv.setText(plan.priceLabel);
            priceTv.setTextColor(selected ? colorPrimary : colorSecondary);
            priceTv.setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(R.dimen.text_chip));
            priceTv.getPaint().setFakeBoldText(selected);
            row.addView(priceTv);

            containerPlans.addView(row);

            if (i < plans.size() - 1) {
                View div = new View(this);
                div.setLayoutParams(new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, dimenPx(R.dimen.divider_thickness)));
                div.setBackgroundColor(colorDivider);
                containerPlans.addView(div);
            }
        }
    }

    private void completeDemoPayment() {
        SubscriptionState existing = prefs.getSubscriptionState();
        SubscriptionState next = SubscriptionEngine.completeStaticPurchase(
                selectedPlanId,
                existing.username,
                System.currentTimeMillis(),
                new Random()
        );
        prefs.setSubscriptionStateJson(next.toJson().toString());
        Toast.makeText(this, "Payment completed · " + next.getDisplayHandle(), Toast.LENGTH_LONG).show();
        render();
    }

    private void copyUsername() {
        SubscriptionState state = prefs.getSubscriptionState();
        if (state.username.isEmpty()) return;
        ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText("Focus Username", state.getDisplayHandle()));
            Toast.makeText(this, "Copied " + state.getDisplayHandle(), Toast.LENGTH_SHORT).show();
        }
    }

    private void confirmResetToFree() {
        new AlertDialog.Builder(this, R.style.Theme_Focus_Dialog)
                .setTitle("Reset to Free?")
                .setMessage("Clears the local demo subscription and username so you can test checkout again.")
                .setPositiveButton("Reset", (d, w) -> {
                    prefs.clearSubscriptionState();
                    render();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private int dimenPx(int dimenRes) {
        return getResources().getDimensionPixelSize(dimenRes);
    }

    private int resolveColor(int attrRes, int fallbackRes) {
        TypedValue tv = new TypedValue();
        if (getTheme().resolveAttribute(attrRes, tv, true)) {
            return tv.resourceId != 0 ? ContextCompat.getColor(this, tv.resourceId) : tv.data;
        }
        return ContextCompat.getColor(this, fallbackRes);
    }
}
