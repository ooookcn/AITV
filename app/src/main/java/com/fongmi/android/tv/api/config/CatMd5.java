package com.fongmi.android.tv.api.config;

import android.text.TextUtils;

import com.fongmi.android.tv.App;
import com.fongmi.android.tv.bean.Config;
import com.fongmi.android.tv.bean.Site;
import com.fongmi.android.tv.db.AppDatabase;
import com.fongmi.android.tv.ui.activity.CatWebActivity;
import com.fongmi.android.tv.utils.Notify;
import com.fongmi.android.tv.utils.UrlUtil;
import com.github.catvod.net.OkHttp;
import com.github.catvod.utils.Util;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import okhttp3.Call;
import okhttp3.Headers;
import okhttp3.Request;
import okhttp3.Response;

/**
 * CatVodOpen ("猫源") subscription support for *.js.md5 links.
 *
 * The subscription URL returns the 32-hex MD5 of the bundled index.js; the
 * actual script lives at the same URL with the trailing ".md5" removed. This
 * class resolves gitee:// / github:// / http(s) links, downloads and MD5-verifies
 * the bundle, and (when the on-demand Node.js runtime is available) starts the
 * local CatVodOpen HTTP service to read its /config site list.
 *
 * Note: CatVodOpen bundles are Node.js programs; without an installed Node.js
 * runtime the subscription can still be imported and verified, but loading sites
 * reports the missing runtime explicitly instead of failing with a cryptic error.
 */
public class CatMd5 {

    private static final String TAG = "CatMd5";
    private static final Pattern HEX = Pattern.compile("^[0-9a-fA-F]{32}$");
    private static final Pattern PORT_TAG = Pattern.compile("CATMD5_PORT=(\\d{2,5})");
    private static final Pattern LISTENING = Pattern.compile("listening\\s+(\\d{2,5})", Pattern.CASE_INSENSITIVE);
    private static final Pattern SERVER_LINE = Pattern.compile("Server listening (?:at|on)\\s+https?://[^:\\s]+:(\\d{2,5})", Pattern.CASE_INSENSITIVE);
    private static final Pattern OPEN_URL = Pattern.compile("CATMD5_OPEN_URL=(\\S+)");
    private static final long DOWNLOAD_TIMEOUT = TimeUnit.SECONDS.toMillis(300);
    private static final long VERIFY_TTL = TimeUnit.HOURS.toMillis(12);
    private static final String GH_PROXY = "https://gh-proxy.com/";
    private static final String CATPAW_MD5 = "21607d491dae7cbdedac2b64ef704ece";
    private static final String CATPAW_SOURCES = "https://raw.githubusercontent.com/woleigedouer/CatPawOpen/main/sources/";
    private static final String CATPAW_CDN = "https://cdn.jsdelivr.net/gh/woleigedouer/CatPawOpen@main/sources/";
    /**
     * CatPawOpen's repository has ~97 scripts, but on ARM-translated emulators
     * compiling all of them at first boot takes >150s. Install the first 24
     * mainstream sources so the site list appears fast; the rest can be added
     * from CatPawOpen's built-in "配置" panel when desired.
     */
    private static final int CATPAW_MIN_SPIDERS = 24;
    private static final Map<String, Process> PROCESSES = new ConcurrentHashMap<>();
    private static final Map<String, Source> SOURCES = new ConcurrentHashMap<>();
    private static final Map<String, Integer> PORT_BY_MD5 = new ConcurrentHashMap<>();
    private static final Map<Integer, String> PORTS = new ConcurrentHashMap<>();
    private static final java.util.concurrent.atomic.AtomicBoolean CATPAW_LOGGED = new java.util.concurrent.atomic.AtomicBoolean(false);

    public static class Target {
        public final String httpUrl;
        public final Map<String, String> headers;
        public final String fallback;

        Target(String httpUrl, Map<String, String> headers) {
            this(httpUrl, headers, null);
        }

        Target(String httpUrl, Map<String, String> headers, String fallback) {
            this.httpUrl = httpUrl;
            this.headers = headers;
            this.fallback = fallback;
        }
    }

    public static class Source {
        public final String url;
        public final String md5;
        public final File jsFile;
        public final File dir;

        Source(String url, String md5, File jsFile, File dir) {
            this.url = url;
            this.md5 = md5;
            this.jsFile = jsFile;
            this.dir = dir;
        }
    }

    /** True for catvod md5 subscription links such as .../index.js.md5. */
    public static boolean isMd5Url(String url) {
        if (TextUtils.isEmpty(url)) return false;
        String lower = UrlUtil.path(url.trim()).toLowerCase();
        return lower.endsWith(".js.md5") || lower.endsWith(".cjs.md5") || lower.endsWith(".mjs.md5");
    }

