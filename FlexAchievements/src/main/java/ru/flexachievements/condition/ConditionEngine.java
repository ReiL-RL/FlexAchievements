/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  ru.flexachievements.condition.ConditionEngine
 */
package ru.flexachievements.condition;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/*
 * Exception performing whole class analysis ignored.
 */
public final class ConditionEngine {
    private ConditionEngine() {
    }

    public static boolean matches(Map<String, String> map, Map<String, Object> map2) {
        if (map == null || map.isEmpty()) {
            return true;
        }
        LinkedHashMap<String, Map> linkedHashMap = new LinkedHashMap<String, Map>();
        LinkedHashMap<String, Map> linkedHashMap2 = new LinkedHashMap<String, Map>();
        for (Map.Entry<String, String> object : map.entrySet()) {
            int n;
            Object object2;
            Object object3 = object.getKey();
            if (((String)object3).startsWith("or.")) {
                object2 = ((String)object3).substring(3);
                n = ((String)object2).indexOf(46);
                if (n <= 0) continue;
                linkedHashMap.computeIfAbsent(((String)object2).substring(0, n), string -> new LinkedHashMap()).put(((String)object2).substring(n + 1), object.getValue());
                continue;
            }
            if (((String)object3).startsWith("any.")) {
                object2 = ((String)object3).substring(4);
                n = ((String)object2).indexOf(46);
                if (n <= 0) continue;
                linkedHashMap.computeIfAbsent(((String)object2).substring(0, n), string -> new LinkedHashMap()).put(((String)object2).substring(n + 1), object.getValue());
                continue;
            }
            if (((String)object3).startsWith("and.")) {
                object2 = ((String)object3).substring(4);
                n = ((String)object2).indexOf(46);
                if (n <= 0) continue;
                linkedHashMap2.computeIfAbsent(((String)object2).substring(0, n), string -> new LinkedHashMap()).put(((String)object2).substring(n + 1), object.getValue());
                continue;
            }
            object2 = map2.get(object3);
            if (ConditionEngine.test((Object)object2, (String)object.getValue())) continue;
            return false;
        }
        for (Map map3 : linkedHashMap2.values()) {
            if (ConditionEngine.matchesFlat((Map)map3, map2)) continue;
            return false;
        }
        if (!linkedHashMap.isEmpty()) {
            boolean bl = false;
            for (Object object3 : linkedHashMap.values()) {
                if (!ConditionEngine.matchesFlat((Map)object3, map2)) continue;
                bl = true;
                break;
            }
            if (!bl) {
                return false;
            }
        }
        return true;
    }

    private static boolean matchesFlat(Map<String, String> map, Map<String, Object> map2) {
        for (Map.Entry<String, String> entry : map.entrySet()) {
            if (ConditionEngine.test((Object)map2.get(entry.getKey()), (String)entry.getValue())) continue;
            return false;
        }
        return true;
    }

    private static boolean test(Object object, String string) {
        if (string == null) {
            return true;
        }
        if (object == null) {
            return false;
        }
        String string2 = string.trim();
        if (string2.startsWith(">=") || string2.startsWith("<=") || string2.startsWith(">") || string2.startsWith("<") || string2.startsWith("==") || string2.startsWith("!=")) {
            String string3 = string2.startsWith(">=") || string2.startsWith("<=") || string2.startsWith("==") || string2.startsWith("!=") ? string2.substring(0, 2) : string2.substring(0, 1);
            String string4 = string2.substring(string3.length()).trim();
            Double d = ConditionEngine.asDouble((Object)object);
            Double d2 = ConditionEngine.parseDouble((String)string4);
            if (d != null && d2 != null) {
                if (">=".equals(string3)) return d >= d2;
                if ("<=".equals(string3)) return d <= d2;
                if (">".equals(string3)) return d > d2;
                if ("<".equals(string3)) return d < d2;
                if ("==".equals(string3)) return Objects.equals(d, d2);
                if ("!=".equals(string3)) return !Objects.equals(d, d2);
                return false;
            }
            int n = String.valueOf(object).compareToIgnoreCase(string4);
            if ("==".equals(string3)) return String.valueOf(object).equalsIgnoreCase(string4);
            if ("!=".equals(string3)) return !String.valueOf(object).equalsIgnoreCase(string4);
            return n == 0;
        }
        if (string2.startsWith("between:")) {
            return ConditionEngine.between((Object)object, (String)string2.substring(8));
        }
        if (string2.startsWith("contains:")) {
            return String.valueOf(object).toLowerCase(Locale.ROOT).contains(string2.substring(9).toLowerCase(Locale.ROOT));
        }
        if (string2.startsWith("regex:")) {
            return String.valueOf(object).matches(string2.substring(6));
        }
        return String.valueOf(object).equalsIgnoreCase(string2);
    }

    private static boolean between(Object object, String string) {
        String[] stringArray = string.split("-", 2);
        if (stringArray.length != 2) {
            return false;
        }
        String string2 = String.valueOf(object);
        if (string2.matches("\\d{2}:\\d{2}") && stringArray[0].matches("\\d{2}:\\d{2}") && stringArray[1].matches("\\d{2}:\\d{2}")) {
            int n;
            int n2 = ConditionEngine.minutes((String)string2);
            int n3 = ConditionEngine.minutes((String)stringArray[0]);
            return n3 <= (n = ConditionEngine.minutes((String)stringArray[1])) ? n2 >= n3 && n2 <= n : n2 >= n3 || n2 <= n;
        }
        Double d = ConditionEngine.asDouble((Object)object);
        Double d2 = ConditionEngine.parseDouble((String)stringArray[0].trim());
        Double d3 = ConditionEngine.parseDouble((String)stringArray[1].trim());
        return d != null && d2 != null && d3 != null && d >= d2 && d <= d3;
    }

    private static int minutes(String string) {
        return Integer.parseInt(string.substring(0, 2)) * 60 + Integer.parseInt(string.substring(3, 5));
    }

    private static Double asDouble(Object object) {
        if (object instanceof Number) {
            Number number = (Number)object;
            return number.doubleValue();
        }
        return ConditionEngine.parseDouble((String)String.valueOf(object));
    }

    private static Double parseDouble(String string) {
        try {
            return Double.parseDouble(string);
        }
        catch (Exception exception) {
            return null;
        }
    }
}
