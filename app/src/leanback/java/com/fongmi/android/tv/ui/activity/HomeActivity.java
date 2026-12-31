package com.fongmi.android.tv.ui.activity;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.ImageView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.leanback.widget.ArrayObjectAdapter;
import androidx.leanback.widget.HorizontalGridView;
import androidx.leanback.widget.ItemBridgeAdapter;
import androidx.leanback.widget.OnChildViewHolderSelectedListener;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewbinding.ViewBinding;

import com.bumptech.glide.Glide;
import com.fongmi.android.tv.App;
import com.fongmi.android.tv.Product;
import com.fongmi.android.tv.R;
import com.fongmi.android.tv.api.config.LiveConfig;
import com.fongmi.android.tv.api.config.LocalJs;
import com.fongmi.android.tv.api.config.LocalPy;
import com.fongmi.android.tv.api.config.VodConfig;
import com.fongmi.android.tv.api.config.WallConfig;
import com.fongmi.android.tv.bean.Class;
import com.fongmi.android.tv.bean.Config;
import com.fongmi.android.tv.bean.Func;
import com.fongmi.android.tv.bean.Result;
import com.fongmi.android.tv.bean.Site;
import com.fongmi.android.tv.bean.Style;
import com.fongmi.android.tv.bean.Vod;

import com.fongmi.android.tv.db.AppDatabase;
import com.fongmi.android.tv.event.CastEvent;
import com.fongmi.android.tv.event.ConfigEvent;
import com.fongmi.android.tv.event.RefreshEvent;
import com.fongmi.android.tv.event.ServerEvent;
import com.fongmi.android.tv.impl.Callback;
import com.fongmi.android.tv.impl.SiteListener;
import com.fongmi.android.tv.model.SiteViewModel;
import com.fongmi.android.tv.player.Source;
import com.fongmi.android.tv.server.Server;
import com.fongmi.android.tv.service.DLNARendererService;
import com.fongmi.android.tv.service.PlaybackService;
import com.fongmi.android.tv.ui.adapter.BaseDiffCallback;
import com.fongmi.android.tv.ui.adapter.TypeAdapter;
import androidx.appcompat.widget.AppCompatImageView;
import com.fongmi.android.tv.ui.base.BaseActivity;
import com.fongmi.android.tv.ui.dialog.ConfigDialog;
import com.fongmi.android.tv.ui.dialog.ExitConfirmDialog;
import com.fongmi.android.tv.ui.dialog.SiteDialog;
import com.fongmi.android.tv.ui.presenter.FuncPresenter;
import com.fongmi.android.tv.ui.presenter.VodPresenter;
import com.fongmi.android.tv.ui.theme.TvSkin;
import com.fongmi.android.tv.utils.FileChooser;
import com.fongmi.android.tv.utils.KeyUtil;
import com.fongmi.android.tv.utils.Notify;
import com.fongmi.android.tv.utils.PermissionUtil;
import com.fongmi.android.tv.utils.ResUtil;
import com.fongmi.android.tv.utils.DoubanHelper;
import com.fongmi.android.tv.utils.TmdbHelper;
import com.fongmi.android.tv.utils.UrlUtil;
import com.fongmi.android.tv.utils.Util;
import com.github.catvod.net.OkHttp;

import org.greenrobot.eventbus.Subscribe;
import org.greenrobot.eventbus.ThreadMode;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

public class HomeActivity extends BaseActivity implements SiteListener, VodPresenter.OnClickListener, FuncPresenter.OnClickListener, TypeAdapter.OnClickListener {

        private androidx.leanback.widget.HorizontalGridView mNavRecycler;
    private androidx.recyclerview.widget.RecyclerView mTypeRecycler;
    // v1 默认样式用 VerticalGridView，v2/v3 用 HorizontalGridView，统一用基类 BaseGridView
    private androidx.leanback.widget.BaseGridView mRecycler;
    private com.google.android.material.textview.MaterialTextView mSiteName;
    private com.google.android.material.textview.MaterialTextView mWeekday;
    private com.google.android.material.textview.MaterialTextView mClock;
    private View mHomeBtn;
    private android.view.View mOverlayProgress;
    private android.view.View mOverlayEmpty;
    private AppCompatImageView mHeroBg;
    private ImageView mHeroLogoImg;
    private TextView mHeroNameText;
    private TextView mHeroMetaText;
    private TextView mHeroDescText;
    private ArrayObjectAdapter mFuncAdapter;
    private ArrayObjectAdapter mAdapter;
    private SiteViewModel mViewModel;
    private TypeAdapter mTypeAdapter;
    private Result mResult;
    private Vod mHeroVod;
    private String mHomeStyle; // "v1" | "v2" | "v3"
    private boolean mTypesInited; // types 只在 homeContent 初始化一次
    private boolean mReady; // showContent() 之后才允许 onRefresh 触发 categoryContent
    private boolean mFuncInited; // setFunc 只初始化一次（监听器/spacing/焦点），后续只更新源名
    private int mSelectedTypePosition = -1; // 记住用户选了哪个分类 TAB，跳转详情页回来恢复
    private boolean mTypeFocusRestoring = false; // 程序化恢复分类 TAB 焦点时，跳过 onRefresh 的网络请求避免循环
    private ActivityResultLauncher<Uri> mPyTreeLauncher;
    private Handler mClockHandler = new Handler(Looper.getMainLooper());
    private final Runnable mClockTick = new Runnable() {
        @Override
        public void run() {
            updateClock();
            mClockHandler.postDelayed(this, 1000);
        }
    };

    private Site getHome() {
        return VodConfig.get().getHome();
    }

    private Config getConfig() {
        return VodConfig.get().getConfig();
    }

