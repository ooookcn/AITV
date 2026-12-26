package com.fongmi.android.tv.ui.dialog;

import android.view.View;

import androidx.fragment.app.FragmentActivity;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.viewbinding.ViewBinding;

import com.fongmi.android.tv.databinding.DialogThemeBinding;
import com.fongmi.android.tv.event.RefreshEvent;
import com.fongmi.android.tv.setting.Setting;
import com.fongmi.android.tv.ui.adapter.ThemeAdapter;
import com.fongmi.android.tv.ui.custom.SpaceItemDecoration;
import com.fongmi.android.tv.ui.theme.TvSkin;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

public class ThemeDialog extends BaseAlertDialog {

    private DialogThemeBinding binding;

    public static ThemeDialog create() {
        return new ThemeDialog();
    }

    public void show(FragmentActivity activity) {
        show(activity.getSupportFragmentManager(), "theme");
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
        TvSkin skin = TvSkin.get();
        binding.getRoot().setBackground(skin.panelBackground());
        binding.title.setTextColor(skin.accent);
        binding.desc.setTextColor(skin.muted);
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
