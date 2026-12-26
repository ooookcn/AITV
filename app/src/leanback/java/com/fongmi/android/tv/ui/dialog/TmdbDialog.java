package com.fongmi.android.tv.ui.dialog;

import android.app.Activity;
import android.text.TextUtils;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;

import com.fongmi.android.tv.R;
import com.fongmi.android.tv.setting.Setting;
import com.fongmi.android.tv.utils.ResUtil;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.function.Supplier;

/** TMDB 影视数据增强设置：开关 + API Key + 语言 */
public class TmdbDialog {

    public static void show(Activity activity, Runnable onChanged) {
        boolean enabled = Setting.isTmdbEnabled();
        String apiKey = Setting.getTmdbApiKey();
        String lang = Setting.getTmdbLanguage();

        // 布局
        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = ResUtil.dp2px(16);
        root.setPadding(pad, pad, pad, pad);

        EditText etApiKey = new EditText(activity);
        etApiKey.setHint(R.string.setting_tmdb_api_key);
        etApiKey.setText(apiKey);
        etApiKey.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        root.addView(etApiKey);

        LinearLayout langRow = new LinearLayout(activity);
        langRow.setOrientation(LinearLayout.HORIZONTAL);
        langRow.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        // 用 Spinner 选择语言 —— 为简便用两个 ToggleButton 或直接 EditText
        EditText etLang = new EditText(activity);
        etLang.setHint(R.string.setting_tmdb_language + " (zh-CN / en-US)");
        etLang.setText(lang);
        etLang.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        root.addView(etLang);

        new MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.setting_tmdb)
                .setMessage(R.string.setting_tmdb_open_hint)
                .setView(root)
                .setPositiveButton(activity.getString(R.string.dialog_positive), (d, w) -> {
                    String k = etApiKey.getText().toString().trim();
                    String l = etLang.getText().toString().trim();
                    Setting.putTmdbApiKey(k);
                    Setting.putTmdbLanguage(TextUtils.isEmpty(l) ? "zh-CN" : l);
                    Setting.putTmdbEnabled(!k.isEmpty());
                    if (onChanged != null) onChanged.run();
                })
                .setNegativeButton(activity.getString(R.string.setting_disable), (d, w) -> {
                    Setting.putTmdbEnabled(false);
                    if (onChanged != null) onChanged.run();
                })
                .setNeutralButton(activity.getString(R.string.dialog_negative), null)
                .show();
    }
}
