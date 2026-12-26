package com.fongmi.android.tv.ui.adapter;

import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.fongmi.android.tv.R;
import com.fongmi.android.tv.bean.Class;
import com.fongmi.android.tv.bean.Result;
import com.fongmi.android.tv.databinding.AdapterTypeBinding;
import com.fongmi.android.tv.ui.theme.Skin;
import com.fongmi.android.tv.ui.theme.ThemeShape;
import com.fongmi.android.tv.utils.ResUtil;

import java.util.ArrayList;
import java.util.List;

public class TypeAdapter extends RecyclerView.Adapter<TypeAdapter.ViewHolder> {

    private final OnClickListener listener;
    private final List<Class> mItems;

    public TypeAdapter(OnClickListener listener) {
        this.listener = listener;
        this.mItems = new ArrayList<>();
    }

    public interface OnClickListener {

        void onItemClick(int position, Class item);
    }

    private Class home() {
        Class type = new Class();
        type.setTypeName(ResUtil.getString(R.string.vod_home));
        type.setTypeId("home");
        return type;
    }

    public void clear() {
        mItems.clear();
        notifyDataSetChanged();
    }

    public void addAll(Result result) {
        mItems.addAll(result.getTypes());
        if (!result.getList().isEmpty()) mItems.add(0, home());
        if (!mItems.isEmpty()) mItems.get(0).setSelected(true);
        notifyDataSetChanged();
    }

    public void setSelected(int position) {
        for (Class item : mItems) item.setSelected(false);
        mItems.get(position).setSelected(true);
        notifyItemRangeChanged(0, mItems.size());
    }

    public Class get(int position) {
        return mItems.get(position);
    }

    public List<Class> getItems() {
        return mItems;
    }

    @Override
    public int getItemCount() {
        return mItems.size();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new ViewHolder(AdapterTypeBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Class item = mItems.get(position);
        Skin skin = Skin.get();
        boolean selected = item.isSelected();
        boolean ghost = !selected && position > 3;
        int radius = ResUtil.dp2px((int) Math.min(skin.tabRadiusDp, 20));
        GradientDrawable bg = null;
        if (selected || ghost) {
            bg = new GradientDrawable();
            bg.setShape(GradientDrawable.RECTANGLE);
            bg.setCornerRadius(radius);
            if (selected) {
                bg.setOrientation(GradientDrawable.Orientation.TL_BR);
                bg.setColors(skin.gradient);
            } else {
                bg.setColor(skin.accent & 0x00FFFFFF | 0x14000000);
                bg.setStroke(ResUtil.dp2px(1), skin.accent & 0x00FFFFFF | 0x33000000);
            }
        }
        holder.binding.text.setText(item.getTypeName());
        holder.binding.text.setBackground(bg);
        holder.binding.text.setTextColor(selected ? skin.onAccent : skin.muted);
        holder.binding.text.setTypeface(skin.serif ? Typeface.SERIF : Typeface.DEFAULT, selected ? Typeface.BOLD : Typeface.NORMAL);
        holder.binding.text.setLetterSpacing(skin.serif ? 0.18f : 0.06f);
        if (selected && skin.chamfer) holder.binding.text.setShadowLayer(ResUtil.dp2px(6), 0, 0, skin.accent);
        else holder.binding.text.setShadowLayer(0, 0, 0, 0);
        if (skin.chamfer) ThemeShape.chamfer(holder.binding.text, ResUtil.dp2px(7));
        else ThemeShape.clearClip(holder.binding.text);
        holder.binding.text.setOnClickListener(v -> listener.onItemClick(position, item));
    }

    public class ViewHolder extends RecyclerView.ViewHolder {

        private final AdapterTypeBinding binding;

        ViewHolder(@NonNull AdapterTypeBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
