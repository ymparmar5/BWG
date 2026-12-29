package com.example.focus.ui;

import android.app.Activity;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.LayoutRes;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.example.focus.R;

/**
 * Binds any screen's inner layout into the single shared flat page shell (layout_base_page.xml).
 */
public final class PageLayoutHelper {

    public final ImageView backButton;
    public final TextView titleView;
    public final TextView actionView;
    public final FrameLayout contentContainer;

    private PageLayoutHelper(ImageView backButton,
                             TextView titleView,
                             TextView actionView,
                             FrameLayout contentContainer) {
        this.backButton = backButton;
        this.titleView = titleView;
        this.actionView = actionView;
        this.contentContainer = contentContainer;
    }

    public static PageLayoutHelper bind(Activity activity,
                                        @LayoutRes int bodyLayoutRes,
                                        String title,
                                        @Nullable String actionLabel,
                                        @Nullable View.OnClickListener onActionClick) {
        activity.setContentView(R.layout.layout_base_page);

        ImageView back = activity.findViewById(R.id.page_back);
        TextView titleTv = activity.findViewById(R.id.page_title);
        TextView actionTv = activity.findViewById(R.id.page_action);
        FrameLayout container = activity.findViewById(R.id.page_content_container);

        int primaryColor = resolveColor(activity, android.R.attr.textColorPrimary, R.color.theme_text_dark);
        back.setColorFilter(primaryColor);
        back.setOnClickListener(v -> activity.finish());
        titleTv.setText(title);

        if (actionLabel != null && !actionLabel.isEmpty()) {
            actionTv.setVisibility(View.VISIBLE);
            actionTv.setText(actionLabel);
            actionTv.setOnClickListener(onActionClick);
        } else {
            actionTv.setVisibility(View.GONE);
            actionTv.setOnClickListener(null);
        }

        if (bodyLayoutRes != 0) {
            LayoutInflater.from(activity).inflate(bodyLayoutRes, container, true);
        }

        // Keep content comfortably centered on tablets / wide landscape screens (>640dp).
        int screenWidthDp = activity.getResources().getConfiguration().screenWidthDp;
        if (screenWidthDp >= 640) {
            float density = activity.getResources().getDisplayMetrics().density;
            int maxWidthPx = Math.round(600f * density);
            int padH = Math.max(0, (Math.round(screenWidthDp * density) - maxWidthPx) / 2);
            View header = activity.findViewById(R.id.page_header);
            if (header != null) {
                header.setPadding(padH + header.getPaddingStart(), header.getPaddingTop(),
                        padH + header.getPaddingEnd(), header.getPaddingBottom());
            }
            container.setPadding(padH, container.getPaddingTop(), padH, container.getPaddingBottom());
        }

        return new PageLayoutHelper(back, titleTv, actionTv, container);
    }

    public void setActionText(String text) {
        if (text != null && !text.isEmpty()) {
            actionView.setVisibility(View.VISIBLE);
            actionView.setText(text);
        } else {
            actionView.setVisibility(View.GONE);
        }
    }

    private static int resolveColor(Activity activity, int attrRes, int fallbackRes) {
        TypedValue tv = new TypedValue();
        if (activity.getTheme().resolveAttribute(attrRes, tv, true)) {
            return tv.resourceId != 0 ? ContextCompat.getColor(activity, tv.resourceId) : tv.data;
        }
        return ContextCompat.getColor(activity, fallbackRes);
    }
}
