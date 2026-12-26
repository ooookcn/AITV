package com.fongmi.android.tv.lab;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import com.github.catvod.Proxy;
import com.fongmi.android.tv.server.Server;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * LabRepository —— 对齐默影视 LabConfig + LabEnv 核心
 * 单例，负责 lab.json 加载、安装状态、路径辅助
 */
public class LabRepository {

    private static final String PREF = "lab";
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private static LabRepository instance;
    private final Context context;
    private final Gson gson = new GsonBuilder().setLenient().create();

    private volatile LabModels.LabConfig config;
    private volatile String loadError = "";

    public interface LoadCallback {
        void onLoaded(LabModels.LabConfig config);
        void onError(String error);
    }

    public static synchronized LabRepository get(Context ctx) {
        if (instance == null) instance = new LabRepository(ctx.getApplicationContext());
        return instance;
    }

    private LabRepository(Context ctx) {
        this.context = ctx;
    }

    // ===== 核心：加载配置 =====

    public LabModels.LabConfig getConfig() {
        if (config == null) loadSync();
        return config;
    }

    public String getLoadError() {
        return loadError;
    }

    public void reload(LoadCallback cb) {
        EXECUTOR.execute(() -> {
            try {
                loadSync();
                MAIN.post(() -> cb.onLoaded(config));
            } catch (Exception e) {
                loadError = e.getMessage();
                MAIN.post(() -> cb.onError(loadError));
            }
        });
    }

    private synchronized void loadSync() {
        try {
            loadError = "";
            String json = readJson();
            if (json == null) { loadError = "找不到 lab.json"; config = emptyConfig(); return; }
            config = gson.fromJson(json, LabModels.LabConfig.class);
            if (config == null) { config = emptyConfig(); return; }
            if (config.groups == null) config.groups = new ArrayList<>();
            if (config.lists == null) config.lists = new ArrayList<>();
            refreshInstallStatus();
        } catch (Exception e) {
            loadError = e.getClass().getSimpleName() + ": " + e.getMessage();
            config = emptyConfig();
        }
    }

    /** 按优先级搜索 lab.json */
    private String readJson() {
        // 1. 先在本地磁盘候选路径找（用户手动放进去的）
        String[] candidates = {
                "/storage/emulated/0/AITV/lab.json",
                "/storage/emulated/0/WebHTV/lab.json",
                "/storage/emulated/0/Download/lab.json",
                "/storage/emulated/0/Downloads/lab.json",
                "/storage/emulated/0/Documents/lab.json",
                "/storage/emulated/0/lab.json",
        };
        for (String p : candidates) {
            File f = new File(p);
            if (f.exists()) {
                try { return readAll(new FileInputStream(f)); } catch (Exception ignored) {}
            }
        }
        // 2. 读 assets 内置的 lab.json（兜底）
        try {
            return readAll(context.getAssets().open("lab.json"));
        } catch (Exception ignored) {}
        return null;
    }

    private static String readAll(InputStream is) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = is.read(buf)) != -1) baos.write(buf, 0, n);
        is.close();
        return baos.toString(StandardCharsets.UTF_8.name());
    }

    private LabModels.LabConfig emptyConfig() {
        LabModels.LabConfig c = new LabModels.LabConfig();
        c.groups = new ArrayList<>();
        c.lists = new ArrayList<>();
        return c;
    }

    // ===== 路径辅助 =====

    /** 工具安装根目录 = /data/.../files/lab/ */
    public File baseRoot() {
        File dir = new File(context.getFilesDir(), "lab");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    /** 单个工具目录 = /data/.../files/lab/{name}/ */
    public File packageRoot(LabModels.Item item) {
        return new File(baseRoot(), item.name);
    }

    /** 共享 bin = /data/.../files/lab/bin/ */
    public File sharedBin() {
        File dir = new File(baseRoot(), "bin");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    /** 兼容旧 API */
    public String getEnvRootPath() {
        return baseRoot().getAbsolutePath();
    }

    // ===== 架构 =====

    public String arch() {
        String[] abis = android.os.Build.SUPPORTED_ABIS;
        for (String a : abis) {
            if ("arm64-v8a".equals(a) || "armeabi-v7a".equals(a)
                    || "x86_64".equals(a) || "x86".equals(a)) return a;
        }
        return "arm64-v8a";
    }

    // ===== 安装状态 =====

    /** 判断 item 是否已安装 */
    public boolean installed(LabModels.Item item) {
        File pr = packageRoot(item);
        if (!pr.exists() || !pr.isDirectory()) return false;
        // rootfs 类型
        if (item.rootfs != null && item.rootfs) {
            File rootfs = new File(pr, "rootfs");
            return rootfs.exists() && rootfs.isDirectory() && rootfs.list().length > 0;
        }
        // 有 binary_path → 检查 binary 是否存在
        if (item.binary_path != null && !item.binary_path.isEmpty()) {
            File bin = new File(pr, item.binary_path);
            if (bin.exists()) return true;
        }
        // 有 bin 目录且非空
        File binDir = new File(pr, "bin");
        if (binDir.exists() && binDir.isDirectory() && binDir.list().length > 0) return true;
        // 目录本身非空（python/nodejs 可能这样）
        return pr.list().length > 0;
    }

    /** 刷新所有 item 安装状态 */
    public void refreshInstallStatus() {
        if (config == null || config.lists == null) return;
        for (LabModels.Item item : config.lists) {
            item.installed = installed(item);
            item.installedVersion = item.installed ? item.version : null;
            // 显示第一个 download 的 size
            if (item.downloads != null && !item.downloads.isEmpty() && item.downloads.get(0).size != null) {
                item.installedSize = item.downloads.get(0).size;
            } else {
                item.installedSize = "";
            }
        }
    }

    // ===== URL 占位符替换 =====

    public String serverPort() {
        int port = Proxy.getPort();
        if (port <= 0) {
            try { Server.get().startManage(); port = Proxy.getPort(); } catch (Exception ignored) {}
        }
        if (port <= 0) port = 9978;
        return String.valueOf(port);
    }

    public String expandUrl(String url) {
        if (url == null) return null;
        return url
                .replace("{serverPort}", serverPort())
                .replace("{sdcard}", "/storage/emulated/0")
                .replace("{dataPath}", baseRoot().getAbsolutePath());
    }

    public String expandCmd(LabModels.Item item, String cmd) {
        if (cmd == null) return null;
        File pkgRoot = packageRoot(item);
        return cmd
                .replace("{serverPort}", serverPort())
                .replace("{sdcard}", "/storage/emulated/0")
                .replace("{dataPath}", new File(pkgRoot, "data").getAbsolutePath())
                .replace("{envRootPath}", pkgRoot.getAbsolutePath())
                .replace("{cachePath}", context.getCacheDir().getAbsolutePath());
    }
}
