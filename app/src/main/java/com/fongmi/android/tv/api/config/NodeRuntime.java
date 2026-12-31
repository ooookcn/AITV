package com.fongmi.android.tv.api.config;

import android.text.TextUtils;
import android.util.Log;

import com.fongmi.android.tv.App;
import com.fongmi.android.tv.utils.Notify;
import com.github.catvod.net.OkHttp;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import okhttp3.Call;
import okhttp3.Response;

/**
 * Private, headless Node.js runtime loader used only by CatVod MD5 ("猫源") sources.
 *
 * Starting with 4.0.0 the APK no longer bundles php/python/nodejs and the Lab UI
 * has been removed. CatVod bundles are Node.js programs, so this class restores
 * the node binary on demand from a local nodejs.zip or the upstream chunked
 * manifest, verifies it and unpacks it into app-private storage.
 */
public final class NodeRuntime {

    private static final String TAG = "NodeRuntime";
    private static final int PART_THREADS = 4;
    private static final long PART_TIMEOUT = TimeUnit.SECONDS.toMillis(180);
    private static final String MANIFEST_URL = "https://gh-proxy.com/https://raw.githubusercontent.com/Hululu007/xingchen-lab-assets/main/env/env-node.json";
    private static final String CHUNKS_BASE = "https://gh-proxy.com/https://raw.githubusercontent.com/Hululu007/xingchen-lab-assets/main/";
    private static final String[] LOCAL_ARCHIVES = {
            "/storage/emulated/0/AITV/EnvFiles/nodejs.zip",
            "/storage/emulated/0/WebHTV/EnvFiles/nodejs.zip",
            "/storage/emulated/0/Download/nodejs.zip",
            "/storage/emulated/0/Downloads/nodejs.zip",
            "/storage/emulated/0/AITV/nodejs.zip",
    };

    private static final Object LOCK = new Object();

    private NodeRuntime() {
    }

    /** Returns an executable node binary if one has already been restored. */
    public static File findNode() {
        File root = new File(App.get().getFilesDir(), "runtime");
        File[] candidates = {
                new File(root, "nodejs/bin/node"),
                // Legacy locations from builds that installed Node through Lab
                new File(App.get().getFilesDir(), "lab/nodejs/bin/node"),
                new File(App.get().getFilesDir(), "lab/bin/node"),
        };
        for (File candidate : candidates) {
            if (candidate.exists() && candidate.canExecute()) return candidate;
        }
        return null;
    }

    /** Synchronously restores Node.js if missing, returning the executable or null. */
    public static File ensureNode() {
        File existing = findNode();
        if (existing != null) return existing;
        synchronized (LOCK) {
            existing = findNode();
            if (existing != null) return existing;
            try {
                App.post(() -> Notify.show("猫源首次加载：正在并行下载 Node 运行环境（约 52MB），请稍候…"));
                File archive = findLocalArchive();
                if (archive == null) archive = downloadChunked();
                File node = install(archive);
                if (node != null) App.post(() -> Notify.show("猫源 Node 运行环境已就绪"));
                return node;
            } catch (Throwable e) {
                Log.w(TAG, "ensureNode failed: " + e.getMessage());
                return null;
            }
        }
    }

    private static File findLocalArchive() {
        for (String path : LOCAL_ARCHIVES) {
            File file = new File(path);
            if (file.exists() && file.isFile() && file.length() > 0) return file;
        }
        return null;
    }

