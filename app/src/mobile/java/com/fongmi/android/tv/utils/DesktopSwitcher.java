package com.fongmi.android.tv.utils;

import android.text.TextUtils;

import com.fongmi.android.tv.App;
import com.fongmi.android.tv.R;
import com.fongmi.android.tv.api.config.LiveConfig;
import com.fongmi.android.tv.api.config.VodConfig;
import com.fongmi.android.tv.bean.Config;
import com.fongmi.android.tv.bean.Site;
import com.fongmi.android.tv.event.RefreshEvent;
import com.fongmi.android.tv.impl.Callback;
import com.fongmi.android.tv.setting.CustomCspSetting;
import com.fongmi.android.tv.setting.Setting;
import com.fongmi.android.tv.setting.WebHomeSkin;
import com.fongmi.android.tv.ui.theme.Skin;
import com.github.catvod.crawler.SpiderDebug;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class DesktopSwitcher {

    public static boolean apply(int mode) {
        if (mode == WebHomeSkin.CUSTOM) return enableHtml();
        disableHtml(mode);
        return true;
    }

    public static String name(int mode) {
        int resId = switch (mode) {
            case WebHomeSkin.ECLIPSE -> R.string.desktop_name_eclipse;
            case WebHomeSkin.CUSTOM -> R.string.desktop_name_html;
            default -> R.string.desktop_name_aitv;
        };
        return App.get().getString(resId);
    }

    public static String currentName() {
        return name(WebHomeSkin.getMode());
    }

    public static void ensureStartupHome() {
        int mode = WebHomeSkin.getMode();
        if (mode == WebHomeSkin.CUSTOM) return;
        String key = WebHomeSkin.getHomeKey(mode);
        if (TextUtils.isEmpty(key)) return;
        try {
            Site current = VodConfig.get().getHome();
            if (current == null || current.isEmpty() || !key.equals(current.getKey())) {
                Site target = VodConfig.get().getSite(key);
                if (target != null && !target.isEmpty()) VodConfig.get().setHome(target);
            }
        } catch (Throwable ignored) {
        }
    }

    private static void disableHtml(int mode) {
        WebHomeSkin.putMode(mode);
        boolean cyber = mode == WebHomeSkin.DEFAULT && Setting.getSkin() != Skin.CYBER;
        if (cyber) Setting.putSkin(Skin.CYBER);
        boolean enabled = false;
        Set<String> customKeys = new LinkedHashSet<>();
        try {
            CustomCspSetting.Registry registry = CustomCspSetting.load();
            enabled = registry.isEnabled();
            if (enabled) {
                for (Site site : registry.sites()) customKeys.add(site.getKey());
                registry.setEnabled(false);
                CustomCspSetting.save(registry);
            }
        } catch (Throwable e) {
            SpiderDebug.log("webhome", "switch desktop error=%s", e.getMessage());
        }
        String preferred = WebHomeSkin.getHomeKey(mode);
        if (!customKeys.isEmpty() && applyInMemory(customKeys, preferred)) {
            if (cyber) RefreshEvent.theme();
            return;
        }
        restoreHome(preferred);
        if (cyber) RefreshEvent.theme();
        else RefreshEvent.home();
        if (enabled) reloadConfig(true, preferred);
    }

    private static void restoreHome(String preferred) {
        try {
            List<Site> sites = VodConfig.get().getSites();
            if (sites == null || sites.isEmpty()) return;
            String current = VodConfig.get().getHome().getKey();
            Site target = pickSite(sites, preferred, current);
            if (target != null && !target.isEmpty() && !TextUtils.equals(target.getKey(), current)) VodConfig.get().setHome(target);
        } catch (Throwable ignored) {
        }
    }

    private static boolean enableHtml() {
        try {
            CustomCspSetting.Registry registry = CustomCspSetting.load();
            Site target = pickHtmlSite(registry);
            if (target.isEmpty()) {
                Notify.show(R.string.desktop_html_empty);
                return false;
            }
            WebHomeSkin.putMode(WebHomeSkin.CUSTOM);
            registry.setEnabled(true);
            registry.setHomeKey(target.getKey());
            CustomCspSetting.save(registry);
            if (applyInMemory(target)) return true;
            reloadConfig(false, "");
            return true;
        } catch (Throwable e) {
            Notify.show(R.string.desktop_html_empty);
            return false;
        }
    }

    private static boolean applyInMemory(Site target) {
        try {
            List<Site> sites = VodConfig.get().getSites();
            if (sites == null || sites.isEmpty()) return false;
            CustomCspSetting.Result custom = CustomCspSetting.inject(sites);
            Site home = !custom.home().isEmpty() ? custom.home() : target;
            if (home == null || home.isEmpty() || !sites.contains(home)) return false;
            VodConfig.get().setHome(home);
            return true;
        } catch (Throwable e) {
            return false;
        }
    }

    private static boolean applyInMemory(Set<String> removeKeys, String preferred) {
        try {
            List<Site> sites = VodConfig.get().getSites();
            if (sites == null || sites.isEmpty()) return false;
            sites.removeIf(site -> site != null && removeKeys.contains(site.getKey()));
            Config config = VodConfig.get().getConfig();
            String configHome = config == null ? "" : config.getHome();
            Site home = sites.isEmpty() ? new Site() : pickSite(sites, preferred, configHome);
            VodConfig.get().setHome(home);
            return true;
        } catch (Throwable e) {
            return false;
        }
    }

    private static Site pickSite(List<Site> sites, String... keys) {
        for (String key : keys) {
            if (TextUtils.isEmpty(key)) continue;
            Site site = sites.stream().filter(item -> item != null && !item.isEmpty() && key.equals(item.getKey())).findFirst().orElse(null);
            if (site != null) return site;
        }
        return sites.get(0);
    }

    private static Site resolveSite(String... keys) {
        for (String key : keys) {
            if (TextUtils.isEmpty(key)) continue;
            Site site = VodConfig.get().getSite(key);
            if (site != null && !site.isEmpty()) return site;
        }
        return new Site();
    }

    private static Site pickHtmlSite(CustomCspSetting.Registry registry) {
        Site first = new Site();
        if (registry.getItems() != null) {
            for (CustomCspSetting.Item item : registry.getItems()) {
                if (item == null || !item.isValid() || !item.isWebHome()) continue;
                Site site = item.site();
                if (site == null || site.isEmpty()) continue;
                if (!item.isEnabled()) item.setEnabled(true);
                if (first.isEmpty()) first = site;
                if (site.getKey().equals(registry.getHomeKey())) return site;
            }
        }
        if (!first.isEmpty()) return first;
        List<Site> all = new ArrayList<>(registry.sites());
        for (Site site : all) {
            if (site.hasHomePage()) return site;
        }
        return new Site();
    }

    private static void reloadConfig(boolean restoreHome, String preferred) {
        Config config = VodConfig.get().getConfig();
        String homeKey = restoreHome ? VodConfig.get().getHome().getKey() : "";
        VodConfig.get().clear().config(config).load(new Callback() {
            @Override
            public void success() {
                if (restoreHome) {
                    Site site = resolveSite(preferred, homeKey);
                    if (site != null && !site.isEmpty()) VodConfig.get().setHome(site);
                }
                RefreshEvent.home();
            }

            @Override
            public void error(String msg) {
                RefreshEvent.home();
            }
        });
        if (LiveConfig.hasLoadedLives() || !LiveConfig.get().getConfig().isEmpty() || CustomCspSetting.hasLives()) {
            LiveConfig.get().clear().config(LiveConfig.get().getConfig()).load();
        }
    }
}
