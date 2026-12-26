package com.fongmi.android.tv.ui.activity;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.viewbinding.ViewBinding;

import com.fongmi.android.tv.R;
import com.fongmi.android.tv.databinding.ActivitySettingAitvBinding;
import com.fongmi.android.tv.setting.Setting;
import com.fongmi.android.tv.ui.base.BaseActivity;
import com.fongmi.android.tv.ui.dialog.ThemeDialog;
import com.fongmi.android.tv.ui.theme.TvSkin;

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
        // 给每个 item 行加 selector 背景
        View[] rows = {mBinding.lab, mBinding.adblock, mBinding.tmdb, mBinding.aiService, mBinding.theme};
        for (View v : rows) v.setBackgroundResource(R.drawable.selector_item);
    }

    private void setText() {
        mBinding.labText.setText(getString(R.string.setting_lab_summary));
        mBinding.adblockText.setText(getString(Setting.isAdBlockEnabled()
                ? R.string.setting_adblock_summary_on : R.string.setting_adblock_summary));
        mBinding.tmdbText.setText(getString(Setting.isTmdbEnabled()
                ? R.string.setting_tmdb_summary_configured : R.string.setting_tmdb_summary));
        mBinding.aiText.setText(getString(Setting.isAiEnabled()
                ? R.string.setting_ai_summary_on : R.string.setting_ai_summary));
        mBinding.themeText.setText(TvSkin.name(Setting.getSkin()));
    }

    @Override
    protected void initEvent() {
        mBinding.lab.setOnClickListener(v -> LabActivity.start(this));
        mBinding.adblock.setOnClickListener(v -> SettingAdActivity.start(this));
        mBinding.tmdb.setOnClickListener(v -> SettingTmdbActivity.start(this));
        mBinding.aiService.setOnClickListener(v -> SettingAiActivity.start(this));
        mBinding.theme.setOnClickListener(v -> ThemeDialog.create().show(this));
    }

    @Override
    protected void onResume() {
        super.onResume();
        setText();
    }
}
