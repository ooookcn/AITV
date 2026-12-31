package com.fongmi.android.tv.api.loader;

import com.fongmi.android.tv.api.config.CatMd5;
import com.github.catvod.crawler.Spider;
import com.github.catvod.net.OkHttp;

import org.json.JSONObject;

import java.util.HashMap;
import java.util.List;

import okhttp3.MediaType;
import okhttp3.RequestBody;
import okhttp3.Response;

/**
 * CatVodOpen (猫源) HTTP spider.
 * CatVodOpen bundles run as a local Node service exposing /spider/{key}/3/{action}.
 * VodConfig rewrites site.api to the absolute local URL, and this spider forwards
 * catvod Spider calls to that endpoint as JSON POST requests.
 */
public class CatHttpSpider extends Spider {

    private static final MediaType JSON = MediaType.parse("application/json; charset=utf-8");

    private final String base;

    public CatHttpSpider(String api) {
        this.base = api.endsWith("/") ? api.substring(0, api.length() - 1) : api;
    }

    public static boolean isCatHttp(String api) {
        return api != null && (api.startsWith("http://127.0.0.1:") || api.startsWith("http://localhost:"))
                && api.contains("/spider/");
    }

    private String post(String action, JSONObject body) throws Exception {
        RequestBody request = RequestBody.create(body.toString(), JSON);
        try {
            return execute(base, action, request);
        } catch (Exception first) {
            String revived = CatMd5.revive(base);
            if (revived != null && !revived.equals(base)) {
                try {
                    return execute(revived, action, request);
                } catch (Exception ignored) {
                }
            }
            throw first;
        }
    }

    private String execute(String root, String action, RequestBody request) throws Exception {
        try (Response response = OkHttp.newCall(OkHttp.client(25000), root + "/" + action, request).execute()) {
            String result = response.body() == null ? "" : response.body().string().trim();
            return result.isEmpty() ? "{}" : result;
        }
    }

    private static int pageInt(String page) {
        try {
            return Integer.parseInt(page);
        } catch (Exception e) {
            return 1;
        }
    }

    @Override
    public void init(android.content.Context context, String ext) throws Exception {
        post("init", new JSONObject());
    }

    @Override
    public String homeContent(boolean filter) throws Exception {
        JSONObject body = new JSONObject();
        body.put("action", "home");
        try {
            return post("home", body);
        } catch (Exception e) {
            return "{\"list\":[],\"class\":[]}";
        }
    }

    @Override
    public String homeVideoContent() throws Exception {
        return "{\"list\":[]}";
    }

    @Override
    public String categoryContent(String tid, String page, boolean filter, HashMap<String, String> extend) throws Exception {
        JSONObject body = new JSONObject();
        body.put("id", tid == null ? "" : tid);
        body.put("page", pageInt(page));
        body.put("filters", extend == null ? new JSONObject() : new JSONObject(extend));
        return post("category", body);
    }

    @Override
    public String detailContent(List<String> ids) throws Exception {
        JSONObject body = new JSONObject();
        body.put("id", ids == null || ids.isEmpty() ? "" : ids.get(0));
        return post("detail", body);
    }

    @Override
    public String searchContent(String key, boolean quick) throws Exception {
        return searchContent(key, quick, "1");
    }

    @Override
    public String searchContent(String key, boolean quick, String page) throws Exception {
        JSONObject body = new JSONObject();
        body.put("wd", key == null ? "" : key);
        body.put("page", pageInt(page));
        return post("search", body);
    }

    @Override
    public String playerContent(String flag, String id, List<String> vipFlags) throws Exception {
        JSONObject body = new JSONObject();
        body.put("flag", flag == null ? "" : flag);
        body.put("id", id == null ? "" : id);
        return post("play", body);
    }

    @Override
    public String action(String action) throws Exception {
        JSONObject body = new JSONObject();
        body.put("action", action == null ? "" : action);
        return post("action", body);
    }
}
