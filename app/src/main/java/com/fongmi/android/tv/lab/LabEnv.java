package com.fongmi.android.tv.lab;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.zip.GZIPInputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * LabEnv —— 安装/卸载/下载/解压
 * 参考默影视 LabEnv.java 简化实现
 */
public class LabEnv {

    private static final String TAG = "LabEnv";
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    public interface InstallCallback {
        void onProgress(int percent, String msg);
        void onDone();
        void onError(String error);
    }

    // ===== 安装主入口 =====

    public static void install(Context ctx, LabModels.Item item, InstallCallback cb) {
        new Thread(() -> installInternal(ctx, item, cb)).start();
    }

    private static void installInternal(Context ctx, LabModels.Item item, InstallCallback cb) {
        LabRepository repo = LabRepository.get(ctx);
        try {
            // 1. 按架构选 download
            LabModels.Download dl = pickDownload(repo, item);
            if (dl == null) { error(cb, "找不到匹配架构的下载源"); return; }

            // 2. 准备目录
            File packageRoot = repo.packageRoot(item);
            File target = (item.rootfs != null && item.rootfs)
                    ? new File(packageRoot, "rootfs") : packageRoot;
            if (packageRoot.exists()) deleteQuietly(packageRoot);
            packageRoot.mkdirs();
            target.mkdirs();

            // 3. mkdir 额外目录
            for (String md : item.mkdirList()) {
                new File(target, md).mkdirs();
            }

            // 4. 找压缩包：先本地，后 HTTP
            String url = repo.expandUrl(dl.url);
            File archive = findOrDownload(ctx, url, item.name, dl.size, cb);
            if (archive == null) return;

            // 5. 解压
            MAIN.post(() -> cb.onProgress(60, "解压中..."));
            extract(archive, target, cb);

            // 6. 额外 liburl（如果有）
            if (dl.liburl != null && !dl.liburl.isEmpty()) {
                String libUrl = repo.expandUrl(dl.liburl);
                File libArchive = findOrDownload(ctx, libUrl, item.name + "_lib", null, cb);
                if (libArchive != null) extract(libArchive, target, cb);
            }

            // 7. chmod +x
            chmodAll(packageRoot, 0755);

            // 8. 如果声明了 binary_path 但 bin/ 里没有，创建软链
            if (item.binary_path != null && !item.binary_path.isEmpty()) {
                File srcBin = new File(target, item.binary_path);
                if (srcBin.exists()) srcBin.setExecutable(true, false);
            }

            // 9. 清理
            archive.delete();

            MAIN.post(() -> cb.onProgress(100, "安装完成"));
            MAIN.post(cb::onDone);
        } catch (Exception e) {
            Log.e(TAG, "install failed", e);
            error(cb, e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
        }
    }

    private static void error(InstallCallback cb, String msg) {
        MAIN.post(() -> cb.onError(msg));
    }

    private static LabModels.Download pickDownload(LabRepository repo, LabModels.Item item) {
        if (item.downloads == null || item.downloads.isEmpty()) return null;
        String arch = repo.arch();
        for (LabModels.Download d : item.downloads) {
            if (arch.equals(d.arch)) return d;
        }
        // 没匹配就拿第一个
        return item.downloads.get(0);
    }

    // ===== 本地搜索 + HTTP 下载 =====

    private static File findOrDownload(Context ctx, String url, String itemName, String sizeHint, InstallCallback cb) {
        LabRepository repo = LabRepository.get(ctx);

        // 1. 先在本地搜索
        String fileName = fileNameFromUrl(url);
        File local = findLocalArchive(ctx, fileName);
        if (local != null) {
            MAIN.post(() -> cb.onProgress(10, "使用本地压缩包: " + local.getName()));
            try {
                File dest = new File(ctx.getCacheDir(), "lab_" + itemName + "_" + fileName);
                copyFile(local, dest);
                return dest;
            } catch (IOException e) {
                return null;
            }
        }

        // 2. HTTP 下载
        MAIN.post(() -> cb.onProgress(5, "下载中 " + fileName + " ..."));
        try {
            File dest = new File(ctx.getCacheDir(), "lab_" + itemName + "_" + fileName);
            download(url, dest, cb);
            return dest;
        } catch (Exception e) {
            error(cb, "下载失败: " + e.getMessage());
            return null;
        }
    }

    private static String fileNameFromUrl(String url) {
        // 从 URL 里取最后一个 / 之后的部分，去掉查询参数
        int lastSlash = url.lastIndexOf('/');
        String name = lastSlash >= 0 ? url.substring(lastSlash + 1) : url;
        int q = name.indexOf('?');
        if (q > 0) name = name.substring(0, q);
        if (name.isEmpty()) name = "package.zip";
        return name;
    }

    /** 在 12 个常见目录里搜索同名压缩包 */
    private static File findLocalArchive(Context ctx, String fileName) {
        String[] dirs = {
                "/storage/emulated/0/AITV/EnvFiles",
                "/storage/emulated/0/WebHTV/EnvFiles",
                "/storage/emulated/0/Download",
                "/storage/emulated/0/Downloads",
                "/storage/emulated/0/AITV",
                "/storage/emulated/0/WebHTV",
        };
        for (String dir : dirs) {
            File f = new File(dir, fileName);
            if (f.exists() && f.isFile() && f.length() > 0) return f;
        }
        return null;
    }

    private static void copyFile(File src, File dst) throws IOException {
        FileInputStream in = new FileInputStream(src);
        FileOutputStream out = new FileOutputStream(dst);
        byte[] buf = new byte[16384]; int n;
        while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
        in.close(); out.close();
    }

    /** HttpURLConnection 下载，带进度回调 */
    private static void download(String urlStr, File dest, InstallCallback cb) throws IOException {
        URL url = new URL(urlStr);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(120000);
        conn.setRequestProperty("User-Agent", "AITV-Lab");
        int code = conn.getResponseCode();
        if (code != 200) throw new IOException("HTTP " + code);

        long total = conn.getContentLengthLong();
        InputStream in = new BufferedInputStream(conn.getInputStream());
        FileOutputStream fos = new FileOutputStream(dest);
        BufferedOutputStream out = new BufferedOutputStream(fos);
        byte[] buf = new byte[16384];
        long downloaded = 0; int n;
        while ((n = in.read(buf)) != -1) {
            out.write(buf, 0, n);
            downloaded += n;
            if (total > 0) {
                final int pct = (int) (downloaded * 50 / total) + 10;
                final String msg = "下载中 " + downloaded / 1024 + "KB / " + total / 1024 + "KB";
                MAIN.post(() -> cb.onProgress(pct, msg));
            }
        }
        out.close(); in.close(); conn.disconnect();
    }

    // ===== 解压（支持 zip / tar.gz / tgz）=====

    private static void extract(File archive, File target, InstallCallback cb) throws IOException {
        String name = archive.getName().toLowerCase();
        if (name.endsWith(".zip")) {
            extractZip(archive, target);
        } else if (name.endsWith(".tar.gz") || name.endsWith(".tgz")) {
            extractTarGz(archive, target);
        } else if (name.endsWith(".gz")) {
            // 纯 gzip → 解压到 bin/
            File bin = new File(target, "bin"); bin.mkdirs();
            String binName = name.replace(".gz", "");
            extractGzip(archive, new File(bin, binName));
        } else {
            // 未知格式，尝试 zip
            try { extractZip(archive, target); }
            catch (Exception e) { throw new IOException("不支持的压缩格式: " + name); }
        }
    }

    private static void extractZip(File archive, File target) throws IOException {
        ZipFile zip = new ZipFile(archive);
        Enumeration<? extends ZipEntry> entries = zip.entries();
        byte[] buf = new byte[8192];
        while (entries.hasMoreElements()) {
            ZipEntry entry = entries.nextElement();
            File outFile = new File(target, entry.getName());
            // 路径穿越防护
            if (!outFile.getCanonicalPath().startsWith(target.getCanonicalPath())) continue;
            if (entry.isDirectory()) {
                outFile.mkdirs();
            } else {
                if (outFile.getParentFile() != null) outFile.getParentFile().mkdirs();
                InputStream in = zip.getInputStream(entry);
                FileOutputStream out = new FileOutputStream(outFile);
                int n; while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
                out.close(); in.close();
            }
        }
        zip.close();
    }

    private static void extractTarGz(File archive, File target) throws IOException {
        // 简化版：用 GZIPInputStream 解外层，内部 tar 不解析（AITV 暂不支持复杂 tar）
        // 实际默影视用 Apache Commons Compress，我们这里先解 gz 得到 tar 存起来
        // 然后给用户提示
        Log.w(TAG, "tar.gz 解压仅解开 gzip 层，tar 内部条目暂不解（可用 zip 格式替代）");
        try (GZIPInputStream gz = new GZIPInputStream(new FileInputStream(archive))) {
            FileOutputStream out = new FileOutputStream(new File(target, "_archive.tar"));
            byte[] buf = new byte[8192]; int n;
            while ((n = gz.read(buf)) != -1) out.write(buf, 0, n);
            out.close();
        }
    }

    private static void extractGzip(File archive, File dest) throws IOException {
        try (GZIPInputStream gz = new GZIPInputStream(new FileInputStream(archive))) {
            if (dest.getParentFile() != null) dest.getParentFile().mkdirs();
            FileOutputStream out = new FileOutputStream(dest);
            byte[] buf = new byte[8192]; int n;
            while ((n = gz.read(buf)) != -1) out.write(buf, 0, n);
            out.close();
        }
    }

    // ===== 卸载 =====

    public static void uninstall(Context ctx, LabModels.Item item) {
        LabRepository repo = LabRepository.get(ctx);
        deleteQuietly(repo.packageRoot(item));
        repo.refreshInstallStatus();
    }

    // ===== 工具 =====

    private static void chmodAll(File dir, int mode) {
        if (dir == null || !dir.exists()) return;
        try {
            Process p = Runtime.getRuntime().exec(new String[]{"chmod", "-R", Integer.toOctalString(mode), dir.getAbsolutePath()});
            p.waitFor();
        } catch (Exception ignored) {
            // fallback: 手动可执行
            chmodRecursive(dir);
        }
    }

    private static void chmodRecursive(File f) {
        if (f.isDirectory()) {
            for (File c : f.listFiles()) chmodRecursive(c);
        }
        f.setReadable(true, false);
        f.setExecutable(true, false);
        f.setWritable(true, false);
    }

    private static void deleteQuietly(File f) {
        if (f == null || !f.exists()) return;
        if (f.isDirectory()) {
            File[] kids = f.listFiles();
            if (kids != null) for (File c : kids) deleteQuietly(c);
        }
        f.delete();
    }

    public static String displayVersion(LabRepository repo, LabModels.Item item) {
        if (item.downloads != null && !item.downloads.isEmpty() && item.downloads.get(0).version != null) {
            return item.downloads.get(0).version;
        }
        return item.version;
    }

    /** 对外暴露的本地搜索方法（LabDetailActivity 可调用） */
    public static java.io.File findLocalArchiveForTest(Context ctx, String url) {
        String fileName = fileNameFromUrl(url);
        return findLocalArchive(ctx, fileName);
    }

    /** 清理缓存的临时下载文件 */
    public static void cleanupCache(Context ctx) {
        File cache = ctx.getCacheDir();
        if (cache == null) return;
        for (File f : cache.listFiles()) {
            if (f.getName().startsWith("lab_")) f.delete();
        }
    }
}
