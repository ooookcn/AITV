package com.fongmi.android.tv.utils;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;

import com.fongmi.android.tv.App;
import com.github.catvod.net.OkHttp;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

import okhttp3.Response;

/**
 * TMDB 横版 backdrop 壁纸获取器
 * 参考 TvMoives 反编译的 ta3.java / s93.java / yx2.java
 * API key: d7040155454e7fdf547c4d889ebbcca7
 */
public class TmdbHelper {

    private static final String TMDB_API = "https://api.tmdb.org/3";
    private static final String TMDB_KEY = "d7040155454e7fdf547c4d889ebbcca7";
    private static final String TMDB_IMG = "https://image.tmdb.org/t/p/original";
    private static final String CACHE_NAME = "tmdb_backdrop_cache";
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();

    private static SharedPreferences sp() {
        return App.get().getSharedPreferences(CACHE_NAME, Context.MODE_PRIVATE);
    }

    private static String norm(String name) {
        if (TextUtils.isEmpty(name)) return "";
        return name.replaceAll("\\s+", "")
                .replaceAll("[,，.。:：;；!！?？、/\\\\\"'·]+", "")
                .trim();
    }

    /**
     * 异步获取片名的横版 backdrop 壁纸。
     * 先查 SP 缓存，命中则直接回调；未命中则调用 TMDB search/multi，
     * 取第一个有 backdrop_path 的结果，缓存后回调。
     */
    public static void fetchBackdrop(String rawName, Consumer<String> callback) {
        if (TextUtils.isEmpty(rawName)) {
            post(callback, null);
            return;
        }
        String key = norm(rawName);
        if (TextUtils.isEmpty(key)) {
            post(callback, null);
            return;
        }
        // 命中缓存
        String cached = sp().getString(key, null);
        if (cached != null) {
            post(callback, cached);
            return;
        }
        EXECUTOR.execute(() -> {
            try {
                String url = TMDB_API + "/search/multi?api_key=" + TMDB_KEY
                        + "&query=" + java.net.URLEncoder.encode(rawName, "UTF-8")
                        + "&language=zh-CN&page=1";
                String body = null;
                try (Response response = OkHttp.newCall(url, "tmdb").execute()) {
                    if (response.isSuccessful() && response.body() != null) {
                        body = response.body().string();
                    }
                }
                if (TextUtils.isEmpty(body)) {
                    post(callback, null);
                    return;
                }
                JSONObject root = new JSONObject(body);
                JSONArray results = root.optJSONArray("results");
                if (results == null) {
                    post(callback, null);
                    return;
                }
                String backdrop = null;
                for (int i = 0; i < results.length(); i++) {
                    JSONObject item = results.getJSONObject(i);
                    String mediaType = item.optString("media_type", "");
                    if ("person".equals(mediaType)) continue;
                    String path = item.optString("backdrop_path", "");
                    if (!TextUtils.isEmpty(path)) {
                        backdrop = TMDB_IMG + path;
                        break;
                    }
                }
                if (TextUtils.isEmpty(backdrop)) {
                    for (int i = 0; i < results.length(); i++) {
                        JSONObject item = results.getJSONObject(i);
                        String mediaType = item.optString("media_type", "");
                        if ("person".equals(mediaType)) continue;
                        String path = item.optString("poster_path", "");
                        if (!TextUtils.isEmpty(path)) {
                            backdrop = TMDB_IMG + path;
                            break;
                        }
                    }
                }
                if (!TextUtils.isEmpty(backdrop)) {
                    sp().edit().putString(key, backdrop).apply();
                }
                post(callback, backdrop);
            } catch (Throwable t) {
                post(callback, null);
            }
        });
    }