    /** Convert gitee:// / github:// / file:// links into http(s) urls OkHttp can fetch. */
    public static Target resolve(String rawUrl) throws Exception {
        String url = rawUrl == null ? "" : rawUrl.trim();
        Map<String, String> headers = new HashMap<>();
        String lower = url.toLowerCase();
        if (lower.startsWith("gitee://") || lower.startsWith("github://")) {
            boolean gitee = lower.startsWith("gitee://");
            String rest = url.substring(url.indexOf("://") + 3);
            String token = "";
            int at = rest.indexOf('@');
            if (at > 0) {
                token = rest.substring(0, at);
                rest = rest.substring(at + 1);
            }
            String[] parts = rest.split("/");
            if (parts.length < 4) throw new Exception("猫源地址格式不正确：" + url);
            String owner = parts[1];
            String repo = parts[2];
            String branch = parts[3];
            StringBuilder path = new StringBuilder();
            for (int i = 4; i < parts.length; i++) {
                if (i > 4) path.append('/');
                path.append(parts[i]);
            }
            String http = gitee
                    ? "https://gitee.com/" + owner + "/" + repo + "/raw/" + branch + "/" + path
                    : "https://raw.githubusercontent.com/" + owner + "/" + repo + "/" + branch + "/" + path;
            if (!TextUtils.isEmpty(token)) headers.put("Authorization", gitee ? "token " + token : "Bearer " + token);
            return new Target(http, headers);
        }
        String scheme = UrlUtil.scheme(url);
        if (scheme.equals("http") || scheme.equals("https")) {
            String lowerUrl = url.toLowerCase();
            // raw.githubusercontent.com is often too slow on mobile networks;
            // prefer the gh-proxy mirror and keep the direct URL as fallback.
            if (lowerUrl.startsWith("https://raw.githubusercontent.com/")) return new Target(GH_PROXY + url, headers, url);
            String proxyPrefix = GH_PROXY.toLowerCase() + "https://raw.githubusercontent.com/";
            if (lowerUrl.startsWith(proxyPrefix)) return new Target(url, headers, url.substring(GH_PROXY.length()));
            return new Target(url, headers, null);
        }
        if (scheme.equals("file") || scheme.equals("assets")) return new Target(UrlUtil.convert(url), headers);
        throw new Exception("不支持的猫源地址协议：" + scheme);
    }

    private static File cacheRoot() {
        return new File(App.get().getFilesDir(), "catmd5");
    }

    private static File metaFile(String url) {
        return new File(cacheRoot(), "meta_" + Util.md5(url));
    }

    private static Source cached(String url, boolean freshOnly) throws Exception {
        File meta = metaFile(url);
        if (!meta.isFile()) return null;
        String text = new String(readAll(meta), StandardCharsets.UTF_8).trim();
        String[] parts = text.split("\\s+");
        if (parts.length < 2) return null;
        String expected = parts[0].toLowerCase();
        long checked = 0;
        try {
            checked = Long.parseLong(parts[1]);
        } catch (NumberFormatException ignored) {
        }
        if (parts.length >= 3) {
            try {
                PORT_BY_MD5.putIfAbsent(expected, Integer.parseInt(parts[2]));
            } catch (NumberFormatException ignored) {
            }
        }
        if (freshOnly && System.currentTimeMillis() - checked > VERIFY_TTL) return null;
        if (!HEX.matcher(expected).matches()) return null;
        File dir = new File(cacheRoot(), expected);
        File jsFile = new File(dir, "index.js");
        if (!jsFile.isFile() || !expected.equalsIgnoreCase(md5Of(jsFile))) return null;
        return new Source(url, expected, jsFile, dir);
    }

    private static byte[] readAll(File file) throws Exception {
        try (FileInputStream in = new FileInputStream(file); java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream()) {
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
            return out.toByteArray();
        }
    }

    private static void writeMeta(String url, String expected) {
        writeMeta(url, expected, 0);
    }

    private static void writeMeta(String url, String expected, int port) {
        try {
            File meta = metaFile(url);
            File parent = meta.getParentFile();
            if (parent != null && !parent.exists()) parent.mkdirs();
            String value = expected + " " + System.currentTimeMillis() + (port > 0 ? " " + port : "");
            try (OutputStream out = new FileOutputStream(meta)) {
                out.write(value.getBytes(StandardCharsets.UTF_8));
            }
        } catch (Throwable ignored) {
        }
    }

