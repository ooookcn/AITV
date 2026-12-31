package com.fongmi.android.tv.ui.fragment;

import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.LinearLayoutCompat;
import androidx.viewbinding.ViewBinding;

import com.fongmi.android.tv.App;
import com.fongmi.android.tv.R;
import com.fongmi.android.tv.api.config.CatMd5;
import com.fongmi.android.tv.api.config.LiveConfig;
import com.fongmi.android.tv.api.config.LocalJs;
import com.fongmi.android.tv.api.config.LocalPy;
import com.fongmi.android.tv.api.config.VodConfig;
import com.fongmi.android.tv.bean.Config;
import com.fongmi.android.tv.bean.Live;
import com.fongmi.android.tv.bean.Site;
import com.fongmi.android.tv.databinding.FragmentSettingApiBinding;
import com.fongmi.android.tv.databinding.ItemSettingApiSourceBinding;
import com.fongmi.android.tv.db.AppDatabase;
import com.fongmi.android.tv.event.ConfigEvent;
import com.fongmi.android.tv.impl.Callback;
import com.fongmi.android.tv.impl.ConfigListener;
import com.fongmi.android.tv.impl.LiveListener;
import com.fongmi.android.tv.impl.SiteListener;
import com.fongmi.android.tv.setting.CustomCspSetting;
import com.fongmi.android.tv.ui.activity.ApiManagerActivity;
import com.fongmi.android.tv.ui.base.BaseFragment;
import com.fongmi.android.tv.ui.dialog.ApiAddDialog;
import com.fongmi.android.tv.ui.dialog.ConfigDialog;
import com.fongmi.android.tv.ui.dialog.CustomCspDialog;
import com.fongmi.android.tv.ui.dialog.HistoryDialog;
import com.fongmi.android.tv.ui.dialog.LiveDialog;
import com.fongmi.android.tv.ui.dialog.SiteDialog;
import com.fongmi.android.tv.ui.theme.SettingCatStyle;
import com.fongmi.android.tv.ui.theme.Skin;
import com.fongmi.android.tv.utils.Notify;
import com.fongmi.android.tv.utils.PermissionUtil;
import com.fongmi.android.tv.utils.ResUtil;

import java.util.List;

import org.greenrobot.eventbus.EventBus;
import org.greenrobot.eventbus.Subscribe;
import org.greenrobot.eventbus.ThreadMode;

public class SettingApiFragment extends BaseFragment implements ConfigListener, SiteListener, LiveListener {

    private FragmentSettingApiBinding mBinding;

    public static SettingApiFragment newInstance() {
        return new SettingApiFragment();
    }

    private String getSwitch(boolean value) {
        return getString(value ? R.string.setting_enable : R.string.setting_disable);
    }

    @Override
    protected ViewBinding getBinding(@NonNull LayoutInflater inflater, @Nullable ViewGroup container) {
        return mBinding = FragmentSettingApiBinding.inflate(inflater, container, false);
    }

    @Override
    protected void initView() {
        EventBus.getDefault().register(this);
        mBinding.vodUrl.setText(VodConfig.getDesc());
        mBinding.liveUrl.setText(LiveConfig.getDesc());
        setCustomCspText();
        renderSources(0);
        renderSources(1);
        SettingCatStyle.apply(mBinding.getRoot(), SettingCatStyle.ACCENT_BLUE);
    }

    @Override
    protected void initEvent() {
        mBinding.vod.setOnClickListener(this::onVod);
        mBinding.live.setOnClickListener(this::onLive);
        mBinding.vod.setOnLongClickListener(this::onVodEdit);
        mBinding.live.setOnLongClickListener(this::onLiveEdit);
        mBinding.vodHome.setOnClickListener(this::onVodHome);
        mBinding.liveHome.setOnClickListener(this::onLiveHome);
        mBinding.vodHistory.setOnClickListener(this::onVodHistory);
        mBinding.liveHistory.setOnClickListener(this::onLiveHistory);
        mBinding.customCsp.setOnClickListener(this::onCustomCsp);
        mBinding.apiVod.setOnClickListener(v -> ApiManagerActivity.start(requireActivity(), 0));
        mBinding.apiLive.setOnClickListener(v -> ApiManagerActivity.start(requireActivity(), 1));
        mBinding.apiVodAdd.setOnClickListener(v -> showAddDialog(0));
        mBinding.apiLiveAdd.setOnClickListener(v -> showAddDialog(1));
    }

