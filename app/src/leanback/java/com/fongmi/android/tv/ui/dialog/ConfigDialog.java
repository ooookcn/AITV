package com.fongmi.android.tv.ui.dialog;

import android.app.Dialog;
import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
import android.view.View;
import android.view.Window;
import android.view.inputmethod.EditorInfo;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.FragmentActivity;
import androidx.viewbinding.ViewBinding;

import com.fongmi.android.tv.App;
import com.fongmi.android.tv.R;
import com.fongmi.android.tv.api.config.CatMd5;
import com.fongmi.android.tv.api.config.LiveConfig;
import com.fongmi.android.tv.api.config.LocalJs;
import com.fongmi.android.tv.api.config.LocalPy;
import com.fongmi.android.tv.api.config.VodConfig;
import com.fongmi.android.tv.api.config.WallConfig;
import com.fongmi.android.tv.bean.Config;
import com.fongmi.android.tv.db.AppDatabase;
import com.fongmi.android.tv.databinding.DialogConfigBinding;
import com.fongmi.android.tv.event.ServerEvent;
import com.fongmi.android.tv.impl.ConfigListener;
import com.fongmi.android.tv.server.Server;
import com.fongmi.android.tv.utils.FileChooser;
import com.fongmi.android.tv.utils.Notify;
import com.fongmi.android.tv.utils.QRCode;
import com.fongmi.android.tv.utils.ResUtil;
import com.fongmi.android.tv.utils.Task;
import com.github.catvod.utils.Path;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import org.greenrobot.eventbus.EventBus;
import org.greenrobot.eventbus.Subscribe;
import org.greenrobot.eventbus.ThreadMode;

import java.util.Objects;

public class ConfigDialog extends BaseAlertDialog {

    private DialogConfigBinding binding;
    private boolean edit;
    private String url;
    private int type;

    // 批量 PY 目录选择 launcher
    private final ActivityResultLauncher<Uri> mPyTreeLauncher = registerForActivityResult(
            new ActivityResultContracts.OpenDocumentTree(), this::onPyTreeSelected);

    public static ConfigDialog create() {
        return new ConfigDialog();
    }

    public ConfigDialog vod() {
        type = 0;
        return this;
    }

    public ConfigDialog live() {
        type = 1;
        return this;
    }

    public ConfigDialog wall() {
        type = 2;
        return this;
    }

    public ConfigDialog edit() {
        edit = true;
        return this;
    }

    public void show(FragmentActivity activity) {
        show(activity.getSupportFragmentManager(), null);
    }

