package com.fongmi.android.tv.ui.activity;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.viewbinding.ViewBinding;

import com.fongmi.android.tv.R;
import com.fongmi.android.tv.databinding.ActivitySettingAdBinding;
import com.fongmi.android.tv.setting.Setting;
import com.fongmi.android.tv.ui.base.BaseActivity;
import com.fongmi.android.tv.ui.dialog.AdBlockDialog;
import com.fongmi.android.tv.ui.theme.SettingCatStyle;
import com.fongmi.android.tv.utils.Notify;

public class SettingAdActivity extends BaseActivity {

    private ActivitySettingAdBinding mBinding;

    public static void start(Activity activity) {
        activity.startActivity(new Intent(activity, SettingAdActivity.class));
    }

    @Override
    protected ViewBinding getBinding() {
        return mBinding = ActivitySettingAdBinding.inflate(getLayoutInflater());
    }

    @Override
    protected void initView(Bundle savedInstanceState) {
        SettingCatStyle.apply(mBinding.getRoot());
        mBinding.toolbar.setNavigationOnClickListener(v -> finish());
        setText();
    }

    @Override
    protected void initEvent() {
        // 总开关：直接切换
        mBinding.adblock.setOnClickListener(v -> {
            Setting.putAdBlockEnabled(!Setting.isAdBlockEnabled());
            setText();
        });
        // 规则管理：打开现有 AdBlockDialog
        mBinding.adRuleManage.setOnClickListener(v -> AdBlockDialog.show(this, this::setText));
        // 拦截统计
        mBinding.adBlockStats.setOnClickListener(v -> Notify.show("暂无拦截统计数据"));
        // 自动跳过片头片尾：占位
        mBinding.autoSkipIntroOutro.setOnClickListener(v -> {
            Setting.putAdBlockAutoUpdate(!Setting.isAdBlockAutoUpdate());
            setText();
        });
    }

    private void setText() {
        if (mBinding == null || isFinishing()) return;
        mBinding.adblockText.setText(getSwitch(Setting.isAdBlockEnabled()));
        mBinding.autoSkipIntroOutroText.setText(getSwitch(Setting.isAdBlockAutoUpdate()));
        String custom = Setting.getAdBlockCustomRules();
        mBinding.adRuleManageText.setText((custom != null && !custom.trim().isEmpty())
                ? "已配置规则" : "默认规则");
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
