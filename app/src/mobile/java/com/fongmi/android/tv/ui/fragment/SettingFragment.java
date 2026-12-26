package com.fongmi.android.tv.ui.fragment;

import android.content.Intent;
import android.graphics.LinearGradient;
import android.graphics.Shader;
import android.net.Uri;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.viewbinding.ViewBinding;

import com.fongmi.android.tv.R;
import com.fongmi.android.tv.databinding.FragmentSettingBinding;
import com.fongmi.android.tv.ui.activity.HomeActivity;
import com.fongmi.android.tv.ui.base.BaseFragment;
import com.fongmi.android.tv.BuildConfig;
import com.fongmi.android.tv.ui.dialog.AboutDialog;
import com.fongmi.android.tv.utils.Notify;
import com.fongmi.android.tv.utils.ResUtil;

public class SettingFragment extends BaseFragment {

    public static final int POSITION_API = 5;
    public static final int POSITION_OTHER = 6;
    public static final int POSITION_STYLE = 7;

    private static final String URL_QQ_CHANNEL = "https://pd.qq.com/s/1sgooqme8";
    private static final String URL_OFFICIAL_SITE = "https://okfm.cn/";
    private static final String URL_OOOK = "https://ooook.cn/";

    private FragmentSettingBinding mBinding;

    public static SettingFragment newInstance() {
        return new SettingFragment();
    }

    private HomeActivity getRoot() {
        return (HomeActivity) requireActivity();
    }

    @Override
    protected ViewBinding getBinding(@NonNull LayoutInflater inflater, @Nullable ViewGroup container) {
        return mBinding = FragmentSettingBinding.inflate(inflater, container, false);
    }

    @Override
    protected void initView() {
        int barHeight = mBinding.toolbar.getMinimumHeight();
        ViewCompat.setOnApplyWindowInsetsListener(mBinding.getRoot(), (view, insets) -> {
            int top = insets.getInsets(WindowInsetsCompat.Type.statusBars() | WindowInsetsCompat.Type.displayCutout()).top;
            mBinding.toolbar.setPadding(0, top, 0, 0);
            mBinding.toolbar.setMinimumHeight(barHeight + top);
            mBinding.scroll.setPadding(mBinding.scroll.getPaddingLeft(), top, mBinding.scroll.getPaddingRight(), mBinding.scroll.getPaddingBottom());
            return insets;
        });
        mBinding.getRoot().post(() -> ViewCompat.requestApplyInsets(mBinding.getRoot()));
        mBinding.versionText.setText("v" + BuildConfig.VERSION_NAME);
        applyLogoGradient();
    }

    private void applyLogoGradient() {
        Runnable apply = () -> {
            float w = mBinding.titleLogo.getPaint().measureText("AITV");
            if (w <= 0) return;
            mBinding.titleLogo.getPaint().setShader(new LinearGradient(0, 0, w, 0,
                    new int[]{0xFF19E6FF, 0xFF4D7CFF, 0xFFB45CFF, 0xFFFF4FA3},
                    new float[]{0f, 0.36f, 0.68f, 1f}, Shader.TileMode.CLAMP));
            mBinding.titleLogo.invalidate();
        };
        mBinding.titleLogo.post(apply);
        mBinding.titleLogo.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (r - l != or - ol) apply.run();
        });
    }

    @Override
    protected void initEvent() {
        mBinding.catApi.setOnClickListener(view -> getRoot().change(POSITION_API));
        mBinding.catEnhance.setOnClickListener(view -> getRoot().change(HomeActivity.POSITION_ENHANCE));
        mBinding.catStyle.setOnClickListener(view -> getRoot().change(POSITION_STYLE));
        mBinding.catOther.setOnClickListener(view -> getRoot().change(POSITION_OTHER));
        mBinding.channelQq.setOnClickListener(view -> openUrl(URL_QQ_CHANNEL));
        mBinding.channelWeb.setOnClickListener(view -> openUrl(URL_OFFICIAL_SITE));
        mBinding.channelOoook.setOnClickListener(view -> openUrl(URL_OOOK));
        mBinding.about.setOnClickListener(view -> AboutDialog.show(requireActivity(), null));
    }

    private void openUrl(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception e) {
            Notify.show(R.string.manage_page_no_browser);
        }
    }
}
