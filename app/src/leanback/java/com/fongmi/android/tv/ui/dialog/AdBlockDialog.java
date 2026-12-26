package com.fongmi.android.tv.ui.dialog;

import android.app.Activity;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;

import com.fongmi.android.tv.R;
import com.fongmi.android.tv.setting.Setting;
import com.fongmi.android.tv.utils.ResUtil;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/** 去广告设置：开关 + 自动更新 + 自定义规则（Hosts/域名列表） */
public class AdBlockDialog {

    public static void show(Activity activity, Runnable onChanged) {
        boolean enabled = Setting.isAdBlockEnabled();
        boolean autoUpdate = Setting.isAdBlockAutoUpdate();
        String rules = Setting.getAdBlockCustomRules();

        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = ResUtil.dp2px(16);
        root.setPadding(pad, pad, pad, pad);

        CheckBox cbEnabled = new CheckBox(activity);
        cbEnabled.setText(R.string.setting_adblock_enable);
        cbEnabled.setChecked(enabled);
        root.addView(cbEnabled);

        CheckBox cbAuto = new CheckBox(activity);
        cbAuto.setText(R.string.setting_adblock_auto_update);
        cbAuto.setChecked(autoUpdate);
        root.addView(cbAuto);

        EditText etRules = new EditText(activity);
        etRules.setHint(R.string.setting_adblock_custom_rules + " (每行一个域名或 URL 关键字)");
        etRules.setText(rules);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ResUtil.dp2px(160));
        etRules.setLayoutParams(lp);
        root.addView(etRules);

        new MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.setting_adblock)
                .setMessage("拦截常见广告域名与弹窗，支持自定义规则。留空则使用内置规则。")
                .setView(root)
                .setPositiveButton(activity.getString(R.string.dialog_positive), (d, w) -> {
                    Setting.putAdBlockEnabled(cbEnabled.isChecked());
                    Setting.putAdBlockAutoUpdate(cbAuto.isChecked());
                    Setting.putAdBlockCustomRules(etRules.getText().toString());
                    if (onChanged != null) onChanged.run();
                })
                .setNegativeButton(activity.getString(R.string.dialog_negative), null)
                .show();
    }
}
