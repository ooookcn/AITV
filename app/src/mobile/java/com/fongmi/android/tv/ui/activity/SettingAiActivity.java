package com.fongmi.android.tv.ui.activity;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.viewbinding.ViewBinding;

import com.fongmi.android.tv.R;
import com.fongmi.android.tv.databinding.ActivitySettingAiBinding;
import com.fongmi.android.tv.setting.Setting;
import com.fongmi.android.tv.ui.base.BaseActivity;
import com.fongmi.android.tv.ui.dialog.AiServiceDialog;
import com.fongmi.android.tv.ui.theme.SettingCatStyle;

public class SettingAiActivity extends BaseActivity {

    private ActivitySettingAiBinding mBinding;

    public static void start(Activity activity) {
        activity.startActivity(new Intent(activity, SettingAiActivity.class));
    }

    @Override
    protected ViewBinding getBinding() {
        return mBinding = ActivitySettingAiBinding.inflate(getLayoutInflater());
    }

    @Override
    protected void initView(Bundle savedInstanceState) {
        SettingCatStyle.apply(mBinding.getRoot());
        mBinding.toolbar.setNavigationOnClickListener(v -> finish());
        setText();
    }

    @Override
    protected void initEvent() {
        mBinding.aiRecommendation.setOnClickListener(v -> {
            Setting.putAiEnabled(!Setting.isAiEnabled());
            setText();
        });
        mBinding.aiConfig.setOnClickListener(v -> AiServiceDialog.show(this, this::setText));
    }

    private void setText() {
        if (mBinding == null || isFinishing()) return;
        mBinding.aiRecommendationText.setText(getSwitch(Setting.isAiEnabled()));
        mBinding.aiConfigText.setText(getAiConfigSummary());
    }

    private String getAiConfigSummary() {
        if (!Setting.isAiEnabled()) return getString(R.string.setting_adblock_summary);
        String url = Setting.getAiApiUrl();
        String key = Setting.getAiApiKey();
        boolean hasKey = key != null && !key.trim().isEmpty();
        boolean hasUrl = url != null && !url.trim().isEmpty();
        if (!hasUrl && !hasKey) return getString(R.string.setting_tmdb_summary);
        if (hasUrl) return url;
        return hasKey ? "API Key: " + (key.length() > 8 ? key.substring(0, 4) + "****" + key.substring(key.length() - 4) : "****") : getString(R.string.setting_tmdb_summary);
    }

    private String getSwitch(boolean value) {
        return getString(value ? R.string.setting_enable : R.string.setting_disable);
    }

    @Override
    protected void onResume() {
        super.onResume();
        setText();
    }
}
