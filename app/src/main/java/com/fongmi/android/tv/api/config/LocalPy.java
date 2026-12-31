package com.fongmi.android.tv.api.config;

import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.text.TextUtils;

import com.fongmi.android.tv.App;
import com.fongmi.android.tv.R;
import com.fongmi.android.tv.bean.Config;
import com.fongmi.android.tv.db.AppDatabase;
import com.fongmi.android.tv.utils.UrlUtil;
import com.github.catvod.utils.Util;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URLDecoder;
import java.util.ArrayList;
import java.util.List;

/**
 * Aggregated local VOD config that collects Python (.py) spider sources.
 *
 * Every single or batch imported .py url is merged into one Config row
 * (url = {@link #MARKER}, name = 本地PY源). The site list is persisted in
 * Config.json and rebuilt at load time, converting file:// urls into the
 * built-in local server urls so the existing PyLoader can execute them.
 */
public class LocalPy {

    public static final String MARKER = "localpy://sources";
    private static final String DIR = "localpy";
    private static final int LIMIT = 500;

    public static boolean isMarker(String url) {
        return MARKER.equals(url);
    }

    /**
     * A user entered url that points directly at a Python spider script,
     * e.g. https://host/a.py, file://TV/a.py or a bare absolute path.
     */
    public static boolean isPyUrl(String url) {
        if (TextUtils.isEmpty(url)) return false;
        String value = url.trim();
        String scheme = UrlUtil.scheme(value);
        boolean schemeOk = scheme.isEmpty() ? value.startsWith("/") : scheme.equals("http") || scheme.equals("https") || scheme.equals("file") || scheme.equals("assets");
        if (!schemeOk) return false;
        return UrlUtil.path(value).toLowerCase().endsWith(".py");
    }

    /** The saved aggregate config, or null when nothing has been imported yet. */
    public static Config get() {
        return AppDatabase.get().getConfigDao().find(MARKER, 0);
    }

    /** Add (or replace) one .py source into the aggregate config and persist it. */
    public static Config add(String rawUrl) {
        String source = normalize(rawUrl);
        JsonObject root = readRoot();
        merge(root, source);
        return save(root);
    }