        @Override
    protected ViewBinding getBinding() {
        return null; // 自行 setContentView + findViewById，支持三种首页样式切换
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        checkAction(intent);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        setTheme(R.style.Theme_App);
        // 注册 PY/JS 批量导入 launcher（OpenDocumentTree）
        mPyTreeLauncher = registerForActivityResult(new ActivityResultContracts.OpenDocumentTree(), this::onPyTreeSelected);
        super.onCreate(savedInstanceState); // getBinding() 返回 null → BaseActivity 不会 setContentView
        // 根据首页样式 key 动态选择布局
        mHomeStyle = com.github.catvod.utils.Prefers.getString("home_style", "v2");
        int layoutId;
        switch (mHomeStyle) {
            case "v1": layoutId = R.layout.activity_home_v1; break;
            case "v3": layoutId = R.layout.activity_home_v3; break;
            default:   layoutId = R.layout.activity_home_v2; break;
        }
        // 用 View 版本 setContentView，触发 BaseActivity 添加壁纸 + scrim
        setContentView(getLayoutInflater().inflate(layoutId, null));
        // findViewById 14 个
        mNavRecycler = findViewById(R.id.navRecycler);
        mTypeRecycler = findViewById(R.id.typeRecycler);
        mRecycler = findViewById(R.id.recycler);
        mSiteName = findViewById(R.id.siteName);
        mWeekday = findViewById(R.id.weekday);
        mClock = findViewById(R.id.clock);
        mHomeBtn = findViewById(R.id.homeBtn);
        mOverlayProgress = findViewById(R.id.overlayProgress);
        mOverlayEmpty = findViewById(R.id.overlayEmpty);
        mHeroBg = findViewById(R.id.heroBg);
        mHeroLogoImg = findViewById(R.id.heroLogoImg);
        mHeroNameText = findViewById(R.id.heroNameText);
        mHeroMetaText = findViewById(R.id.heroMetaText);
        mHeroDescText = findViewById(R.id.heroDescText);
        // 恢复选中的分类 TAB 位置（Activity 被系统杀进程重建场景）
        if (savedInstanceState != null) {
            mSelectedTypePosition = savedInstanceState.getInt("selectedTypePosition", -1);
        }
        // 手动调初始化（BaseActivity.onCreate 里 initView/initEvent 是空实现）
        initHomeView(savedInstanceState);
        initHomeEvent();
    }

    private void onPyTreeSelected(Uri treeUri) {
        if (treeUri == null) return;
        com.fongmi.android.tv.utils.Notify.progress(this);
        com.fongmi.android.tv.utils.Task.submit(() -> {
            try {
                int py = LocalPy.importTree(this, treeUri);
                int js = LocalJs.importTree(this, treeUri);
                int count = py + js;
                App.post(() -> {
                    com.fongmi.android.tv.utils.Notify.dismiss();
                    if (count > 0) {
                        com.fongmi.android.tv.utils.Notify.show("导入 " + count + " 个 PY/JS 脚本");
                        showDialog();
                    } else {
                        com.fongmi.android.tv.utils.Notify.show("未找到 .py / .js 文件");
                    }
                });
            } catch (Throwable e) {
                App.post(() -> {
                    com.fongmi.android.tv.utils.Notify.dismiss();
                    com.fongmi.android.tv.utils.Notify.show("导入失败: " + e.getMessage());
                });
            }
        });
    }

    @Override
    protected void initView(Bundle savedInstanceState) {
        // 空实现：BaseActivity 在 super.onCreate() 里自动调 initView，
        // 但那时 HomeActivity 还没 setContentView + findViewById，所有 mXxx 都是 null。
        // 真正的初始化在 onCreate 末尾手动调 initHomeView() / initHomeEvent()。
    }

    private void initHomeView(Bundle savedInstanceState) {
        // TV 端强制海报尺寸：6 幅一行
        // Product.getColumn() = Math.abs(PlayerSetting.getSize() - 7)
        // size=1 → column=6; size=2 → column=5; size=3 → column=4
        com.fongmi.android.tv.setting.PlayerSetting.putSize(1);
        mResult = Result.empty();
        mOverlayProgress.setVisibility(View.VISIBLE);
        setRecyclerView();
        setViewModel();
        initConfig();
    }

    private void setRecyclerView() {
        // recycler: Vod 海报横排，Style.rect() 宽卡，不再 ListRow 分段
        VodPresenter vodPresenter;
        // v1 用 VerticalGridView（多行网格横向排列自动换行），v2/v3 用 HorizontalGridView（单行横向滚动）
        if (mRecycler instanceof androidx.leanback.widget.VerticalGridView) {
            // v1: 卡片宽度设为 MATCH_PARENT，让网格列宽决定卡片宽度，保证所有行列严格对齐
            int[] spec = Product.getSpec(Style.rect());
            vodPresenter = new VodPresenter(this, Style.rect(), new int[]{ViewGroup.LayoutParams.MATCH_PARENT, spec[1]});
        } else {
            vodPresenter = new VodPresenter(this, Style.rect());
        }
        mAdapter = new ArrayObjectAdapter(vodPresenter);
        mRecycler.setAdapter(new ItemBridgeAdapter(mAdapter));
        if (mRecycler instanceof androidx.leanback.widget.HorizontalGridView) {
            ((androidx.leanback.widget.HorizontalGridView) mRecycler).setHorizontalSpacing(ResUtil.dp2px(16));
        } else {
            androidx.leanback.widget.VerticalGridView vgv = (androidx.leanback.widget.VerticalGridView) mRecycler;
            vgv.setVerticalSpacing(ResUtil.dp2px(16));
            vgv.setHorizontalSpacing(ResUtil.dp2px(16));
            // 6 列横向排列，自动换行
            vgv.setNumColumns(Product.getColumn(Style.rect()));
        }
        mRecycler.setFocusScrollStrategy(0);
        // 关闭 focusDrawingOrder：避免焦点绘制顺序导致海报视觉错位
        mRecycler.setFocusDrawingOrderEnabled(false);
        // v1 用 VerticalGridView（多行纵向滚动），占满剩余空间，不设固定高度
        // v2/v3 用 HorizontalGridView（单行横向滚动），需固定高度
        if (!(mRecycler instanceof androidx.leanback.widget.VerticalGridView)) {
            int[] spec = Product.getSpec(Style.rect());
            int fixedH = spec[1] + ResUtil.dp2px(64);
            ViewGroup.LayoutParams lp = mRecycler.getLayoutParams();
            lp.height = fixedH;
            mRecycler.setLayoutParams(lp);
        }

        // navRecycler: Func 导航项
        FuncPresenter funcPresenter = new FuncPresenter(this);
        mFuncAdapter = new ArrayObjectAdapter(funcPresenter);
        mNavRecycler.setAdapter(new ItemBridgeAdapter(mFuncAdapter));
        mNavRecycler.setHorizontalSpacing(ResUtil.dp2px(16));
        mNavRecycler.setFocusScrollStrategy(1);

        // typeRecycler: 分类 chips (标准 RecyclerView + LinearLayoutManager → 一次按键切换)
        mTypeAdapter = new TypeAdapter(this);
        mTypeRecycler.setLayoutManager(new androidx.recyclerview.widget.LinearLayoutManager(this, androidx.recyclerview.widget.LinearLayoutManager.HORIZONTAL, false));
        // item 间 12dp 间距
        final int typeSpacing = ResUtil.dp2px(12);
        mTypeRecycler.addItemDecoration(new androidx.recyclerview.widget.RecyclerView.ItemDecoration() {
            @Override public void getItemOffsets(android.graphics.Rect outRect, android.view.View view, androidx.recyclerview.widget.RecyclerView parent, androidx.recyclerview.widget.RecyclerView.State state) {
                int pos = parent.getChildAdapterPosition(view);
                if (pos > 0) outRect.left = typeSpacing;
            }
        });
        mTypeRecycler.setAdapter(mTypeAdapter);
        // OK/Enter 键 → 跳转 VodActivity（分类列表页）
        mTypeRecycler.setOnKeyListener((v, keyCode, event) -> {
            if (event.getAction() == KeyEvent.ACTION_DOWN
                    && (keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER)) {
                int pos = getFocusedTypePosition();
                if (pos >= 0 && pos < mTypeAdapter.getItemCount()) {
                    onItemClick(mTypeAdapter.get(pos));
                    return true;
                }
            }
            return false;
        });
    }

