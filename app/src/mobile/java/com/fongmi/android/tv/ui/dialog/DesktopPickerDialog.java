package com.fongmi.android.tv.ui.dialog;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.FragmentManager;
import androidx.viewbinding.ViewBinding;

import com.fongmi.android.tv.R;
import com.fongmi.android.tv.databinding.DialogDesktopPickerBinding;
import com.fongmi.android.tv.setting.WebHomeSkin;
import com.fongmi.android.tv.utils.DesktopSwitcher;
import com.fongmi.android.tv.utils.ResUtil;
import com.google.android.material.bottomsheet.BottomSheetDialog;

public class DesktopPickerDialog extends BaseBottomSheetDialog {

    private static final String TAG = "DesktopPickerDialog";

    private DialogDesktopPickerBinding mBinding;
    private Runnable mOnApplied;

    public static DesktopPickerDialog create() {
        return new DesktopPickerDialog();
    }

    public DesktopPickerDialog onApplied(Runnable callback) {
        mOnApplied = callback;
        return this;
    }

    public void show(FragmentManager manager) {
        show(manager, TAG);
    }

    @Override
    protected ViewBinding getBinding(@NonNull LayoutInflater inflater, @Nullable ViewGroup container) {
        return mBinding = DialogDesktopPickerBinding.inflate(inflater, container, false);
    }

    @Override
    protected void initEvent() {
        mBinding.itemAitv.setOnClickListener(v -> select(WebHomeSkin.DEFAULT));
        mBinding.itemEclipse.setOnClickListener(v -> select(WebHomeSkin.ECLIPSE));
        mBinding.itemHtml.setOnClickListener(v -> select(WebHomeSkin.CUSTOM));
    }

    @Override
    protected void initView() {
        render();
    }

    private void select(int mode) {
        if (WebHomeSkin.getMode() == mode) {
            dismiss();
            return;
        }
        if (DesktopSwitcher.apply(mode)) {
            if (mOnApplied != null) mOnApplied.run();
            dismiss();
        }
    }

    private void render() {
        int mode = WebHomeSkin.getMode();
        renderItem(mBinding.itemAitv, mBinding.checkAitv, mBinding.iconBgAitv, mode == WebHomeSkin.DEFAULT);
        renderItem(mBinding.itemEclipse, mBinding.checkEclipse, mBinding.iconBgEclipse, mode == WebHomeSkin.ECLIPSE);
        renderItem(mBinding.itemHtml, mBinding.checkHtml, mBinding.iconBgHtml, mode == WebHomeSkin.CUSTOM);
    }

    private void renderItem(View card, View check, View iconBg, boolean selected) {
        card.setBackgroundResource(selected ? R.drawable.shape_desktop_card_selected : R.drawable.shape_desktop_card);
        check.setVisibility(selected ? View.VISIBLE : View.GONE);
        iconBg.setBackgroundResource(selected ? R.drawable.shape_desktop_icon_selected : R.drawable.shape_desktop_icon);
    }

    @Override
    protected void setBehavior(BottomSheetDialog dialog) {
        super.setBehavior(dialog);
        android.widget.FrameLayout sheet = dialog.findViewById(com.google.android.material.R.id.design_bottom_sheet);
        if (sheet != null) {
            sheet.setBackgroundColor(ResUtil.getColor(R.color.transparent));
            if (sheet.getParent() instanceof View) ((View) sheet.getParent()).setBackgroundColor(ResUtil.getColor(R.color.transparent));
        }
    }
}
