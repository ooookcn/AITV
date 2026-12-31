package com.fongmi.android.tv.ui.dialog;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.fragment.app.FragmentActivity;
import androidx.viewbinding.ViewBinding;

import com.fongmi.android.tv.App;
import com.fongmi.android.tv.R;
import com.fongmi.android.tv.api.config.LocalJs;
import com.fongmi.android.tv.api.config.LocalPy;
import com.fongmi.android.tv.databinding.DialogApiAddBinding;
import com.fongmi.android.tv.ui.custom.CustomTextListener;
import com.fongmi.android.tv.utils.FileChooser;
import com.fongmi.android.tv.utils.Notify;
import com.fongmi.android.tv.utils.ResUtil;
import com.fongmi.android.tv.utils.Task;
import com.github.catvod.utils.Path;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

public class ApiAddDialog extends BaseAlertDialog {

    private DialogApiAddBinding binding;
    private Callback callback;
    private boolean append = true;

    public static ApiAddDialog create() {
        return new ApiAddDialog();
    }

    public ApiAddDialog params(String name, String url, boolean useSource) {
        return params(name, url, useSource, true);
    }

    public ApiAddDialog params(String name, String url, boolean useSource, boolean vod) {
        Bundle args = new Bundle();
        args.putString("name", name == null ? "" : name);
        args.putString("url", url == null ? "" : url);
        args.putBoolean("use", useSource);
        args.putBoolean("vod", vod);
        setArguments(args);
        return this;
    }

    public ApiAddDialog callback(Callback callback) {
        this.callback = callback;
        return this;
    }

    public void show(FragmentActivity activity) {
        show(activity.getSupportFragmentManager(), null);
    }

    @Override
    protected ViewBinding getBinding() {
        return binding = DialogApiAddBinding.inflate(getLayoutInflater());
    }

    @Override
    protected MaterialAlertDialogBuilder getBuilder() {
        return new MaterialAlertDialogBuilder(requireActivity(), R.style.ThemeOverlay_WebHTV_LightDialog).setView(getBinding().getRoot());
    }

    @Override
    protected void initView() {
        boolean vod = getArguments() == null || getArguments().getBoolean("vod", true);
        if (getArguments() != null) {
            binding.name.setText(getArguments().getString("name", ""));
            binding.url.setText(getArguments().getString("url", ""));
            binding.useSource.setChecked(getArguments().getBoolean("use", true));
        }
        binding.btnBatch.setVisibility(vod ? View.VISIBLE : View.GONE);
    }

    @Override
    protected void initEvent() {
        binding.btnCancel.setOnClickListener(v -> dismiss());
        binding.btnConfirm.setOnClickListener(v -> onConfirm());
        binding.btnLocal.setOnClickListener(v -> FileChooser.from(launcher).show());
        binding.btnBatch.setOnClickListener(v -> folderLauncher.launch(null));
        binding.url.addTextChangedListener(new CustomTextListener() {
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                detect(s.toString(), start, before, count);
            }
        });
    }

    @Override
    public void onStart() {
        super.onStart();
        configureWindow();
        if (TextUtils.isEmpty(binding.url.getText())) binding.url.requestFocus();
        else binding.name.requestFocus();
    }

    private void detect(String s, int start, int before, int count) {
        if (s.isEmpty()) {
            append = true;
        } else if (append && count == 1 && start == 0 && before == 0 && s.length() == 1) {
            String c = s;
            binding.url.post(() -> {
                if (!append || !c.equalsIgnoreCase(binding.url.getText().toString())) return;
                append = false;
                if ("h".equalsIgnoreCase(c)) binding.url.append("ttp://");
                else if ("f".equalsIgnoreCase(c)) binding.url.append("ile://");
                else if ("a".equalsIgnoreCase(c)) binding.url.append("ssets://");
            });
        } else if (s.length() > 1) {
            append = false;
        }
    }

    private void onConfirm() {
        String url = fixUrl(binding.url.getText().toString().trim());
        String name = binding.name.getText().toString().trim();
        if (url.isEmpty()) {
            Notify.show(R.string.api_mgr_url_required);
            binding.url.requestFocus();
            return;
        }
        if (callback != null) callback.onAddApi(name, url, binding.useSource.isChecked());
        dismiss();
    }

    private String fixUrl(String url) {
        if (url.startsWith("http://ttps://")) return "https://" + url.substring(14);
        if (url.startsWith("https://ttps://")) return "https://" + url.substring(15);
        if (url.startsWith("file://ile://")) return "file://" + url.substring(13);
        if (url.startsWith("assets://ssets://")) return "assets://" + url.substring(17);
        return url;
    }

    private void configureWindow() {
        if (getDialog() == null || getDialog().getWindow() == null) return;
        Window window = getDialog().getWindow();
        WindowManager.LayoutParams params = window.getAttributes();
        int width = Math.min(Math.round(ResUtil.getScreenWidth(requireContext()) * 0.88f), ResUtil.dp2px(440));
        params.width = Math.max(width, ResUtil.dp2px(300));
        params.height = WindowManager.LayoutParams.WRAP_CONTENT;
        params.gravity = Gravity.CENTER;
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.getDecorView().setPadding(0, 0, 0, 0);
        window.setAttributes(params);
        window.setLayout(params.width, WindowManager.LayoutParams.WRAP_CONTENT);
    }

    private final ActivityResultLauncher<Intent> launcher = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
        if (result.getResultCode() != Activity.RESULT_OK || result.getData() == null || result.getData().getData() == null) return;
        String path = FileChooser.getPathFromUri(result.getData().getData());
        if (TextUtils.isEmpty(path)) return;
        String url = "file:/" + path.replace(Path.rootPath(), "");
        binding.url.setText(url);
        binding.url.setSelection(url.length());
        append = false;
    });

    private final ActivityResultLauncher<Uri> folderLauncher = registerForActivityResult(new ActivityResultContracts.OpenDocumentTree(), this::onFolder);

    private void onFolder(Uri uri) {
        if (uri == null || getActivity() == null) return;
        boolean useSource = binding.useSource.isChecked();
        Notify.progress(requireActivity());
        Task.submit(() -> {
            try {
                int py = LocalPy.importTree(App.get(), uri);
                int js = LocalJs.importTree(App.get(), uri);
                App.post(() -> finishImport(py, js, useSource));
            } catch (Throwable e) {
                e.printStackTrace();
                App.post(() -> {
                    Notify.dismiss();
                    Notify.show(e.getMessage());
                });
            }
        });
    }

    private void finishImport(int py, int js, boolean useSource) {
        Notify.dismiss();
        if (!isAdded() || getActivity() == null) return;
        int count = py + js;
        if (count <= 0) {
            Notify.show(R.string.api_mgr_py_none);
        } else {
            Notify.show(getString(R.string.api_mgr_py_imported, count));
            if (callback != null) callback.onImportScripts(py, js, useSource);
            dismiss();
        }
    }

    public interface Callback {

        void onAddApi(String name, String url, boolean useSource);

        default void onImportPy(int count, boolean useSource) {
        }

        default void onImportScripts(int py, int js, boolean useSource) {
            onImportPy(py + js, useSource);
        }
    }
}