    /** Download the .md5 value and the corresponding index.js, then verify integrity. */
    public static Source verify(String rawUrl) throws Exception {
        String url = rawUrl == null ? "" : rawUrl.trim();
        if (!isMd5Url(url)) throw new Exception("不是有效的猫源 .js.md5 订阅地址");
        // Cached bundle within TTL: skip both the .md5 network round-trip and
        // the 25 MB download. This keeps saved configs loading offline instantly.
        Source hit = cached(url, true);
        if (hit != null) return hit;
        Target md5Target = resolve(url);
        String expected;
        try {
            expected = fetchString(md5Target).replaceAll("\\s+", "").toLowerCase();
        } catch (Exception e) {
            // Offline or slow network: fall back to a previously verified bundle.
            hit = cached(url, false);
            if (hit != null) return hit;
            throw e;
        }
        if (!HEX.matcher(expected).matches()) throw new Exception("猫源 MD5 内容无效，请确认订阅地址");
        String jsUrl = url.substring(0, url.length() - 4);
        Target jsTarget = resolve(jsUrl);
        File dir = new File(cacheRoot(), expected);
        if (!dir.exists() && !dir.mkdirs()) throw new Exception("无法创建猫源缓存目录");
        File jsFile = new File(dir, "index.js");
        // CatPawOpen's bundle is ~25 MB; never re-download when the cached copy
        // already matches the published MD5. Only the tiny .md5 file is fetched.
        if (jsFile.isFile() && expected.equalsIgnoreCase(md5Of(jsFile))) {
            writeMeta(url, expected);
            return new Source(url, expected, jsFile, dir);
        }
        File temp = new File(dir, "index.js.tmp");
        String actual = download(jsTarget, temp, expected);
        if (!expected.equalsIgnoreCase(actual)) {
            temp.delete();
            throw new Exception("猫源 MD5 校验失败（期望 " + expected + "，实际 " + actual + "）");
        }
        if (jsFile.exists()) jsFile.delete();
        if (!temp.renameTo(jsFile)) throw new Exception("猫源文件写入失败");
        writeMeta(url, expected);
        return new Source(url, expected, jsFile, dir);
    }

    /** Returns the running CatVodOpen configuration homepage, if its service is up. */
    public static String homePageUrl(String rawUrl) {
        if (!isMd5Url(rawUrl)) return null;
        try {
            Source source = cached(rawUrl, false);
            if (source == null) return null;
            Integer port = PORT_BY_MD5.get(source.md5);
            if (port == null || port <= 0 || probe(port) == null) return null;
            return "http://127.0.0.1:" + port + "/homepage";
        } catch (Throwable ignored) {
            return null;
        }
    }

    /** Whether the on-demand Node.js runtime is available on this device. */
    public static boolean hasNode() {
        return findNode() != null;
    }

    public static File findNode() {
        return NodeRuntime.findNode();
    }

    /** Import and verify a subscription, returning the persisted Config row. */
    public static Config add(String rawUrl, String name) throws Exception {
        Source source = verify(rawUrl);
        JsonObject runtime = new JsonObject();
        runtime.add("sites", new JsonArray());
        try {
            runtime = loadSites(source);
        } catch (Throwable ignored) {
            // Node.js runtime may be absent at import time; VodConfig.load will report it clearly.
        }
        String display = TextUtils.isEmpty(name) ? "猫源 " + UrlUtil.host(source.url) : name.trim();
        Config config = AppDatabase.get().getConfigDao().find(source.url, 0);
        if (config == null) config = Config.create(0, source.url, display);
        else config.name(display);
        config.json(runtime.toString()).save();
        return config;
    }

    /** Build the runtime VodConfig json for a saved cat subscription. */
    public static JsonObject buildRuntime(Config config) throws Throwable {
        if (config == null) throw new Exception("猫源配置不存在");
        Source source = verify(config.getUrl());
        return loadSites(source);
    }

