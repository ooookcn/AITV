package com.fongmi.android.tv.ui.activity;

import android.app.PendingIntent;
import android.app.SearchManager;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Outline;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;

import androidx.annotation.NonNull;
import androidx.core.content.pm.ShortcutInfoCompat;
import androidx.core.content.pm.ShortcutManagerCompat;
import androidx.core.graphics.drawable.IconCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.viewbinding.ViewBinding;

import com.fongmi.android.tv.App;
import com.fongmi.android.tv.R;
import com.fongmi.android.tv.api.config.LiveConfig;
import com.fongmi.android.tv.api.config.VodConfig;
import com.fongmi.android.tv.api.config.WallConfig;
import com.fongmi.android.tv.bean.Config;
import com.fongmi.android.tv.bean.Site;
import com.fongmi.android.tv.databinding.ActivityHomeBinding;
import com.fongmi.android.tv.db.AppDatabase;
import com.fongmi.android.tv.event.ConfigEvent;
import com.fongmi.android.tv.event.RefreshEvent;
import com.fongmi.android.tv.event.ServerEvent;
import com.fongmi.android.tv.event.StateEvent;
import com.fongmi.android.tv.impl.Callback;
import com.fongmi.android.tv.player.Source;
import com.fongmi.android.tv.receiver.ShortcutReceiver;
import com.fongmi.android.tv.server.Server;
import com.fongmi.android.tv.service.PlaybackService;
import com.fongmi.android.tv.setting.Setting;
import com.fongmi.android.tv.setting.WebHomeSkin;
import com.fongmi.android.tv.ui.theme.Skin;
import com.fongmi.android.tv.ui.base.BaseActivity;
import com.fongmi.android.tv.ui.custom.FragmentStateManager;
import com.fongmi.android.tv.ui.dialog.DesktopSwitchPopup;
import com.fongmi.android.tv.ui.fragment.SettingApiFragment;
import com.fongmi.android.tv.ui.fragment.SettingEnhanceFragment;
import com.fongmi.android.tv.ui.fragment.SettingDanmakuFragment;
import com.fongmi.android.tv.ui.fragment.SettingFragment;
import com.fongmi.android.tv.ui.fragment.SettingOtherFragment;
import com.fongmi.android.tv.ui.fragment.SettingPlayerFragment;
import com.fongmi.android.tv.ui.fragment.SettingStyleFragment;
import com.fongmi.android.tv.ui.fragment.VodFragment;
import com.fongmi.android.tv.utils.FileChooser;
import com.fongmi.android.tv.utils.MobileWindow;
import com.fongmi.android.tv.utils.Notify;
import com.fongmi.android.tv.utils.PermissionUtil;
import com.fongmi.android.tv.utils.ResUtil;
import com.fongmi.android.tv.utils.UrlUtil;
import com.fongmi.android.tv.utils.Util;
import com.fongmi.android.tv.web.WebHomeChromeStartup;
import com.fongmi.android.tv.web.WebHomeViewport;
import com.github.catvod.net.OkHttp;
import com.google.android.material.color.MaterialColors;
import com.google.gson.JsonObject;

import eightbitlab.com.blurview.BlurView;
import eightbitlab.com.blurview.RenderEffectBlur;
import eightbitlab.com.blurview.RenderScriptBlur;

import org.greenrobot.eventbus.Subscribe;
import org.greenrobot.eventbus.ThreadMode;

public class HomeActivity extends BaseActivity implements WebHomeChromeController.Host {

    public static final String EXTRA_NAV_POSITION = "nav_position";
    public static final int POSITION_PLAYER = 2;
    public static final int POSITION_ENHANCE = 3;
    public static final int POSITION_DANMAKU = 4;
    public static final int POSITION_API = 5;
    private static final String STATE_RETURN_VOD_FROM_ENHANCE = "returnVodFromEnhance";
    private static final String STATE_CURRENT_POSITION = "currentPosition";

    private FragmentStateManager mManager;
    private ActivityHomeBinding mBinding;
    private WebHomeChromeController mChrome;
    private Config mStartupConfig;
    private boolean wideWindow;
    private int currentPosition;
    private boolean returnVodFromEnhance;
    private boolean trayMaster = true;
    private boolean trayOnScreen = true;
    private boolean webPageActive;
    private boolean blurActive = true;

    @Override
    protected ViewBinding getBinding() {
        return mBinding = ActivityHomeBinding.inflate(getLayoutInflater());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        checkAction(intent);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        if (WebHomeSkin.getMode() == WebHomeSkin.DEFAULT && Setting.getSkin() != Skin.CYBER) Setting.putSkin(Skin.CYBER);
        setTheme(R.style.Theme_App);
        super.onCreate(savedInstanceState);
    }

