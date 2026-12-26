package com.fongmi.android.tv.ui.activity;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Html;
import android.text.Spanned;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewbinding.ViewBinding;

import com.fongmi.android.tv.R;
import com.fongmi.android.tv.databinding.ActivityLabDetailBinding;
import com.fongmi.android.tv.lab.LabEnv;
import com.fongmi.android.tv.lab.LabModels;
import com.fongmi.android.tv.lab.LabRepository;
import com.fongmi.android.tv.lab.LabRunner;
import com.fongmi.android.tv.ui.base.BaseActivity;
import com.fongmi.android.tv.utils.Notify;
import com.google.gson.Gson;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * LabDetailActivity —— 1:1 对齐默影视
 * 下载安装 → LabEnv.install（在线 HTTP + 本地搜索）
 * 运行命令 → LabRunner.run（ProcessBuilder + applyEnv）
 */
public class LabDetailActivity extends BaseActivity {

    private static final String EXTRA_ITEM = "lab_item_json";
    private ActivityLabDetailBinding mBinding;
    private LabModels.Item item;
    private LabRepository repo;
    private boolean outputExpanded = false;

    public static void start(Activity activity, LabModels.Item item) {
        Intent intent = new Intent(activity, LabDetailActivity.class);
        intent.putExtra(EXTRA_ITEM, new Gson().toJson(item));
        activity.startActivity(intent);
    }

    public static void pickAndInstall(Activity activity) {
        Notify.show("请先进入工具详情页再安装");
    }

    @Override
    protected ViewBinding getBinding() {
        return mBinding = ActivityLabDetailBinding.inflate(getLayoutInflater());
    }

    @Override
    protected void initView(Bundle savedInstanceState) {
        repo = LabRepository.get(this);
        String json = getIntent().getStringExtra(EXTRA_ITEM);
        if (json != null) {
            item = new Gson().fromJson(json, LabModels.Item.class);
        }
        if (item == null) {
            Notify.show("工具数据加载失败");
            finish();
            return;
        }
        repo.refreshInstallStatus();
        refreshUI();
        setupCommands();
    }

    @Override
    protected void initEvent() {
        mBinding.installBtn.setOnClickListener(v -> {
            if (item.installed) {
                // 已安装 → 静默重新安装
                new AlertDialog.Builder(this)
                        .setTitle("重新安装")
                        .setMessage("确定要重新下载安装 " + item.name + " 吗？")
                        .setPositiveButton("确定", (d, w) -> startInstall())
                        .setNegativeButton("取消", null)
                        .show();
            } else {
                startInstall();
            }
        });

        mBinding.uninstallBtn.setOnClickListener(v -> {
            new AlertDialog.Builder(this)
                    .setTitle("卸载")
                    .setMessage("确定要卸载 " + item.name + " 吗？")
                    .setPositiveButton("确定", (d, w) -> {
                        LabEnv.uninstall(this, item);
                        Notify.show(item.name + " 已卸载");
                        item.installed = false;
                        refreshUI();
                    })
                    .setNegativeButton("取消", null)
                    .show();
        });

        mBinding.outputToggle.setOnClickListener(v -> {
            outputExpanded = !outputExpanded;
            mBinding.outputScroll.setVisibility(outputExpanded ? View.VISIBLE : View.GONE);
        });
    }

    // ===== 安装 =====

    private void startInstall() {
        LabModels.Download dl = null;
        if (item.downloads != null && !item.downloads.isEmpty()) {
            dl = item.downloads.get(0);
            for (LabModels.Download d : item.downloads) {
                if (repo.arch().equals(d.arch)) { dl = d; break; }
            }
        }
        if (dl == null || dl.url == null || dl.url.isEmpty()) {
            Notify.show("没有可用的下载源");
            return;
        }

        // 先找本地
        File localFind = LabEnv.findLocalArchiveForTest(this, repo.expandUrl(dl.url));
        if (localFind != null) {
            Notify.show("使用本地压缩包: " + localFind.getName());
        } else {
            Notify.show("开始下载 " + repo.expandUrl(dl.url));
        }

        showProgress(true);
        LabEnv.install(this, item, new LabEnv.InstallCallback() {
            @Override public void onProgress(int percent, String msg) {
                runOnUiThread(() -> {
                    mBinding.progressBar.setProgress(percent);
                    mBinding.progressText.setText(msg);
                });
            }
            @Override public void onDone() {
                runOnUiThread(() -> {
                    showProgress(false);
                    repo.refreshInstallStatus();
                    item.installed = repo.installed(item);
                    refreshUI();
                    Notify.show(item.name + " 安装完成");
                });
            }
            @Override public void onError(String error) {
                runOnUiThread(() -> {
                    showProgress(false);
                    Notify.show("安装失败: " + error);
                });
            }
        });
    }

