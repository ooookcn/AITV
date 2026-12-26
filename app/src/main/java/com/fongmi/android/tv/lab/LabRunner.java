package com.fongmi.android.tv.lab;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * LabRunner —— 命令执行器
 * 参考默影视 LabRunner.java 简化实现
 */
public class LabRunner {

    private static final String TAG = "LabRunner";
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    // key = item.name + ":" + command.id
    private static final Map<String, Process> RUNNING = new ConcurrentHashMap<>();
    private static final Map<String, OutputStream> STDIN = new ConcurrentHashMap<>();

    public interface OutputListener {
        void onOutput(String text);
        void onDone(int exitCode);
        void onError(String error);
    }

    // ===== 执行入口 =====

    /** 运行命令：展开变量 → 组环境变量 → 起 sh -c 进程 → 读输出 */
    public static Process run(Context ctx, LabModels.Item item, LabModels.Command cmd,
                              Map<String, String> userVars, OutputListener listener) {
        String key = item.name + ":" + cmd.id;
        stop(key); // 先停掉上次运行的同 key

        try {
            LabRepository repo = LabRepository.get(ctx);

            // 1. 展开变量
            String expanded = expandAll(repo, item, cmd.command, userVars);

            // 2. 组环境变量
            ProcessBuilder pb = new ProcessBuilder("/system/bin/sh", "-c", expanded);
            pb.directory(repo.packageRoot(item));
            pb.redirectErrorStream(true);
            applyEnv(pb.environment(), ctx, repo, item);

            // 3. 启动
            Process p = pb.start();
            RUNNING.put(key, p);
            STDIN.put(key, p.getOutputStream());

            // 4. 读输出
            new Thread(() -> pump(p, key, listener)).start();

            Log.d(TAG, "started " + key + " cmd=" + expanded);
            return p;
        } catch (Exception e) {
            Log.e(TAG, "run failed", e);
            if (listener != null) MAIN.post(() -> listener.onError(e.getMessage()));
            return null;
        }
    }

    /** 快速运行：不带变量输入，直接展开占位符 */
    public static Process runQuick(Context ctx, LabModels.Item item, LabModels.Command cmd, OutputListener listener) {
        return run(ctx, item, cmd, new LinkedHashMap<>(), listener);
    }

    // ===== 变量展开 =====

    /** 把 command 里的 {xxx} 全部替换成实际值 */
    private static String expandAll(LabRepository repo, LabModels.Item item, String cmd, Map<String, String> userVars) {
        if (cmd == null) return "";
        File pkgRoot = repo.packageRoot(item);
        String s = cmd;

        // 1. 内置占位符
        s = s.replace("{serverPort}", repo.serverPort());
        s = s.replace("{sdcard}", "/storage/emulated/0");
        s = s.replace("{envRootPath}", pkgRoot.getAbsolutePath());
        s = s.replace("{dataPath}", new File(pkgRoot, "data").getAbsolutePath());

        // 2. 用户传入的变量值（优先级最高）
        if (userVars != null) {
            for (Map.Entry<String, String> e : userVars.entrySet()) {
                s = s.replace("{" + e.getKey() + "}", e.getValue() == null ? "" : e.getValue());
            }
        }
        return s;
    }

    // ===== 环境变量组装 =====

