package com.lengroo.snfx;

import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Set;

/**
 * 备份：收藏、已看、次数、全部设置、导入文案、时间胶囊 → 一个 JSON 字符串。
 * 格式仍是 v1，只往里加字段：旧版本读新备份会忽略不认识的字段；
 * 新版本读旧备份时缺失字段保持当前值、不动已有的导入文案。
 */
public final class Backup {

    private Backup() {
    }

    private static JSONArray arr(Set<Integer> set) {
        JSONArray a = new JSONArray();
        for (Integer v : set) a.put(v.intValue());
        return a;
    }

    private static JSONArray arr(String[] items) {
        JSONArray a = new JSONArray();
        if (items != null) {
            for (int i = 0; i < items.length; i++) a.put(items[i] == null ? "" : items[i]);
        }
        return a;
    }

    /**
     * custom 依次为导入文案四组：原创中文、原创英文、热门中文、热门英文，
     * 与 filesDir 下 custom_own.txt 等四个文件一一对应。
     */
    public static String toJson(SharedPreferences p, Set<Integer> seenOwn, Set<Integer> seenHot,
                                Set<Integer> favOwn, Set<Integer> favHot, String[][] custom) {
        try {
            JSONObject o = new JSONObject();
            o.put("v", 1);
            o.put("app", "meiriyibian");
            o.put("mode", p.getInt("mode", 0));
            o.put("countOwn", p.getInt("count_own", 0));
            o.put("countHot", p.getInt("count_hot", 0));
            o.put("speakEn", p.getBoolean("speak_en", false));
            o.put("textSize", p.getInt("text_size", 1));
            o.put("lineSpace", p.getInt("line_space", 1));
            o.put("comfort", p.getBoolean("comfort_on", true));
            o.put("continuous", p.getBoolean("continuous", false));
            o.put("daily", p.getString("daily", ""));
            o.put("seenOwn", arr(seenOwn));
            o.put("seenHot", arr(seenHot));
            o.put("favOwn", arr(favOwn));
            o.put("favHot", arr(favHot));
            // 以下为后补字段，旧备份没有，恢复时保持当前值。
            o.put("randomMode", p.getBoolean("random_mode", false));
            o.put("themeMode", p.getInt("theme_mode", ThemeKit.THEME_SYSTEM));
            o.put("speakRate", p.getInt("speak_rate", 95));
            o.put("shareTemplate", p.getInt("share_template", ShareCard.TEMPLATE_DARK));
            o.put("reminderOn", p.getBoolean("reminder_on", false));
            o.put("reminderHour", p.getInt("reminder_hour", 22));
            o.put("reminderMin", p.getInt("reminder_min", 0));
            o.put("capsuleText", p.getString("capsule_text", ""));
            o.put("capsuleDate", p.getString("capsule_date", ""));
            o.put("capsuleSent", p.getBoolean("capsule_sent", false));
            if (custom != null) {
                String[] keys = {"customOwn", "customOwnEn", "customHot", "customHotEn"};
                for (int i = 0; i < keys.length && i < custom.length; i++) {
                    o.put(keys[i], arr(custom[i]));
                }
            }
            return o.toString();
        } catch (Throwable t) {
            return "";
        }
    }

    private static void fill(Set<Integer> into, JSONArray a) {
        into.clear();
        if (a == null) return;
        for (int i = 0; i < a.length(); i++) {
            int v = a.optInt(i, -1);
            if (v >= 0) into.add(v);
        }
    }

    private static String[] strings(JSONArray a) {
        if (a == null) return null;
        String[] out = new String[a.length()];
        for (int i = 0; i < a.length(); i++) out[i] = a.optString(i, "");
        return out;
    }

    /**
     * 返回 true 表示解析并写入成功。customOut 长度 4，备份里有导入文案时
     * 逐组填入（调用方负责写文件），旧备份没有则保持 null 表示不要动现有文件。
     * 缺失的设置字段保持 p 里的当前值，不重置。
     */
    public static boolean apply(String json, SharedPreferences p, SharedPreferences.Editor ed,
                               Set<Integer> seenOwn, Set<Integer> seenHot,
                               Set<Integer> favOwn, Set<Integer> favHot,
                               String[][] customOut) {
        try {
            JSONObject o = new JSONObject(json);
            if (o.optInt("v", 0) != 1) return false;
            ed.putInt("mode", o.optInt("mode", p.getInt("mode", 0)));
            ed.putInt("count_own", o.optInt("countOwn", p.getInt("count_own", 0)));
            ed.putInt("count_hot", o.optInt("countHot", p.getInt("count_hot", 0)));
            ed.putBoolean("speak_en", o.optBoolean("speakEn", p.getBoolean("speak_en", false)));
            ed.putInt("text_size", o.optInt("textSize", p.getInt("text_size", 1)));
            ed.putInt("line_space", o.optInt("lineSpace", p.getInt("line_space", 1)));
            ed.putBoolean("comfort_on", o.optBoolean("comfort", p.getBoolean("comfort_on", true)));
            ed.putBoolean("continuous", o.optBoolean("continuous", p.getBoolean("continuous", false)));
            ed.putString("daily", o.optString("daily", p.getString("daily", "")));
            fill(seenOwn, o.optJSONArray("seenOwn"));
            fill(seenHot, o.optJSONArray("seenHot"));
            fill(favOwn, o.optJSONArray("favOwn"));
            fill(favHot, o.optJSONArray("favHot"));
            ed.putString("seen_own", QuoteRepo.writeSeen(seenOwn));
            ed.putString("seen_hot", QuoteRepo.writeSeen(seenHot));
            ed.putString("fav_own", QuoteRepo.writeSeen(favOwn));
            ed.putString("fav_hot", QuoteRepo.writeSeen(favHot));
            if (o.has("randomMode")) {
                ed.putBoolean("random_mode", o.optBoolean("randomMode", false));
            }
            if (o.has("themeMode")) {
                ed.putInt("theme_mode", o.optInt("themeMode", ThemeKit.THEME_SYSTEM));
            }
            if (o.has("speakRate")) {
                ed.putInt("speak_rate", o.optInt("speakRate", 95));
            }
            if (o.has("shareTemplate")) {
                ed.putInt("share_template", o.optInt("shareTemplate", ShareCard.TEMPLATE_DARK));
            }
            if (o.has("reminderOn")) {
                ed.putBoolean("reminder_on", o.optBoolean("reminderOn", false));
            }
            if (o.has("reminderHour")) {
                ed.putInt("reminder_hour", o.optInt("reminderHour", 22));
            }
            if (o.has("reminderMin")) {
                ed.putInt("reminder_min", o.optInt("reminderMin", 0));
            }
            if (o.has("capsuleText")) {
                ed.putString("capsule_text", o.optString("capsuleText", ""));
            }
            if (o.has("capsuleDate")) {
                ed.putString("capsule_date", o.optString("capsuleDate", ""));
            }
            if (o.has("capsuleSent")) {
                ed.putBoolean("capsule_sent", o.optBoolean("capsuleSent", false));
            }
            if (customOut != null) {
                String[] keys = {"customOwn", "customOwnEn", "customHot", "customHotEn"};
                for (int i = 0; i < keys.length && i < customOut.length; i++) {
                    customOut[i] = strings(o.optJSONArray(keys[i]));
                }
            }
            ed.apply();
            return true;
        } catch (Throwable t) {
            return false;
        }
    }
}
