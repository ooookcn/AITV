package com.fongmi.android.tv.ui.adapter;

import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.fongmi.android.tv.R;
import com.fongmi.android.tv.api.config.CatMd5;
import com.fongmi.android.tv.bean.Config;
import com.fongmi.android.tv.databinding.AdapterApiManagerBinding;

import java.util.List;

public class ApiManagerAdapter extends RecyclerView.Adapter<ApiManagerAdapter.ViewHolder> {

    private final OnClickListener listener;
    private List<Config> mItems;
    private String currentUrl;

    public ApiManagerAdapter(OnClickListener listener) {
        this.listener = listener;
    }

    public interface OnClickListener {

        void onSelect(Config item);

        void onDelete(Config item);

        default void onConfig(Config item) {
        }
    }

    public ApiManagerAdapter load(int type, String currentUrl) {
        this.currentUrl = currentUrl;
        this.mItems = Config.getAll(type);
        notifyDataSetChanged();
        return this;
    }

    public int getCount() {
        return mItems == null ? 0 : mItems.size();
    }

    public void remove(Config item) {
        if (mItems == null) return;
        int position = mItems.indexOf(item);
        if (position == -1) return;
        item.delete();
        mItems.remove(position);
        notifyItemRemoved(position);
        notifyItemRangeChanged(Math.max(0, position - 1), mItems.size() - position + 1);
    }

    public void add(Config item) {
        if (mItems == null) return;
        mItems.add(item);
        notifyItemInserted(mItems.size() - 1);
    }

    @Override
    public int getItemCount() {
        return mItems == null ? 0 : mItems.size();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new ViewHolder(AdapterApiManagerBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Config item = mItems.get(position);
        boolean selected = TextUtils.equals(item.getUrl(), currentUrl);
        String name = TextUtils.isEmpty(item.getName()) ? holder.binding.getRoot().getContext().getString(R.string.api_mgr_name_default, position + 1) : item.getName();
        holder.binding.name.setText(name);
        holder.binding.url.setText(item.getUrl());
        holder.binding.radio.setImageResource(selected ? R.drawable.ic_api_check_circle : R.drawable.ic_api_radio);
        holder.binding.radio.setAlpha(selected ? 1f : 0.55f);
        holder.binding.name.setTextColor(selected ? 0xFF2EBDFF : 0xFF202326);
        holder.binding.currentTag.setVisibility(selected ? android.view.View.VISIBLE : android.view.View.GONE);
        holder.binding.getRoot().setBackgroundResource(selected ? R.drawable.bg_api_item_selected : R.drawable.bg_api_item);
        holder.binding.getRoot().setActivated(selected);
        holder.binding.getRoot().setOnClickListener(v -> listener.onSelect(item));
        holder.binding.delete.setOnClickListener(v -> listener.onDelete(item));
        boolean cat = CatMd5.isMd5Url(item.getUrl());
        holder.binding.btnConfig.setVisibility(cat ? View.VISIBLE : View.GONE);
        holder.binding.btnConfig.setOnClickListener(v -> listener.onConfig(item));
    }

    static class ViewHolder extends RecyclerView.ViewHolder {

        private final AdapterApiManagerBinding binding;

        ViewHolder(@NonNull AdapterApiManagerBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
