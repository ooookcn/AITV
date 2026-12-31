package com.fongmi.chaquo;

import android.content.res.AssetManager;
import android.net.Uri;
import android.os.Build;
import android.text.TextUtils;
import android.util.Log;

import com.chaquo.python.PyObject;
import com.chaquo.python.Python;
import com.github.catvod.Init;
import com.github.catvod.net.OkHttp;
import com.github.catvod.utils.Path;
import com.github.catvod.utils.Util;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;

import okhttp3.Response;

public class Loader {

    private static final String TAG = "ChaquopyLoader";
    private final PyObject app;

    public Loader() {
        File requirements = ensureRequirements();
        if (!Python.isStarted()) Python.start(Platform.create());
        if (requirements != null) {
            // Chaquopy's AssetFinder may skip requirements-<abi>.imy on some devices.
            // Mount the exact same package zip explicitly so requests/lxml/bs4/etc. work.
            Python.getInstance().getModule("sys").get("path").callAttr("insert", 0, requirements.getAbsolutePath());
        }
        app = Python.getInstance().getModule("app");
    }

    /** Copy the ABI-matched Chaquopy requirements archive out of APK assets once. */
    private static File ensureRequirements() {
        try {
            AssetManager am = Init.context().getAssets();
            String asset = null;
            for (String abi : Build.SUPPORTED_ABIS) {
                String candidate = "chaquopy/requirements-" + abi + ".imy";
                if (assetSize(am, candidate) > 1024) {
                    asset = candidate;
                    break;
                }
            }
            if (asset == null) return null;
            File dir = new File(Init.context().getFilesDir(), "chaquopy_deps");
            if (!dir.exists()) dir.mkdirs();
            File target = new File(dir, new File(asset).getName());
            int size = assetSize(am, asset);
            if (!target.exists() || target.length() != size) {
                try (InputStream in = am.open(asset); OutputStream out = new FileOutputStream(target)) {
                    byte[] buf = new byte[16384];
                    int n;
                    while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
                }
            }
            return target.exists() ? target : null;
        } catch (Throwable e) {
            Log.w(TAG, "ensure requirements failed", e);
            return null;
        }
    }

    private static int assetSize(AssetManager am, String path) {
        try (InputStream in = am.open(path)) {
            return in.available();
        } catch (Throwable ignored) {
            return -1;
        }
    }

    public Spider spider(String api) {
        try {
            String name = scriptName(api);
            String source = readScript(api);
            PyObject obj = app.callAttr("spider", Path.py().getAbsolutePath(), source, name);
            return new Spider(app, obj, api);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    /**
     * Resolve a Python spider into its source text. Local files are read directly
     * instead of going through the loopback Nano HTTP server, which avoids
     * scoped-storage / loopback differences between emulators and real phones.
     */
    private String readScript(String api) throws Exception {
        if (TextUtils.isEmpty(api)) throw new IllegalArgumentException("Python source address is empty");
        String value = api.trim();
        String local = localPath(value);
        if (local != null) return readFile(new File(local));
        if (value.startsWith("content://")) {
            InputStream in = Init.context().getContentResolver().openInputStream(Uri.parse(value));
            if (in == null) throw new IllegalStateException("Unable to open " + value);
            try (InputStream stream = in) {
                return decode(stream);
            }
        }
        if (value.startsWith("assets://")) {
            try (InputStream stream = Init.context().getAssets().open(value.substring("assets://".length()))) {
                return decode(stream);
            }
        }
        if (value.startsWith("http://") || value.startsWith("https://")) return source(value, scriptName(value));
        if (value.startsWith("/")) return readFile(new File(value));
        throw new IllegalArgumentException("Unsupported Python source address: " + value);
    }

    /**
     * Convert file:// and local-server /file/ urls to an absolute filesystem path.
     * The local server resolves /file/<relative> against external storage root
     * (see Path.local), so a relative path must be resolved the same way here.
     */
    private static String localPath(String api) {
        String path = null;
        if (api.startsWith("file://")) path = api.substring("file://".length());
        else if (api.startsWith("http://127.0.0.1") || api.startsWith("http://localhost")) {
            int idx = api.indexOf("/file/");
            if (idx >= 0) path = api.substring(idx + "/file/".length());
        }
        if (path == null) return null;
        int query = path.indexOf('?');
        if (query >= 0) path = path.substring(0, query);
        try {
            path = URLDecoder.decode(path, "UTF-8");
        } catch (Exception ignored) {
        }
        while (path.startsWith("/")) path = path.substring(1);
        File absolute = new File("/" + path);
        if (absolute.isFile()) return absolute.getAbsolutePath();
        // /file/Pictures/xxx.py -> /storage/emulated/0/Pictures/xxx.py
        File external = new File(Path.root(), path);
        if (external.isFile()) return external.getAbsolutePath();
        return absolute.getAbsolutePath();
    }

    private static String readFile(File file) throws Exception {
        if (!file.exists() || !file.isFile()) throw new IllegalStateException("Python script not found: " + file.getAbsolutePath());
        try (InputStream stream = new FileInputStream(file)) {
            return decode(stream);
        }
    }

    private static String decode(InputStream stream) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int read;
        while ((read = stream.read(buf)) != -1) out.write(buf, 0, read);
        String text = new String(out.toByteArray(), StandardCharsets.UTF_8);
        if (text.startsWith("\uFEFF")) text = text.substring(1);
        return text;
    }

    private String source(String api, String name) {
        File cache = Path.py(name);
        try (Response response = OkHttp.newCall(OkHttp.client(15000), api).execute()) {
            if (!response.isSuccessful()) throw new IllegalStateException("HTTP " + response.code());
            String source = response.body() == null ? "" : response.body().string();
            if (TextUtils.isEmpty(source)) throw new IllegalStateException("Empty python script");
            if (source.startsWith("\uFEFF")) source = source.substring(1);
            Path.write(cache, source.getBytes(StandardCharsets.UTF_8));
            return source;
        } catch (Exception e) {
            String cached = Path.read(cache);
            if (!TextUtils.isEmpty(cached)) return cached;
            throw new IllegalStateException("Unable to download python script: " + api, e);
        }
    }

    private String scriptName(String api) {
        String lower = api.toLowerCase();
        String suffix = lower.contains(".py") ? ".py" : ".script";
        return Util.md5(api) + suffix;
    }
}
