package com.lengroo.snfx;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** 文案与本地记录：assets 读取、已看/收藏序列化、每日翻篇统计。 */
public final class QuoteRepo {

    public static final String SEP = "\n@@@\n";

    private QuoteRepo() {
    }

    public static String[] load(Context c, String name) {
        InputStream in = null;
        try {
            in = c.getAssets().open(name);
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            String all = new String(bos.toByteArray(), "UTF-8").trim();
            if (all.length() > 0) return all.split(SEP);
        } catch (Throwable t) {
            return new String[0];
        } finally {
            if (in != null) try {
                in.close();
            } catch (Throwable ignored) {
            }
        }
        return new String[0];
    }

    /** 纯函数："1,3,7" → {1,3,7}，非法项与负数忽略（负数不是合法下标）。 */
    public static java.util.LinkedHashSet<Integer> parseSeen(String s) {
        java.util.LinkedHashSet<Integer> out = new java.util.LinkedHashSet<Integer>();
        if (s == null || s.length() == 0) return out;
        String[] parts = s.split(",");
        for (int i = 0; i < parts.length; i++) {
            try {
                int v = Integer.parseInt(parts[i].trim());
                if (v >= 0) out.add(v);
            } catch (Throwable ignored) {
            }
        }
        return out;
    }

    /** 纯函数：同 parseSeen，但只保留 [0, poolLen) 内的下标。 */
    public static java.util.LinkedHashSet<Integer> parseSeen(String s, int poolLen) {
        java.util.LinkedHashSet<Integer> out = parseSeen(s);
        pruneToPool(out, poolLen);
        return out;
    }

    /** 纯函数：原地删掉越界下标（负数或 >= poolLen）。池子缩水/旧数据污染时清洗用。 */
    public static void pruneToPool(Set<Integer> set, int poolLen) {
        Iterator<Integer> it = set.iterator();
        while (it.hasNext()) {
            int v = it.next().intValue();
            if (v < 0 || v >= poolLen) it.remove();
        }
    }

    /** 纯函数：删掉下标 removed 后修正集合——等于它的去掉，大于它的减一。只作用于传入的集合。 */
    public static void shiftAfterDelete(Set<Integer> set, int removed) {
        java.util.List<Integer> list = new java.util.ArrayList<Integer>(set);
        set.clear();
        for (Integer v : list) {
            if (v.intValue() < removed) set.add(v);
            else if (v.intValue() > removed) set.add(v.intValue() - 1);
        }
    }

    /** 纯函数：删掉所有 >= from 的下标（清空导入文案时用）。只作用于传入的集合。 */
    public static void removeFrom(Set<Integer> set, int from) {
        Iterator<Integer> it = set.iterator();
        while (it.hasNext()) {
            if (it.next().intValue() >= from) it.remove();
        }
    }

    /**
     * 纯函数：内置池长度从 oldBase 变到 newBase 时修正下标。
     * 导入文案接在内置池后面，基线变了导入段下标整体平移 delta；
     * 内置段下标（< oldBase）不动。平移后变负的丢弃。
     * 内置文案若被重排/中间删改则无从迁移，这里只保证不崩、不串到导入段。
     */
    public static void shiftForBaseChange(Set<Integer> set, int oldBase, int newBase) {
        int delta = newBase - oldBase;
        if (delta == 0) return;
        java.util.List<Integer> list = new java.util.ArrayList<Integer>(set);
        set.clear();
        for (Integer v : list) {
            int nv = v.intValue() >= oldBase ? v.intValue() + delta : v.intValue();
            if (nv >= 0) set.add(nv);
        }
    }

    /** 纯函数：集合 → "1,3,7"（按迭代顺序）。 */
    public static String joinSeen(Set<Integer> set) {
        StringBuilder sb = new StringBuilder();
        for (Integer v : set) {
            if (sb.length() > 0) sb.append(',');
            sb.append(v.intValue());
        }
        return sb.toString();
    }

    public static void readSeen(SharedPreferences prefs, String key, Set<Integer> into) {
        into.clear();
        into.addAll(parseSeen(prefs.getString(key, "")));
    }

    public static String writeSeen(Set<Integer> set) {
        return joinSeen(set);
    }

    public static String dayKey() {
        return dayKey(java.util.Calendar.getInstance());
    }

    /** 把 "daily"（yyyyMMdd:count;…）一次解析成 Map；调用方复用它，别反复 split。 */
    public static LinkedHashMap<String, Integer> dailyMap(SharedPreferences prefs) {
        LinkedHashMap<String, Integer> map = new LinkedHashMap<String, Integer>();
        String raw = prefs.getString("daily", "");
        for (String part : raw.split(";")) {
            int c = part.indexOf(':');
            if (c <= 0) continue;
            try {
                map.put(part.substring(0, c), Integer.parseInt(part.substring(c + 1)));
            } catch (Throwable ignored) {
            }
        }
        return map;
    }