    /**
     * 异步获取片名的 logo_path（艺术字标题图，TvMoives 用这个当 hero 标题）。
     * 先 search/multi 拿第一个 movie/tv 的 id，再调 /movie|tv/{id}/images
     * 取第一个 zh 语言的 logos[].file_path。
     */
    public static void fetchLogo(String rawName, Consumer<String> callback) {
        if (TextUtils.isEmpty(rawName)) { post(callback, null); return; }
        String key = "logo:" + norm(rawName);
        if (TextUtils.isEmpty(norm(rawName))) { post(callback, null); return; }
        String cached = sp().getString(key, null);
        if (cached != null) { post(callback, cached); return; }

        EXECUTOR.execute(() -> {
            try {
                // Step 1: search/multi 拿第一个 movie/tv 的 id 和 media_type
                String searchUrl = TMDB_API + "/search/multi?api_key=" + TMDB_KEY
                        + "&query=" + java.net.URLEncoder.encode(rawName, "UTF-8")
                        + "&language=zh-CN&page=1";
                String body = null;
                try (Response r = OkHttp.newCall(searchUrl, "tmdb").execute()) {
                    if (r.isSuccessful() && r.body() != null) body = r.body().string();
                }
                if (TextUtils.isEmpty(body)) { post(callback, null); return; }
                JSONObject root = new JSONObject(body);
                JSONArray results = root.optJSONArray("results");
                if (results == null) { post(callback, null); return; }

                int id = -1;
                String mediaType = null;
                for (int i = 0; i < results.length(); i++) {
                    JSONObject item = results.getJSONObject(i);
                    String mt = item.optString("media_type", "");
                    if ("person".equals(mt)) continue;
                    if ("movie".equals(mt) || "tv".equals(mt)) {
                        id = item.optInt("id", -1);
                        mediaType = mt;
                        break;
                    }
                }
                if (id < 0 || mediaType == null) { post(callback, null); return; }

                // Step 2: /movie|tv/{id}/images → 取 zh 语言的 logos[].file_path
                String imgUrl = TMDB_API + "/" + mediaType + "/" + id + "/images?api_key=" + TMDB_KEY + "&language=zh";
                String imgBody = null;
                try (Response r = OkHttp.newCall(imgUrl, "tmdb").execute()) {
                    if (r.isSuccessful() && r.body() != null) imgBody = r.body().string();
                }
                if (TextUtils.isEmpty(imgBody)) { post(callback, null); return; }
                JSONObject imgRoot = new JSONObject(imgBody);
                JSONArray logos = imgRoot.optJSONArray("logos");
                String logoPath = null;
                if (logos != null) {
                    // 优先 zh，其次 en，最后任意
                    String[] prefLang = {"zh", "zh-CN", "zh-Hans", "en", "xx", ""};
                    for (String lang : prefLang) {
                        for (int i = 0; i < logos.length(); i++) {
                            JSONObject l = logos.getJSONObject(i);
                            if (lang.equals(l.optString("iso_639_1", ""))) {
                                logoPath = l.optString("file_path", "");
                                break;
                            }
                        }
                        if (logoPath != null) break;
                    }
                }
                String logo = TextUtils.isEmpty(logoPath) ? null : TMDB_IMG + logoPath;
                if (!TextUtils.isEmpty(logo)) sp().edit().putString(key, logo).apply();
                post(callback, logo);
            } catch (Throwable t) {
                post(callback, null);
            }
        });
    }

    /**
     * 异步获取片名的竖版 poster 海报（给全屏样式用）。
     * 优先取 poster_path，fallback backdrop_path。
     */
    public static void fetchPoster(String rawName, Consumer<String> callback) {
        if (TextUtils.isEmpty(rawName)) { post(callback, null); return; }
        String key = "poster:" + norm(rawName);
        if (TextUtils.isEmpty(norm(rawName))) { post(callback, null); return; }
        String cached = sp().getString(key, null);
        if (cached != null) { post(callback, cached); return; }

        EXECUTOR.execute(() -> {
            try {
                String url = TMDB_API + "/search/multi?api_key=" + TMDB_KEY
                        + "&query=" + java.net.URLEncoder.encode(rawName, "UTF-8")
                        + "&language=zh-CN&page=1";
                String body = null;
                try (Response r = OkHttp.newCall(url, "tmdb").execute()) {
                    if (r.isSuccessful() && r.body() != null) body = r.body().string();
                }
                if (TextUtils.isEmpty(body)) { post(callback, null); return; }
                JSONObject root = new JSONObject(body);
                JSONArray results = root.optJSONArray("results");
                if (results == null) { post(callback, null); return; }
                String poster = null;
                // 优先 poster_path（竖版），fallback backdrop_path（横版）
                for (int i = 0; i < results.length(); i++) {
                    JSONObject item = results.getJSONObject(i);
                    if ("person".equals(item.optString("media_type", ""))) continue;
                    String path = item.optString("poster_path", "");
                    if (!TextUtils.isEmpty(path)) { poster = TMDB_IMG + path; break; }
                }
                if (TextUtils.isEmpty(poster)) {
                    for (int i = 0; i < results.length(); i++) {
                        JSONObject item = results.getJSONObject(i);
                        if ("person".equals(item.optString("media_type", ""))) continue;
                        String path = item.optString("backdrop_path", "");
                        if (!TextUtils.isEmpty(path)) { poster = TMDB_IMG + path; break; }
                    }
                }
                if (!TextUtils.isEmpty(poster)) {
                    sp().edit().putString(key, poster).apply();
                }
                post(callback, poster);
            } catch (Throwable t) {
                post(callback, null);
            }
        });
    }

    private static void post(Consumer<String> callback, String value) {
        if (callback == null) return;
        App.post(() -> callback.accept(value));
    }

    public static void clearCache() {
        sp().edit().clear().apply();
    }
}