    private static void applyEnv(Map<String, String> env, Context ctx, LabRepository repo, LabModels.Item item) {
        File pkgRoot = repo.packageRoot(item);
        File sharedBin = repo.sharedBin();

        // 1. PATH
        LinkedHashMap<String, Boolean> pathSet = new LinkedHashMap<>();
        pathSet.put(sharedBin.getAbsolutePath(), true);
        pathSet.put(new File(pkgRoot, "bin").getAbsolutePath(), true);
        pathSet.put(repo.baseRoot().getAbsolutePath(), true);
        pathSet.put("/system/bin", true);
        pathSet.put("/system/xbin", true);
        pathSet.put("/vendor/bin", true);
        pathSet.put("/sbin", true);

        // item.var_path 里声明的 PATH
        if (item.var_path != null) {
            String vp = item.var_path.get("PATH");
            if (vp != null) {
                // {xxx} 前缀 → 拼到 packageRoot 下
                String expanded = expandAll(repo, item, vp, null);
                for (String p : expanded.split(":")) {
                    if (p.startsWith("{") && p.endsWith("}")) continue; // 未展开的跳过
                    pathSet.put(p, true);
                }
            }
        }

        String joined = String.join(":", pathSet.keySet());
        env.put("PATH", joined);

        // 2. LD_LIBRARY_PATH
        StringBuilder ld = new StringBuilder();
        ld.append(sharedBin.getAbsolutePath());
        String existingLd = System.getenv("LD_LIBRARY_PATH");
        if (existingLd != null) ld.append(":").append(existingLd);
        env.put("LD_LIBRARY_PATH", ld.toString());

        // 3. item.var_path 里声明的其他变量
        if (item.var_path != null) {
            for (Map.Entry<String, String> e : item.var_path.entrySet()) {
                if ("PATH".equals(e.getKey())) continue; // PATH 已处理
                String v = expandAll(repo, item, e.getValue(), null);
                env.put(e.getKey(), v);
            }
        }

        // 4. item.settings 面板里的变量
        if (item.settings != null) {
            for (LabModels.Setting s : item.settings) {
                String val = s.defaultValue != null ? s.defaultValue : "";
                env.put(s.key, expandAll(repo, item, val, null));
            }
        }

        // 5. 所有已安装包的 XXX_BIN 变量（例: NODEJS_BIN=/files/lab/nodejs/node）
        addBinEnvVars(env, repo);

        // 6. HOME / TMPDIR
        env.put("HOME", pkgRoot.getAbsolutePath());
        env.put("TMPDIR", ctx.getCacheDir().getAbsolutePath());

        // 7. Node.js 特殊处理
        if ("nodejs".equalsIgnoreCase(item.name)) {
            env.put("NODE_OPTIONS", "--max-old-space-size=512");
        }
    }

    private static void addBinEnvVars(Map<String, String> env, LabRepository repo) {
        File base = repo.baseRoot();
        if (!base.exists()) return;
        for (File pkg : base.listFiles()) {
            if (!pkg.isDirectory() || pkg.getName().equals("bin")) continue;
            // 找 binary_path 声明的二进制
            for (LabModels.Item item : repo.getConfig().lists) {
                if (item.name.equals(pkg.getName()) && item.binary_path != null) {
                    File bin = new File(pkg, item.binary_path);
                    if (bin.exists()) {
                        String var = item.name.toUpperCase() + "_BIN";
                        env.put(var, bin.getAbsolutePath());
                    }
                }
            }
        }
    }

    // ===== 输出读取 =====

    private static void pump(Process p, String key, OutputListener listener) {
        StringBuilder sb = new StringBuilder();
        try {
            BufferedReader reader = new BufferedReader(new InputStreamReader(p.getInputStream()));
            String line;
            while ((line = reader.readLine()) != null) {
                final String out = line;
                sb.append(line).append("\n");
                if (listener != null) {
                    MAIN.post(() -> listener.onOutput(out));
                }
            }
            int exit = p.waitFor();
            RUNNING.remove(key);
            STDIN.remove(key);
            if (listener != null) {
                final int ec = exit;
                MAIN.post(() -> listener.onDone(ec));
            }
            Log.d(TAG, key + " exit=" + exit);
        } catch (Exception e) {
            RUNNING.remove(key);
            STDIN.remove(key);
            if (listener != null) {
                MAIN.post(() -> listener.onError(e.getMessage()));
            }
        }
    }

    // ===== 控制 =====

    public static void stop(String key) {
        Process p = RUNNING.remove(key);
        if (p != null) {
            try { p.destroy(); } catch (Exception ignored) {}
        }
        STDIN.remove(key);
    }

    public static void stopAll() {
        for (String key : new ArrayList<>(RUNNING.keySet())) stop(key);
    }

    public static boolean isRunning(String key) {
        Process p = RUNNING.get(key);
        return p != null && p.isAlive();
    }

    public static void writeInput(String key, String text) {
        OutputStream os = STDIN.get(key);
        if (os != null) {
            try { os.write((text + "\n").getBytes()); os.flush(); } catch (Exception ignored) {}
        }
    }
}