    private void showAddDialog(int type) {
        String name = getString(R.string.api_mgr_name_default, Config.getAll(type).size() + 1);
        ApiAddDialog.create().params(name, "", true, type == 0).callback(new ApiAddDialog.Callback() {
            @Override
            public void onAddApi(String n, String u, boolean use) {
                saveApiConfig(type, n, u, use);
            }

            @Override
            public void onImportScripts(int py, int js, boolean use) {
                renderSources(0);
                if (!use || py + js <= 0) return;
                boolean preferJs = js > 0 && (py == 0 || js >= py);
                Config config = preferJs ? LocalJs.get() : LocalPy.get();
                if (config != null) useApiConfig(0, config);
            }
        }).show(requireActivity());
    }

    private void saveApiConfig(int type, String name, String url, boolean useSource) {
        if (type == 0 && CatMd5.isMd5Url(url)) {
            Notify.progress(getActivity() != null ? getActivity() : App.get());
            com.fongmi.android.tv.utils.Task.submit(() -> {
                try {
                    Config config = CatMd5.add(url, name);
                    App.post(() -> {
                        Notify.dismiss();
                        if (!isAdded()) return;
                        if (useSource) useApiConfig(type, config);
                        else renderSources(type);
                    });
                } catch (Throwable e) {
                    App.post(() -> {
                        Notify.dismiss();
                        Notify.show(e.getMessage());
                    });
                }
            });
            return;
        }
        Config config;
        if (type == 0 && LocalPy.isPyUrl(url)) {
            config = LocalPy.add(url);
        } else if (type == 0 && LocalJs.isJsUrl(url)) {
            config = LocalJs.add(url);
        } else {
            Config exists = AppDatabase.get().getConfigDao().find(url, type);
            if (exists != null) {
                config = exists.type(type).name(name).save();
            } else {
                config = Config.create(type, url, name);
            }
        }
        if (useSource) useApiConfig(type, config);
        else renderSources(type);
    }

    private void useApiConfig(int type, Config config) {
        if (!isAdded()) return;
        if (config == null || TextUtils.isEmpty(config.getUrl())) return;
        if (config.getUrl().startsWith("file")) {
            PermissionUtil.requestFile(this, granted -> {
                if (granted) loadApiConfig(type, config);
            });
        } else {
            loadApiConfig(type, config);
        }
    }

    private void loadApiConfig(int type, Config config) {
        if (!isAdded()) return;
        config.update();
        Callback callback = new Callback() {
            @Override
            public void start() {
                if (isAdded() && getActivity() != null) Notify.progress(getActivity());
            }

            @Override
            public void success() {
                Notify.dismiss();
                if (isAdded()) refreshUrlText();
            }

            @Override
            public void error(String msg) {
                Notify.dismiss();
                if (!isAdded()) return;
                Notify.show(msg);
                refreshUrlText();
            }
        };
        if (type == 0) VodConfig.load(config, callback);
        else LiveConfig.load(config, callback);
    }

    private void refreshUrlText() {
        mBinding.vodUrl.setText(VodConfig.getDesc());
        mBinding.liveUrl.setText(LiveConfig.getDesc());
        renderSources(0);
        renderSources(1);
    }

    private void renderSources(int type) {
        LinearLayoutCompat container = type == 0 ? mBinding.vodSources : mBinding.liveSources;
        com.google.android.material.textview.MaterialTextView empty = type == 0 ? mBinding.vodEmpty : mBinding.liveEmpty;
        List<Config> list = Config.getAll(type);
        String current = type == 0 ? VodConfig.getUrl() : LiveConfig.getUrl();
        container.removeAllViews();
        empty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
        int accent = SettingCatStyle.ACCENT_BLUE;
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        for (int i = 0; i < list.size(); i++) {
            Config config = list.get(i);
            ItemSettingApiSourceBinding item = ItemSettingApiSourceBinding.inflate(inflater, container, false);
            boolean active = TextUtils.equals(config.getUrl(), current);
            String name = TextUtils.isEmpty(config.getName()) ? getString(R.string.api_mgr_name_default, i + 1) : config.getName();
            item.name.setText(name);
            item.url.setText(config.getUrl());
            item.name.setTypeface(active ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            item.name.setTextColor(active ? accent : 0xFFFFFFFF);
            item.url.setTextColor(active ? 0xCCFFFFFF : 0x99FFFFFF);
            item.dot.setBackground(dotDrawable(accent, active));
            item.getRoot().setBackground(itemBackground(accent, active));
            item.getRoot().setTag(R.id.cat_style_tag, Boolean.TRUE);
            item.getRoot().setOnClickListener(v -> {
                if (!TextUtils.equals(config.getUrl(), type == 0 ? VodConfig.getUrl() : LiveConfig.getUrl())) {
                    useApiConfig(type, config);
                }
            });
            if (i > 0) {
                ViewGroup.LayoutParams lp = item.getRoot().getLayoutParams();
                if (lp instanceof LinearLayoutCompat.LayoutParams) ((LinearLayoutCompat.LayoutParams) lp).topMargin = ResUtil.dp2px(8);
            }
            container.addView(item.getRoot());
        }
    }

    private int alphaColor(int color, int alpha) {
        return (color & 0x00FFFFFF) | (alpha << 24);
    }

    private GradientDrawable dotDrawable(int accent, boolean active) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        if (active) {
            d.setColor(accent);
        } else {
            d.setColor(0x00000000);
            d.setStroke(ResUtil.dp2px(1), 0x66FFFFFF);
        }
        return d;
    }

