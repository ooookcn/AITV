package com.fongmi.android.tv.ui.dialog;

import android.app.Activity;
import android.widget.EditText;
import android.widget.LinearLayout;

import com.fongmi.android.tv.R;
import com.fongmi.android.tv.setting.Setting;
import com.fongmi.android.tv.utils.ResUtil;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import android.text.TextUtils;

/** AI 服务设置：API URL + API Key + Model —— 通用 OpenAI 兼容协议（Deepseek/月之暗面/硅基流动 等） */
public class AiServiceDialog {

    public static void show(Activity activity, Runnable onChanged) {
        String url = Setting.getAiApiUrl();
        String key = Setting.getAiApiKey();
        String model = Setting.getAiModel();

        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = ResUtil.dp2px(16);
        root.setPadding(pad, pad, pad, pad);

        EditText etUrl = new EditText(activity);
        etUrl.setHint(R.string.setting_ai_api_url + " (如 https://api.deepseek.com/v1)");
        etUrl.setText(url);
        root.addView(etUrl);

        EditText etKey = new EditText(activity);
        etKey.setHint(R.string.setting_ai_api_key);
        etKey.setText(key);
        root.addView(etKey);

        EditText etModel = new EditText(activity);
        etModel.setHint(R.string.setting_ai_model + " (deepseek-chat / gpt-4o-mini / 月之暗面)");
        etModel.setText(model);
        root.addView(etModel);

        new MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.setting_ai)
                .setMessage("支持 OpenAI 兼容 API。留空 Key 即关闭 AI 功能。")
                .setView(root)
                .setPositiveButton(activity.getString(R.string.dialog_positive), (d, w) -> {
                    String u = etUrl.getText().toString().trim();
                    String k = etKey.getText().toString().trim();
                    String m = etModel.getText().toString().trim();
                    Setting.putAiApiUrl(TextUtils.isEmpty(u) ? "https://api.deepseek.com/v1" : u);
                    Setting.putAiApiKey(k);
                    Setting.putAiModel(TextUtils.isEmpty(m) ? "deepseek-chat" : m);
                    Setting.putAiEnabled(!k.isEmpty());
                    if (onChanged != null) onChanged.run();
                })
                .setNegativeButton(activity.getString(R.string.setting_disable), (d, w) -> {
                    Setting.putAiEnabled(false);
                    if (onChanged != null) onChanged.run();
                })
                .setNeutralButton(activity.getString(R.string.dialog_negative), null)
                .show();
    }
}
