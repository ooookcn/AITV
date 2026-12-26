package com.fongmi.android.tv.ui.adapter;

import android.graphics.Typeface;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.fongmi.android.tv.databinding.AdapterThemeBinding;
import com.fongmi.android.tv.ui.theme.TvSkin;

public class ThemeAdapter extends RecyclerView.Adapter<ThemeAdapter.ViewHolder> {

    private final OnClickListener listener;
    private int selected;

    public ThemeAdapter(OnClickListener listener, int selected) {
        this.listener = listener;
        this.selected = selected;
    }

    @Override
    public int getItemCount() {
        return TvSkin.COUNT;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new ViewHolder(AdapterThemeBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        TvSkin skin = TvSkin.of(position);
        boolean checked = position == selected;
        holder.binding.root.setBackground(skin.rowBackground());
        holder.binding.preview.setBackground(skin.previewBackground(checked));
        holder.binding.strip.setBackground(skin.previewStrip());
        holder.binding.pill1.setBackground(skin.previewBlock(true));
        holder.binding.pill2.setBackground(skin.previewBlock(false));
        holder.binding.pill3.setBackground(skin.previewBlock(false));
        holder.binding.block1.setBackground(skin.previewBlock(true));
        holder.binding.block2.setBackground(skin.previewBlock(false));
        holder.binding.block3.setBackground(skin.previewBlock(false));
        holder.binding.name.setText(skin.name());
        holder.binding.name.setTextColor(checked ? skin.accent : skin.text);
        holder.binding.name.setTypeface(checked ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        holder.binding.root.setOnClickListener(v -> listener.onItemClick(position));
    }

    public interface OnClickListener {

        void onItemClick(int id);
    }

    static class ViewHolder extends RecyclerView.ViewHolder {

        private final AdapterThemeBinding binding;

        ViewHolder(@NonNull AdapterThemeBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
