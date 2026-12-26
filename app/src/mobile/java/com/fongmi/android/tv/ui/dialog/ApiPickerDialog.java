package com.fongmi.android.tv.ui.dialog;

import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewbinding.ViewBinding;

import com.fongmi.android.tv.R;
import com.fongmi.android.tv.api.config.LocalPy;
import com.fongmi.android.tv.api.config.VodConfig;
import com.fongmi.android.tv.bean.Config;
import com.fongmi.android.tv.databinding.AdapterApiPickerBinding;
import com.fongmi.android.tv.databinding.DialogApiPickerBinding;
import com.fongmi.android.tv.db.AppDatabase;
import com.fongmi.android.tv.impl.Callback;
import com.fongmi.android.tv.utils.Notify;
import com.fongmi.android.tv.utils.PermissionUtil;
import com.fongmi.android.tv.utils.ResUtil;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.List;

public class ApiPickerDialog extends BaseAlertDialog {

    private DialogApiPickerBinding binding;
    private final List<Config> mItems = new ArrayList<>();
    private PickerAdapter mAdapter;

    public static ApiPickerDialog create() {
        return new ApiPickerDialog();
    }

    public void show(Fragment fragment) {
        show(fragment.getChildFragmentManager(), null);
    }

    @Override
    protected ViewBinding getBinding() {
        return binding = DialogApiPickerBinding.inflate(getLayoutInflater());
    }

    @Override
    protected MaterialAlertDialogBuilder getBuilder() {
        return new MaterialAlertDialogBuilder(requireActivity(), R.style.ThemeOverlay_WebHTV_LightDialog).setView(getBinding().getRoot());
    }

    @Override
    protected void initView() {
        binding.recycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.recycler.setAdapter(mAdapter = new PickerAdapter());
        loadItems();
    }

    @Override
    protected void initEvent() {
        binding.btnAdd.setOnClickListener(v -> showAdd());
        binding.btnAddCta.setOnClickListener(v -> showAdd());
    }

    private void loadItems() {
        mItems.clear();
        mItems.addAll(Config.getAll(0));
        if (mAdapter != null) mAdapter.notifyDataSetChanged();
        if (binding != null) {
            boolean empty = mItems.isEmpty();
            binding.empty.setVisibility(empty ? View.VISIBLE : View.GONE);
            binding.recycler.setVisibility(empty ? View.GONE : View.VISIBLE);
        }
    }

    private String getCurrentUrl() {
        return VodConfig.getUrl();
    }

    private void showAdd() {
        String name = getString(R.string.api_mgr_name_default, mItems.size() + 1);
        ApiAddDialog.create().params(name, "", true).callback(new ApiAddDialog.Callback() {
            @Override
            public void onAddApi(String n, String u, boolean use) {
                Config config;
                if (LocalPy.isPyUrl(u)) {
                    config = LocalPy.add(u);
                } else {
                    Config exists = AppDatabase.get().getConfigDao().find(u, 0);
                    config = exists != null ? exists.type(0).name(n).save() : Config.create(0, u, n);
                }
                if (use) useConfig(config);
                else loadItems();
            }

            @Override
            public void onImportPy(int count, boolean use) {
                loadItems();
                Config config = LocalPy.get();
                if (use && count > 0 && config != null) useConfig(config);
            }
        }).show(requireActivity());
    }

    private void useConfig(Config config) {
        if (config == null || TextUtils.isEmpty(config.getUrl())) return;
        if (config.getUrl().startsWith("file")) {
            PermissionUtil.requestFile(requireActivity(), granted -> {
                if (granted) loadConfig(config);
            });
        } else {
            loadConfig(config);
        }
    }

    private void loadConfig(Config config) {
        config.update();
        VodConfig.load(config, new Callback() {
            @Override
            public void start() {
                Notify.progress(requireActivity());
            }

            @Override
            public void success() {
                Notify.dismiss();
                Notify.show(config.getDesc());
                dismissAllowingStateLoss();
            }

            @Override
            public void error(String msg) {
                Notify.dismiss();
                Notify.show(msg);
                loadItems();
            }
        });
    }

    @Override
    public void onStart() {
        super.onStart();
        if (getDialog() == null || getDialog().getWindow() == null) return;
        Window window = getDialog().getWindow();
        WindowManager.LayoutParams params = window.getAttributes();
        int width = Math.min(Math.round(ResUtil.getScreenWidth(requireContext()) * 0.9f), ResUtil.dp2px(520));
        params.width = Math.max(width, ResUtil.dp2px(300));
        params.height = WindowManager.LayoutParams.WRAP_CONTENT;
        params.gravity = Gravity.CENTER;
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.clearFlags(WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM);
        window.getDecorView().setPadding(0, 0, 0, 0);
        window.setAttributes(params);
        window.setLayout(params.width, WindowManager.LayoutParams.WRAP_CONTENT);
    }

    private class PickerAdapter extends RecyclerView.Adapter<PickerAdapter.ViewHolder> {

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new ViewHolder(AdapterApiPickerBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            Config item = mItems.get(position);
            boolean selected = TextUtils.equals(item.getUrl(), getCurrentUrl());
            String name = TextUtils.isEmpty(item.getName()) ? holder.binding.getRoot().getContext().getString(R.string.api_mgr_name_default, position + 1) : item.getName();
            holder.binding.name.setText(name);
            holder.binding.url.setText(item.getUrl());
            holder.binding.radio.setImageResource(selected ? R.drawable.ic_api_check_circle : R.drawable.ic_api_radio);
            holder.binding.name.setTextColor(selected ? 0xFF2E9C89 : 0xFF202326);
            holder.binding.getRoot().setActivated(selected);
            holder.binding.getRoot().setOnClickListener(v -> {
                if (selected) dismissAllowingStateLoss();
                else useConfig(item);
            });
        }

        @Override
        public int getItemCount() {
            return mItems.size();
        }

        class ViewHolder extends RecyclerView.ViewHolder {

            private final AdapterApiPickerBinding binding;

            ViewHolder(@NonNull AdapterApiPickerBinding binding) {
                super(binding.getRoot());
                this.binding = binding;
            }
        }
    }
}
