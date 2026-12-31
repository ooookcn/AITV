package com.fongmi.android.tv.ui.activity;

import android.app.Activity;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.view.ViewGroup;

import androidx.core.view.WindowCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.viewbinding.ViewBinding;

import com.fongmi.android.tv.App;
import com.fongmi.android.tv.R;
import com.fongmi.android.tv.api.config.CatMd5;
import com.fongmi.android.tv.api.config.LiveConfig;
import com.fongmi.android.tv.api.config.LocalJs;
import com.fongmi.android.tv.api.config.LocalPy;
import com.fongmi.android.tv.api.config.VodConfig;
import com.fongmi.android.tv.bean.Config;
import com.fongmi.android.tv.databinding.ActivityApiManagerBinding;
import com.fongmi.android.tv.db.AppDatabase;
import com.fongmi.android.tv.impl.Callback;
import com.fongmi.android.tv.ui.activity.CatWebActivity;
import com.fongmi.android.tv.ui.adapter.ApiManagerAdapter;
import com.fongmi.android.tv.ui.base.BaseActivity;
import com.fongmi.android.tv.ui.dialog.ApiAddDialog;
import com.fongmi.android.tv.utils.Notify;
import com.fongmi.android.tv.utils.PermissionUtil;
import com.fongmi.android.tv.utils.Task;

public class ApiManagerActivity extends BaseActivity implements ApiManagerAdapter.OnClickListener {

    private ActivityApiManagerBinding mBinding;
    private ApiManagerAdapter mAdapter;
    private int mType;

    public static void start(Activity activity, int type) {
        Intent intent = new Intent(activity, ApiManagerActivity.class);
        intent.putExtra("type", type);
        activity.startActivity(intent);
    }

    @Override
    protected ViewBinding getBinding() {
        return mBinding = ActivityApiManagerBinding.inflate(getLayoutInflater());
    }