    @Override
    protected void initView(Bundle savedInstanceState) {
        wideWindow = MobileWindow.isWide(this);
        returnVodFromEnhance = savedInstanceState != null && savedInstanceState.getBoolean(STATE_RETURN_VOD_FROM_ENHANCE);
        currentPosition = savedInstanceState == null ? 0 : savedInstanceState.getInt(STATE_CURRENT_POSITION, 0);
        mStartupConfig = Config.vod();
        mChrome = new WebHomeChromeController(this, mBinding, this, savedInstanceState, WebHomeChromeStartup.restore(mStartupConfig));
        mBinding.getRoot().addOnLayoutChangeListener((view, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> checkWindowShape(right - left, bottom - top));
        mBinding.vod.setOnClickListener(v -> onNavTab(0));
        mBinding.setting.setOnClickListener(v -> onNavTab(1));
        mBinding.live.setOnClickListener(v -> openLive());
        mBinding.desktop.setOnClickListener(v -> onDesktop());
        setupBlurView();
        PermissionUtil.requestFile(this, allGranted -> PermissionUtil.requestNotify(this));
        initFragment(savedInstanceState);
        initConfig();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        outState.putBoolean(STATE_RETURN_VOD_FROM_ENHANCE, returnVodFromEnhance);
        outState.putInt(STATE_CURRENT_POSITION, currentPosition);
        if (mChrome != null) mChrome.save(outState);
        super.onSaveInstanceState(outState);
    }

    @Override
    protected void initEvent() {
        mBinding.live.setOnLongClickListener(this::addShortcut);
    }

    private void setupBlurView() {
        Drawable background = getWindow().getDecorView().getBackground();
        ViewGroup content = (ViewGroup) findViewById(android.R.id.content);
        mBinding.blurView.setupWith(content, Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ? new RenderEffectBlur() : new RenderScriptBlur(this))
                .setFrameClearDrawable(background)
                .setBlurRadius(15f);
        mBinding.blurView.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), ResUtil.dp2px(27));
            }
        });
        mBinding.blurView.setClipToOutline(true);
        mBinding.desktop.setupWith(content, Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ? new RenderEffectBlur() : new RenderScriptBlur(this))
                .setFrameClearDrawable(background)
                .setBlurRadius(15f);
        mBinding.desktop.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setOval(0, 0, view.getWidth(), view.getHeight());
            }
        });
        mBinding.desktop.setClipToOutline(true);
        mBinding.navigation.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> syncTraySize());
        mBinding.navigation.post(this::syncTraySize);
    }

    /**
     * web 页面（HTML 桌面/影视详情）显示期间必须彻底关闭 BlurView：
     * 它注册的 OnPreDrawListener 每帧都会把含 WebView 的整棵视图树离屏重绘一遍做模糊采样，
     * 滚动时会持续破坏/抢占 WebView 的硬件合成纹理，表现为顶部标题抖闪、海报评分胶囊变黑、
     * 详情页按钮与分类标签残缺。关闭后 BlurView 回落到自身半透明 shape 背景，观感接近。
     * 离开 web 页面（原生首页/设置等）再恢复毛玻璃。
     */
    public void syncBlurState() {
        if (mBinding == null) return;
        boolean enabled = !(mManager != null && mManager.isVisible(0) && isWebPageVisible());
        if (enabled == blurActive) return;
        blurActive = enabled;
        mBinding.blurView.setBlurEnabled(enabled);
        mBinding.desktop.setBlurEnabled(enabled);
    }

    private void syncTraySize() {
        int width = mBinding.navigation.getWidth();
        int height = mBinding.navigation.getHeight();
        ViewGroup.LayoutParams params = mBinding.blurView.getLayoutParams();
        if (width > 0 && height > 0 && (params.width != width || params.height != height)) {
            params.width = width;
            params.height = height;
            mBinding.blurView.setLayoutParams(params);
        }
    }

    private void checkAction(Intent intent) {
        if (intent.hasExtra(EXTRA_NAV_POSITION)) {
            change(intent.getIntExtra(EXTRA_NAV_POSITION, 0));
            intent.removeExtra(EXTRA_NAV_POSITION);
        } else if (Intent.ACTION_SEND.equals(intent.getAction())) {
            VideoActivity.push(this, intent.getStringExtra(Intent.EXTRA_TEXT));
        } else if (Intent.ACTION_VIEW.equals(intent.getAction()) && intent.getData() != null) {
            PermissionUtil.requestFile(this, allGranted -> checkType(intent));
        } else if (Intent.ACTION_SEARCH.equals(intent.getAction())) {
            String keyword = intent.getStringExtra(SearchManager.QUERY);
            if (!TextUtils.isEmpty(keyword)) SearchActivity.start(this, keyword);
        }
    }

    private void checkType(Intent intent) {
        if ("text/plain".equals(intent.getType()) || UrlUtil.path(intent.getData()).endsWith(".m3u")) {
            loadLive("file:/" + FileChooser.getPathFromUri(intent.getData()));
        } else {
            VideoActivity.push(this, intent.getData().toString());
        }
    }

    private void initFragment(Bundle savedInstanceState) {
        mManager = new FragmentStateManager(mBinding.container, getSupportFragmentManager(), position -> switch (position) {
            case 0 -> VodFragment.newInstance();
            case 1 -> SettingFragment.newInstance();
            case 2 -> SettingPlayerFragment.newInstance();
            case 3 -> SettingEnhanceFragment.newInstance();
            case 4 -> SettingDanmakuFragment.newInstance();
            case 5 -> SettingApiFragment.newInstance();
            case 6 -> SettingOtherFragment.newInstance();
            case 7 -> SettingStyleFragment.newInstance();
            default -> null;
        });
        if (savedInstanceState == null) change(0);
        else restorePosition(currentPosition);
    }

    private void restorePosition(int position) {
        setNavigation();
        syncNavigationSelection();
        changeFragment(position <= 0 ? 0 : position);
    }

    private void initConfig() {
        VodConfig.get().config(mStartupConfig == null ? Config.vod() : mStartupConfig).load(getCallback());
        LiveConfig.get().init().load();
        WallConfig.get().init();
    }

    private Callback getCallback() {
        return new Callback() {
            @Override
            public void success() {
                checkAction(getIntent());
            }

            @Override
            public void error(String msg) {
                resetVodChrome();
                checkAction(getIntent());
                StateEvent.empty();
                Notify.show(msg);
            }
        };
    }

    private void loadLive(String url) {
        LiveConfig.load(Config.find(url, 1), new Callback() {
            @Override
            public void success() {
                openLive();
            }
        });
    }

    private void setNavigation() {
        mBinding.vod.setVisibility(View.VISIBLE);
        mBinding.setting.setVisibility(View.VISIBLE);
        mBinding.live.setVisibility(LiveConfig.hasUrl() ? View.VISIBLE : View.GONE);
        syncNavigationSelection();
    }

    private void setNavChecked(int id) {
        mBinding.vod.setChecked(id == R.id.vod);
        mBinding.setting.setChecked(id == R.id.setting);
        mBinding.live.setChecked(false);
    }

    private void onNavTab(int position) {
        returnVodFromEnhance = false;
        setNavigationVisible(true);
        setNavChecked(position == 0 ? R.id.vod : R.id.setting);
        changeFragment(position);
    }

    private boolean openLive() {
        LiveActivity.start(this);
        return false;
    }

    private boolean addShortcut(View view) {
        ShortcutInfoCompat info = new ShortcutInfoCompat.Builder(this, getString(R.string.nav_live)).setIcon(IconCompat.createWithResource(this, R.mipmap.ic_launcher)).setIntent(new Intent(Intent.ACTION_VIEW, null, this, LiveActivity.class)).setShortLabel(getString(R.string.nav_live)).build();
        PendingIntent pendingIntent = PendingIntent.getBroadcast(this, 0, new Intent(this, ShortcutReceiver.class).setAction(ShortcutReceiver.ACTION), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        ShortcutManagerCompat.requestPinShortcut(this, info, pendingIntent.getIntentSender());
        return true;
    }

    public void change(int position) {
        if (position != 3) returnVodFromEnhance = false;
        setNavigationVisible(true);
        if (position < 2) selectNavigation(position);
        else changeFragment(position);
    }

    public void setNavigationVisible(boolean visible) {
        trayMaster = visible;
        trayOnScreen = true;
        renderTray();
        mBinding.getRoot().requestApplyInsets();
    }

    public void hideTrayAuto() {
        if (!trayMaster || !trayOnScreen || mManager == null || !mManager.isVisible(0)) return;
        trayOnScreen = false;
        renderTray();
    }

    private boolean showTrayForBack() {
        if (!trayMaster || trayOnScreen) return false;
        trayOnScreen = true;
        renderTray();
        return true;
    }

    private void renderTray() {
        boolean show = trayMaster && trayOnScreen;
        mBinding.trayGroup.setVisibility(show ? View.VISIBLE : View.GONE);
        if (mChrome != null) {
            mChrome.setTrayVisible(trayMaster);
            mChrome.setTrayOnScreen(trayOnScreen);
        }
    }

    private void syncWebTrayState() {
        boolean web = mManager != null && mManager.isVisible(0) && isWebPageVisible();
        if (webPageActive == web) return;
        webPageActive = web;
        if (web) {
            trayOnScreen = false;
            renderTray();
        } else {
            trayMaster = true;
            trayOnScreen = true;
            renderTray();
        }
        syncBlurState();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (trayMaster && !trayOnScreen && !(mManager != null && mManager.isVisible(0) && isWebPageVisible())) {
            trayOnScreen = true;
            renderTray();
        }
        syncBlurState();
    }

    private void onDesktop() {
        setNavigationVisible(true);
        setNavChecked(R.id.vod);
        if (!mManager.isVisible(0)) changeFragment(0);
        DesktopSwitchPopup.show(this, mBinding.desktop);
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public void onConfigEvent(ConfigEvent event) {
        switch (event.type()) {
            case VOD:
                RefreshEvent.home();
                break;
            case COMMON:
                setNavigation();
                break;
            case BOOT:
                LiveActivity.start(this);
                break;
        }
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public void onRefreshEvent(RefreshEvent event) {
        if (event.getType() == RefreshEvent.Type.THEME) recreate();
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public void onServerEvent(ServerEvent event) {
        if (event.type() == ServerEvent.Type.PUSH) VideoActivity.push(this, event.text());
        if (event.type() == ServerEvent.Type.SEARCH) SearchActivity.start(this, event.text());
    }

    private void selectNavigation(int position) {
        setNavChecked(position == 0 ? R.id.vod : R.id.setting);
        changeFragment(position);
    }

    private void syncNavigationSelection() {
        setNavChecked(currentPosition == 0 ? R.id.vod : R.id.setting);
    }

    private boolean changeFragment(int position) {
        boolean changed = mManager.change(position);
        if (changed) currentPosition = position;
        updateNavTint();
        refreshWebHomeChromeLayout();
        return changed;
    }

    private void updateNavTint() {
        int primary = MaterialColors.getColor(mBinding.getRoot(), androidx.appcompat.R.attr.colorPrimary);
        int unchecked = mBinding.getRoot().getContext().getColor(R.color.white);
        ColorStateList tint = new ColorStateList(new int[][]{new int[]{android.R.attr.state_checked}, new int[]{}}, new int[]{primary, unchecked});
        ImageViewCompat.setImageTintList(mBinding.vod, tint);
        ImageViewCompat.setImageTintList(mBinding.live, tint);
        ImageViewCompat.setImageTintList(mBinding.setting, tint);
    }

    @Override
    public boolean consumeTopInset() {
        return true;
    }

    public void refreshWebHomeChromeLayout() {
        if (mChrome != null) mChrome.refreshLayout();
        syncWebTrayState();
    }

    public boolean exitWebHome() {
        if (mManager == null || !mManager.isVisible(0)) return false;
        VodFragment fragment = (VodFragment) mManager.getFragment(0);
        if (fragment == null || !fragment.isWebHomeVisible()) return false;
        fragment.exitWebHome();
        return true;
    }

    private void resetVodChrome() {
        if (mChrome != null) mChrome.setLegacyToolbar(true);
    }

    public void applyWebHomeDefaultChrome(Site site) {
        if (!Setting.isWebHomeFullscreen()) {
            if (mChrome != null) mChrome.setChrome(normalWebHomeChrome());
            return;
        }
        if (mChrome != null) mChrome.applyDefault(WebHomeChromeStartup.resolve(VodConfig.get().getConfig(), site));
    }

    public void setWebHomeChrome(JsonObject payload) {
        if (!Setting.isWebHomeFullscreen()) {
            if (mChrome != null) mChrome.setChrome(normalWebHomeChrome());
            return;
        }
        if (isStartupChrome(payload)) WebHomeChromeStartup.remember(VodConfig.get().getConfig(), VodConfig.get().getHome(), payload);
        if (mChrome != null) mChrome.setChrome(payload);
    }

    private boolean isStartupChrome(JsonObject payload) {
        try {
            return payload != null && payload.has("startup") && payload.get("startup").getAsBoolean();
        } catch (Throwable e) {
            return false;
        }
    }

    public void restoreWebHomeChrome() {
        if (!Setting.isWebHomeFullscreen()) {
            if (mChrome != null) mChrome.setChrome(normalWebHomeChrome());
            return;
        }
        if (mChrome != null) mChrome.restore();
    }

    public void setWebHomeLegacyToolbar(boolean visible) {
        if (!Setting.isWebHomeFullscreen()) {
            if (mChrome != null) mChrome.setChrome(normalWebHomeChrome());
            return;
        }
        if (mChrome != null) mChrome.setLegacyToolbar(visible);
    }

    public void refreshWebHomeChromeState() {
        onWebHomeChromeChanged(getWebHomeChromeMode());
    }

    private JsonObject normalWebHomeChrome() {
        JsonObject object = new JsonObject();
        object.addProperty("mode", "normal");
        return object;
    }

    public void openVod() {
        resetVodChrome();
        setNavigationVisible(true);
        setNavChecked(R.id.vod);
        VodFragment fragment = (VodFragment) mManager.getFragment(0);
        if (fragment != null) fragment.openVodHome();
    }

    public void openEnhanceFromVod() {
        returnVodFromEnhance = true;
        setNavigationVisible(true);
        changeFragment(3);
    }

    public String getWebHomeChromeMode() {
        return mChrome == null ? "normal" : mChrome.getMode();
    }

    public WebHomeViewport getWebHomeViewport() {
        return mChrome == null ? WebHomeViewport.EMPTY : mChrome.getViewport();
    }

    @Override
    public boolean isWebHomeChromeActive() {
        return mManager != null && mManager.isVisible(0);
    }

    @Override
    public boolean isWebPageVisible() {
        if (mManager == null) return false;
        VodFragment fragment = (VodFragment) mManager.getFragment(0);
        return fragment != null && fragment.isWebHomeVisible();
    }

    @Override
    public void onWebHomeChromeChanged(String mode) {
        if (mManager == null) return;
        VodFragment fragment = (VodFragment) mManager.getFragment(0);
        if (fragment != null) fragment.applyWebHomeChrome(mode);
    }

    @Override
    public void onWebHomeViewportChanged(WebHomeViewport viewport) {
        if (mManager == null) return;
        VodFragment fragment = (VodFragment) mManager.getFragment(0);
        if (fragment != null) fragment.applyWebHomeViewport(viewport);
    }

    @Override
    public void onConfigurationChanged(@NonNull Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (mChrome != null) mChrome.onConfigurationChanged();
        App.post(this::checkWindowShape, 100);
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (mChrome != null) mChrome.onWindowFocusChanged(hasFocus);
    }

    private void checkWindowShape() {
        checkWindowShape(MobileWindow.getWidth(this), MobileWindow.getHeight(this));
    }

    private void checkWindowShape(int width, int height) {
        if (width <= 0 || height <= 0) return;
        boolean wide = width > height;
        if (wideWindow != wide) {
            wideWindow = wide;
            RefreshEvent.home();
        }
    }

    @Override
    protected void onBackInvoked() {
        if (mManager != null && mManager.isVisible(0)) {
            if (isWebPageVisible()) {
                if (showTrayForBack()) return;
                VodFragment webFragment = (VodFragment) mManager.getFragment(0);
                if (webFragment != null && webFragment.handleWebBack()) return;
                if (WebHomeSkin.isDefault()) {
                    if (mManager.canBack(0)) {
                        if (PlaybackService.isRunning()) Util.moveToBackground(this);
                        else super.onBackInvoked();
                    }
                    return;
                }
                if (exitWebHome()) return;
            } else if (showTrayForBack()) {
                return;
            }
        }
        if (mChrome != null && mChrome.consumeBack()) {
            return;
        } else if (mBinding.vod.getVisibility() != View.VISIBLE) {
            setNavigation();
        } else if (returnVodFromEnhance && mManager.isVisible(3)) {
            returnVodFromEnhance = false;
            change(0);
        } else if (mManager.isVisible(2) || mManager.isVisible(3) || mManager.isVisible(4) || mManager.isVisible(5) || mManager.isVisible(6) || mManager.isVisible(7)) {
            change(1);
        } else if (mManager.isVisible(1)) {
            change(0);
        } else if (mManager.canBack(0)) {
            if (PlaybackService.isRunning()) Util.moveToBackground(this);
            else super.onBackInvoked();
        }
    }

    @Override
    protected void onDestroy() {
        if (mChrome != null) mChrome.destroy();
        LiveConfig.get().clear();
        VodConfig.get().clear();
        OkHttp.get().clear();
        Source.get().exit();
        Server.get().stop();
        super.onDestroy();
    }
}
