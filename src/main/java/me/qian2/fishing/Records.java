package me.qian2.fishing;

import me.qian2.shared.Text;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** 圖鑑和最大紀錄，存在 data.yml。 */
final class Records {
    private final FishingPlugin plugin;
    private final java.util.Random rng;
    private final YamlConfiguration data;

    Records(FishingPlugin plugin, java.util.Random rng, YamlConfiguration data) {
        this.plugin = plugin;
        this.rng = rng;
        this.data = data;
    }

    void caught(Player p, Fish f, double cm, boolean big) {
        String mine = "book." + p.getUniqueId() + "." + f.id();
        boolean fresh = !data.contains(mine);
        if (fresh) Text.send(p, "new-fish", Text.pick(f.name()));
        data.set(mine, Math.max(cm, data.getDouble(mine, 0)));
        String best = "best." + f.id();
        double before = data.getDouble(best + ".cm", 0);
        boolean tell = plugin.settings().getBoolean("announce", true), told = false;
        if (cm > before) {
            data.set(best + ".cm", cm);
            data.set(best + ".who", p.getName());
            // 小魚破紀錄不用吵大家
            if (big && before > 0 && tell && f.rarity() != Fish.Rarity.MYTHIC) {
                told = true;
                for (Player o : Bukkit.getOnlinePlayers()) Text.send(o, "record", p.getName(), Text.pick(f.name()), cm);
            }
        }
        // 傳說魚每次都公告；已經用破紀錄講過就不重複
        if (tell && f.rarity() == Fish.Rarity.MYTHIC) {
            for (Player o : Bukkit.getOnlinePlayers()) Text.send(o, "mythic-caught", p.getName(), Text.pick(f.name()), cm);
        } else if (tell && !told && f.rarity() == Fish.Rarity.LEGENDARY) {
            for (Player o : Bukkit.getOnlinePlayers()) Text.send(o, "legendary", p.getName(), Text.pick(f.name()), cm);
        }
        plugin.changed = true;
        // 魚販照這個決定要收什麼
        List<String> lately = new ArrayList<>(data.getStringList("recent"));
        lately.add(f.id());
        data.set("recent", lately.size() > 80 ? new ArrayList<>(lately.subList(lately.size() - 80, lately.size())) : lately);
        if (fresh) collect(p);
    }

    /** 全服最近 80 條裡有的魚種。 */
    /** 奇遇給的特殊魚也算自己釣到的。不是魚就不管。長度照一般大小抽，不會冒充大魚。 */
    void gift(Player p, ItemStack i) {
        String kind = plugin.items.kind(i);
        Fish f = kind.startsWith("fish:") ? plugin.fish.get(kind.substring(5)) : null;
        if (f == null || !p.isOnline()) return;
        double big = plugin.settings().getDouble("big-from", 0.7), cm = f.grow(rng, 1);
        for (int n = 0; n < 40 && f.grade(cm) >= big; n++) cm = f.grow(rng, 1);
        Text.send(p, "caught", Text.pick(f.name()), cm);
        caught(p, f, cm, false);
    }

    Set<String> recent() { return new HashSet<>(data.getStringList("recent")); }

    /** 遇到一次威脅、驚喜或離譜。 */
    void met(Player p, Happening h) {
        data.set("met." + p.getUniqueId() + "." + h.id(), times(p, h) + 1);
        plugin.changed = true;
    }

    int times(Player p, Happening h) { return times(p.getUniqueId(), h); }

    int times(UUID p, Happening h) { return data.getInt("met." + p + "." + h.id(), 0); }

    int met(UUID p) { return (int) plugin.happenings.values().stream().filter(h -> times(p, h) > 0).count(); }

    /** 這個人釣過最大的；沒釣過是 0。 */
    double best(Player p, Fish f) { return best(p.getUniqueId(), f); }

    double best(UUID p, Fish f) { return data.getDouble("book." + p + "." + f.id(), 0); }

    int kinds(Player p) { return kinds(p.getUniqueId()); }

    int kinds(UUID p) { return (int) plugin.fish.values().stream().filter(f -> best(p, f) > 0).count(); }

    double record(Fish f) { return data.getDouble("best." + f.id() + ".cm", 0); }

    String holder(Fish f) { return data.getString("best." + f.id() + ".who"); }

    /** 收集獎勵，每人每階段一次。all 代表神話以外全部收齊，之後加了新魚也不會再給。 */
    private void collect(Player p) {
        int got = kinds(p);
        for (Map<?, ?> m : plugin.settings().getMapList("book-prizes")) {
            boolean all = "all".equals(String.valueOf(m.get("at")));
            // 神話魚太難遇到，不算在全部裡面
            int need = all ? (int) plugin.fish.values().stream().filter(f -> f.rarity() != Fish.Rarity.MYTHIC).count() : m.get("at") instanceof Number n ? n.intValue() : Integer.MAX_VALUE;
            String done = "prizes." + p.getUniqueId() + "." + m.get("at");
            int have = all ? (int) plugin.fish.values().stream().filter(f -> f.rarity() != Fish.Rarity.MYTHIC && best(p, f) > 0).count() : got;
            if (have < need || need == 0 || data.getBoolean(done) || !(m.get("give") instanceof List<?> give)) continue;
            data.set(done, true);
            for (ItemStack i : plugin.items.rollAll(give.stream().map(String::valueOf).toList(), null)) plugin.hand(p, i);
            Text.send(p, all ? "book-all" : "book-some", have);
            p.playSound(p.getLocation(), "minecraft:ui.toast.challenge_complete", 0.7f, 1f);
        }
    }

    void top(CommandSender to) {
        Text.send(to, "top");
        boolean any = false;
        for (Fish f : plugin.fish.values()) if (data.contains("best." + f.id())) {
            any = true;
            to.sendMessage("§f" + Text.pick(f.name()) + " §7" + data.getDouble("best." + f.id() + ".cm") + " cm　" + data.getString("best." + f.id() + ".who"));
        }
        if (!any) Text.send(to, "top-empty");
    }
}
