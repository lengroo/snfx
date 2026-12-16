import android.content.SharedPreferences;

import com.lengroo.snfx.Backup;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * 备份往返测试：用内存版 SharedPreferences + 真 org.json 跑。
 * 编译运行需要 org.json jar（Android 自带，桌面测试单独下）：
 *   javac -cp android.jar:json.jar:... BackupTest.java
 *   java  -cp json.jar:... BackupTest   (json.jar 排在 android.jar 前)
 */
public class BackupTest {

    private static int pass = 0;
    private static int fail = 0;

    private static void check(String name, boolean ok) {
        if (ok) {
            pass++;
            System.out.println("  ok   " + name);
        } else {
            fail++;
            System.out.println("  FAIL " + name);
        }
    }

    /** 最小内存 SharedPreferences，只实现 Backup 用到的部分。 */
    static class FakePrefs implements SharedPreferences {
        final Map<String, Object> map = new HashMap<String, Object>();

        public Map<String, ?> getAll() { return map; }
        public String getString(String k, String def) {
            Object v = map.get(k); return v == null ? def : (String) v;
        }
        public Set<String> getStringSet(String k, Set<String> def) { return def; }
        public int getInt(String k, int def) {
            Object v = map.get(k); return v == null ? def : ((Integer) v).intValue();
        }
        public long getLong(String k, long def) {
            Object v = map.get(k); return v == null ? def : ((Long) v).longValue();
        }
        public float getFloat(String k, float def) {
            Object v = map.get(k); return v == null ? def : ((Float) v).floatValue();
        }
        public boolean getBoolean(String k, boolean def) {
            Object v = map.get(k); return v == null ? def : ((Boolean) v).booleanValue();
        }
        public boolean contains(String k) { return map.containsKey(k); }
        public void registerOnSharedPreferenceChangeListener(
                OnSharedPreferenceChangeListener l) { }
        public void unregisterOnSharedPreferenceChangeListener(
                OnSharedPreferenceChangeListener l) { }

        public Editor edit() {
            return new Editor() {
                public Editor putString(String k, String v) { map.put(k, v); return this; }
                public Editor putStringSet(String k, Set<String> v) { map.put(k, v); return this; }
                public Editor putInt(String k, int v) { map.put(k, v); return this; }
                public Editor putLong(String k, long v) { map.put(k, v); return this; }
                public Editor putFloat(String k, float v) { map.put(k, v); return this; }
                public Editor putBoolean(String k, boolean v) { map.put(k, v); return this; }
                public Editor remove(String k) { map.remove(k); return this; }
                public Editor clear() { map.clear(); return this; }
                public boolean commit() { return true; }
                public void apply() { }
            };
        }
    }

    private static Set<Integer> setOf(int... vs) {
        Set<Integer> s = new HashSet<Integer>();
        for (int v : vs) s.add(v);
        return s;
    }

    public static void main(String[] args) {
        System.out.println("Backup 往返测试");

        FakePrefs src = new FakePrefs();
        src.map.put("mode", 1);
        src.map.put("count_own", 42);
        src.map.put("count_hot", 7);
        src.map.put("random_mode", true);
        src.map.put("theme_mode", 2);
        src.map.put("speak_rate", 120);
        src.map.put("share_template", 3);
        src.map.put("reminder_on", true);
        src.map.put("reminder_hour", 21);
        src.map.put("reminder_min", 30);
        src.map.put("capsule_text", "给未来的自己");
        src.map.put("capsule_date", "20270101");
        src.map.put("capsule_sent", false);
        String[][] custom = {
                {"我导入的原创一", "原创二"}, {"own one", ""},
                {"热门导入一"}, {"hot one"}};
        String json = Backup.toJson(src, setOf(0, 5), setOf(2), setOf(5), setOf(),
                custom);
        check("导出非空", json.length() > 0);

        FakePrefs dst = new FakePrefs();
        Set<Integer> seenOwn = new HashSet<Integer>(), seenHot = new HashSet<Integer>();
        Set<Integer> favOwn = new HashSet<Integer>(), favHot = new HashSet<Integer>();
        String[][] customOut = new String[4][];
        boolean ok = Backup.apply(json, dst, dst.edit(), seenOwn, seenHot, favOwn, favHot,
                customOut);
        check("恢复成功", ok);
        check("模式/次数恢复", dst.getInt("mode", -1) == 1
                && dst.getInt("count_own", -1) == 42 && dst.getInt("count_hot", -1) == 7);
        check("已看/收藏恢复", seenOwn.equals(setOf(0, 5)) && favOwn.equals(setOf(5))
                && seenHot.equals(setOf(2)) && favHot.isEmpty());
        check("随机/主题/语速/模板恢复", dst.getBoolean("random_mode", false)
                && dst.getInt("theme_mode", -1) == 2 && dst.getInt("speak_rate", -1) == 120
                && dst.getInt("share_template", -1) == 3);
        check("提醒恢复", dst.getBoolean("reminder_on", false)
                && dst.getInt("reminder_hour", -1) == 21
                && dst.getInt("reminder_min", -1) == 30);
        check("胶囊恢复", "给未来的自己".equals(dst.getString("capsule_text", ""))
                && "20270101".equals(dst.getString("capsule_date", "")));
        check("导入文案恢复", customOut[0] != null && customOut[0].length == 2
                && "我导入的原创一".equals(customOut[0][0])
                && customOut[2] != null && "热门导入一".equals(customOut[2][0])
                && customOut[3] != null && "hot one".equals(customOut[3][0]));

        // 旧备份（无新字段）恢复：缺失字段保持当前值，导入文案不动
        String oldJson = "{\"v\":1,\"app\":\"meiriyibian\",\"mode\":0,\"countOwn\":3,"
                + "\"countHot\":1,\"seenOwn\":[1,-2,4],\"seenHot\":[],"
                + "\"favOwn\":[],\"favHot\":[2]}";
        FakePrefs dst2 = new FakePrefs();
        dst2.map.put("theme_mode", 1);
        dst2.map.put("reminder_on", true);
        dst2.map.put("capsule_text", "现有的胶囊");
        String[][] customOut2 = new String[4][];
        boolean ok2 = Backup.apply(oldJson, dst2, dst2.edit(),
                seenOwn, seenHot, favOwn, favHot, customOut2);
        check("旧备份可恢复", ok2);
        check("旧备份缺失字段保持当前值", dst2.getInt("theme_mode", -1) == 1
                && dst2.getBoolean("reminder_on", false)
                && "现有的胶囊".equals(dst2.getString("capsule_text", "")));
        check("旧备份导入文案不动", customOut2[0] == null && customOut2[2] == null);
        check("旧备份负下标被清洗", seenOwn.equals(setOf(1, 4)));

        check("非备份文件拒绝", !Backup.apply("{\"v\":9}", dst2, dst2.edit(),
                seenOwn, seenHot, favOwn, favHot, new String[4][]));

        System.out.println("通过 " + pass + " / 失败 " + fail);
        if (fail > 0) System.exit(1);
    }
}