    @Override
    @NonNull
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        // 霓紫幻电半透明弹窗壳（不再使用白色 LightDialog）
        Dialog dialog = new Dialog(requireContext());
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(getBinding().getRoot());
        initView();
        initEvent();
        return dialog;
    }

    @Override
    protected ViewBinding getBinding() {
        return binding = DialogConfigBinding.inflate(getLayoutInflater());
    }

    @Override
    protected MaterialAlertDialogBuilder getBuilder() {
        return builder().setView(getBinding().getRoot());
    }

    @Override
    protected void initView() {
        Config config = getConfig();
        binding.title.setText(getDialogTitle());
        binding.name.setText(edit ? config.getName() : "");
        binding.text.setText(url = config.getUrl());
        binding.text.setSelection(TextUtils.isEmpty(url) ? 0 : url.length());
        binding.positive.setText(edit ? R.string.dialog_edit : R.string.dialog_positive);
        binding.code.setImageBitmap(QRCode.getLightBitmap(Server.get().getAddress(4), 200, 0));
        binding.info.setText(highlightUrl(ResUtil.getString(R.string.push_info, Server.get().getAddress()).replace("\uff0c", "\n")));
        // 批量PY源按钮 —— 仅点播(vod)新增模式下显示
        binding.btnPy.setVisibility((type == 0 && !edit) ? View.VISIBLE : View.GONE);
    }

    /** 霓虹风格：推送地址用青色高亮，其余文字保持亮白 */
    private CharSequence highlightUrl(String text) {
        SpannableString span = new SpannableString(text);
        int start = 0;
        while (true) {
            int http = text.indexOf("http", start);
            if (http < 0) break;
            int end = text.indexOf('\n', http);
            if (end < 0) end = text.length();
            span.setSpan(new ForegroundColorSpan(0xFFA5F3FC), http, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            start = end;
        }
        return span;
    }

    @Override
    protected void initEvent() {
        binding.btnPy.setOnClickListener(v -> {
            if (mPyTreeLauncher != null) mPyTreeLauncher.launch(null);
        });
        binding.choose.setOnClickListener(this::onChoose);
        binding.positive.setOnClickListener(this::onPositive);
        binding.negative.setOnClickListener(this::onNegative);
        // text 输入框：不再有 detect() 自动补全 http://（和软键盘/粘贴/扫码冲突）
        // 正常情况下用户都是粘贴完整 URL 或扫码输入，不需要手动敲 http://
        binding.text.setOnEditorActionListener((textView, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) binding.positive.performClick();
            return true;
        });
    }

    private void onPyTreeSelected(Uri treeUri) {
        if (treeUri == null || getActivity() == null) return;
        FragmentActivity activity = requireActivity();
        Notify.progress(activity);
        Task.submit(() -> {
            try {
                int py = LocalPy.importTree(App.get(), treeUri);
                int js = LocalJs.importTree(App.get(), treeUri);
                App.post(() -> {
                    Notify.dismiss();
                    int count = py + js;
                    if (count > 0) {
                        Notify.show("已导入 " + count + " 个 PY/JS 源");
                        // 自动切换到对应的本地脚本合集
                        boolean preferJs = js > 0 && (py == 0 || js >= py);
                        Config merged = preferJs ? LocalJs.get() : LocalPy.get();
                        if (merged != null && !isStateSaved()) {
                            dismiss();
                            ((ConfigListener) activity).setConfig(merged);
                        }
                    } else {
                        Notify.show("未找到 .py / .js 文件");
                    }
                });
            } catch (Throwable e) {
                App.post(() -> {
                    Notify.dismiss();
                    Notify.show("导入失败: " + e.getMessage());
                });
            }
        });
    }

    private String getUrl() {
        return switch (type) {
            case 0 -> VodConfig.getUrl();
            case 1 -> LiveConfig.getUrl();
            case 2 -> WallConfig.getUrl();
            default -> "";
        };
    }

    private Config getConfig() {
        return switch (type) {
            case 0 -> VodConfig.get().getConfig();
            case 1 -> LiveConfig.get().getConfig();
            case 2 -> WallConfig.get().getConfig();
            default -> Config.create(type);
        };
    }

    private Config getStoredConfig() {
        return switch (type) {
            case 0 -> Config.vod();
            case 1 -> Config.live();
            case 2 -> Config.wall();
            default -> Config.create(type);
        };
    }

    private int getTypeName() {
        return switch (type) {
            case 0 -> R.string.setting_vod;
            case 1 -> R.string.setting_live;
            case 2 -> R.string.setting_wall;
            default -> R.string.remote_trust_config_type;
        };
    }

    private String getDialogTitle() {
        int action = edit ? R.string.remote_trust_config_edit : R.string.remote_trust_config_add;
        return getString(R.string.setting_config_dialog_title, getString(action), getString(getTypeName()));
    }

    private void onChoose(View view) {
        FileChooser.from(launcher).show();
    }

    private void onPositive(View view) {
        String name = binding.name.getText().toString().trim();
        String text = binding.text.getText().toString().trim();
        if (type == 0 && !edit && CatMd5.isMd5Url(text)) {
            addCatMd5(text, name);
            return;
        }
        try {
            Config config = saveConfig(text, name);
            if (config == null) {
                Notify.show(R.string.remote_trust_config_url_required);
                binding.text.requestFocus();
                return;
            }
            ((ConfigListener) requireActivity()).setConfig(config);
            dismiss();
        } catch (Throwable e) {
            e.printStackTrace();
            Notify.show("保存失败: " + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage()));
            dismiss();
        }
    }

    private void addCatMd5(String text, String name) {
        if (getActivity() == null) return;
        FragmentActivity activity = requireActivity();
        Notify.progress(activity);
        Task.submit(() -> {
            try {
                Config config = CatMd5.add(text, name);
                App.post(() -> {
                    Notify.dismiss();
                    
                    if (!isStateSaved()) {
                        dismiss();
                        ((ConfigListener) activity).setConfig(config);
                    }
                });
            } catch (Throwable e) {
                App.post(() -> {
                    Notify.dismiss();
                    Notify.show("猫源导入失败: " + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage()));
                });
            }
        });
    }

    private Config saveConfig(String text, String name) {
        if (text.isEmpty()) {
            if (!edit) return null;
            if (!TextUtils.isEmpty(url)) Config.delete(url, type);
            return getStoredConfig();
        }
        if (type == 0 && !edit) {
            String raw = text.startsWith("/") ? "file://" + text : text;
            if (LocalJs.isJsUrl(raw)) return LocalJs.add(raw);
            if (LocalPy.isPyUrl(raw)) return LocalPy.add(raw);
        }
        // 安全网：确保 URL 有正确 scheme
        text = sanitizeUrl(text);
        if (edit) {
            return Config.find(url, type).url(text).name(name).update();
        } else {
            Config exists = AppDatabase.get().getConfigDao().find(text, type);
            return exists != null ? exists : Config.create(type).url(text).name(name).update();
        }
    }

    /**
     * 修复 detect() 被删掉后可能残留的 URL scheme 问题：
     * - ttp:// → http://（补 h）
     * - ttps:// → https://（补 h）
     * - 没有 scheme 的补 http://
     */
    private String sanitizeUrl(String url) {
        String u = url.trim();
        // 修复被截断的 scheme
        if (u.startsWith("ttp://")) u = "h" + u;
        else if (u.startsWith("ttps://")) u = "h" + u;
        else if (u.startsWith("ile://")) u = "f" + u;
        else if (u.startsWith("ssets://")) u = "a" + u;
        // 没有 scheme 则补 http://
        if (!u.contains("://")) u = "http://" + u;
        return u;
    }

    private void onNegative(View view) {
        dismiss();
    }

    @Subscribe(threadMode = ThreadMode.MAIN)
    public void onServerEvent(ServerEvent event) {
        if (event.type() != ServerEvent.Type.SETTING) return;
        binding.name.setText(event.name());
        binding.text.setText(event.text());
        binding.text.setSelection(binding.text.getText().length());
    }

    @Override
    public void onStart() {
        super.onStart();
        setWidth(0.55f);
        Window window = getDialog() == null ? null : getDialog().getWindow();
        if (window != null) window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        EventBus.getDefault().register(this);
    }

    @Override
    public void onStop() {
        super.onStop();
        EventBus.getDefault().unregister(this);
    }

    private final ActivityResultLauncher<Intent> launcher = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
        if (result.getResultCode() != Activity.RESULT_OK || result.getData() == null || result.getData().getData() == null) return;
        FragmentActivity activity = requireActivity();
        String path = Objects.toString(FileChooser.getPathFromUri(result.getData().getData()), "");
        if (TextUtils.isEmpty(path)) return;
        App.post(() -> {
            if (activity.isFinishing() || activity.isDestroyed()) return;
            dismissAllowingStateLoss();
            App.post(() -> ((ConfigListener) activity).setConfig(saveConfig("file:/" + path.replace(Path.rootPath(), ""), binding.name.getText().toString().trim())), 100);
        }, 100);
    });
}
