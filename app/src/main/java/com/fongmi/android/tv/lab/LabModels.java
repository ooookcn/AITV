package com.fongmi.android.tv.lab;

import com.google.gson.annotations.SerializedName;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * LabModels —— 1:1 对齐默影视 lab.json 数据结构
 * 源码参考: H:\AITV\jadx_myying\sources\com\fongmi\android\tv\lab\LabModels.java
 */
public final class LabModels {

    /** 顶层配置（默影视叫 LabRoot） */
    public static class LabConfig {
        public String version;
        public String root;
        public List<Group> groups;
        public List<Item> lists;
    }

    public static class Group {
        public String id;
        public String name;
        public int order;
    }

    /** 工具条目（默影视叫 Item） */
    public static class Item {
        public String name;
        public String group;
        public String version;
        public String icon;
        public boolean auto_install;
        public boolean available;
        public boolean show;
        public String info;
        public String binary_path;
        public String cmd_name;
        public int min_version;
        public Object mkdir;           // String 或 List<String>
        public Boolean rootfs;
        public Map<String, String> var_path;
        public List<Command> commands;
        public List<Download> downloads;
        public List<Setting> settings;

        // === 运行时字段（不从 JSON 来） ===
        public boolean installed;
        public String installedVersion;
        public String installedSize;

        public List<String> mkdirList() {
            java.util.ArrayList<String> result = new java.util.ArrayList<>();
            if (mkdir != null) {
                if (mkdir instanceof String) {
                    result.add((String) mkdir);
                } else if (mkdir instanceof List) {
                    for (Object o : (List<?>) mkdir) {
                        if (o instanceof String) result.add((String) o);
                    }
                }
            }
            return result;
        }
    }

    public static class Command {
        public String id;
        public String name;
        public String description;
        public String command;
        public boolean auto_execute;
        public Boolean background;        // null 表示不指定
        public Boolean show_output;       // null = 默认显示
        public int min_version;
        public List<Variable> variables;
        public List<Click> clicks;
        public CommandDownload download;

        public boolean isShowOutput() {
            return show_output == null || show_output;
        }

        public boolean hasVariables() {
            return variables != null && !variables.isEmpty();
        }
    }

    public static class Variable {
        public String key;
        public String name;
        public String type;                // text / number / select / switch / multiline / file / directory
        @SerializedName("default")
        public String defaultValue;
        public String hint;
        public boolean required;
        public String min;
        public String max;
        public String filter;
        public List<Option> options;
    }

    public static class CommandDownload {
        public String url;
        public String size;
        public String title;
        public boolean required;
        public String check_file;
        public String save_to;
        public String extract_to;
        public Object mirrors;

        public List<String> getMirrorNames() {
            java.util.ArrayList<String> arr = new java.util.ArrayList<>();
            arr.add("默认");
            if (mirrors instanceof Map) {
                for (Object k : ((Map<?, ?>) mirrors).keySet()) {
                    if (k instanceof String) arr.add((String) k);
                }
            }
            return arr;
        }

        public String getUrlByMirror(String name) {
            if (name != null && !"默认".equals(name) && mirrors instanceof Map) {
                Object u = ((Map<?, ?>) mirrors).get(name);
                if (u instanceof String) return (String) u;
            }
            return url;
        }
    }

    public static class Download {
        public String arch;
        public String version;
        public String url;
        public String size;
        public String liburl;
        public Object mirrors;

        public List<String> getMirrorNames() {
            java.util.ArrayList<String> arr = new java.util.ArrayList<>();
            arr.add("默认");
            if (mirrors instanceof Map) {
                for (Object k : ((Map<?, ?>) mirrors).keySet()) {
                    if (k instanceof String) arr.add((String) k);
                }
            }
            return arr;
        }

        public String getUrlByMirror(String name) {
            if (name != null && !"默认".equals(name) && mirrors instanceof Map) {
                Object u = ((Map<?, ?>) mirrors).get(name);
                if (u instanceof String) return (String) u;
            }
            return url;
        }
    }

    public static class Setting {
        public String key;
        public String name;
        public String type;
        @SerializedName("default")
        public String defaultValue;
        public String hint;
        public Boolean editable;
        public List<Option> options;
    }

    public static class Option {
        public String label;
        public String value;
    }

    public static class Click {
        public String title;
        public String action;
        public String value;
        public String style;
        public String content;
        public int width;
        public int height;
    }
}