    @SuppressLint("RestrictedApi")
    private void setViewModel() {
        mViewModel = new ViewModelProvider(this).get(SiteViewModel.class);
        mViewModel.getResult().observe(this, result -> {
            if (result == null) return;
            // types 只初始化一次（homeContent 返回完整分类列表）
            // categoryContent 回来时 mTypesInited 已 true，跳过 setTypes 避免覆盖
            if (!mTypesInited) {
                setTypes(result);
                mTypesInited = true;
            } else if ((result.getTypes() == null || result.getTypes().isEmpty()) && mResult != null) {
                // 后续 result 若 types 为空，保留之前的 types
                result.setTypes(mResult.getTypes());
            }
            mResult = result;
            addVideo(result);
            showContent();
        });
        mViewModel.getAction().observe(this, result -> {
            if (result == null) return;
            // categoryContent 可能不返回 types，保留之前的 types（分类TAB列表）
            if ((result.getTypes() == null || result.getTypes().isEmpty()) && mResult != null) {
                result.setTypes(mResult.getTypes());
            }
            mResult = result;
            addVideo(result);
        });
    }

    @SuppressLint("RestrictedApi")
    private void setTypes(Result result) {
        if (result.getTypes() == null || result.getTypes().isEmpty()) {
            mTypeAdapter.addAll(new ArrayList<>());
            mTypeRecycler.setVisibility(View.GONE);
            return;
        }
        // 关键：清掉服务器返回的 selected 标记，只有用户实际点击过的 tab 才算"已选"
        for (Class c : result.getTypes()) c.setSelected(false);
        mTypeAdapter.addAll(result.getTypes());
        mTypeRecycler.setVisibility(View.VISIBLE);
        // types 填好后立即应用之前记住的选中位置（如有）
        applyTypeSelection();
    }

    /**
     * 根据 mSelectedTypePosition 恢复分类 TAB 的突出显示状态。
     * 在 setTypes()（首次加载 types）和 onResume()（从 VodActivity 回来）时调。
     */
    private void applyTypeSelection() {
        if (mSelectedTypePosition < 0 || mSelectedTypePosition >= mTypeAdapter.getItemCount()) return;
        for (int i = 0; i < mTypeAdapter.getItemCount(); i++) {
            mTypeAdapter.get(i).setSelected(i == mSelectedTypePosition);
        }
        mTypeAdapter.notifyDataSetChanged();
        // 滚动到选中的 TAB，确保可见
        mTypeRecycler.post(() -> mTypeRecycler.scrollToPosition(mSelectedTypePosition));
    }

    @SuppressLint("RestrictedApi")
    private void addVideo(Result result) {
        // 保存需要恢复的分类 TAB 位置：
        // 优先用 mSelectedTypePosition（用户切换的目标分类），
        // 因为网络响应回来时焦点可能已被 mRecycler 重绑偷走，getFocusedTypePosition() 会返回 -1。
        final int focusedTypePos = mSelectedTypePosition >= 0 ? mSelectedTypePosition : getFocusedTypePosition();
        // 冻结顶部区域（homeBtn + 导航栏）的可聚焦性：海报重绑时布局遍历会做焦点搜索，
        // 若不冻结，焦点会被搜到 homeBtn（AITV）产生可见回弹。冻结后焦点无处可逃，留在分类 TAB。
        if (focusedTypePos >= 0) freezeTopFocus(true);
        mAdapter.clear();
        List<Vod> list = result == null ? null : result.getList();
        if (list == null || list.isEmpty()) {
            // 无源配置 或 源返回空 → fallback 豆瓣默认推荐
            DoubanHelper.fetchRecommend(doubanList -> {
                if (doubanList != null && !doubanList.isEmpty() && !isFinishing()) {
                    mAdapter.addAll(0, doubanList);
                    mOverlayEmpty.setVisibility(View.GONE);
                    mOverlayProgress.setVisibility(View.GONE);
                    Vod hero = doubanList.get(0);
                    updateHero(hero);
                } else {
                    updateHero(null);
                    mOverlayEmpty.setVisibility(View.VISIBLE);
                    mOverlayProgress.setVisibility(View.GONE);
                }
                restoreTypeFocus(focusedTypePos);
            });
            return;
        }
        mAdapter.addAll(0, list);
        mOverlayEmpty.setVisibility(View.GONE);
        mOverlayProgress.setVisibility(View.GONE);
        // 不主动 requestLayout：adapter 变更已触发重排，额外 requestLayout 会导致焦点搜索回到 homeBtn
        Vod hero = list.get(0);
        updateHero(hero);
        restoreTypeFocus(focusedTypePos);
    }