    private static File downloadChunked() throws Exception {
        File cache = App.get().getCacheDir();
        File manifest = new File(cache, "node_manifest.json");
        File partsDir = new File(cache, "node_chunks");
        File merged = new File(cache, "node_chunks.zip");
        if (!partsDir.exists() && !partsDir.mkdirs()) throw new IOException("无法创建分片缓存目录");
        download(MANIFEST_URL, manifest, true);
        JSONObject json = new JSONObject(readText(manifest));
        JSONArray parts = json.optJSONArray("parts");
        if (parts == null || parts.length() == 0) throw new IOException("运行环境清单中无分片");
        long chunkSize = json.optLong("chunkSize", 8388608L);
        // Fetch the 7 x 8 MB chunks concurrently instead of one by one; finished
        // chunks stay cached so a failed attempt only retries the missing ones.
        ExecutorService pool = Executors.newFixedThreadPool(Math.min(PART_THREADS, parts.length()));
        List<Future<?>> futures = new ArrayList<>();
        try {
            for (int i = 0; i < parts.length(); i++) {
                final String url = CHUNKS_BASE + parts.getString(i);
                final File part = new File(partsDir, "p" + i);
                final long expect = i == parts.length() - 1 ? -1 : chunkSize;
                if (part.isFile() && part.length() > 0 && (expect < 0 || part.length() == expect)) continue;
                futures.add(pool.submit((java.util.concurrent.Callable<Void>) () -> {
                    download(url, part, true);
                    return null;
                }));
            }
            for (Future<?> future : futures) future.get();
        } finally {
            pool.shutdownNow();
        }
        if (merged.exists() && !merged.delete()) throw new IOException("无法清理旧的分片缓存");
        try (OutputStream out = new BufferedOutputStream(new FileOutputStream(merged))) {
            for (int i = 0; i < parts.length(); i++) {
                File part = new File(partsDir, "p" + i);
                if (!part.isFile() || part.length() <= 0) throw new IOException("运行环境分片缺失：" + i);
                try (InputStream in = new BufferedInputStream(new FileInputStream(part))) {
                    copy(in, out);
                }
            }
            out.flush();
        }
        String expected = json.optString("sha256", "");
        if (!TextUtils.isEmpty(expected) && !sha256Hex(merged).equalsIgnoreCase(expected)) {
            merged.delete();
            deleteQuietly(partsDir);
            throw new IOException("运行环境分片 SHA256 校验失败");
        }
        manifest.delete();
        deleteQuietly(partsDir);
        return merged;
    }

    private static File install(File archive) throws Exception {
        if (archive == null || !archive.exists() || archive.length() <= 0) {
            throw new IOException("找不到 Node 运行环境压缩包");
        }
        File target = new File(new File(App.get().getFilesDir(), "runtime"), "nodejs");
        deleteQuietly(target);
        if (!target.mkdirs()) throw new IOException("无法创建运行环境目录");
        extractZip(archive, target);
        chmodRecursive(target);
        if (archive.getParentFile() != null
                && archive.getParentFile().getAbsolutePath().equals(App.get().getCacheDir().getAbsolutePath())) {
            archive.delete();
        }
        return findNode();
    }

    private static void download(String urlStr, File dest, boolean overwrite) throws IOException {
        Call call = OkHttp.newCall(OkHttp.client(PART_TIMEOUT), urlStr, TAG);
        try (Response res = call.execute()) {
            if (!res.isSuccessful() || res.body() == null) throw new IOException("HTTP " + res.code() + " " + urlStr);
            File parent = dest.getParentFile();
            if (parent != null && !parent.exists()) parent.mkdirs();
            try (InputStream in = new BufferedInputStream(res.body().byteStream());
                 BufferedOutputStream out = new BufferedOutputStream(new FileOutputStream(dest, !overwrite))) {
                copy(in, out);
            }
        }
    }

    private static void copy(InputStream in, OutputStream out) throws IOException {
        byte[] buf = new byte[16384];
        int n;
        while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
        out.flush();
    }

    private static String readText(File file) throws IOException {
        try (InputStream in = new FileInputStream(file)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            copy(in, new BufferedOutputStream(out));
            return out.toString(StandardCharsets.UTF_8.name());
        }
    }

    private static String sha256Hex(File file) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        try (InputStream in = new FileInputStream(file)) {
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) != -1) md.update(buf, 0, n);
        }
        StringBuilder sb = new StringBuilder();
        for (byte b : md.digest()) sb.append(String.format("%02x", b & 0xff));
        return sb.toString();
    }

    private static void extractZip(File archive, File target) throws IOException {
        try (ZipFile zip = new ZipFile(archive)) {
            Enumeration<? extends ZipEntry> entries = zip.entries();
            byte[] buf = new byte[8192];
            String root = target.getCanonicalPath();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                File out = new File(target, entry.getName());
                if (!out.getCanonicalPath().startsWith(root)) continue;
                if (entry.isDirectory()) {
                    out.mkdirs();
                } else {
                    File parent = out.getParentFile();
                    if (parent != null) parent.mkdirs();
                    try (InputStream in = zip.getInputStream(entry);
                         FileOutputStream fos = new FileOutputStream(out)) {
                        int n;
                        while ((n = in.read(buf)) != -1) fos.write(buf, 0, n);
                    }
                }
            }
        }
    }

    private static void chmodRecursive(File file) {
        if (file == null || !file.exists()) return;
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children != null) for (File child : children) chmodRecursive(child);
        }
        file.setReadable(true, false);
        file.setWritable(true, false);
        file.setExecutable(true, false);
    }

    private static void deleteQuietly(File file) {
        if (file == null || !file.exists()) return;
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children != null) for (File child : children) deleteQuietly(child);
        }
        file.delete();
    }
}
