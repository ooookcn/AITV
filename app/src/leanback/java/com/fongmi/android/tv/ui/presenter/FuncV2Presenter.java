package com.fongmi.android.tv.ui.presenter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.leanback.widget.Presenter;

import com.fongmi.android.tv.bean.Func;
import com.fongmi.android.tv.databinding.AdapterFuncV2Binding;

public class FuncV2Presenter extends Presenter {

    private final OnClickListener listener;

    public FuncV2Presenter(OnClickListener listener) {
        this.listener = listener;
    }

    public interface OnClickListener {
        void onItemClick(Func item);

        boolean onLongClick(Func item);
    }

    @NonNull
    @Override
    public Presenter.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent) {
        AdapterFuncV2Binding binding = AdapterFuncV2Binding.inflate(LayoutInflater.from(parent.getContext()), parent, false);
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull Presenter.ViewHolder viewHolder, Object object) {
        Func item = (Func) object;
        ViewHolder holder = (ViewHolder) viewHolder;
        holder.binding.text.setText(item.getText());
        holder.binding.text.setOnClickListener(v -> listener.onItemClick(item));
        holder.binding.text.setOnLongClickListener(v -> listener.onLongClick(item));
        holder.binding.getRoot().setOnClickListener(v -> listener.onItemClick(item));
        holder.binding.getRoot().setOnLongClickListener(v -> listener.onLongClick(item));
        // focus scale: 选中 1.1f，未选中 1.0f
        holder.binding.getRoot().setOnFocusChangeListener((v, hasFocus) -> {
            float scale = hasFocus ? 1.1f : 1.0f;
            v.setScaleX(scale);
            v.setScaleY(scale);
            holder.binding.indicator.setVisibility(hasFocus ? View.VISIBLE : View.INVISIBLE);
        });
    }

    @Override
    public void onUnbindViewHolder(@NonNull Presenter.ViewHolder viewHolder) {
    }

    public static class ViewHolder extends Presenter.ViewHolder {

        private final AdapterFuncV2Binding binding;

        public ViewHolder(@NonNull AdapterFuncV2Binding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