    public static String writeDaily(Map<String, Integer> map) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, Integer> e : map.entrySet()) {
            if (sb.length() > 0) sb.append(';');
            sb.append(e.getKey()).append(':').append(e.getValue());
        }
        return sb.toString();
    }

    public static String dayKey(java.util.Calendar d) {
        int y = d.get(java.util.Calendar.YEAR);
        int m = d.get(java.util.Calendar.MONTH) + 1;
        int day = d.get(java.util.Calendar.DAY_OF_MONTH);
        StringBuilder sb = new StringBuilder(8);
        sb.append(y);
        if (m < 10) sb.append('0');
        sb.append(m);
        if (day < 10) sb.append('0');
        sb.append(day);
        return sb.toString();
    }

    public static void recordFlip(SharedPreferences prefs) {
        SharedPreferences.Editor ed = prefs.edit();
        recordFlipInto(prefs, ed);
        ed.apply();
    }

    /** 把今天的翻篇数 +1 后写进给定的 Editor，由调用方一次 apply（省一次落盘）。 */
    public static void recordFlipInto(SharedPreferences prefs, SharedPreferences.Editor ed) {
        LinkedHashMap<String, Integer> map = dailyMap(prefs);
        String today = dayKey();
        Integer v = map.get(today);
        map.put(today, v == null ? 1 : v + 1);
        while (map.size() > 40) {
            Iterator<String> it = map.keySet().iterator();
            it.next();
            it.remove();
        }
        ed.putString("daily", writeDaily(map));
    }

    /** 纯函数："20260101:3;20260102:1" → 有序 Map。 */
    public static LinkedHashMap<String, Integer> parseDaily(String raw) {
        LinkedHashMap<String, Integer> map = new LinkedHashMap<String, Integer>();
        if (raw == null) return map;
        for (String part : raw.split(";")) {
            int c = part.indexOf(':');
            if (c <= 0) continue;
            try {
                map.put(part.substring(0, c), Integer.parseInt(part.substring(c + 1)));
            } catch (Throwable ignored) {
            }
        }
        return map;
    }

    public static String joinDaily(Map<String, Integer> map) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, Integer> e : map.entrySet()) {
            if (sb.length() > 0) sb.append(';');
            sb.append(e.getKey()).append(':').append(e.getValue());
        }
        return sb.toString();
    }

    /** 纯函数：从某一天往前数连续有记录的天数；当天为 0 时从昨天起算。 */
    public static int streakFrom(Map<String, Integer> daily, int year, int month, int day) {
        int n = 0;
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.set(year, month - 1, day);
        boolean first = true;
        for (int i = 0; i < 400; i++) {
            java.util.Calendar d = (java.util.Calendar) c.clone();
            d.add(java.util.Calendar.DAY_OF_YEAR, -i);
            String key = String.format("%04d%02d%02d", d.get(java.util.Calendar.YEAR),
                    d.get(java.util.Calendar.MONTH) + 1, d.get(java.util.Calendar.DAY_OF_MONTH));
            Integer v = daily.get(key);
            if (v != null && v > 0) {
                n++;
                first = false;
            } else if (first) {
                first = false;
            } else {
                break;
            }
        }
        return n;
    }

    public static int dailyCount(SharedPreferences prefs, String key) {
        Integer v = dailyMap(prefs).get(key);
        return v == null ? 0 : v.intValue();
    }

    /** 连续天数：从今天（或昨天）往前数，遇到 0 就停。 */
    public static int streak(SharedPreferences prefs) {
        return streak(dailyMap(prefs));
    }

    /** 同上，但复用调用方已经解析好的 Map（回顾弹窗一次解析，7 天 + 连续天数共用）。 */
    public static int streak(Map<String, Integer> daily) {
        int n = 0;
        java.util.Calendar c = java.util.Calendar.getInstance();
        boolean first = true;
        for (int i = 0; i < 400; i++) {
            java.util.Calendar d = (java.util.Calendar) c.clone();
            d.add(java.util.Calendar.DAY_OF_YEAR, -i);
            Integer v = daily.get(dayKey(d));
            if (v != null && v.intValue() > 0) {
                n++;
                first = false;
            } else if (first) {
                first = false;
                continue;
            } else {
                break;
            }
        }
        return n;
    }

    public static String[] loadComfort(Context c) {
        try {
            InputStream in = c.getAssets().open("comfort.txt");
            BufferedReader br = new BufferedReader(new InputStreamReader(in, "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) sb.append(line).append((char) 10);
            br.close();
            return sb.toString().split("@@@");
        } catch (Throwable t) {
            return new String[]{"歇一会儿吧。"};
        }
    }
}
