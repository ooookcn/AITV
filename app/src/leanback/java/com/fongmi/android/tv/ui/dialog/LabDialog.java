package com.fongmi.android.tv.ui.dialog;

import android.app.Activity;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import com.fongmi.android.tv.R;
import com.fongmi.android.tv.setting.Setting;
import com.fongmi.android.tv.utils.ResUtil;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/** 实验室：体验性实验开关 —— H.265/预加载/硬解码/低延迟 */
public class LabDialog {

    public static void show(Activity activity, Runnable onChanged) {
        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = ResUtil.dp2px(16);
        root.setPadding(pad, pad, pad, pad);

        CheckBox cbH265 = mk(activity, R.string.setting_lab_force_h265, Setting.isLabForceH265());
        CheckBox cbPreload = mk(activity, R.string.setting_lab_preload_next, Setting.isLabPreloadNext());
        CheckBox cbHw = mk(activity, R.string.setting_lab_hw_decode, Setting.isLabHardwareDecode());
        CheckBox cbLowLat = mk(activity, R.string.setting_lab_low_latency, Setting.isLabLowLatency());

        root.addView(cbH265);
        root.addView(cbPreload);
        root.addView(cbHw);
        root.addView(cbLowLat);

        new MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.setting_lab)
                .setMessage("实验性功能可能不稳定，请谨慎开启。")
                .setView(root)
                .setPositiveButton(activity.getString(R.string.dialog_positive), (d, w) -> {
                    Setting.putLabForceH265(cbH265.isChecked());
                    Setting.putLabPreloadNext(cbPreload.isChecked());
                    Setting.putLabHardwareDecode(cbHw.isChecked());
                    Setting.putLabLowLatency(cbLowLat.isChecked());
                    if (onChanged != null) onChanged.run();
                })
                .setNegativeButton(activity.getString(R.string.dialog_negative), null)
                .show();
    }

    private static CheckBox mk(Activity a, int textRes, boolean checked) {
        CheckBox cb = new CheckBox(a);
        cb.setText(textRes);
        cb.setChecked(checked);
        return cb;
    }
}