    /**
     * 获取当前聚焦的分类 TAB 在 adapter 中的位置，未聚焦返回 -1。
     */
    private int getFocusedTypePosition() {
        if (mTypeRecycler == null) return -1;
        for (int i = 0; i < mTypeRecycler.getChildCount(); i++) {
            View child = mTypeRecycler.getChildAt(i);
            if (child != null && child.hasFocus()) {
                return mTypeRecycler.getChildAdapterPosition(child);
            }
        }
        // 焦点在 typeRecycler 本身（无焦点子 view），兜底用 mSelectedTypePosition
        if (mSelectedTypePosition >= 0 && mSelectedTypePosition < mTypeAdapter.getItemCount()) {
            return mSelectedTypePosition;
        }
        return -1;
    }

    /**
     * 判断焦点是否真正停留在 typeRecycler 或其子 item 上。
     * 用于 dispatchKeyEvent 拦截 OK/Enter：只有用户正在操作分类 TAB 时才跳转 VodActivity，
     * 否则让事件继续分发（例如顶部 navRecycler、homeBtn、Recycler 的点击）。
     */
    private boolean isTypeRecyclerFocused() {
        if (mTypeRecycler == null) return false;
        if (mTypeRecycler.hasFocus()) return true;
        for (int i = 0; i < mTypeRecycler.getChildCount(); i++) {
            View child = mTypeRecycler.getChildAt(i);
            if (child != null && child.hasFocus()) return true;
        }
        return false;
    }

    /**
     * 海报更新后恢复分类 TAB 焦点。
     * 仅当用户之前聚焦在分类 TAB 上时才恢复；若用户已导航到海报区则不打扰。
     * 顺序：1) 等布局稳定 → 2) 恢复 typeRecycler 焦点（此时顶部仍冻结）→ 3) 解冻顶部。
     * 解冻时 freezeTopFocus 内部会先 setSelectedPosition(-1) 取消 navRecycler 选中，
     * 避免 Leanback 自动抢焦点到搜索。
     */
    private void restoreTypeFocus(int position) {
        if (position < 0) {
            freezeTopFocus(false);
            return;
        }
        final int pos = position;
        // 延迟恢复：notifyDataSetChanged 触发的 HorizontalGridView 重绑会在布局遍历中偷走焦点，
        // 需等布局遍历完成后再恢复，否则恢复会被立即覆盖。
        mTypeRecycler.postDelayed(() -> {
            if (mTypeRecycler == null) {
                freezeTopFocus(false);
                return;
            }
            // 用户已主动导航到海报区 → 不抢回焦点
            if (mRecycler != null && mRecycler.hasFocus()) {
                freezeTopFocus(false);
                return;
            }
            // 标志位：requestFocus 会触发焦点变化监听 → onRefresh，
            // 但这是程序化恢复，不应再发起网络请求（否则会死循环）
            mTypeFocusRestoring = true;
            LinearLayoutManager llm = (LinearLayoutManager) mTypeRecycler.getLayoutManager();
            if (llm != null) {
                View v = llm.findViewByPosition(pos);
                if (v != null) v.requestFocus();
            }
            // 焦点已恢复到 typeRecycler 后，再解冻顶部
            // （freezeTopFocus 内部会先取消 navRecycler 选中，不会抢焦点）
            freezeTopFocus(false);
            mTypeFocusRestoring = false;
        }, 100);
    }

    /**
     * 冻结/解冻顶部区域（homeBtn + 导航栏 + siteName）和底部 recycler 的可聚焦性。
     * 海报 adapter 更新期间冻结，防止布局遍历的焦点搜索把焦点从 typeRecycler 抢走。
     * 关键：解冻 navRecycler 前先 setSelectedPosition(-1) 取消选中，
     * 否则 Leanback HorizontalGridView 会在 setFocusable(true) 时自动 requestFocus 到
     * 上次选中的项（通常是 position 0 = 搜索），导致可见闪烁。
     */
    private void freezeTopFocus(boolean freeze) {
        if (mHomeBtn != null) mHomeBtn.setFocusable(!freeze);
        if (mNavRecycler != null) {
            if (freeze) {
                mNavRecycler.setFocusable(false);
            } else {
                // 解冻前取消选中，防止 Leanback 自动抢焦点到搜索
                mNavRecycler.setSelectedPosition(-1);
                mNavRecycler.setFocusable(true);
            }
        }
        // siteName 也是 focusable=true（点击弹源列表），一并冻结
        if (mSiteName != null) mSiteName.setFocusable(!freeze);
        // 底部 recycler 在海报重绑期间也会抢焦点，一并冻结
        if (mRecycler != null) mRecycler.setFocusable(!freeze);
    }

    private void showContent() {
        // 只在首次加载完成时设置默认焦点到导航栏（搜索）；
        // 分类切换后的响应回来时，焦点应保持在 typeRecycler，不能被 setFocus 拉到搜索导致闪烁。
        boolean wasReady = mReady;
        mReady = true; // allow onRefresh to trigger categoryContent
        mOverlayProgress.setVisibility(View.GONE);
        checkAction(getIntent());
        setFunc();
        if (!wasReady) setFocus();
    }

    private void setFocus() {
        // 默认焦点在导航第一项（搜索），让 AITV 保持深色 pill 背景
        mNavRecycler.requestFocus();
        mNavRecycler.setSelectedPosition(0);
    }

