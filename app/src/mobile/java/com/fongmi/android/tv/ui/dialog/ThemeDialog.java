package com.fongmi.android.tv.ui.dialog;

import android.view.View;

import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.viewbinding.ViewBinding;

import com.fongmi.android.tv.databinding.DialogThemeBinding;
import com.fongmi.android.tv.event.RefreshEvent;
import com.fongmi.android.tv.setting.Setting;
import com.fongmi.android.tv.ui.adapter.ThemeAdapter;
import com.fongmi.android.tv.ui.custom.SpaceItemDecoration;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

public class ThemeDialog extends BaseAlertDialog {

    private DialogThemeBinding binding;

    public static ThemeDialog create() {
        return new ThemeDialog();
    }

    public static void show(FragmentActivity activity) {
        new ThemeDialog().show(activity.getSupportFragmentManager(), "theme");
    }

    public static void show(Fragment fragment) {
        new ThemeDialog().show(fragment.getParentFragmentManager(), "theme");
    }

    @Override
    protected ViewBinding getBinding() {
        return binding = DialogThemeBinding.inflate(getLayoutInflater());
    }

    @Override
    protected MaterialAlertDialogBuilder getBuilder() {
        return builder().setView(getBinding().getRoot());
    }

    @Override
    protected void initView() {
        binding.title.setTextColor(0xFF2B2620);
        binding.recycler.setLayoutManager(new GridLayoutManager(requireActivity(), 3));
        binding.recycler.setNestedScrollingEnabled(false);
        binding.recycler.addItemDecoration(new SpaceItemDecoration(3, 16));
        binding.recycler.setAdapter(new ThemeAdapter(this::onTheme, Setting.getSkin()));
        binding.recycler.post(() -> {
            View view = binding.recycler.getLayoutManager().findViewByPosition(Setting.getSkin());
            if (view != null) view.requestFocus();
        });
    }

    private void onTheme(int id) {
        if (id == Setting.getSkin()) {
            dismissAllowingStateLoss();
            return;
        }
        Setting.putSkin(id);
        dismissAllowingStateLoss();
        RefreshEvent.theme();
    }

    @Override
    public void onStart() {
        super.onStart();
        setWidth(0.82f);
    }
}
