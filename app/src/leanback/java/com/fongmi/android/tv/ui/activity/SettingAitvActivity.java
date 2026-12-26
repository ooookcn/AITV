package com.fongmi.android.tv.ui.activity;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.viewbinding.ViewBinding;

import com.fongmi.android.tv.R;
import com.fongmi.android.tv.databinding.ActivitySettingAitvBinding;
import com.fongmi.android.tv.setting.Setting;
import com.github.catvod.utils.Prefers;
import com.fongmi.android.tv.ui.base.BaseActivity;
import com.fongmi.android.tv.ui.dialog.ThemeDialog;
import com.fongmi.android.tv.ui.theme.TvSkin;

import androidx.appcompat.app.AlertDialog;
import java.util.Arrays;

public class SettingAitvActivity extends BaseActivity {

    private ActivitySettingAitvBinding mBinding;

    public static void start(Activity activity) {
        activity.startActivity(new Intent(activity, SettingAitvActivity.class));
    }

    @Override
    protected ViewBinding getBinding() {
        return mBinding = ActivitySettingAitvBinding.inflate(getLayoutInflater());
    }

    @Override
    protected void initView(Bundle savedInstanceState) {
        applySkin();
        mBinding.lab.requestFocus();
        setText();
    }

    private void applySkin() {
        TvSkin skin = TvSkin.get();
        View[] rows = {mBinding.homeStyle, mBinding.lab, mBinding.adblock, mBinding.tmdb, mBinding.aiService, mBinding.theme};
        for (View v : rows) v.setBackground(skin.rowBackground());
    }

    private void setText() {
        mBinding.homeStyleText.setText(getStyleLabel(Prefers.getString("home_style", "v2")));
        mBinding.labText.setText(getString(R.string.setting_lab_summary));
        mBinding.adblockText.setText(getString(Setting.isAdBlockEnabled()
                ? R.string.setting_adblock_summary_on : R.string.setting_adblock_summary));
        mBinding.tmdbText.setText(getString(Setting.isTmdbEnabled()
                ? R.string.setting_tmdb_summary_configured : R.string.setting_tmdb_summary));
        mBinding.aiText.setText(getString(Setting.isAiEnabled()
                ? R.string.setting_ai_summary_on : R.string.setting_ai_summary));
        mBinding.themeText.setText(TvSkin.name(Setting.getSkin()));
    }

    private String getStyleLabel(String key) {
        switch (key) {
            case "v1": return getString(R.string.setting_home_style_default);
            case "v3": return getString(R.string.setting_home_style_poster2);
            default:   return getString(R.string.setting_home_style_poster1);
        }
    }

    @Override
    protected void initEvent() {
        mBinding.homeStyle.setOnClickListener(v -> showHomeStyleDialog());
        mBinding.lab.setOnClickListener(v -> LabActivity.start(this));
        mBinding.adblock.setOnClickListener(v -> SettingAdActivity.start(this));
        mBinding.tmdb.setOnClickListener(v -> SettingTmdbActivity.start(this));
        mBinding.aiService.setOnClickListener(v -> SettingAiActivity.start(this));
        mBinding.theme.setOnClickListener(v -> ThemeDialog.create().show(this));
    }

        private void showHomeStyleDialog() {
        String[] labels = {
            getString(R.string.setting_home_style_default),
            getString(R.string.setting_home_style_poster1),
            getString(R.string.setting_home_style_poster2)
        };
        final String[] keys = { "v1", "v2", "v3" };
        String current = Prefers.getString("home_style", "v2");
        int checked = Arrays.asList(keys).indexOf(current);
        if (checked < 0) checked = 1;
        new AlertDialog.Builder(this)
            .setTitle(getString(R.string.setting_home_style))
            .setSingleChoiceItems(labels, checked, (d, which) -> {
                Prefers.put("home_style", keys[which]);
                mBinding.homeStyleText.setText(labels[which]);
                d.dismiss();
                com.fongmi.android.tv.utils.Notify.show(getString(R.string.setting_home_style_restart));
            })
            .show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        setText();
    }
}
