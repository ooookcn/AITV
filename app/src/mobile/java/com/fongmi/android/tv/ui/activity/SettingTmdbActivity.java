package com.fongmi.android.tv.ui.activity;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.viewbinding.ViewBinding;

import com.fongmi.android.tv.R;
import com.fongmi.android.tv.databinding.ActivitySettingTmdbBinding;
import com.fongmi.android.tv.setting.Setting;
import com.fongmi.android.tv.ui.base.BaseActivity;
import com.fongmi.android.tv.ui.dialog.TmdbDialog;
import com.fongmi.android.tv.ui.theme.SettingCatStyle;

public class SettingTmdbActivity extends BaseActivity {

    private ActivitySettingTmdbBinding mBinding;

    public static void start(Activity activity) {
        activity.startActivity(new Intent(activity, SettingTmdbActivity.class));
    }

    @Override
    protected ViewBinding getBinding() {
        return mBinding = ActivitySettingTmdbBinding.inflate(getLayoutInflater());
    }

    @Override
    protected void initView(Bundle savedInstanceState) {
        SettingCatStyle.apply(mBinding.getRoot());
        mBinding.toolbar.setNavigationOnClickListener(v -> finish());
        setText();
    }

    @Override
    protected void initEvent() {
        mBinding.tmdbSource.setOnClickListener(v -> TmdbDialog.show(this, this::setText));
        mBinding.detailInteractionMode.setOnClickListener(v -> TmdbDialog.show(this, this::setText));
        mBinding.tmdbMatchMode.setOnClickListener(v -> TmdbDialog.show(this, this::setText));
        mBinding.tmdbEpisodeFileSize.setOnClickListener(v -> TmdbDialog.show(this, this::setText));
        mBinding.tmdbApiKey.setOnClickListener(v -> TmdbDialog.show(this, this::setText));
    }

    private void setText() {
        if (mBinding == null || isFinishing()) return;

        // 数据源：是否启用 + API Key 状态
        boolean enabled = Setting.isTmdbEnabled();
        String apiKey = Setting.getTmdbApiKey();
        String sourceText = !enabled ? getString(R.string.setting_adblock_summary)
                : (apiKey == null || apiKey.trim().isEmpty()
                        ? getString(R.string.setting_tmdb_summary)
                        : getString(R.string.setting_tmdb_summary_configured));
        mBinding.tmdbSourceText.setText(sourceText);

        // 详情页打开模式
        mBinding.detailInteractionModeText.setText(getDetailOpenModeText());

        // 匹配模式
        mBinding.tmdbMatchModeText.setText(getMatchModeText());

        // 剧集文件大小
        mBinding.tmdbEpisodeFileSizeText.setText(getSwitch(Setting.isTmdbEpisodeFileSize()));

        // API Key 摘要
        mBinding.tmdbApiKeyText.setText(apiKey == null || apiKey.trim().isEmpty()
                ? getString(R.string.setting_tmdb_summary) : maskKey(apiKey));
    }

    private String maskKey(String key) {
        if (key.length() <= 8) return "****";
        return key.substring(0, 4) + "****" + key.substring(key.length() - 4);
    }

    private String getSwitch(boolean value) {
        return getString(value ? R.string.setting_enable : R.string.setting_disable);
    }

    private String getDetailOpenModeText() {
        int mode = Setting.getTmdbDetailOpenMode();
        int[] modes = {5, 0, 1, 4, 2};
        String[] labels = {
                getString(R.string.setting_detail_open_original_enhanced),
                getString(R.string.setting_detail_open_fusion),
                getString(R.string.setting_detail_open_enhanced),
                getString(R.string.setting_detail_open_player),
                getString(R.string.setting_detail_open_direct)
        };
        for (int i = 0; i < modes.length; i++) if (modes[i] == mode) return labels[i];
        return labels[0];
    }

    private String getMatchModeText() {
        int mode = Setting.getTmdbMatchMode();
        if (mode == 0) return "严格";
        if (mode == 1) return "宽松";
        return "自动";
    }

    @Override
    protected void onResume() {
        super.onResume();
        setText();
    }
}