    private void showProgress(boolean show) {
        mBinding.progressContainer.setVisibility(show ? View.VISIBLE : View.GONE);
        if (show) {
            mBinding.progressBar.setProgress(0);
            mBinding.progressText.setText("准备中...");
        }
    }

    // ===== UI 刷新 =====

    private void refreshUI() {
        repo.refreshInstallStatus();
        item.installed = repo.installed(item);

        String name = item.name != null ? item.name : "?";
        mBinding.nameText.setText(name);
        mBinding.versionBadge.setText(item.version != null ? item.version : "");
        mBinding.sizeText.setText(LabEnv.displayVersion(repo, item));
        // infoText 支持 HTML：JSON 自动包 <code> 显示等宽
        String infoRaw = item.info != null ? item.info : "暂无描述";
        if (infoRaw.contains("{") || infoRaw.contains("[")) {
            // 检测到 JSON 结构 → 用 HTML code 块包裹，等宽字体
            String escaped = android.text.TextUtils.htmlEncode(infoRaw)
                    .replace("\n", "<br/>");
            String html = "<span style='color:#ccffffff'>说明：</span><br/><span style='font-family:monospace;font-size:11.5pt;color:#8bd3dd'>"
                    + escaped + "</span>";
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N) {
                mBinding.infoText.setText(Html.fromHtml(html, Html.FROM_HTML_MODE_LEGACY));
            } else {
                mBinding.infoText.setText(Html.fromHtml(html));
            }
        } else {
            mBinding.infoText.setText(infoRaw);
        }

        GradientDrawable bg = (GradientDrawable) mBinding.iconBg.getBackground();
        bg.setColor(android.graphics.Color.parseColor(getColorForGroup(item.group)));
        mBinding.iconInitial.setText(name.substring(0, 1).toUpperCase());

