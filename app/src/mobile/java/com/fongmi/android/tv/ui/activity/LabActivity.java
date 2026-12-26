package com.fongmi.android.tv.ui.activity;

import android.app.Activity;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewbinding.ViewBinding;

import com.fongmi.android.tv.R;
import com.fongmi.android.tv.databinding.ActivityLabBinding;
import com.fongmi.android.tv.lab.LabModels;
import com.fongmi.android.tv.lab.LabRepository;
import com.fongmi.android.tv.ui.base.BaseActivity;
import com.fongmi.android.tv.utils.Notify;
import com.google.android.material.tabs.TabLayout;

import java.util.ArrayList;
import java.util.List;

public class LabActivity extends BaseActivity {

    private ActivityLabBinding mBinding;
    private LabRepository repo;
    private final List<LabModels.Group> groups = new ArrayList<>();
    private final List<LabModels.Item> allTools = new ArrayList<>();
    private int currentTab = 0;
    private ToolAdapter adapter;

    public static void start(Activity activity) {
        activity.startActivity(new Intent(activity, LabActivity.class));
    }

    @Override
    protected ViewBinding getBinding() {
        return mBinding = ActivityLabBinding.inflate(getLayoutInflater());
    }

    @Override
    protected void initView(Bundle savedInstanceState) {
        repo = LabRepository.get(this);
        loadData();
        setupTabs();
        setupList();
    }

    @Override
    protected void initEvent() {
        mBinding.helpIcon.setOnClickListener(v ->
                Notify.show("实验室帮助：压缩包可放到 /storage/emulated/0/AITV/EnvFiles/ 或使用在线下载"));
        mBinding.addIcon.setOnClickListener(v ->
                Notify.show("请点击工具卡片进入详情页安装"));
        mBinding.settingsIcon.setOnClickListener(v ->
                Notify.show("安装根目录：" + repo.baseRoot().getAbsolutePath()));
    }

    private void loadData() {
        LabModels.LabConfig config = repo.getConfig();
        groups.clear();
        allTools.clear();
        if (config.groups != null) groups.addAll(config.groups);
        if (config.lists != null) allTools.addAll(config.lists);
    }

    private void setupTabs() {
        mBinding.tabLayout.addTab(mBinding.tabLayout.newTab().setText("全部"));
        for (LabModels.Group g : groups) {
            mBinding.tabLayout.addTab(mBinding.tabLayout.newTab().setText(g.name));
        }
        mBinding.tabLayout.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override public void onTabSelected(TabLayout.Tab tab) {
                currentTab = tab.getPosition();
                refreshList();
            }
            @Override public void onTabUnselected(TabLayout.Tab tab) {}
            @Override public void onTabReselected(TabLayout.Tab tab) {}
        });
    }

    private void setupList() {
        mBinding.recyclerView.setLayoutManager(new LinearLayoutManager(this));
        adapter = new ToolAdapter(filterTools(currentTab));
        mBinding.recyclerView.setAdapter(adapter);
    }

    private void refreshList() {
        repo.refreshInstallStatus();
        adapter.setData(filterTools(currentTab));
    }

    private List<LabModels.Item> filterTools(int tab) {
        List<LabModels.Item> result = new ArrayList<>();
        if (tab == 0) {
            result.addAll(allTools);
        } else {
            int groupIdx = tab - 1;
            if (groupIdx >= 0 && groupIdx < groups.size()) {
                String groupId = groups.get(groupIdx).id;
                for (LabModels.Item t : allTools) {
                    if (groupId.equals(t.group)) result.add(t);
                }
            }
        }
        return result;
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshList();
    }

    // ============ Adapter ============

    private class ToolAdapter extends RecyclerView.Adapter<ToolAdapter.ViewHolder> {
        private List<LabModels.Item> data;

        ToolAdapter(List<LabModels.Item> data) { this.data = data; }

        void setData(List<LabModels.Item> data) {
            this.data = data;
            notifyDataSetChanged();
        }

        @NonNull @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_lab_tool, parent, false);
            return new ViewHolder(v);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder h, int position) {
            LabModels.Item item = data.get(position);
            String name = item.name != null ? item.name : "?";
            h.name.setText(name);
            h.version.setText(item.version != null ? item.version : "");
            h.desc.setText(item.info != null && !item.info.isEmpty()
                    ? item.info.split("\n")[0] : "");
            h.size.setText(item.installedSize != null ? item.installedSize : "");

            h.initial.setText(name.substring(0, 1).toUpperCase());
            GradientDrawable bg = (GradientDrawable) h.iconBg.getBackground();
            bg.setColor(android.graphics.Color.parseColor(getColorForGroup(item.group)));

            if (item.installed) {
                h.status.setText("已安装");
                h.status.setBackgroundResource(R.drawable.shape_lab_installed);
            } else {
                h.status.setText("未安装");
                h.status.setBackgroundResource(R.drawable.shape_lab_not_installed);
            }

            h.itemView.setOnClickListener(v ->
                    LabDetailActivity.start(LabActivity.this, item));
        }

        @Override public int getItemCount() { return data.size(); }

        class ViewHolder extends RecyclerView.ViewHolder {
            TextView name, version, desc, status, size, initial;
            View iconBg;
            ViewHolder(View v) {
                super(v);
                name = v.findViewById(R.id.nameText);
                version = v.findViewById(R.id.versionBadge);
                desc = v.findViewById(R.id.descText);
                status = v.findViewById(R.id.statusBadge);
                size = v.findViewById(R.id.sizeText);
                initial = v.findViewById(R.id.iconInitial);
                iconBg = v.findViewById(R.id.iconBg);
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
