package com.fongmi.android.tv.ui.adapter;

import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.fongmi.android.tv.databinding.AdapterThemeBinding;
import com.fongmi.android.tv.ui.theme.Skin;
import com.fongmi.android.tv.utils.ResUtil;

public class ThemeAdapter extends RecyclerView.Adapter<ThemeAdapter.ViewHolder> {

    private final OnClickListener listener;
    private int selected;

    public ThemeAdapter(OnClickListener listener, int selected) {
        this.listener = listener;
        this.selected = selected;
    }

    public interface OnClickListener {

        void onItemClick(int id);
    }

    @Override
    public int getItemCount() {
        return Skin.COUNT;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new ViewHolder(AdapterThemeBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Skin skin = Skin.of(position);
        boolean checked = position == selected;
        holder.binding.preview.setBackground(previewBackground(skin, checked));
        holder.binding.strip.setBackground(gradient(skin));
        holder.binding.pill1.setBackground(block(skin, true));
        holder.binding.pill2.setBackground(block(skin, false));
        holder.binding.pill3.setBackground(block(skin, false));
        holder.binding.block1.setBackground(block(skin, true));
        holder.binding.block2.setBackground(block(skin, false));
        holder.binding.block3.setBackground(block(skin, false));
        holder.binding.name.setText(skin.name());
        holder.binding.name.setTextColor(checked ? 0xFF2B2620 : 0xFF6B645B);
        holder.binding.name.setTypeface(checked ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        holder.binding.root.setOnClickListener(v -> listener.onItemClick(position));
    }

    private GradientDrawable block(Skin skin, boolean active) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.RECTANGLE);
        drawable.setCornerRadius(ResUtil.dp2px(2));
        drawable.setColor(active ? skin.accent : 0x29FFFFFF);
        return drawable;
    }

    private GradientDrawable gradient(Skin skin) {
        GradientDrawable drawable = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, skin.gradient);
        drawable.setShape(GradientDrawable.RECTANGLE);
        drawable.setCornerRadius(ResUtil.dp2px(3));
        return drawable;
    }

    private GradientDrawable previewBackground(Skin skin, boolean checked) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.RECTANGLE);
        drawable.setCornerRadius(ResUtil.dp2px(12));
        drawable.setColor(skin.previewBg);
        drawable.setStroke(ResUtil.dp2px(checked ? 2 : 1), checked ? skin.accent : 0x26FFFFFF);
        return drawable;
    }

    static class ViewHolder extends RecyclerView.ViewHolder {

        private final AdapterThemeBinding binding;

        ViewHolder(@NonNull AdapterThemeBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