        if (item.installed) {
            mBinding.statusBadge.setText("已安装");
            mBinding.statusBadge.setBackgroundResource(R.drawable.shape_lab_installed);
            mBinding.installBtn.setText("重新安装");
            mBinding.installBtn.setBackgroundResource(R.drawable.shape_lab_install_btn);
            mBinding.uninstallBtn.setVisibility(View.VISIBLE);
        } else {
            mBinding.statusBadge.setText("未安装");
            mBinding.statusBadge.setBackgroundResource(R.drawable.shape_lab_not_installed);
            mBinding.installBtn.setText("下载安装");
            mBinding.installBtn.setBackgroundResource(R.drawable.shape_lab_install_btn);
            mBinding.uninstallBtn.setVisibility(View.GONE);
        }
    }

    // ===== 命令列表 =====

    private void setupCommands() {
        List<LabModels.Command> commands = item.commands != null ? item.commands : new ArrayList<>();
        mBinding.commandList.setLayoutManager(new LinearLayoutManager(this));
        mBinding.commandList.setAdapter(new CommandAdapter(commands));
    }

    private void runCommandWithVarDialog(LabModels.Command cmd) {
        Map<String, String> vars = new LinkedHashMap<>();
        if (cmd.hasVariables()) {
            // 简化版：AlertDialog + EditText 构造变量输入面板
            LinearLayout container = new LinearLayout(this);
            container.setOrientation(LinearLayout.VERTICAL);
            container.setPadding(48, 24, 48, 12);

            for (LabModels.Variable v : cmd.variables) {
                TextView label = new TextView(this);
                label.setText((v.name != null ? v.name : v.key) + (v.required ? " *" : ""));
                label.setTextColor(0xFFFFFFFF);
                label.setTextSize(15);
                container.addView(label);

                EditText et = new EditText(this);
                et.setHint(v.hint != null ? v.hint : "请输入");
                if (v.defaultValue != null) et.setText(v.defaultValue);
                et.setTextColor(0xFFFFFFFF);
                et.setHintTextColor(0xFF888888);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                lp.topMargin = 4;
                container.addView(et, lp);

                vars.put(v.key, et.getText().toString());
            }

            new AlertDialog.Builder(this)
                    .setTitle(cmd.name)
                    .setView(container)
                    .setPositiveButton("运行", (d, w) -> {
                        for (int i = 0; i < cmd.variables.size(); i++) {
                            EditText et = (EditText) container.getChildAt(i * 2 + 1);
                            vars.put(cmd.variables.get(i).key, et.getText().toString());
                        }
                        runCommand(cmd, vars);
                    })
                    .setNegativeButton("取消", null)
                    .show();
        } else {
            runCommand(cmd, vars);
        }
    }

    private void runCommand(LabModels.Command cmd, Map<String, String> vars) {
        if (!item.installed) {
            Notify.show("请先安装 " + item.name);
            return;
        }

        // 展开 vars 里没填的用 defaultValue
        if (cmd.variables != null) {
            for (LabModels.Variable v : cmd.variables) {
                if (!vars.containsKey(v.key) || vars.get(v.key) == null || vars.get(v.key).isEmpty()) {
                    if (v.defaultValue != null) vars.put(v.key, v.defaultValue);
                }
            }
        }

        // 清空输出框 + 展开
        mBinding.outputText.setText("");
        outputExpanded = true;
        mBinding.outputScroll.setVisibility(View.VISIBLE);

        Notify.show("运行: " + cmd.name);

        LabRunner.run(this, item, cmd, vars, new LabRunner.OutputListener() {
            @Override public void onOutput(String text) {
                runOnUiThread(() -> {
                    TextView tv = mBinding.outputText;
                    tv.append(text + "\n");
                    // 自动滚动到底
                    mBinding.outputScroll.post(() -> mBinding.outputScroll.fullScroll(View.FOCUS_DOWN));
                });
            }
            @Override public void onDone(int exitCode) {
                runOnUiThread(() -> mBinding.outputText.append("\n[exit code: " + exitCode + "]"));
            }
            @Override public void onError(String error) {
                runOnUiThread(() -> {
                    mBinding.outputText.append("\n[错误] " + error);
                    Notify.show("运行失败: " + error);
                });
            }
        });
    }

    // ===== Adapter =====

    private class CommandAdapter extends RecyclerView.Adapter<CommandAdapter.ViewHolder> {
        private final List<LabModels.Command> data;

        CommandAdapter(List<LabModels.Command> data) { this.data = data; }

        @NonNull @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_lab_command, parent, false);
            return new ViewHolder(v);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder h, int position) {
            LabModels.Command cmd = data.get(position);
            h.name.setText(cmd.name != null ? cmd.name : "?");
            h.desc.setText(cmd.description != null && !cmd.description.isEmpty()
                    ? cmd.description : (cmd.command != null ? cmd.command : ""));

            h.itemView.setOnClickListener(v -> runCommandWithVarDialog(cmd));
            h.runBtn.setOnClickListener(v -> runCommandWithVarDialog(cmd));
        }

        @Override public int getItemCount() { return data.size(); }

        class ViewHolder extends RecyclerView.ViewHolder {
            TextView name, desc, runBtn;
            ImageView statusDot;
            ViewHolder(View v) {
                super(v);
                name = v.findViewById(R.id.cmdName);
                desc = v.findViewById(R.id.cmdDesc);
                runBtn = v.findViewById(R.id.runBtn);
                statusDot = v.findViewById(R.id.statusDot);
            }
        }
    }

    private String getColorForGroup(String group) {
        if (group == null) return "#607D8B";
        switch (group) {
            case "runtime": return "#4A90D9";
            case "tools": return "#8BC34A";
            case "network": return "#FF9800";
            case "ubuntu": return "#E91E63";
            default: return "#607D8B";
        }
    }
}
