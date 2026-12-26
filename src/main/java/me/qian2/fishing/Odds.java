package me.qian2.fishing;

import me.qian2.shared.Text;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 機率。每一竿：特殊魚、威脅、驚喜、離譜各幾 %，剩下的是原版漁獲。
 * 特殊魚裡：指定了 % 的稀有度照 %，沒指定（auto）的照 advanced.yml 的比例分剩下的。
 */
final class Odds {
    static final List<String> CASTS = List.of("fish", "threat", "surprise", "absurd");
    private static final String AUTO = "auto", DEFAULT = "default";

    private final FishingPlugin plugin;
    private final Map<String, Double> casts = new LinkedHashMap<>(), usual = new LinkedHashMap<>();
    /** 照稀有度順序，沒指定的是 -1。 */
    private final double[] fixed = new double[Fish.Rarity.values().length], shares = new double[fixed.length];

    Odds(FishingPlugin plugin) { this.plugin = plugin; }

    // ==================== 讀設定 ====================

    /** 寫錯的那一項用預設值，後台會說是哪一項。 */
    void load(YamlConfiguration builtIn) {
        YamlConfiguration s = plugin.settings();
        double sum = 0;
        for (String k : CASTS) {
            double normal = builtIn.getDouble("chance." + k), now = percent(s.get("chance." + k));
            if (now < 0) {
                bad("chance." + k, s.get("chance." + k), show(normal) + "%");
                now = normal;
            }
            usual.put(k, normal);
            casts.put(k, now);
            sum += now;
        }
        if (sum > 100) plugin.getLogger().warning("config.yml > chance 加起來超過 100%，特殊魚會變少｜adds up to more than 100%, so there will be fewer special fish");
        sum = 0;
        for (Fish.Rarity r : Fish.Rarity.values()) {
            int i = r.ordinal();
            shares[i] = Math.max(0, s.getDouble("rarity." + r.key(), 1));
            Object x = s.get("rarity-percent." + r.key());
            boolean auto = x == null || String.valueOf(x).trim().equalsIgnoreCase(AUTO);
            fixed[i] = auto ? -1 : percent(x);
            if (!auto && fixed[i] < 0) bad("rarity-percent." + r.key(), x, AUTO);
            sum += Math.max(0, fixed[i]);
        }
        if (sum > 100) plugin.getLogger().warning("config.yml > rarity-percent 加起來超過 100%，會照比例縮小｜adds up to more than 100%, so it is scaled down");
    }

    private void bad(String where, Object x, String instead) {
        plugin.getLogger().warning("config.yml > " + where + " 要寫 0 到 100 的數字，先用 " + instead + "｜must be a number from 0 to 100, using " + instead + ": " + x);
    }

    /** 25、2.5、"25%" 都可以，看不懂就是 -1。 */
    private static double percent(Object x) {
        String t = String.valueOf(x).trim();
        if (!t.matches("\\d{1,3}(\\.\\d{1,9})?\\s*%?")) return -1;
        double d = Double.parseDouble(t.replace("%", "").trim());
        return d <= 100 ? d : -1;
    }

    // ==================== 查機率 ====================

    /** 一竿有幾 % 是這種東西。 */
    double cast(String key) { return casts.get(key); }

    double vanilla() { return Math.max(0, 100 - casts.values().stream().mapToDouble(Double::doubleValue).sum()); }

    /** 這裡有這些稀有度的魚，各佔幾 %。沒有的稀有度是 0，它的份讓給沒指定 % 的。 */
    double[] split(boolean[] here) { return split(here, fixed); }

    private double[] split(boolean[] here, double[] fixed) {
        double set = 0, share = 0;
        for (int i = 0; i < here.length; i++) {
            if (!here[i]) continue;
            if (fixed[i] >= 0) set += fixed[i];
            else share += shares[i];
        }
        double[] w = new double[here.length];
        for (int i = 0; i < w.length; i++) {
            if (!here[i]) continue;
            // 全部都指定時，加起來不是 100 就照比例
            if (fixed[i] >= 0) w[i] = set > 0 && (set > 100 || share <= 0) ? fixed[i] * 100 / set : fixed[i];
            else w[i] = share <= 0 ? 0 : shares[i] / share * Math.max(0, 100 - set);
        }
        return w;
    }

