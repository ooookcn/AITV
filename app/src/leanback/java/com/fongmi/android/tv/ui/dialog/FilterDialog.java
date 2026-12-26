package com.fongmi.android.tv.ui.dialog;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.FragmentActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.fongmi.android.tv.R;
import com.fongmi.android.tv.bean.Filter;
import com.fongmi.android.tv.bean.Value;
import com.fongmi.android.tv.databinding.DialogFilterBinding;
import com.fongmi.android.tv.utils.ResUtil;
import com.google.android.material.textview.MaterialTextView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/**
 * TV 版筛选弹窗（霓紫幻电风格）。
 * DialogFragment + 动态注入 Filter 行，每行 = 标题 + RecyclerView 横向 chips。
 */
public class FilterDialog extends DialogFragment {

    private DialogFilterBinding binding;
    private final List<Filter> filters;
    private FilterListener listener;

    public interface FilterListener {
        void onApply(HashMap<String, String> extend);
    }

    public FilterDialog() {
        this.filters = new ArrayList<>();
    }

    /** 兼容旧 API —— context 参数忽略，用 DialogFragment 自身 context */
    public FilterDialog(Activity context, List<Filter> filters) {
        this.filters = filters == null ? new ArrayList<>() : new ArrayList<>(filters);
    }

    public FilterDialog(@NonNull List<Filter> filters) {
        this.filters = filters == null ? new ArrayList<>() : new ArrayList<>(filters);
    }

    public FilterDialog listener(FilterListener listener) {
        this.listener = listener;
        return this;
    }

    /** 无参 show —— 从已挂起的 Activity 自动取 FragmentManager */
    public void show() {
        FragmentActivity activity = null;
        if (getContext() instanceof FragmentActivity) activity = (FragmentActivity) getContext();
        else if (getActivity() != null) activity = getActivity();
        if (activity != null && !isStateSaved()) {
            show(activity.getSupportFragmentManager(), "FilterDialog");
        }
    }

    public void show(Activity activity) {
        if (activity == null) return;
        show(((FragmentActivity) activity).getSupportFragmentManager(), "FilterDialog");
    }

    @Override
    public Dialog onCreateDialog(Bundle savedInstanceState) {
        Dialog dialog = new Dialog(requireContext());
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(getBinding().getRoot());
        initView();
        initEvent();
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            WindowManager.LayoutParams params = window.getAttributes();
            params.width = (int) (ResUtil.getScreenWidth() * 0.58f);
            params.height = (int) (ResUtil.getScreenHeight() * 0.82f);
            window.setAttributes(params);
        }
        return dialog;
    }

    private DialogFilterBinding getBinding() {
        if (binding == null) binding = DialogFilterBinding.inflate(getLayoutInflater());
        return binding;
    }

    private void initView() {
        LinearLayout container = binding.filterContainer;
        container.removeAllViews();

        if (filters.isEmpty()) {
            TextView empty = new TextView(requireContext());
            empty.setTextSize(15);
            empty.setTextColor(Color.parseColor("#BBBBBB"));
            empty.setText("该分类暂无筛选条件");
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, ResUtil.dp2px(24), 0, ResUtil.dp2px(24));
            empty.setLayoutParams(lp);
            container.addView(empty);
            return;
        }

        for (Filter filter : filters) {
            if (filter.getValue() == null || filter.getValue().isEmpty()) continue;

            TextView nameTv = new TextView(requireContext());
            nameTv.setTextSize(13);
            nameTv.setTextColor(Color.parseColor("#A5F3FC"));
            nameTv.setText(TextUtils.isEmpty(filter.getName()) ? filter.getKey() : filter.getName());
            LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            titleLp.setMargins(0, ResUtil.dp2px(12), 0, ResUtil.dp2px(6));
            nameTv.setLayoutParams(titleLp);
            container.addView(nameTv);

            RecyclerView rv = new RecyclerView(requireContext());
            rv.setLayoutManager(new LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false));
            rv.setItemAnimator(null);
            rv.setAdapter(new ValueAdapter(filter));
            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            rowLp.setMargins(0, 0, 0, ResUtil.dp2px(12));
            rv.setLayoutParams(rowLp);
            container.addView(rv);
        }
    }

    private void initEvent() {
        binding.btnPositive.setOnClickListener(vPositive -> {
            if (listener != null) listener.onApply(buildExtend());
            dismiss();
        });
        binding.btnNegative.setOnClickListener(vNegative -> dismiss());
        binding.btnReset.setOnClickListener(vReset -> {
            for (Filter filter : filters) {
                for (Value val : filter.getValue()) val.setSelected(false);
            }
            initView();
        });
    }

    private HashMap<String, String> buildExtend() {
        HashMap<String, String> extend = new HashMap<>();
        for (Filter filter : filters) {
            for (Value v : filter.getValue()) {
                if (v.isSelected() && !TextUtils.isEmpty(v.getV())) {
                    extend.put(filter.getKey(), v.getV());
                    break;
                }
            }
        }
        return extend;
    }

    private class ValueAdapter extends RecyclerView.Adapter<ValueAdapter.VH> {
        private final Filter filter;
        private final List<Value> values;

        ValueAdapter(Filter filter) {
            this.filter = filter;
            this.values = new ArrayList<>(filter.getValue());
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            MaterialTextView tv = new MaterialTextView(requireContext());
            int h = ResUtil.dp2px(36);
            tv.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, h));
            int padH = ResUtil.dp2px(18);
            int padV = ResUtil.dp2px(8);
            tv.setPadding(padH, padV, padH, padV);
            tv.setTextSize(14);
            tv.setFocusable(true);
            tv.setFocusableInTouchMode(true);
            tv.setClickable(true);
            // 用 selector 自动按 state_focused / state_selected 切换
            tv.setBackgroundResource(R.drawable.selector_neon_pill);
            tv.setTextColor(getResources().getColorStateList(R.color.text_neon_pill));
            return new VH(tv);
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            Value v = values.get(position);
            holder.tv.setText(v.getN());
            holder.tv.setSelected(v.isSelected());
            // 背景和文字颜色由 selector 根据 state_selected / state_focused 自动分发
            holder.tv.setOnClickListener(view -> {
                int pos = holder.getBindingAdapterPosition();
                if (pos == RecyclerView.NO_POSITION) return;
                for (Value vv : values) vv.setSelected(false);
                v.setSelected(true);
                notifyItemRangeChanged(0, values.size());
                holder.tv.post(() -> holder.tv.requestFocusFromTouch());
            });
        }

        @Override
        public int getItemCount() {
            return values.size();
        }

        class VH extends RecyclerView.ViewHolder {
            final MaterialTextView tv;
            VH(MaterialTextView tv) { super(tv); this.tv = tv; }
        }
    }
}
