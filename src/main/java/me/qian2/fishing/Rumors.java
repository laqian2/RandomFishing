package me.qian2.fishing;

import me.qian2.shared.Hush;
import me.qian2.shared.Text;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * 傳聞：每隔幾個遊戲日，換一個地方魚況特別好。
 * 用世界種子和日期算出來，不用存檔也不用排程，重開之後還是同一個地方。
 */
final class Rumors {
    private final FishingPlugin plugin;
    /** 每個人聽過、去過哪一期的，同一期只說一次。 */
    private final Map<UUID, Long> heard = new HashMap<>(), been = new HashMap<>();
    private long known = -1;
    private Fish.Place place;

    Rumors(FishingPlugin plugin) { this.plugin = plugin; }

    double number(String key, double normal) { return Math.max(0, plugin.settings().getDouble("hotspot." + key, normal)); }

    private long turn() { return Bukkit.getWorlds().get(0).getFullTime() / 24000 / Math.max(1, (long) number("days", 3)); }

    /** 這一期是哪裡，關掉就是 null。 */
    Fish.Place now() {
        if (!plugin.settings().getBoolean("rumors", true)) return null;
        long turn = turn();
        if (turn != known) {
            known = turn;
            place = pick(turn);
        }
        return place;
    }

    /** 每個地方輪過一遍才會重複，兩輪接起來的地方也不會連續兩次。 */
    private Fish.Place pick(long turn) {
        List<Fish.Place> all = new ArrayList<>();
        for (String k : plugin.settings().getStringList("hotspot.places")) if (plugin.places.containsKey(k)) all.add(plugin.places.get(k));
        if (all.isEmpty()) return null;
        int n = all.size();
        long round = Math.floorDiv(turn, n);
        List<Fish.Place> order = shuffled(all, round), last = shuffled(all, round - 1);
        if (n > 2 && order.get(0).id().equals(last.get(n - 1).id())) Collections.swap(order, 0, 1);
        return order.get((int) Math.floorMod(turn, n));
    }

    private static List<Fish.Place> shuffled(List<Fish.Place> all, long round) {
        List<Fish.Place> l = new ArrayList<>(all);
        World w = Bukkit.getWorlds().get(0);
        Collections.shuffle(l, new Random(w.getSeed() * 31 + round * 0x9E3779B97F4A7C15L));
        return l;
    }

    boolean here(Fish.Spot at) {
        Fish.Place p = now();
        return p != null && p.has(at);
    }

    /** 一句傳聞。 */
    String say(Random rng) {
        Fish.Place p = now();
        List<String> all = plugin.settings().getStringList("hotspot.says");
        if (p == null || all.isEmpty()) return null;
        return Text.pick(all.get(rng.nextInt(all.size()))).replace("%s", Text.pick(p.name()));
    }

    /** 跟魚販或漁夫打交道時聽到，每期一次。 */
    void hear(Player p) {
        if (now() == null || heard.getOrDefault(p.getUniqueId(), -1L) == known) return;
        String s = say(plugin.rng);
        if (s == null) return;
        heard.put(p.getUniqueId(), known);
        p.sendMessage("§7" + s);
        Hush.spoke(plugin, p.getLocation());
    }

    /** 在對的地方拋竿，告訴他來對了，每期一次。 */
    void arrive(Player p) {
        if (been.getOrDefault(p.getUniqueId(), -1L) == known) return;
        been.put(p.getUniqueId(), known);
        heard.put(p.getUniqueId(), known);
        Text.send(p, "hotspot-here", Text.pick(place.name()));
    }

    /** /fishing rumor。沒聽過的要自己去問，管理員直接看得到。 */
    void tell(Player p) {
        Fish.Place at = now();
        if (at == null) Text.send(p, "hotspot-off");
        else if (heard.getOrDefault(p.getUniqueId(), -1L) != known && !p.hasPermission("fishing.admin")) Text.send(p, "hotspot-ask");
        else {
            long days = Math.max(1, (long) number("days", 3)), left = days - Bukkit.getWorlds().get(0).getFullTime() / 24000 % days;
            Text.send(p, "hotspot-now", Text.pick(at.name()), left);
        }
    }

    /** 設定重讀過，下次重新算。 */
    void reset() { known = -1; }
}
