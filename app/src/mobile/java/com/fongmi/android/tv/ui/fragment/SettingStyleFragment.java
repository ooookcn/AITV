package com.fongmi.android.tv.ui.fragment;

import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.viewbinding.ViewBinding;

import com.fongmi.android.tv.R;
import com.fongmi.android.tv.api.config.WallConfig;
import com.fongmi.android.tv.bean.Config;
import com.fongmi.android.tv.databinding.FragmentSettingStyleBinding;
import com.fongmi.android.tv.event.ConfigEvent;
import com.fongmi.android.tv.event.RefreshEvent;
import com.fongmi.android.tv.impl.Callback;
import com.fongmi.android.tv.impl.ConfigListener;
import com.fongmi.android.tv.setting.PlayerSetting;
import com.fongmi.android.tv.setting.Setting;
import com.fongmi.android.tv.ui.base.BaseFragment;
import com.fongmi.android.tv.ui.dialog.ChoiceDialog;
import com.fongmi.android.tv.ui.dialog.ConfigDialog;
import com.fongmi.android.tv.ui.dialog.DesktopPickerDialog;
import com.fongmi.android.tv.ui.dialog.HistoryDialog;
import com.fongmi.android.tv.ui.dialog.ThemeDialog;
import com.fongmi.android.tv.ui.theme.SettingCatStyle;
import com.fongmi.android.tv.ui.theme.Skin;
import com.fongmi.android.tv.utils.DesktopSwitcher;
import com.fongmi.android.tv.utils.Notify;
import com.fongmi.android.tv.utils.PermissionUtil;
import com.fongmi.android.tv.utils.ResUtil;

import org.greenrobot.eventbus.EventBus;
import org.greenrobot.eventbus.Subscribe;
import org.greenrobot.eventbus.ThreadMode;

public class SettingStyleFragment extends BaseFragment implements ConfigListener {

    private FragmentSettingStyleBinding mBinding;
    private String[] uiScales;
    private String[] imageSizes;
    private String[] languages;

    public static SettingStyleFragment newInstance() {
        return new SettingStyleFragment();
    }

    @Override
    protected ViewBinding getBinding(@NonNull LayoutInflater inflater, @Nullable ViewGroup container) {
        return mBinding = FragmentSettingStyleBinding.inflate(inflater, container, false);
    }

    @Override
    protected void initView() {
        SettingCatStyle.apply(mBinding.getRoot(), SettingCatStyle.ACCENT_GREEN);
        EventBus.getDefault().register(this);
        uiScales = ResUtil.getStringArray(R.array.select_ui_scale);
        imageSizes = ResUtil.getStringArray(R.array.select_size);
        languages = ResUtil.getStringArray(R.array.select_language);
        setWallText();
        setDesktopText();
        mBinding.themeText.setText(Skin.name(Setting.getSkin()));
        mBinding.uiScaleText.setText(uiScales[Setting.getUiScaleIndex()]);
        mBinding.imageSizeText.setText(imageSizes[PlayerSetting.getSize()]);
        mBinding.languageText.setText(languages[Setting.getLanguageIndex()]);
    }

    @Override
    protected void initEvent() {
        mBinding.theme.setOnClickListener(view -> ThemeDialog.show(this));
        mBinding.desktopSelect.setOnClickListener(view -> DesktopPickerDialog.create().onApplied(this::setDesktopText).show(getParentFragmentManager()));
        mBinding.wall.setOnClickListener(this::onWall);
        mBinding.wall.setOnLongClickListener(this::onWallEdit);
        mBinding.wallDefault.setOnClickListener(this::setWallDefault);
        mBinding.wallRefresh.setOnClickListener(this::setWallRefresh);
        mBinding.wallRefresh.setOnLongClickListener(this::onWallHistory);
        mBinding.uiScale.setOnClickListener(view -> chooseUiScale());
        mBinding.imageSize.setOnClickListener(view -> chooseImageSize());
        mBinding.language.setOnClickListener(view -> chooseLanguage());
    }

    private void chooseUiScale() {
        ChoiceDialog.showSingle(this, R.string.setting_ui_scale, uiScales, Setting.getUiScaleIndex(), which -> {
            if (which == Setting.getUiScaleIndex()) return;
            Setting.putUiScaleIndex(which);
            mBinding.uiScaleText.setText(uiScales[which]);
            requireActivity().recreate();
        });
    }

    private void chooseImageSize() {
        ChoiceDialog.showSingle(this, R.string.setting_size, imageSizes, PlayerSetting.getSize(), which -> {
            PlayerSetting.putSize(which);
            mBinding.imageSizeText.setText(imageSizes[which]);
            RefreshEvent.size();
        });
    }

    private void chooseLanguage() {
        ChoiceDialog.showSingle(this, R.string.setting_language, languages, Setting.getLanguageIndex(), which -> {
            if (which == Setting.getLanguageIndex()) return;
            Setting.putLanguageIndex(which);
            mBinding.languageText.setText(languages[which]);
            RefreshEvent.language();
        });
    }

    private void onWall(View view) {
        ConfigDialog.create().wall().show(this);
    }

    private boolean onWallEdit(View view) {
        ConfigDialog.create().wall().edit().show(this);
        return true;
    }

    private void setWallDefault(View view) {
        Setting.putWall(Setting.nextDefaultWall());
        Setting.putWallType(0);
        setWallText();
        ConfigEvent.wall();
    }

    private void setWallRefresh(View view) {
        Setting.putWall(0);
        WallConfig.get().load(getCallback());
    }

    private boolean onWallHistory(View view) {
        HistoryDialog.create().wall().show(this);
        return true;
    }

    @Override
    public void setConfig(Config config) {
        if (config == null) return;
        String url = config.getUrl();
        if (!TextUtils.isEmpty(url) && url.startsWith("file")) {
            requireView().post(() -> PermissionUtil.requestFile(this, allGranted -> load(config)));
        } else {
            load(config);
        }
    }

    private void load(Config config) {
        if (config.getType() == 2) {
            Setting.putWall(0);
            WallConfig.load(config, getCallback());
        }
    }

    private Callback getCallback() {
        return new Callback() {
            @Override
            public void start() {
                Notify.progress(requireActivity());
            }

            @Override
            public void success() {
                Notify.dismiss();
            }

            @Override
            public void error(String msg) {
                Notify.dismiss();
                Notify.show(msg);
            }
        };
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public void onConfigEvent(ConfigEvent event) {
        if (event.type() == ConfigEvent.Type.WALL || event.type() == ConfigEvent.Type.COMMON) setWallText();
    }

    private void setWallText() {
        mBinding.wallUrl.setText(Setting.getWallDesc(WallConfig.getDesc()));
    }

    private void setDesktopText() {
        if (mBinding != null) mBinding.desktopText.setText(DesktopSwitcher.currentName());
    }

    @Override
    public void onResume() {
        super.onResume();
        setDesktopText();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        EventBus.getDefault().unregister(this);
    }
}
