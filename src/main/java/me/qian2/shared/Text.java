package me.qian2.shared;

import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;

import java.util.Locale;

/** 設定檔裡的文字寫成「中文 | English」，照 config.yml 的 language 挑一邊。沒有 | 就兩種語言都用同一句。 */
public final class Text {
    private static boolean english;
    private static ConfigurationSection messages;

    private Text() {}

    public static void load(String language, ConfigurationSection said) {
        english = language != null && language.toLowerCase(Locale.ROOT).startsWith("en");
        messages = said;
    }

    public static boolean english() { return english; }

    public static String pick(String s) {
        if (s == null) return "";
        int i = s.indexOf('|');
        if (i < 0) return s.trim();
        return (english ? s.substring(i + 1) : s.substring(0, i)).trim();
    }

    /** advanced.yml 的 messages。使用者把 %s 改壞了也不能出錯。 */
    public static String say(String key, Object... args) {
        String t = pick(messages == null ? key : messages.getString(key, key));
        try {
            return String.format(Locale.ROOT, t, args);
        } catch (java.util.IllegalFormatException e) {
            return t;
        }
    }

    public static void send(CommandSender to, String key, Object... args) {
        String t = say(key, args);
        if (!t.isEmpty()) to.sendMessage("§7" + t);
    }

    /** 冒號和頓號也跟著語言。 */
    public static String colon() { return english ? ": " : "："; }

    public static String comma() { return english ? ", " : "、"; }

    /** 標點。設定檔讀進來會去掉頭尾空白，英文的逗號後面要補回來。 */
    public static String mark(String key) {
        String s = say(key);
        return s.endsWith(",") ? s + " " : s;
    }

    /** 物品文字用的組件語法。 */
    public static String component(String text, String color) {
        return "{text:\"" + text.replace("\\", "\\\\").replace("\"", "\\\"") + "\",italic:false" + (color == null ? "" : ",color:\"" + color + "\"") + "}";
    }
}
