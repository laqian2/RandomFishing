package me.danny.fishing;

import org.bukkit.World;
import org.bukkit.block.Biome;
import org.bukkit.configuration.ConfigurationSection;

import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.regex.Pattern;

/** 一種特殊魚，來自 fish.yml。不碰世界，方便獨立測試。 */
record Fish(String id, String name, String lore, String hint, String item, String model, Rarity rarity, double min, double max,
            List<Pattern> where, String world, String time, String weather, boolean glint) {

    enum Rarity {
        COMMON("common"), UNCOMMON("uncommon"), RARE("rare"), LEGENDARY("epic");

        /** 原版的稀有度顏色。 */
        final String vanilla;

        Rarity(String vanilla) { this.vanilla = vanilla; }

        String key() { return name().toLowerCase(Locale.ROOT); }
    }

    /** 某個釣點現在的狀況。 */
    record Spot(String biome, String world, boolean day, String weather) {
        static Spot of(World w, Biome b) {
            return new Spot(b.getKey().getKey(), switch (w.getEnvironment()) {
                case NETHER -> "nether";
                case THE_END -> "end";
                default -> "overworld";
            }, w.getTime() < 12500 || w.getTime() > 23500, w.isThundering() && w.hasStorm() ? "thunder" : w.hasStorm() ? "rain" : "clear");
        }
    }

    static Fish parse(String id, ConfigurationSection s) {
        List<Double> cm = s.getDoubleList("length");
        if (cm.size() != 2 || cm.get(0) <= 0 || cm.get(1) <= cm.get(0)) throw new IllegalArgumentException("length 要寫成 [最小, 最大]｜length must be [min, max]");
        return new Fish(id, s.getString("name", id), s.getString("lore", ""), s.getString("hint", ""), s.getString("item", "cod"), s.getString("model"),
                Rarity.valueOf(s.getString("rarity", "common").toUpperCase(Locale.ROOT)), cm.get(0), cm.get(1),
                s.getStringList("where").stream().map(Pattern::compile).toList(), s.getString("world", "overworld"),
                s.getString("time", "any"), s.getString("weather", "any"), s.getBoolean("glint", false));
    }

    boolean lives(Spot at) {
        if (!world.equals("any") && !world.equals(at.world)) return false;
        if (!where.isEmpty() && where.stream().noneMatch(p -> p.matcher(at.biome).matches())) return false;
        if (time.equals("day") && !at.day || time.equals("night") && at.day) return false;
        // 雷雨也算下雨
        return switch (weather) {
            case "rain" -> !at.weather.equals("clear");
            case "thunder", "clear" -> weather.equals(at.weather);
            default -> true;
        };
    }

    /** 大多偏小，偶爾很大。luck 是魚餌的加成，1 為平常。 */
    double grow(Random rng, double luck) {
        double r = Math.pow(rng.nextDouble(), 2.2 / Math.max(0.1, luck));
        return Math.round((min + (max - min) * r) * 10) / 10.0;
    }

    /** 0 是最小，1 是這個魚種的極限。 */
    double grade(double cm) { return (cm - min) / (max - min); }
}