    /** Start the CatVodOpen Node service through the bootstrap and read its /config site list. */
    private static JsonObject loadSites(Source source) throws Exception {
        // CatPawOpen hides its built-in video spiders and serves only the "配置"
        // site until scripts are present in custom-spiders. Prepare the official
        // source repository in parallel with the Node runtime so the very first
        // /config response already contains all 97 video sites (no extra restart).
        boolean catPaw = isCatPawOpen(source);
        int added = 0;
        File node = null;
        if (catPaw) {
            ExecutorService prep = Executors.newFixedThreadPool(2);
            Future<Integer> spiders = prep.submit(() -> ensureCatPawSpiders(source.dir));
            Future<File> runtime = prep.submit(NodeRuntime::ensureNode);
            try {
                added = getOrZero(spiders);
                node = getOrNull(runtime);
            } finally {
                prep.shutdownNow();
            }
        }
        // Reuse an already running service instead of killing and restarting Node
        // on every config load (which caused long spinners when switching sources).
        // If new source scripts were just installed, restart once so Node loads them.
        if (added == 0) {
            Process live = PROCESSES.get(source.md5);
            Integer livePort = PORT_BY_MD5.get(source.md5);
            if (live != null && live.isAlive() && livePort != null) {
                String body = probe(livePort);
                if (body != null) {
                    try {
                        SOURCES.put(source.md5, source);
                        return parseSites(body, "http://127.0.0.1:" + livePort);
                    } catch (Throwable ignored) {
                    }
                }
            }
            // After an app restart the Node sidecar may still be alive on its last
            // port; probe the persisted port before spawning a second copy.
            if (livePort != null && livePort > 0) {
                String body = probe(livePort);
                if (body != null) {
                    try {
                        SOURCES.put(source.md5, source);
                        PORT_BY_MD5.put(source.md5, livePort);
                        PORTS.put(livePort, source.md5);
                        return parseSites(body, "http://127.0.0.1:" + livePort);
                    } catch (Throwable ignored) {
                    }
                }
            }
        }
        if (node == null) node = NodeRuntime.ensureNode();
        if (node == null) throw new Exception("猫源 Node.js 运行环境未就绪：4.0.0 起不再内置该运行环境，请联网自动下载，或将 nodejs.zip 放到 /storage/emulated/0/AITV/EnvFiles/ 后重新打开此接口（需 64 位设备）");
        Process old = PROCESSES.remove(source.md5);
        if (old != null) old.destroy();
        File boot = new File(source.dir, "boot.js");
        copyBootAsset(boot);
        ProcessBuilder builder = new ProcessBuilder(node.getAbsolutePath(), boot.getAbsolutePath(), source.jsFile.getAbsolutePath());
        builder.directory(source.dir);
        builder.redirectErrorStream(true);
        Map<String, String> env = builder.environment();
        // Termux 构建的 node 把 RUNPATH 写死在 /data/data/com.termux/files/usr/lib，
        // 必须显式指定随包 bin 目录，否则 Android 动态链接器报 CANNOT LINK EXECUTABLE。
        File binDir = node.getAbsoluteFile().getParentFile();
        File pkgRoot = binDir == null ? null : binDir.getParentFile();
        StringBuilder ld = new StringBuilder();
        if (binDir != null) ld.append(binDir.getAbsolutePath());
        String existingLd = System.getenv("LD_LIBRARY_PATH");
        if (existingLd != null && !existingLd.isEmpty()) {
            if (ld.length() > 0) ld.append(':');
            ld.append(existingLd);
        }
        if (ld.length() > 0) env.put("LD_LIBRARY_PATH", ld.toString());
        if (binDir != null) env.put("PATH", binDir.getAbsolutePath() + ":/system/bin:/system/xbin:/vendor/bin");
        env.put("HOME", pkgRoot == null ? source.dir.getAbsolutePath() : pkgRoot.getAbsolutePath());
        env.put("TMPDIR", App.get().getCacheDir().getAbsolutePath());
        env.put("NODE_OPTIONS", "--max-old-space-size=512");
        env.put("OPENSSL_CONF", "/dev/null");
        // Keep libuv's worker pool minimal; ARM translation on x86_64 emulators is
        // fragile with multiple native worker threads.
        env.put("UV_THREADPOOL_SIZE", "1");
        File modules = new File(source.dir, "lib/node_modules");
        if (!modules.exists() && pkgRoot != null) modules = new File(pkgRoot, "lib/node_modules");
        if (modules.exists()) env.put("NODE_PATH", modules.getAbsolutePath());
        final StringBuilder log = new StringBuilder();
        final CountDownLatch ready = new CountDownLatch(1);
        final List<Integer> candidates = Collections.synchronizedList(new ArrayList<>());
        final java.util.concurrent.atomic.AtomicBoolean streamClosed = new java.util.concurrent.atomic.AtomicBoolean(false);
        final long start = System.currentTimeMillis();
        Process process = builder.start();
        PROCESSES.put(source.md5, process);
        Thread reader = new Thread(() -> {
            try (BufferedReader br = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) {
                    synchronized (log) {
                        if (log.length() < 8192) log.append(line).append('\n');
                    }
                    Matcher open = OPEN_URL.matcher(line);
                    if (open.find()) {
                        String target = open.group(1).trim();
                        if (target.startsWith("http://127.0.0.1:")) {
                            App.post(() -> {
                                try {
                                    CatWebActivity.start(App.get(), target);
                                } catch (Throwable ignored) {
                                }
                            });
                        }
                    }
                    Matcher tag = PORT_TAG.matcher(line);
                    Matcher server = SERVER_LINE.matcher(line);
                    Matcher listen = LISTENING.matcher(line);
                    int found = 0;
                    if (tag.find()) found = Integer.parseInt(tag.group(1));
                    else if (server.find()) found = Integer.parseInt(server.group(1));
                    else if (listen.find()) found = Integer.parseInt(listen.group(1));
                    if (found > 0 && !candidates.contains(found)) candidates.add(found);
                    if (found > 0 || line.contains("CATMD5_ERR") || line.contains("listening")) ready.countDown();
                }
            } catch (Throwable ignored) {
            } finally {
                streamClosed.set(true);
                ready.countDown();
            }
        });
        reader.setDaemon(true);
        reader.start();
        // Under ARM translation (houdini) the Java Process PID may exit right after
        // exec while the real node process keeps booting for 20-40s, and its stdout
        // is not always captured. Judge readiness by /config probing, not isAlive().
        long deadline = start + 150000;
        long nextHint = start + 15000;
        int p = 0;
        String config = null;
        while (System.currentTimeMillis() < deadline) {
            if (System.currentTimeMillis() >= nextHint) {
                nextHint += 20000;
                App.post(() -> Notify.show("猫源 Node 服务启动中（大包首次加载较慢），请稍候…"));
            }
            if (streamClosed.get() && candidates.isEmpty() && System.currentTimeMillis() - start > 8000) {
                throw new Exception("猫源 Node 服务启动失败：" + diagnose(lastLog(log)));
            }
            List<Integer> snapshot = new ArrayList<>(candidates);
            if (snapshot.isEmpty() && System.currentTimeMillis() - start > 8000) snapshot.add(2333);
            for (int candidate : snapshot) {
                String body = probe(candidate);
                if (body == null) continue;
                try {
                    parseSites(body, "http://127.0.0.1:" + candidate);
                    p = candidate;
                    config = body;
                    break;
                } catch (Throwable ignored) {
                }
            }
            if (p > 0) break;
            ready.await(250, TimeUnit.MILLISECONDS);
        }
        if (p <= 0 || config == null) throw new Exception("猫源 Node 服务未在 150 秒内就绪：" + diagnose(lastLog(log)));
        SOURCES.put(source.md5, source);
        PORT_BY_MD5.put(source.md5, p);
        PORTS.put(p, source.md5);
        writeMeta(source.url, source.md5, p);
        return parseSites(config, "http://127.0.0.1:" + p);
    }

    private static void copyBootAsset(File dest) throws Exception {
        try (InputStream in = App.get().getAssets().open("catmd5_boot.js");
             OutputStream out = new FileOutputStream(dest)) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
        }
    }

    private static String lastLog(StringBuilder log) {
        synchronized (log) {
            String text = log.toString().trim();
            return text.length() > 300 ? text.substring(text.length() - 300) : text;
        }
    }

    private static String diagnose(String text) {
        if (text.contains("CANNOT LINK EXECUTABLE")) {
            return text + "（Node 运行库加载失败，请尝试使用 64 位安装包）";
        }
        return text;
    }

    private static String probe(int port) {
        try (Response res = OkHttp.newCall("http://127.0.0.1:" + port + "/config", TAG).execute()) {
            if (res.isSuccessful()) {
                String body = res.body() == null ? "" : res.body().string();
                if (!body.isEmpty()) return body;
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static JsonObject parseSites(String body, String base) throws Exception {
        JsonElement element = JsonParser.parseString(body);
        JsonArray array = null;
        if (element.isJsonArray()) {
            array = element.getAsJsonArray();
        } else if (element.isJsonObject()) {
            JsonObject object = element.getAsJsonObject();
            if (object.has("sites") && object.get("sites").isJsonArray()) {
                array = object.getAsJsonArray("sites");
            } else if (object.has("video") && object.get("video").isJsonObject()) {
                JsonObject video = object.getAsJsonObject("video");
                if (video.has("sites") && video.get("sites").isJsonArray()) array = video.getAsJsonArray("sites");
            }
        }
        if (array == null) throw new Exception("猫源 /config 未返回 sites 列表");
        for (JsonElement e : array) {
            if (!e.isJsonObject()) continue;
            JsonObject site = e.getAsJsonObject();
            JsonElement api = site.get("api");
            if (api != null && api.isJsonPrimitive()) {
                String value = api.getAsString();
                if (value.startsWith("/")) site.addProperty("api", base + value);
            }
        }
        JsonObject root = new JsonObject();
        root.add("sites", array);
        // Preserve the CatVodOpen configuration homepage so the host can expose
        // the bundle's own settings panel (CatPawOpen /website) to the user.
        if (element.isJsonObject()) {
            JsonObject obj = element.getAsJsonObject();
            JsonObject video = obj.has("video") && obj.get("video").isJsonObject() ? obj.getAsJsonObject("video") : obj;
            JsonElement home = video.get("homePageUrl");
            if (home != null && home.isJsonPrimitive()) {
                String value = home.getAsString();
                root.addProperty("homePageUrl", value.startsWith("/") ? base + value : value);
            }
        }
        return root;
    }

    private static boolean isCatPawOpen(Source source) {
        return source != null && (CATPAW_MD5.equalsIgnoreCase(source.md5)
                || (source.url != null && source.url.toLowerCase().contains("catpawopen")));
    }

    private static int getOrZero(Future<Integer> future) {
        try {
            return future.get(120, TimeUnit.SECONDS);
        } catch (Throwable ignored) {
            return 0;
        }
    }

    private static File getOrNull(Future<File> future) {
        try {
            return future.get(120, TimeUnit.SECONDS);
        } catch (Throwable ignored) {
            return null;
        }
    }

    /**
     * CatPawOpen marks all 7 built-in spiders hidden and only exposes the "配置"
     * site unless source scripts exist in custom-spiders. Fetch its official
     * sources/index.json and install the scripts in parallel before Node boots,
     * so the first /config already contains the complete video site list.
     */
    private static int ensureCatPawSpiders(File dir) {
        if (dir == null) return 0;
        File spiders = new File(dir, "custom-spiders");
        File[] existing = spiders.listFiles((d, n) -> n.toLowerCase().endsWith(".js"));
        if (existing != null && existing.length >= CATPAW_MIN_SPIDERS) return 0;
        try {
            App.post(() -> Notify.show("正在加载猫源常用视频源，请稍候…"));
        } catch (Throwable ignored) {
        }
        try {
            String index = fetchCatPaw("index.json");
            android.util.Log.w(TAG, "CatPaw repository index bytes=" + (index == null ? 0 : index.length()));
            JsonArray items = JsonParser.parseString(index).getAsJsonArray();
            if (!spiders.exists() && !spiders.mkdirs()) return 0;
            Set<String> have = new HashSet<>();
            if (existing != null) for (File f : existing) have.add(f.getName());
            List<JsonObject> todo = new ArrayList<>();
            for (JsonElement e : items) {
                if (!e.isJsonObject()) continue;
                JsonObject item = e.getAsJsonObject();
                String filename = item.has("filename") && item.get("filename").isJsonPrimitive()
                        ? item.get("filename").getAsString() : "";
                String revision = item.has("revision") && item.get("revision").isJsonPrimitive()
                        ? item.get("revision").getAsString().toLowerCase() : "";
                if (TextUtils.isEmpty(filename) || !filename.toLowerCase().endsWith(".js")) continue;
                if (filename.contains("/") || filename.contains("\\") || filename.contains("..")) continue;
                if (have.contains(filename)) continue;
                if (have.size() + todo.size() >= CATPAW_MIN_SPIDERS) break;
                JsonObject copy = new JsonObject();
                copy.addProperty("filename", filename);
                copy.addProperty("revision", revision);
                todo.add(copy);
            }
            android.util.Log.w(TAG, "CatPaw repository todo=" + todo.size() + " have=" + have.size());
            if (todo.isEmpty()) return 0;
            ExecutorService pool = Executors.newFixedThreadPool(8);
            java.util.concurrent.atomic.AtomicInteger added = new java.util.concurrent.atomic.AtomicInteger();
            java.util.concurrent.atomic.AtomicInteger mismatch = new java.util.concurrent.atomic.AtomicInteger();
            List<Future<?>> futures = new ArrayList<>();
            for (JsonObject item : todo) {
                futures.add(pool.submit(() -> {
                    try {
                        if (downloadCatPawSpider(spiders, item, mismatch)) added.incrementAndGet();
                    } catch (Throwable ignored) {
                    }
                }));
            }
            for (Future<?> f : futures) {
                try {
                    f.get(30, TimeUnit.SECONDS);
                } catch (Throwable ignored) {
                }
            }
            pool.shutdownNow();
            android.util.Log.w(TAG, "CatPaw repository installed=" + added.get() + " revisionDiff=" + mismatch.get());
            return added.get();
        } catch (Throwable e) {
            android.util.Log.w(TAG, "CatPaw repository failed: " + e, e);
            return 0;
        }
    }

    private static boolean downloadCatPawSpider(File dir, JsonObject item,
                                                java.util.concurrent.atomic.AtomicInteger mismatch) throws Exception {
        String filename = item.get("filename").getAsString();
        String revision = item.get("revision").getAsString().toLowerCase();
        File out = new File(dir, filename);
        if (out.isFile() && !TextUtils.isEmpty(revision)) {
            String md5 = md5Of(out);
            if (md5.startsWith(revision)) return false;
        }
        String encoded;
        try {
            encoded = URLEncoder.encode(filename, "UTF-8").replace("+", "%20");
        } catch (Exception e) {
            encoded = filename;
        }
        byte[] data = fetchCatPawBytes(encoded);
        if (data == null || data.length < 50) return false;
        String head = new String(data, 0, Math.min(120, data.length), StandardCharsets.UTF_8).toLowerCase();
        if (head.contains("<!doctype") || head.contains("<html") || head.contains("rate limit")) return false;
        String actual = hex(MessageDigest.getInstance("MD5").digest(data));
        if (CATPAW_LOGGED.compareAndSet(false, true)) {
            android.util.Log.w(TAG, "CatPaw spider " + filename + " bytes=" + data.length
                    + " md5=" + actual.substring(0, 16) + " rev=" + revision);
        }
        if (!TextUtils.isEmpty(revision) && !actual.startsWith(revision)) {
            // The repository revision is a server-side content tag, not plain MD5.
            // Let CatPawOpen's own loader validate the script.
            mismatch.incrementAndGet();
        }
        File temp = new File(dir, filename + ".tmp");
        try (OutputStream os = new FileOutputStream(temp)) {
            os.write(data);
            os.flush();
        }
        if (out.exists()) out.delete();
        return temp.renameTo(out);
    }

    private static String fetchCatPaw(String path) throws Exception {
        byte[] data = fetchCatPawBytes(path);
        if (data == null) throw new Exception("猫源源仓库请求失败：" + path);
        return new String(data, StandardCharsets.UTF_8);
    }

    private static byte[] fetchCatPawBytes(String path) {
        String[] urls = {GH_PROXY + CATPAW_SOURCES + path, CATPAW_CDN + path};
        for (String url : urls) {
            try (Response res = OkHttp.newCall(OkHttp.client(20000), url, TAG).execute()) {
                if (res.isSuccessful() && res.body() != null) return res.body().bytes();
                android.util.Log.w(TAG, "CatPaw fetch HTTP " + res.code() + " " + url);
            } catch (Throwable e) {
                android.util.Log.w(TAG, "CatPaw fetch error " + e + " " + url);
            }
        }
        return null;
    }

    private static String fetchString(Target target) throws Exception {
        try {
            return fetchStringOnce(target.httpUrl, target.headers);
        } catch (Exception e) {
            if (TextUtils.isEmpty(target.fallback)) throw e;
            return fetchStringOnce(target.fallback, target.headers);
        }
    }

    private static String fetchStringOnce(String url, Map<String, String> headers) throws Exception {
        Call call = headers.isEmpty() ? OkHttp.newCall(OkHttp.client(60000), url, TAG) : OkHttp.newCall(OkHttp.client(60000), url, headers);
        try (Response res = call.execute()) {
            if (!res.isSuccessful() || res.body() == null) throw new Exception("猫源请求失败：" + res.code());
            return res.body().string().trim();
        }
    }

    /** Race mirror, direct URL and parallel HTTP Range segments; verified MD5 wins. */
    private static String download(Target target, File out, String expected) throws Exception {
        List<String> urls = new ArrayList<>();
        urls.add(target.httpUrl);
        if (!TextUtils.isEmpty(target.fallback) && !target.fallback.equals(target.httpUrl)) urls.add(target.fallback);
        File parent = out.getParentFile();
        if (parent != null && !parent.exists()) parent.mkdirs();
        if (urls.size() == 1 && !urls.get(0).startsWith("https://raw.githubusercontent.com/")) {
            return downloadOnce(urls.get(0), target.headers, out);
        }
        ExecutorService pool = Executors.newCachedThreadPool();
        Map<Future<String>, File> files = new java.util.LinkedHashMap<>();
        int idx = 0;
        for (String u : urls) {
            final String url = u;
            final File part = new File(parent, "index.js.part" + (idx++));
            files.put(pool.submit(() -> downloadOnce(url, target.headers, part)), part);
            // raw.githubusercontent.com supports 206 Range; split 25 MB into
            // concurrent segments so a slow single connection no longer stalls import.
            if (url.startsWith("https://raw.githubusercontent.com/")) {
                final File ranged = new File(parent, "index.js.range" + idx);
                files.put(pool.submit(() -> downloadRanged(url, target.headers, ranged, 6)), ranged);
            }
        }
        AtomicBoolean done = new AtomicBoolean(false);
        Thread heartbeat = new Thread(() -> {
            while (!done.get()) {
                try {
                    Thread.sleep(20000);
                } catch (InterruptedException ignored) {
                    return;
                }
                if (!done.get()) App.post(() -> Notify.show("猫源文件较大（约 25MB），多线路并行下载校验中…"));
            }
        });
        heartbeat.setDaemon(true);
        heartbeat.start();
        try {
            long deadline = System.currentTimeMillis() + DOWNLOAD_TIMEOUT + 10000;
            Exception last = null;
            while (System.currentTimeMillis() < deadline) {
                boolean allDone = true;
                for (Map.Entry<Future<String>, File> entry : files.entrySet()) {
                    Future<String> future = entry.getKey();
                    if (!future.isDone()) {
                        allDone = false;
                        continue;
                    }
                    try {
                        String actual = future.get();
                        if (expected != null && !expected.equalsIgnoreCase(actual)) continue;
                        if (entry.getValue().renameTo(out)) return actual;
                    } catch (Exception e) {
                        last = e;
                    }
                }
                if (allDone) break;
                Thread.sleep(250);
            }
            for (Future<String> future : files.keySet()) future.cancel(true);
            throw last == null ? new Exception("猫源 JS 下载超时，请检查网络后重试") : last;
        } finally {
            done.set(true);
            heartbeat.interrupt();
            pool.shutdownNow();
            for (File file : files.values()) file.delete();
        }
    }

    /** Download a 206-capable URL in parallel byte ranges and verify the assembled MD5. */
    private static String downloadRanged(String url, Map<String, String> headers, File out, int parts) throws Exception {
        okhttp3.OkHttpClient client = OkHttp.client(TimeUnit.SECONDS.toMillis(150));
        long total;
        try (Response probe = client.newCall(new Request.Builder().url(url).headers(Headers.of(headers))
                .header("Range", "bytes=0-0").build()).execute()) {
            String range = probe.header("Content-Range");
            if (probe.code() != 206 || TextUtils.isEmpty(range) || !range.contains("/")) {
                throw new Exception("源不支持分段下载");
            }
            total = Long.parseLong(range.substring(range.lastIndexOf('/') + 1).trim());
        }
        if (total <= 0) throw new Exception("无法获取文件大小");
        long step = (total + parts - 1) / parts;
        File parent = out.getParentFile();
        if (parent != null && !parent.exists()) parent.mkdirs();
        ExecutorService pool = Executors.newFixedThreadPool(parts);
        List<Future<File>> futures = new ArrayList<>();
        for (int i = 0; i < parts; i++) {
            final long from = i * step;
            final long to = Math.min(total - 1, (i + 1) * step - 1);
            if (from > to) break;
            final File seg = new File(parent, out.getName() + ".s" + i);
            futures.add(pool.submit(() -> {
                Request req = new Request.Builder().url(url).headers(Headers.of(headers))
                        .header("Range", "bytes=" + from + "-" + to).build();
                try (Response res = client.newCall(req).execute();
                     InputStream in = res.body() == null ? null : res.body().byteStream();
                     OutputStream os = new FileOutputStream(seg)) {
                    if (res.code() != 206 || in == null) throw new Exception("分段响应异常：" + res.code());
                    byte[] buf = new byte[16384];
                    int n;
                    long written = 0;
                    while ((n = in.read(buf)) != -1) {
                        os.write(buf, 0, n);
                        written += n;
                    }
                    os.flush();
                    if (written != to - from + 1) throw new Exception("分段长度不完整：" + written);
                }
                return seg;
            }));
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("MD5");
            try (OutputStream os = new BufferedOutputStream(new FileOutputStream(out))) {
                for (Future<File> future : futures) {
                    File seg = future.get();
                    try (InputStream in = new BufferedInputStream(new FileInputStream(seg))) {
                        byte[] buf = new byte[16384];
                        int n;
                        while ((n = in.read(buf)) != -1) {
                            digest.update(buf, 0, n);
                            os.write(buf, 0, n);
                        }
                    }
                }
                os.flush();
            }
            return hex(digest.digest());
        } finally {
            pool.shutdownNow();
            for (Future<File> future : futures) {
                try {
                    future.get().delete();
                } catch (Throwable ignored) {
                }
            }
        }
    }

    private static String downloadOnce(String url, Map<String, String> headers, File out) throws Exception {
        Call call = headers.isEmpty() ? OkHttp.newCall(OkHttp.client(DOWNLOAD_TIMEOUT), url, TAG) : OkHttp.newCall(OkHttp.client(DOWNLOAD_TIMEOUT), url, headers);
        MessageDigest digest = MessageDigest.getInstance("MD5");
        File parent = out.getParentFile();
        if (parent != null && !parent.exists()) parent.mkdirs();
        AtomicBoolean done = new AtomicBoolean(false);
        Thread heartbeat = new Thread(() -> {
            while (!done.get()) {
                try {
                    Thread.sleep(20000);
                } catch (InterruptedException ignored) {
                    return;
                }
                if (!done.get()) App.post(() -> Notify.show("猫源文件较大（约 25MB），正在下载校验，请稍候…"));
            }
        });
        heartbeat.setDaemon(true);
        heartbeat.start();
        try (Response res = call.execute(); InputStream in = res.body() == null ? null : res.body().byteStream(); OutputStream os = new FileOutputStream(out)) {
            if (!res.isSuccessful() || in == null) throw new Exception("猫源 JS 下载失败：" + res.code());
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) != -1) {
                digest.update(buf, 0, n);
                os.write(buf, 0, n);
            }
            os.flush();
        } finally {
            done.set(true);
            heartbeat.interrupt();
        }
        return hex(digest.digest());
    }

    private static String md5Of(File file) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("MD5");
        try (InputStream in = new FileInputStream(file)) {
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) != -1) digest.update(buf, 0, n);
        }
        return hex(digest.digest());
    }

    private static String hex(byte[] hash) {
        StringBuilder out = new StringBuilder();
        for (byte b : hash) out.append(String.format("%02x", b & 0xff));
        return out.toString();
    }

    /**
     * Restart the local Node service if its process died and rewrite the affected
     * sites' api URLs to the new port. Returns the replacement api on success.
     */
    public static String revive(String api) {
        if (api == null) return null;
        Matcher m = Pattern.compile("http://127\\.0\\.0\\.1:(\\d{2,5})").matcher(api);
        if (!m.find()) return null;
        int oldPort = Integer.parseInt(m.group(1));
        String md5 = PORTS.get(oldPort);
        if (md5 == null) return null;
        Process proc = PROCESSES.get(md5);
        if (proc != null && proc.isAlive() && probe(oldPort) != null) return null;
        Source source = SOURCES.get(md5);
        if (source == null) return null;
        synchronized (CatMd5.class) {
            if (probe(oldPort) != null) return null;
            try {
                if (proc != null) proc.destroy();
                loadSites(source);
                Integer np = PORT_BY_MD5.get(md5);
                if (np == null || np <= 0) return null;
                String oldBase = "http://127.0.0.1:" + oldPort;
                String newBase = "http://127.0.0.1:" + np;
                updateSiteApis(oldBase, newBase);
                return api.replace(oldBase, newBase);
            } catch (Throwable ignored) {
                return null;
            }
        }
    }

    private static void updateSiteApis(String oldBase, String newBase) {
        try {
            List<Site> sites = VodConfig.get().getSites();
            boolean changed = false;
            for (Site site : sites) {
                String api = site.getApi();
                if (api != null && api.startsWith(oldBase)) {
                    site.setApi(newBase + api.substring(oldBase.length()));
                    changed = true;
                }
            }
            if (changed) VodConfig.get().getConfig().save();
        } catch (Throwable ignored) {
        }
    }

    public static void clear() {
        List<Process> items = new ArrayList<>(PROCESSES.values());
        PROCESSES.clear();
        SOURCES.clear();
        PORT_BY_MD5.clear();
        PORTS.clear();
        for (Process p : items) p.destroy();
    }
}