    private void setFunc() {
        // 源名每次都更新（源可能切换）
        Site home = getHome();
        String name = home != null ? home.getName() : "";
        if (name.length() > 4) name = name.substring(0, 4);
        if (mSiteName != null) mSiteName.setText(name);

        // 以下初始化只执行一次：样式、监听器、功能项、spacing、焦点
        // 分类切换时 showContent 会重复调 setFunc，若每次都 requestFocus+setSelectedPosition(0)
        // 会把焦点从 typeRecycler 拉到搜索，造成可见闪烁。
        if (mFuncInited) return;
        mFuncInited = true;

        if (mHomeBtn instanceof TextView) TvSkin.get().stylePill((TextView) mHomeBtn);
        TvSkin.get().stylePill(mSiteName);
        TvSkin.get().stylePill(mWeekday);
        TvSkin.get().stylePill(mClock);
        mSiteName.setOnClickListener(v -> showDialog());
        updateClock();
        mClockHandler.removeCallbacks(mClockTick);
        mClockHandler.post(mClockTick);

        List<Func> items = new ArrayList<>();
        items.add(Func.create(R.string.home_search));
        items.add(Func.create(R.string.home_tab_history));
        items.add(Func.create(R.string.home_live));
        items.add(Func.create(R.string.home_keep));
        items.add(Func.create(R.string.home_push));
        items.add(Func.create(R.string.home_setting));
        mFuncAdapter.setItems(items, new BaseDiffCallback<>());
        mNavRecycler.setHorizontalSpacing(ResUtil.dp2px(6));
        mNavRecycler.setVerticalSpacing(ResUtil.dp2px(6));
        // 默认焦点在导航第一项（搜索），AITV 保持深色背景（与直播等导航项一致）
        mNavRecycler.requestFocus();
        mNavRecycler.setSelectedPosition(0);
        // homeBtn 右键 → navRecycler position 0（搜索）
        mHomeBtn.setOnKeyListener((v, keyCode, event) -> {
            if (keyCode == android.view.KeyEvent.KEYCODE_DPAD_RIGHT
                    && event.getAction() == android.view.KeyEvent.ACTION_DOWN) {
                HorizontalGridView nav = mNavRecycler;
                if (nav.getAdapter() != null && nav.getAdapter().getItemCount() > 0) {
                    nav.setSelectedPosition(0);
                    nav.scrollToPosition(0);
                    nav.requestFocus();
                    return true;
                }
            }
            return false;
        });
        // navRecycler 左边界 → homeBtn
        mNavRecycler.setOnKeyListener((v, keyCode, event) -> {
            if (keyCode == android.view.KeyEvent.KEYCODE_DPAD_LEFT) {
                if (mNavRecycler.getSelectedPosition() <= 0) {
                    mHomeBtn.requestFocus();
                    return true;
                }
            }
            return false;
        });
    }

    private void focusNavFirst() {
        mNavRecycler.requestFocus();
        mNavRecycler.setSelectedPosition(0);
        mNavRecycler.post(() -> {
            RecyclerView.ViewHolder vh = mNavRecycler.findViewHolderForAdapterPosition(0);
            if (vh != null) vh.itemView.requestFocus();
            else mNavRecycler.post(() -> {
                RecyclerView.ViewHolder vh2 = mNavRecycler.findViewHolderForAdapterPosition(0);
                if (vh2 != null) vh2.itemView.requestFocus();
            });
        });
    }

