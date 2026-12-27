package me.qian2.fishing;

import org.bukkit.World;
import org.bukkit.block.Biome;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.regex.Pattern;

/** 一種特殊魚，來自 fish 資料夾。不碰世界，方便獨立測試。places 是住的地方，空的代表到處都有。 */
record Fish(String id, String name, String lore, String hint, String item, String model, String icon, Rarity rarity, double min, double max,
            List<Place> places, List<Pattern> where, String world, String time, String weather, String moon, boolean glint, String eat) {

    enum Rarity {
        COMMON("common"), UNCOMMON("uncommon"), RARE("rare"), LEGENDARY("epic"), MYTHIC("epic");

        /** 原版的稀有度顏色。 */
        final String vanilla;

        Rarity(String vanilla) { this.vanilla = vanilla; }

        String key() { return name().toLowerCase(Locale.ROOT); }
    }

    /** advanced.yml 的 places：一種地形，也是圖鑑的一章。 */
    record Place(String id, String name, String world, List<Pattern> biomes, boolean ice, boolean high) {
        static Place parse(String id, ConfigurationSection s) {
            return new Place(id, s.getString("name", id), s.getString("world", "overworld"), s.getStringList("biomes").stream().map(Pattern::compile).toList(), s.getBoolean("ice-hole", false), s.getBoolean("high-up", false));
        }

        boolean has(Spot at) {
            return (!ice || at.ice) && (!high || at.high) && (world.equals("any") || world.equals(at.world)) && (biomes.isEmpty() || biomes.stream().anyMatch(p -> p.matcher(at.biome).matches()));
        }
    }

    /** 某個釣點現在的狀況。ice 是在冰洞裡釣，high 是在高空。 */
    record Spot(String biome, String world, boolean day, String weather, int moon, boolean ice, boolean high) {
        Spot(String biome, String world, boolean day, String weather) { this(biome, world, day, weather, 2, false, false); }

        static Spot of(World w, Biome b, boolean ice, boolean high) {
            return new Spot(b.getKey().getKey(), switch (w.getEnvironment()) {
                case NETHER -> "nether";
                case THE_END -> "end";
                default -> "overworld";
            }, w.getTime() < 12500 || w.getTime() > 23500, w.isThundering() && w.hasStorm() ? "thunder" : w.hasStorm() ? "rain" : "clear", (int) (w.getFullTime() / 24000 % 8), ice, high);
        }
    }

    /** 這個釣點，但是假裝成別的時間或天氣。沒寫就回傳 null。 */
    static Spot pretend(Spot at, String time, String weather) {
        if (time.isEmpty() && weather.isEmpty()) return null;
        return new Spot(at.biome, at.world, time.isEmpty() ? at.day : time.equals("day"), weather.isEmpty() ? at.weather : weather, at.moon, at.ice, at.high);
    }

    static Fish parse(String id, ConfigurationSection s, Map<String, Place> known) {
        List<Double> cm = s.getDoubleList("length");
        if (cm.size() != 2 || cm.get(0) <= 0 || cm.get(1) <= cm.get(0)) throw new IllegalArgumentException("length 要寫成 [最小, 最大]｜length must be [min, max]");
        List<Place> places = new ArrayList<>();
        for (String p : s.isList("place") ? s.getStringList("place") : s.contains("place") ? List.of(s.getString("place")) : List.<String>of()) {
            if (!known.containsKey(p)) throw new IllegalArgumentException("沒有這個地點｜unknown place: " + p);
            places.add(known.get(p));
        }
        return new Fish(id, s.getString("name", id), s.getString("lore", ""), s.getString("hint", ""), s.getString("item", "cod"), s.getString("model"), icon(s.getString("icon", "")),
                Rarity.valueOf(s.getString("rarity", "common").toUpperCase(Locale.ROOT)), cm.get(0), cm.get(1), List.copyOf(places),
                s.getStringList("where").stream().map(Pattern::compile).toList(), s.getString("world", places.isEmpty() ? "overworld" : "any"),
                s.getString("time", "any"), s.getString("weather", "any"), s.getString("moon", "any"), s.getBoolean("glint", false), eat(s.getString("eat", "")));
    }

    /** 吃了有什麼效果，寫成「night_vision 30」。最多兩分鐘。 */
    private static String eat(String s) {
        if (!s.isEmpty() && !s.matches("[a-z_]+ ([1-9]\\d?|1[01]\\d|120)")) throw new IllegalArgumentException("eat 要寫成「效果 秒數」，最多 120 秒｜eat must be an effect and seconds, up to 120");
        return s;
    }

    /** 圖鑑的圖示，寫成 item/名字 或 block/名字。 */
    private static String icon(String s) {
        if (!s.isEmpty() && !s.matches("(item|block)/[a-z0-9_/]+")) throw new IllegalArgumentException("icon 要寫成 item/名字 或 block/名字｜icon must be item/name or block/name");
        return s;
    }

    boolean lives(Spot at) {
        if (!world.equals("any") && !world.equals(at.world)) return false;
        if (!places.isEmpty() && places.stream().noneMatch(p -> p.has(at))) return false;
        if (!where.isEmpty() && where.stream().noneMatch(p -> p.matcher(at.biome).matches())) return false;
        if (time.equals("day") && !at.day || time.equals("night") && at.day) return false;
        // 月相：0 是滿月，4 是新月
        if (moon.equals("full") && at.moon != 0 || moon.equals("new") && at.moon != 4) return false;
        // 雷雨也算下雨
        return switch (weather) {
            case "rain" -> !at.weather.equals("clear");
            case "thunder", "clear" -> weather.equals(at.weather);
            default -> true;
        };
    }

    /** 不是到處都有的魚。在當地比較容易釣到。 */
    boolean local() { return !where.isEmpty() || places.stream().anyMatch(p -> p.ice || p.high || !p.biomes.isEmpty()); }

    /** 大多偏小，偶爾很大。luck 是魚餌的加成，1 為平常。 */
    double grow(Random rng, double luck) {
        double r = Math.pow(rng.nextDouble(), 2.2 / Math.max(0.1, luck));
        return Math.round((min + (max - min) * r) * 10) / 10.0;
    }

    /** 0 是最小，1 是這個魚種的極限。 */
    double grade(double cm) { return (cm - min) / (max - min); }
}