    private RippleDrawable itemBackground(int accent, boolean active) {
        GradientDrawable content = new GradientDrawable();
        content.setShape(GradientDrawable.RECTANGLE);
        content.setCornerRadius(ResUtil.dp2px(10));
        if (active) {
            content.setColor(alphaColor(accent, 0x26));
            content.setStroke(ResUtil.dp2px(1), alphaColor(accent, 0xCC));
        } else {
            content.setColor(0x12FFFFFF);
        }
        GradientDrawable mask = new GradientDrawable();
        mask.setShape(GradientDrawable.RECTANGLE);
        mask.setCornerRadius(ResUtil.dp2px(10));
        mask.setColor(0xFFFFFFFF);
        return new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), content, mask);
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
        switch (config.getType()) {
            case 0:
                VodConfig.load(config, getCallback());
                break;
            case 1:
                LiveConfig.load(config, getCallback());
                break;
        }
    }

    private Callback getCallback() {
        return new Callback() {
            @Override
            public void start() {
                if (isAdded() && getActivity() != null) Notify.progress(getActivity());
            }

            @Override
            public void success() {
                Notify.dismiss();
            }

            @Override
            public void error(String msg) {
                Notify.dismiss();
                if (isAdded()) Notify.show(msg);
            }
        };
    }

    @Override
    public void setSite(Site item) {
        VodConfig.get().setHome(item);
    }

    @Override
    public void setLive(Live item) {
        LiveConfig.get().setHome(item);
    }

    private void onVod(View view) {
        ApiManagerActivity.start(requireActivity(), 0);
    }

    private void onLive(View view) {
        ApiManagerActivity.start(requireActivity(), 1);
    }

    private boolean onVodEdit(View view) {
        ConfigDialog.create().vod().edit().show(this);
        return true;
    }

    private boolean onLiveEdit(View view) {
        ConfigDialog.create().live().edit().show(this);
        return true;
    }

    private void onVodHome(View view) {
        SiteDialog.create().search().change().show(this);
    }

    private void onLiveHome(View view) {
        LiveDialog.show(this);
    }

    private void onVodHistory(View view) {
        HistoryDialog.create().vod().show(this);
    }

    private void onLiveHistory(View view) {
        HistoryDialog.create().live().show(this);
    }

    private void onCustomCsp(View view) {
        PermissionUtil.requestFile(this, granted -> {
            if (!isAdded() || isStateSaved() || getActivity() == null) return;
            if (granted) CustomCspDialog.show(this, this::setCustomCspText);
            else Notify.show(R.string.setting_custom_csp_permission_required);
        });
    }

    private void setCustomCspText() {
        try {
            CustomCspSetting.Status status = CustomCspSetting.status();
            if (!status.available()) return;
            CustomCspSetting.Count count = status.count();
            mBinding.customCspText.setText(getSwitch(status.enabled()) + " · " + getString(R.string.setting_custom_csp_count, count.active(), count.enabled()));
        } catch (Throwable e) {
            mBinding.customCspText.setText(R.string.setting_disable);
        }
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public void onConfigEvent(ConfigEvent event) {
        if (event.type() != ConfigEvent.Type.COMMON) return;
        mBinding.vodUrl.setText(VodConfig.getDesc());
        mBinding.liveUrl.setText(LiveConfig.getDesc());
        setCustomCspText();
    }

    @Override
    public void onResume() {
        super.onResume();
        if (mBinding != null) refreshUrlText();
    }

    @Override
    public void onHiddenChanged(boolean hidden) {
        if (!hidden && mBinding != null) {
            setCustomCspText();
            refreshUrlText();
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        EventBus.getDefault().unregister(this);
    }
}