    private static boolean[] every() {
        boolean[] b = new boolean[Fish.Rarity.values().length];
        java.util.Arrays.fill(b, true);
        return b;
    }

    double rarity(Fish.Rarity r) { return split(every())[r.ordinal()]; }

    /** 沒指定任何 % 時的樣子。 */
    double usual(Fish.Rarity r) {
        double[] none = new double[fixed.length];
        java.util.Arrays.fill(none, -1);
        return split(every(), none)[r.ordinal()];
    }

    double usual(String cast) { return usual.get(cast); }

    // ==================== 指令 ====================

    static List<String> names() {
        List<String> l = new ArrayList<>(CASTS);
        for (Fish.Rarity r : Fish.Rarity.values()) l.add(r.key());
        return l;
    }

    /** /fishing chance [名稱 數字|default]，沒寫就列出現在的。 */
    void command(CommandSender to, String[] args) {
        String name = args.length > 1 ? args[1].toLowerCase(Locale.ROOT) : "", value = args.length > 2 ? args[2].toLowerCase(Locale.ROOT) : "";
        if (name.equals(DEFAULT)) {
            Map<String, Object> all = new LinkedHashMap<>();
            for (String k : CASTS) all.put("chance." + k, tidy(usual.get(k)));
            for (Fish.Rarity r : Fish.Rarity.values()) all.put("rarity-percent." + r.key(), AUTO);
            if (write(to, all)) new Guide(plugin).odds(to);
            return;
        }
        if (!names().contains(name) || value.isEmpty()) {
            new Guide(plugin).odds(to);
            return;
        }
        boolean cast = CASTS.contains(name), normal = value.equals(DEFAULT) || value.equals(AUTO);
        double x = normal ? cast ? usual.get(name) : 0 : percent(value);
        if (x < 0) {
            Text.send(to, "chance-bad");
            return;
        }
        double others = 0;
        if (cast) for (String k : CASTS) others += k.equals(name) ? 0 : casts.get(k);
        else for (Fish.Rarity r : Fish.Rarity.values()) others += r.key().equals(name) ? 0 : Math.max(0, fixed[r.ordinal()]);
        if (others + x > 100.000001) {
            Text.send(to, "chance-over", show(Math.max(0, 100 - others)));
            return;
        }
        if (write(to, Map.of((cast ? "chance." : "rarity-percent.") + name, normal && !cast ? AUTO : tidy(x)))) new Guide(plugin).odds(to);
    }

    /** 寫回 config.yml，其他設定和註解不動，馬上生效。檔案本來就壞了就不碰。 */
    private boolean write(CommandSender to, Map<String, Object> changes) {
        File f = new File(plugin.getDataFolder(), "config.yml");
        try {
            YamlConfiguration y = new YamlConfiguration();
            y.options().width(10000);
            y.load(f);
            changes.forEach(y::set);
            y.save(f);
        } catch (IOException | InvalidConfigurationException e) {
            plugin.getLogger().warning("config.yml 寫不進去｜Could not write config.yml: " + e.getMessage());
            Text.send(to, "chance-broken");
            return false;
        }
        changes.forEach(plugin.settings()::set);
        plugin.reodds();
        return true;
    }

    /** 整數就不要寫成 25.0。 */
    private static Object tidy(double d) {
        if (d == Math.rint(d)) return (int) d;
        return d;
    }

    static String show(double d) { return new DecimalFormat("0.##", DecimalFormatSymbols.getInstance(Locale.ROOT)).format(d); }

    /** 平均幾竿一次。 */
    static String every(double percent) {
        double n = 100 / percent;
        return n < 10 ? new DecimalFormat("0.#", DecimalFormatSymbols.getInstance(Locale.ROOT)).format(n) : String.valueOf(Math.round(n));
    }
}