    /**
     * Copy every .py file found in the picked SAF folder tree into app
     * private storage and add all of them to the aggregate config.
     *
     * @return number of .py scripts imported
     */
    public static int importTree(Context context, Uri treeUri) throws Exception {
        ContentResolver resolver = context.getContentResolver();
        try {
            resolver.takePersistableUriPermission(treeUri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (Throwable ignored) {
        }
        File base = baseDir();
        List<String> raws = new ArrayList<>();
        walk(resolver, treeUri, DocumentsContract.getTreeDocumentId(treeUri), "", base, raws);
        if (raws.isEmpty()) return 0;
        JsonObject root = readRoot();
        for (String raw : raws) merge(root, raw);
        save(root);
        return raws.size();
    }

    /**
     * Rebuild the runtime config json. Local file:// apis are kept as-is and read
     * directly by Chaquopy Loader, avoiding loopback HTTP on real phones.
     */
    public static JsonObject buildRuntime(Config config) {
        JsonObject root = config == null ? emptyRoot() : parse(config.getJson());
        JsonArray sites = root.getAsJsonArray("sites");
        for (JsonElement element : sites) {
            if (!element.isJsonObject()) continue;
            JsonObject site = element.getAsJsonObject();
            if (!site.has("api")) continue;
            String raw = site.get("api").getAsString();
            if ("file".equalsIgnoreCase(UrlUtil.scheme(raw)) || raw.startsWith("/")) continue;
            site.addProperty("api", UrlUtil.convert(raw));
        }
        return root;
    }

    /** Site display name derived from the script file name. */
    public static String siteName(String url) {
        try {
            String path = UrlUtil.path(url);
            if (!path.toLowerCase().endsWith(".py")) return "Python";
            String name = path.substring(0, path.length() - 3);
            if (name.toLowerCase().startsWith("py_")) name = name.substring(3);
            name = URLDecoder.decode(name, "UTF-8").trim();
            return name.isEmpty() ? "Python" : name;
        } catch (Exception e) {
            return "Python";
        }
    }

    private static String normalize(String url) {
        String value = url == null ? "" : url.trim();
        if (UrlUtil.scheme(value).isEmpty() && value.startsWith("/")) value = "file://" + value;
        return value;
    }

    private static void merge(JsonObject root, String source) {
        JsonArray sites = root.getAsJsonArray("sites");
        String api = UrlUtil.convert(source);
        String key = "py_" + Util.md5(api);
        JsonObject site = new JsonObject();
        site.addProperty("key", key);
        site.addProperty("name", siteName(source));
        site.addProperty("type", 3);
        site.addProperty("api", source);
        site.addProperty("searchable", 1);
        site.addProperty("quickSearch", 1);
        for (int i = 0; i < sites.size(); i++) {
            JsonObject item = sites.get(i).getAsJsonObject();
            if (item.has("key") && key.equals(item.get("key").getAsString())) {
                sites.set(i, site);
                return;
            }
        }
        sites.add(site);
    }

    private static Config save(JsonObject root) {
        Config config = AppDatabase.get().getConfigDao().find(MARKER, 0);
        if (config == null) {
            config = new Config().type(0).url(MARKER).name(App.get().getString(R.string.api_mgr_local_py)).json(root.toString()).insert();
        } else {
            config.setJson(root.toString());
            config.save();
        }
        return config;
    }

    private static JsonObject readRoot() {
        Config config = AppDatabase.get().getConfigDao().find(MARKER, 0);
        return config == null ? emptyRoot() : parse(config.getJson());
    }

    private static JsonObject parse(String json) {
        try {
            if (!TextUtils.isEmpty(json)) {
                JsonObject object = com.github.catvod.utils.Json.parse(json).getAsJsonObject();
                if (object != null && object.has("sites") && object.get("sites").isJsonArray()) return object;
            }
        } catch (Exception ignored) {
        }
        return emptyRoot();
    }

    private static JsonObject emptyRoot() {
        JsonObject root = new JsonObject();
        root.add("sites", new JsonArray());
        return root;
    }

    private static File baseDir() {
        File dir = App.get().getExternalFilesDir(DIR);
        if (dir == null) dir = new File(App.get().getFilesDir(), DIR);
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    private static void walk(ContentResolver resolver, Uri treeUri, String parentId, String rel, File base, List<String> raws) throws Exception {
        if (raws.size() >= LIMIT || parentId == null) return;
        Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentId);
        String[] columns = {DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME, DocumentsContract.Document.COLUMN_MIME_TYPE};
        try (Cursor cursor = resolver.query(children, columns, null, null, null)) {
            if (cursor == null) return;
            while (cursor.moveToNext() && raws.size() < LIMIT) {
                String docId = cursor.getString(0);
                String name = cursor.getString(1);
                String mime = cursor.getString(2);
                if (TextUtils.isEmpty(name)) continue;
                String nextRel = TextUtils.isEmpty(rel) ? name : rel + "/" + name;
                if (DocumentsContract.Document.MIME_TYPE_DIR.equals(mime)) {
                    walk(resolver, treeUri, docId, nextRel, base, raws);
                } else if (name.toLowerCase().endsWith(".py")) {
                    File target = new File(base, safePath(nextRel));
                    Uri docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId);
                    copy(resolver, docUri, target);
                    raws.add("file://" + target.getAbsolutePath());
                }
            }
        }
    }

    private static String safePath(String rel) {
        String[] segments = rel.split("/");
        StringBuilder builder = new StringBuilder();
        for (String segment : segments) {
            String value = segment.trim().replaceAll("[\\\\/:*?\"<>|]", "_");
            if (value.isEmpty()) continue;
            if (builder.length() > 0) builder.append(File.separator);
            builder.append(value);
        }
        return builder.toString();
    }

    private static void copy(ContentResolver resolver, Uri docUri, File target) throws Exception {
        File parent = target.getParentFile();
        if (parent != null && !parent.exists()) parent.mkdirs();
        try (InputStream input = resolver.openInputStream(docUri); OutputStream output = new FileOutputStream(target)) {
            if (input == null) return;
            byte[] buffer = new byte[8192];
            int read;
            while ((read = input.read(buffer)) != -1) output.write(buffer, 0, read);
            output.flush();
        }
    }
}