    @Override
    protected void initView(Bundle savedInstanceState) {
        // 强制所有层级透明，让 CustomWallView 壁纸完全透出
        getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        getWindow().getDecorView().setBackgroundColor(Color.TRANSPARENT);
        ViewGroup content = findViewById(android.R.id.content);
        if (content != null) content.setBackgroundColor(Color.TRANSPARENT);
        // 递归设置根布局所有子 ViewGroup 透明（但不覆盖卡片的半透明背景）
        makeTransparentExceptCards(mBinding.getRoot());

        mType = getIntent().getIntExtra("type", 0);
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView()).setAppearanceLightStatusBars(true);
        setRecyclerView();
        selectTab(mType);
        loadList();
    }

    private void makeTransparentExceptCards(View v) {
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            // 如果没有设置 shape_* / selector_* drawable background → 设透明
            if (v.getBackground() == null) {
                v.setBackgroundColor(Color.TRANSPARENT);
            }
            for (int i = 0; i < g.getChildCount(); i++) {
                makeTransparentExceptCards(g.getChildAt(i));
            }
        } else {
            if (v.getBackground() == null) {
                v.setBackgroundColor(Color.TRANSPARENT);
            }
        }
    }

    private void setRecyclerView() {
        mBinding.recycler.setLayoutManager(new LinearLayoutManager(this));
        mBinding.recycler.setAdapter(mAdapter = new ApiManagerAdapter(this));
    }

    @Override
    protected void initEvent() {
        mBinding.btnBack.setOnClickListener(v -> finish());
        mBinding.btnAdd.setOnClickListener(v -> showAddDialog(getDefaultName(), ""));
        mBinding.btnPaste.setOnClickListener(v -> onPaste());
        mBinding.tabVod.setOnClickListener(v -> switchTab(0));
        mBinding.tabLive.setOnClickListener(v -> switchTab(1));
    }

    private void switchTab(int type) {
        if (mType == type) return;
        mType = type;
        selectTab(type);
        loadList();
    }

    private void selectTab(int type) {
        boolean vod = type == 0;
        mBinding.textTabVod.setTextColor(getColorValue(vod ? "#35B8A2" : "#7A7F87"));
        mBinding.textTabLive.setTextColor(getColorValue(vod ? "#7A7F87" : "#35B8A2"));
        mBinding.indicatorVod.setVisibility(vod ? View.VISIBLE : View.INVISIBLE);
        mBinding.indicatorLive.setVisibility(vod ? View.INVISIBLE : View.VISIBLE);
    }

    private int getColorValue(String color) {
        return android.graphics.Color.parseColor(color);
    }

    private void loadList() {
        if (!isAlive() || mAdapter == null) return;
        mAdapter.load(mType, getCurrentUrl());
        mBinding.empty.setVisibility(mAdapter.getItemCount() == 0 ? View.VISIBLE : View.GONE);
    }

    private String getCurrentUrl() {
        return mType == 0 ? VodConfig.getUrl() : LiveConfig.getUrl();
    }

    private String getDefaultName() {
        return getString(R.string.api_mgr_name_default, mAdapter.getCount() + 1);
    }

    private boolean isAlive() {
        return !isFinishing() && !isDestroyed() && mBinding != null;
    }

    private void showProgress() {
        if (isAlive()) Notify.progress(this);
    }

    private void showAddDialog(String name, String url) {
        if (!isAlive()) return;
        ApiAddDialog.create().params(name, url, true, mType == 0).callback(new ApiAddDialog.Callback() {
            @Override
            public void onAddApi(String n, String u, boolean useSource) {
                saveConfig(n, u, useSource);
            }

            @Override
            public void onImportScripts(int py, int js, boolean useSource) {
                loadList();
                if (!useSource || py + js <= 0) return;
                boolean preferJs = js > 0 && (py == 0 || js >= py);
                Config config = preferJs ? LocalJs.get() : LocalPy.get();
                if (config != null) useConfig(config);
            }
        }).show(this);
    }

    private void onPaste() {
        String text = "";
        try {
            ClipboardManager manager = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (manager != null && manager.hasPrimaryClip() && manager.getPrimaryClip() != null && manager.getPrimaryClip().getItemCount() > 0) {
                CharSequence clip = manager.getPrimaryClip().getItemAt(0).coerceToText(this);
                text = clip == null ? "" : clip.toString().trim();
            }
        } catch (Throwable e) {
            text = "";
        }
        int index = findUrlStart(text);
        if (index < 0) {
            Notify.show(R.string.api_mgr_clip_empty);
        } else {
            String url = text.substring(index).trim();
            int end = urlEnd(url);
            showAddDialog(getDefaultName(), url.substring(0, end));
        }
    }

    private int findUrlStart(String text) {
        if (TextUtils.isEmpty(text)) return -1;
        String[] schemes = {"http://", "https://", "file://", "assets://"};
        int best = -1;
        for (String scheme : schemes) {
            int i = text.toLowerCase().indexOf(scheme);
            if (i >= 0 && (best < 0 || i < best)) best = i;
        }
        return best;
    }

    private int urlEnd(String url) {
        int end = url.length();
        for (int i = 0; i < url.length(); i++) {
            char c = url.charAt(i);
            if (Character.isWhitespace(c) || c == '\n' || c == '\r') {
                end = i;
                break;
            }
        }
        return end;
    }

    private void saveConfig(String name, String url, boolean useSource) {
        if (mType == 0 && CatMd5.isMd5Url(url)) {
            showProgress();
            Task.submit(() -> {
                try {
                    Config config = CatMd5.add(url, name);
                    App.post(() -> {
                        Notify.dismiss();
                        if (!isAlive()) return;
                        if (useSource) useConfig(config);
                        else loadList();
                    });
                } catch (Throwable e) {
                    e.printStackTrace();
                    App.post(() -> {
                        Notify.dismiss();
                        if (isAlive()) Notify.show(e.getMessage());
                    });
                }
            });
            return;
        }
        Config config;
        if (mType == 0 && LocalPy.isPyUrl(url)) {
            config = LocalPy.add(url);
        } else if (mType == 0 && LocalJs.isJsUrl(url)) {
            config = LocalJs.add(url);
        } else {
            Config exists = AppDatabase.get().getConfigDao().find(url, mType);
            if (exists != null) {
                config = exists.type(mType).name(name).save();
            } else {
                config = Config.create(mType, url, name);
            }
        }
        if (useSource) {
            useConfig(config);
        } else {
            loadList();
        }
    }

    @Override
    public void onSelect(Config item) {
        if (TextUtils.equals(item.getUrl(), getCurrentUrl())) return;
        useConfig(item);
    }

    private void useConfig(Config config) {
        if (!isAlive()) return;
        if (config == null || TextUtils.isEmpty(config.getUrl())) return;
        if (config.getUrl().startsWith("file")) {
            PermissionUtil.requestFile(this, granted -> {
                if (granted && isAlive()) loadConfig(config);
            });
        } else {
            loadConfig(config);
        }
    }

    private void loadConfig(Config config) {
        if (!isAlive()) return;
        config.update();
        Callback callback = new Callback() {
            @Override
            public void start() {
                showProgress();
            }

            @Override
            public void success() {
                Notify.dismiss();
                if (!isAlive()) return;
                loadList();
            }

            @Override
            public void error(String msg) {
                Notify.dismiss();
                if (!isAlive()) return;
                Notify.show(msg);
                loadList();
            }
        };
        if (mType == 0) VodConfig.load(config, callback);
        else LiveConfig.load(config, callback);
    }

    @Override
    public void onDelete(Config item) {
        mAdapter.remove(item);
        loadList();
    }

    @Override
    public void onConfig(Config item) {
        if (!isAlive() || item == null) return;
        String home = CatMd5.homePageUrl(item.getUrl());
        if (home != null) {
            CatWebActivity.start(this, home);
            return;
        }
        showProgress();
        Task.submit(() -> {
            try {
                CatMd5.buildRuntime(item);
                String url = CatMd5.homePageUrl(item.getUrl());
                App.post(() -> {
                    Notify.dismiss();
                    if (!isAlive()) return;
                    if (url == null) Notify.show("猫源配置服务未就绪，请先选中该接口并等待加载完成");
                    else CatWebActivity.start(this, url);
                });
            } catch (Throwable e) {
                e.printStackTrace();
                App.post(() -> {
                    Notify.dismiss();
                    if (isAlive()) Notify.show(e.getMessage());
                });
            }
        });
    }
}
