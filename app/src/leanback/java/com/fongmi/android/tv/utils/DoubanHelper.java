package com.fongmi.android.tv.utils;

import android.content.Context;
import android.content.SharedPreferences;

import com.fongmi.android.tv.App;
import com.fongmi.android.tv.bean.Vod;
import com.github.catvod.net.OkHttp;
import com.google.common.net.HttpHeaders;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

import okhttp3.Response;

/**
 * 豆瓣推荐源获取器
 * 使用豆瓣公开的 JSON API（无 key），默认返回"热门"推荐列表。
 * 带 Referer + User-Agent 防止 403。结果做 SP 缓存。
 */
public class DoubanHelper {

    private static final String DOUBAN_API = "https://movie.douban.com/j/search_subjects"
            + "?type=tv&tag=%E7%83%AD%E9%97%A8&sort=recommend&page_limit=12&page_start=0";
    private static final String CACHE_NAME = "douban_recommend_cache";
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();

    private static SharedPreferences sp() {
        return App.get().getSharedPreferences(CACHE_NAME, Context.MODE_PRIVATE);
    }

    /**
     * 异步拉取豆瓣热门推荐，回调 List<Vod>。失败返回空列表。优先命中缓存。
     */
    public static void fetchRecommend(Consumer<List<Vod>> callback) {
        String cached = sp().getString("list", null);
        if (cached != null) {
            App.post(() -> callback.accept(parseFromCache(cached)));
            return;
        }
        EXECUTOR.execute(() -> {
            try {
                Map<String, String> headers = new HashMap<>();
                headers.put(HttpHeaders.REFERER, "https://movie.douban.com/");
                headers.put(HttpHeaders.USER_AGENT, "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36");
                String body = null;
                try (Response response = OkHttp.newCall(DOUBAN_API, headers).execute()) {
                    if (response.isSuccessful() && response.body() != null) {
                        body = response.body().string();
                    }
                }
                List<Vod> list = new ArrayList<>();
                if (body != null) {
                    JSONObject root = new JSONObject(body);
                    JSONArray subjects = root.optJSONArray("subjects");
                    if (subjects != null) {
                        list = buildVodList(subjects);
                    }
                }
                if (!list.isEmpty()) {
                    sp().edit().putString("list", body).apply();
                }
                post(callback, list);
            } catch (Throwable t) {
                post(callback, new ArrayList<>());
            }
        });
    }

    /**
     * 把豆瓣 subjects JSONArray 转成 Vod 列表。
     * 手动构造 JSON，用 Vod.objectFrom() 让 Gson 的 @SerializedName 注解自动映射
     * （Vod 只有部分字段有 setter，没有 setYear，靠 JSON 反射赋值）。
     */
    private static List<Vod> buildVodList(JSONArray subjects) {
        List<Vod> list = new ArrayList<>();
        for (int i = 0; i < subjects.length(); i++) {
            try {
                JSONObject item = subjects.getJSONObject(i);
                JSONObject vj = new JSONObject();
                vj.put("vod_name", item.optString("title", ""));
                vj.put("vod_pic", item.optString("cover", ""));
                vj.put("vod_id", item.optString("url", ""));
                vj.put("vod_year", item.optString("year", ""));
                String rate = item.optString("rate", "");
                String score = rate; // 豆瓣 j/search_subjects 直接返回 rate 字符串
                if (!score.isEmpty()) {
                    vj.put("vod_content", "豆瓣 " + score + " 分");
                }
                Vod vod = Vod.objectFrom(vj.toString());
                if (vod != null && !vod.getName().isEmpty()) {
                    list.add(vod);
                }
            } catch (Throwable ignore) {}
        }
        return list;
    }

    private static List<Vod> parseFromCache(String body) {
        try {
            JSONObject root = new JSONObject(body);
            JSONArray subjects = root.optJSONArray("subjects");
            if (subjects != null) return buildVodList(subjects);
        } catch (Throwable ignore) {}
        return new ArrayList<>();
    }

    private static void post(Consumer<List<Vod>> callback, List<Vod> value) {
        if (callback == null) return;
        App.post(() -> callback.accept(value == null ? new ArrayList<>() : value));
    }

    public static void clearCache() {
        sp().edit().clear().apply();
    }
}
