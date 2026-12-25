package com.example.focus.ui;

import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.focus.R;
import com.example.focus.data.FocusPreferences;
import com.example.focus.model.AppItem;

import java.util.ArrayList;
import java.util.List;

public class FavoritesAdapter extends RecyclerView.Adapter<FavoritesAdapter.ViewHolder> {

    public interface OnFavoriteClickListener {
        void onFavoriteClick(AppItem app);
        void onFavoriteLongClick(AppItem app);
    }

    private final List<AppItem> favorites = new ArrayList<>();
    private final OnFavoriteClickListener listener;
    private boolean isDarkMode = true;
    private int alignment = FocusPreferences.ALIGN_LEFT;
    private int textSizeSp = 22;
    private int verticalPaddingDp = 10;

    public FavoritesAdapter(OnFavoriteClickListener listener) {
        this.listener = listener;
    }

    public void setDarkMode(boolean darkMode) {
        this.isDarkMode = darkMode;
        notifyDataSetChanged();
    }

    public void setStyle(int alignment, int textSizeSp, int verticalPaddingDp) {
        this.alignment = alignment;
        this.textSizeSp = textSizeSp;
        this.verticalPaddingDp = verticalPaddingDp;
        notifyDataSetChanged();
    }

    public void setFavorites(List<AppItem> list) {
        favorites.clear();
        if (list != null) {
            favorites.addAll(list);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_favorite, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        AppItem app = favorites.get(position);
        TextView tv = holder.favoriteLabel;
        float density = tv.getResources().getDisplayMetrics().density;

        tv.setText(app.getDisplayLabel());
        tv.setTextColor(isDarkMode ? 0xFFFFFFFF : 0xFF111111);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp);

        int padV = Math.round(verticalPaddingDp * density);
        int padH = Math.round(12 * density);
        tv.setPadding(padH, padV, padH, padV);

        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) tv.getLayoutParams();
        if (alignment == FocusPreferences.ALIGN_CENTER) {
            lp.gravity = Gravity.CENTER_HORIZONTAL;
        } else if (alignment == FocusPreferences.ALIGN_RIGHT) {
            lp.gravity = Gravity.END;
        } else {
            lp.gravity = Gravity.START;
        }
        tv.setLayoutParams(lp);

        tv.setOnClickListener(v -> {
            if (listener != null) listener.onFavoriteClick(app);
        });
        tv.setOnLongClickListener(v -> {
            if (listener != null) listener.onFavoriteLongClick(app);
            return true;
        });
    }

    @Override
    public int getItemCount() {
        return favorites.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView favoriteLabel;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            favoriteLabel = itemView.findViewById(R.id.favorite_label);
        }
    }
}