    private void updateClock() {
        Calendar cal = Calendar.getInstance();
        mClock.setText(String.format(Locale.getDefault(), "%02d:%02d",
                cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE)));
        String[] weekdays = {"周日", "周一", "周二", "周三", "周四", "周五", "周六"};
        mWeekday.setText(String.format(Locale.getDefault(), "%02d/%02d %s",
                cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH),
                weekdays[cal.get(Calendar.DAY_OF_WEEK) - 1]));
    }

    private void initConfig() {
        VodConfig.get().init().load(getCallback());
        LiveConfig.get().init().load();
        WallConfig.get().init();
    }

    private Callback getCallback() {
        return new Callback() {
            @Override
            public void success() {
                App.post(() -> showContent());
                getVideo();
                App.post(() -> PermissionUtil.requestFile(HomeActivity.this, allGranted -> PermissionUtil.requestNotify(HomeActivity.this)), 1500);
                App.post(() -> DLNARendererService.start(HomeActivity.this), 2500);
            }

            @Override
            public void error(String msg) {
                Notify.show(msg);
                App.post(() -> showContent());
            }
        };
    }

    private void getVideo() {
        mOverlayProgress.setVisibility(View.VISIBLE);
        mOverlayEmpty.setVisibility(View.GONE);
        mAdapter.clear();
        mTypeAdapter.addAll(new ArrayList<>());
        mTypeRecycler.setVisibility(View.GONE);
        mTypesInited = false; // 允许 homeContent 回来重新设置 types
        mResult = Result.empty();
        mViewModel.homeContent();
    }

    private void loadLive(String url) {
        LiveConfig.load(Config.find(url, 1), new Callback() {
            @Override
            public void success() {
                LiveActivity.start(getActivity());
            }
        });
    }

    private void checkAction(Intent intent) {
        if (Intent.ACTION_SEND.equals(intent.getAction())) {
            VideoActivity.push(this, intent.getStringExtra(Intent.EXTRA_TEXT));
        } else if (Intent.ACTION_VIEW.equals(intent.getAction()) && intent.getData() != null) {
            PermissionUtil.requestFile(this, allGranted -> checkType(intent));
        }
    }

    private void checkType(Intent intent) {
        if ("text/plain".equals(intent.getType()) || UrlUtil.path(intent.getData()).endsWith(".m3u")) {
            loadLive("file:/" + FileChooser.getPathFromUri(intent.getData()));
        } else {
            VideoActivity.push(this, intent.getData().toString());
        }
    }

    // =================== Hero 更新 ===================

    private void updateHero(Vod vod) {
        mHeroVod = vod;
        // v1 默认样式：不显示 TMDB 海报/文字，直接显示底层壁纸
        if ("v1".equals(mHomeStyle)) {
            if (mHeroBg != null) {
                Glide.with(this).clear(mHeroBg);
                mHeroBg.setImageDrawable(null);
            }
            if (mHeroLogoImg != null) mHeroLogoImg.setVisibility(View.GONE);
            if (mHeroNameText != null) mHeroNameText.setVisibility(View.GONE);
            if (mHeroMetaText != null) mHeroMetaText.setVisibility(View.GONE);
            if (mHeroDescText != null) mHeroDescText.setVisibility(View.GONE);
            return;
        }
        if (vod != null && !TextUtils.isEmpty(vod.getName())) {
            // TMDB：v3 优先 poster_path（竖版海报），v2 用 backdrop_path（横版壁纸）
            boolean isPosterFull = "v3".equals(mHomeStyle);
            // 首次加载（mHeroBg 无图）时用占位图，避免露出底层壁纸；
            // 后续切换分类时保持旧背景，直到新 TMDB 图加载完成，实现无缝衔接。
            boolean hasBg = mHeroBg != null && mHeroBg.getDrawable() != null;
            if (!hasBg) {
                int seed = Math.abs(String.valueOf(vod.getName()).hashCode());
                String ratio = isPosterFull ? "1920/1080" : "1920/600";
                String placeholder = "https://picsum.photos/seed/aitv" + seed + "/" + ratio;
                Glide.with(this).load(placeholder).centerCrop().into(mHeroBg);
            }
            if (isPosterFull) {
                TmdbHelper.fetchPoster(vod.getName(), poster -> {
                    if (poster != null && mHeroVod == vod && !isFinishing()) {
                        Glide.with(HomeActivity.this).load(poster).centerCrop().into(mHeroBg);
                    }
                    // 加载失败保持旧背景，不做任何操作
                });
            } else {
                TmdbHelper.fetchBackdrop(vod.getName(), backdrop -> {
                    if (backdrop != null && mHeroVod == vod && !isFinishing()) {
                        Glide.with(HomeActivity.this).load(backdrop).centerCrop().into(mHeroBg);
                    }
                    // 加载失败保持旧背景，不做任何操作
                });
            }
            // 标题：优先 TMDB logo_path（艺术字），降级文字
            // 保持旧标题显示，直到新标题加载完成，避免标题区域闪烁
            TmdbHelper.fetchLogo(vod.getName(), logoUrl -> {
                if (logoUrl != null && mHeroVod == vod && !isFinishing()) {
                    Glide.with(HomeActivity.this).load(logoUrl).into(mHeroLogoImg);
                    if (mHeroLogoImg != null) mHeroLogoImg.setVisibility(View.VISIBLE);
                    if (mHeroNameText != null) mHeroNameText.setVisibility(View.INVISIBLE);
                } else if (mHeroVod == vod) {
                    if (mHeroNameText != null) mHeroNameText.setVisibility(View.VISIBLE);
                }
            });
            if (mHeroNameText != null) mHeroNameText.setText(vod.getName());
            // meta / desc
            if (mHeroMetaText != null) {
                mHeroMetaText.setVisibility(View.VISIBLE);
                mHeroMetaText.setText(buildMeta(vod));
            }
            if (mHeroDescText != null) {
                mHeroDescText.setVisibility(View.VISIBLE);
                mHeroDescText.setText(vod.getContent());
            }
        } else {
            // vod 为空：保持旧背景不清空（避免露出底层壁纸），只隐藏标题信息
            if (mHeroLogoImg != null) mHeroLogoImg.setVisibility(View.INVISIBLE);
            if (mHeroNameText != null) mHeroNameText.setVisibility(View.INVISIBLE);
            if (mHeroMetaText != null) mHeroMetaText.setVisibility(View.INVISIBLE);
            if (mHeroDescText != null) mHeroDescText.setVisibility(View.INVISIBLE);
        }
    }

    private String buildMeta(Vod v) {
        StringBuilder sb = new StringBuilder();
        if (!TextUtils.isEmpty(v.getYear())) sb.append(v.getYear());
        if (!TextUtils.isEmpty(v.getTypeName())) {
            if (sb.length() > 0) sb.append(" · ");
            sb.append(v.getTypeName());
        }
        return sb.toString();
    }

    // =================== initEvent ===================

    @Override
    protected void initEvent() {
        // 空实现：BaseActivity 在 super.onCreate() 里自动调 initEvent，
        // 但那时 HomeActivity 还没 findViewById，所有 mXxx 都是 null。
        // 真正的事件初始化在 initHomeEvent()。
    }

    private void initHomeEvent() {
        // recycler 焦点变化 → 更新 hero + posterCard
        mRecycler.addOnChildViewHolderSelectedListener(new OnChildViewHolderSelectedListener() {
            @Override
            public void onChildViewHolderSelected(@NonNull RecyclerView parent, @Nullable RecyclerView.ViewHolder child, int position, int subposition) {
                if (position >= 0 && mAdapter.size() > position) {
                    Object item = mAdapter.get(position);
                    if (item instanceof Vod) {
                        updateHero((Vod) item);
                    }
                }
            }
        });

        // navRecycler 焦点变化（也更新 hero 为第一项）
        mNavRecycler.addOnChildViewHolderSelectedListener(new OnChildViewHolderSelectedListener() {
            @Override
            public void onChildViewHolderSelected(@NonNull RecyclerView parent, @Nullable RecyclerView.ViewHolder child, int position, int subposition) {
                // nav 焦点时 hero 保持当前状态即可，不做额外变更
            }
        });

        // typeRecycler 焦点变化 → TypeAdapter 的 setOnFocusChangeListener 会调 onRefresh(item)
        // （onRefresh 里做 selected 更新 + categoryContent 刷新海报）
        // 不再需要 addOnChildViewHolderSelectedListener（那是 Leanback HorizontalGridView 专有的）

        // homeBtn 点击 → 没有源时弹新增点播配置；有源时回到顶部；长按 → 刷新
        mHomeBtn.setOnClickListener(v -> {
            if (VodConfig.get().getSites().isEmpty()) {
                ConfigDialog.create().vod().show(this);
            } else {
                scrollToTop();
            }
        });
        mHomeBtn.setOnLongClickListener(v -> {
            onRefresh();
            return true;
        });
    }

    private void scrollToTop() {
        mNavRecycler.scrollToPosition(0);
        mTypeRecycler.scrollToPosition(0);
        mRecycler.scrollToPosition(0);
        mHomeBtn.requestFocus();
    }

    // =================== 事件总线 ===================

    @Subscribe(threadMode = ThreadMode.MAIN)
    public void onConfigEvent(ConfigEvent event) {
        switch (event.type()) {
            case VOD:
                RefreshEvent.history();
                RefreshEvent.home();
                break;
            case COMMON:
                setFunc();
                break;
            case BOOT:
                LiveActivity.start(this);
                break;
        }
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public void onRefreshEvent(RefreshEvent event) {
        switch (event.getType()) {
            case HOME:
                getVideo();
                break;
            case SIZE:
                getVideo();
                break;
        }
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public void onServerEvent(ServerEvent event) {
        switch (event.type()) {
            case SEARCH:
                SearchActivity.start(this, event.text());
                break;
            case PUSH:
                VideoActivity.push(this, event.text());
                break;
        }
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public void onCastEvent(CastEvent event) {
        if (VodConfig.get().getConfig().equals(event.config())) {
            VideoActivity.cast(this, event.history().save(VodConfig.getCid()));
        } else {
            VodConfig.load(event.config(), getCastCallback(event));
        }
    }

    private Callback getCastCallback(CastEvent event) {
        return new Callback() {
            @Override
            public void success() {
                onCastEvent(event);
            }

            @Override
            public void error(String msg) {
                Notify.show(msg);
            }
        };
    }

    // =================== Presenter onClick ===================

    @Override
    public void onItemClick(Func item) {
        if (item.getResId() == R.string.home_live) LiveActivity.start(this);
        else if (item.getResId() == R.string.home_keep) KeepActivity.start(this);
        else if (item.getResId() == R.string.home_push) PushActivity.start(this);
        else if (item.getResId() == R.string.home_search) SearchActivity.start(this);
        else if (item.getResId() == R.string.home_setting) SettingActivity.start(this);
        else if (item.getResId() == R.string.home_tab_history) HistoryActivity.start(this);
    }

    @Override
    public boolean onLongClick(Func item) {
        if (item.getResId() == R.string.home_search) {
            SearchActivity.start(this, "", getHome().getKey());
            return true;
        }
        return false;
    }

    @Override
    public void onItemClick(Class item) {
        Site home = getHome();
        if (item.isHome()) return;
        // 首页点分类 tab 永远只跳 VodActivity，不弹筛选
        // 记住选中的 type，从 VodActivity 回来恢复 TAB 突出显示
        int idx = mTypeAdapter.indexOf(item);
        mSelectedTypePosition = idx;
        for (int i = 0; i < mTypeAdapter.getItemCount(); i++) {
            mTypeAdapter.get(i).setSelected(i == idx);
        }
        mTypeAdapter.notifyDataSetChanged();
        String key = home != null && home.getKey() != null ? home.getKey() : "";
        VodActivity.start(this, key, mResult, idx);
    }

    @Override
    public void onRefresh(Class item) {
        // mReady = false 表示还在初始加载中，homeContent 还没跑完，
        // 这时 categoryContent 会抢数据导致海报加载卡死
        if (!mReady) return;
        // 上键 / 鼠标点击 TAB：只切换预览 + selected，不跳 VodActivity
        int idx = mTypeAdapter.indexOf(item);
        if (idx < 0) return;
        mSelectedTypePosition = idx;
        for (int i = 0; i < mTypeAdapter.getItemCount(); i++) {
            mTypeAdapter.get(i).setSelected(i == idx);
        }
        // 直接更新已在屏幕上的 child view 的 selected，不用 notifyDataSetChanged（会重建 ViewHolder 导致焦点丢失！）
        LinearLayoutManager llm = (LinearLayoutManager) mTypeRecycler.getLayoutManager();
        if (llm != null) {
            int first = llm.findFirstVisibleItemPosition();
            int last = llm.findLastVisibleItemPosition();
            for (int i = first; i <= last; i++) {
                View v = llm.findViewByPosition(i);
                if (v != null) v.setSelected(i == idx);
            }
        }
        // 程序化恢复焦点时不发起网络请求（海报刚刚由 addVideo 更新过，避免死循环）
        if (mTypeFocusRestoring) return;
        // 立即刷新下方海报（不等防抖，因为是手动触发）
        Site home = getHome();
        if (home == null || home.getKey() == null) return;
        // 已有内容时不显示 overlayProgress：避免全屏遮罩导致导航栏（含搜索）闪烁
        if (mAdapter.size() == 0) {
            mOverlayProgress.setVisibility(View.VISIBLE);
            mOverlayEmpty.setVisibility(View.GONE);
        }
        // 不立即 mAdapter.clear()：clear 会触发 HorizontalGridView 重绑偷走分类 TAB 焦点。
        // 等响应回来由 addVideo 统一替换数据，期间旧海报被 overlayProgress 遮盖。
        if (item.isHome()) {
            mViewModel.homeContent();
        } else {
            mViewModel.categoryContent(home.getKey(), item.getTypeId(), "1", item.getFilter(), new java.util.HashMap<>());
        }
    }

    @Override
    public void onItemClick(Vod item) {
        if (item.isAction()) mViewModel.action(getHome().getKey(), item.getAction());
        else if (getHome().isIndex()) CollectActivity.start(this, item.getName());
        else VideoActivity.start(this, getHome().getKey(), item.getId(), item.getName(), item.getPic());
    }

    @Override
    public boolean onLongClick(Vod item) {
        if (item.isAction()) return false;
        CollectActivity.start(this, item.getName());
        return true;
    }

    // =================== SiteListener ===================

    public void showDialog() {
        SiteDialog.create().pyImportListener(() -> {
            if (mPyTreeLauncher != null) mPyTreeLauncher.launch(null);
        }).show(this);
    }

    public void onRefresh() {
        getVideo();
    }

    public void reloadConfig() {
        VodConfig.get().clear().config(getConfig()).load(new Callback() {
            @Override
            public void start() {
                mOverlayProgress.setVisibility(View.VISIBLE);
            }

            @Override
            public void success() {
                initConfig();
            }

            @Override
            public void error(String msg) {
                Notify.show(msg);
                mOverlayProgress.setVisibility(View.GONE);
            }
        });
    }

    @Override
    public void setSite(Site item) {
        VodConfig.get().setHome(item);
        // 如果该站有 homePage（HTML 站点），直接打开 WebHomeActivity
        if (item != null && !TextUtils.isEmpty(item.getHomePage())) {
            WebHomeActivity.start(this, item.getHomePage(), item.getName());
        }
    }

    // =================== dispatchKeyEvent 焦点链 ===================

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        // MENU 键 → SiteDialog
        if (KeyUtil.isMenuKey(event)) {
            showDialog();
            return true;
        }

        // D-pad 焦点链（绕过 HorizontalGridView 几何搜索）：
        // homeBtn ↓ → typeRecycler
        // homeBtn → → navRecycler
        // navRecycler ←（最左）→ homeBtn  [由 nextFocusLeft 处理]
        // navRecycler ↓ → typeRecycler   [由 nextFocusDown 处理]
        // typeRecycler ↑ → homeBtn（不在 nav 时）或 navRecycler  [由 nextFocusUp 指向 navRecycler]
        // typeRecycler ↓ → recycler
        // recycler ↑（第一行首 item）→ typeRecycler

        if (KeyUtil.isActionDown(event)) {
            int keyCode = event.getKeyCode();

            // homeBtn ↓ → typeRecycler
            if (KeyUtil.isDownKey(event) && mHomeBtn.hasFocus()) {
                if (mTypeRecycler.getVisibility() == View.VISIBLE && mTypeRecycler.getAdapter() != null && mTypeRecycler.getAdapter().getItemCount() > 0) {
                    // 直接聚焦第一个子 view，确保焦点真正进入 typeRecycler
                    boolean focused = false;
                    for (int i = 0; i < mTypeRecycler.getChildCount(); i++) {
                        View child = mTypeRecycler.getChildAt(i);
                        if (child != null && child.isFocusable()) {
                            focused = child.requestFocus();
                            if (focused) break;
                        }
                    }
                    if (!focused) {
                        // 子 view 未就绪，先让 typeRecycler 获得焦点，下一帧再聚焦子 view
                        mTypeRecycler.requestFocus();
                        mTypeRecycler.post(() -> {
                            for (int i = 0; i < mTypeRecycler.getChildCount(); i++) {
                                View c = mTypeRecycler.getChildAt(i);
                                if (c != null && c.isFocusable()) {
                                    c.requestFocus();
                                    break;
                                }
                            }
                        });
                    }
                    return true;
                }
                // 没 type 时直接到 recycler
                if (mRecycler.getAdapter() != null && mRecycler.getAdapter().getItemCount() > 0) {
                    mRecycler.requestFocus();
                    return true;
                }
            }

            // homeBtn 右键已由 mHomeBtn.setOnKeyListener 处理（更可靠）
            // navRecycler 最后一个 item 按左边界（KEYCODE_DPAD_LEFT）→ homeBtn
            if (KeyUtil.isLeftKey(event) && mNavRecycler.hasFocus()) {
                int sel = mNavRecycler.getSelectedPosition();
                if (sel <= 0) {
                    mHomeBtn.requestFocus();
                    return true;
                }
            }

            // typeRecycler ↑ → homeBtn（因为 layout 里 nextFocusUp 指向 navRecycler，
            // 但如果 navRecycler 被焦点逻辑跳过我们兜底到 homeBtn）
            if (KeyUtil.isUpKey(event) && mTypeRecycler.hasFocus()) {
                mHomeBtn.requestFocus();
                return true;
            }

            // typeRecycler ← → 手动切换分类焦点（绕过几何搜索跳到 nav 的问题）
            if (mTypeRecycler.hasFocus() && (KeyUtil.isLeftKey(event) || KeyUtil.isRightKey(event))) {
                LinearLayoutManager llm = (LinearLayoutManager) mTypeRecycler.getLayoutManager();
                if (llm != null) {
                    // 遍历查找获得焦点的子 view（getFocusedChild 在 RecyclerView 中可能不准）
                    View focused = null;
                    int current = -1;
                    for (int i = 0; i < mTypeRecycler.getChildCount(); i++) {
                        View child = mTypeRecycler.getChildAt(i);
                        if (child != null && child.hasFocus()) {
                            focused = child;
                            current = mTypeRecycler.getChildAdapterPosition(child);
                            break;
                        }
                    }
                    int target = -1;
                    if (KeyUtil.isRightKey(event) && current >= 0 && current < mTypeAdapter.getItemCount() - 1) {
                        target = current + 1;
                    } else if (KeyUtil.isLeftKey(event) && current > 0) {
                        target = current - 1;
                    }
                    if (target >= 0) {
                        final int finalTarget = target;
                        View next = llm.findViewByPosition(finalTarget);
                        if (next != null) {
                            next.requestFocus();
                            return true;
                        } else {
                            // 目标 item 不在屏幕内，先滚动再聚焦
                            mTypeRecycler.scrollToPosition(finalTarget);
                            mTypeRecycler.post(() -> {
                                View v = llm.findViewByPosition(finalTarget);
                                if (v != null) v.requestFocus();
                            });
                            return true;
                        }
                    }
                }
            }

            // typeRecycler ↓ → recycler
            if (KeyUtil.isDownKey(event) && mTypeRecycler.hasFocus()) {
                if (mRecycler.getAdapter() != null && mRecycler.getAdapter().getItemCount() > 0) {
                    View child = mRecycler.getChildAt(0);
                    if (child != null) child.requestFocus();
                    return true;
                }
            }

            // typeRecycler OK/Enter → 跳转 VodActivity（分类列表页）
            // 注意：只有焦点真的在 typeRecycler 上才拦截，否则会吞掉顶部按钮等其它控件的点击
            if ((keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER)
                    && isTypeRecyclerFocused()) {
                int pos = getFocusedTypePosition();
                if (pos >= 0 && pos < mTypeAdapter.getItemCount()) {
                    onItemClick(mTypeAdapter.get(pos));
                    return true;
                }
            }

            // recycler ↑（第一行首 item）→ typeRecycler
            if (KeyUtil.isUpKey(event) && mRecycler.hasFocus()) {
                int sel = mRecycler.getSelectedPosition();
                if (sel <= 0) {
                    if (mTypeRecycler.getVisibility() == View.VISIBLE && mTypeRecycler.getAdapter() != null && mTypeRecycler.getAdapter().getItemCount() > 0) {
                        mTypeRecycler.requestFocus();
                        return true;
                    }
                    // 没有 type，退到 homeBtn
                    mHomeBtn.requestFocus();
                    return true;
                }
            }
        }
        return super.dispatchKeyEvent(event);
    }

    @Override
    protected void onResume() {
        super.onResume();
        // 从 VodActivity 回来时，恢复分类 TAB 突出显示 + 滚动到该 TAB
        applyTypeSelection();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt("selectedTypePosition", mSelectedTypePosition);
    }

    @Override
    protected void onPause() {
        super.onPause();
    }

    @Override
    protected void onBackInvoked() {
        ExitConfirmDialog.create(this::confirmExitHome).show(this);
    }

    private void confirmExitHome() {
        if (PlaybackService.isRunning()) Util.moveToBackground(this);
        else super.onBackInvoked();
    }

    @Override
    protected void onDestroy() {
        mClockHandler.removeCallbacks(mClockTick);
        DLNARendererService.stop(this);
        LiveConfig.get().clear();
        VodConfig.get().clear();
        OkHttp.get().clear();
        Source.get().exit();
        Server.get().stop();
        super.onDestroy();
    }
}
