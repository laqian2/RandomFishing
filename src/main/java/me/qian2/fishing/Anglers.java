package me.qian2.fishing;

import me.qian2.shared.Text;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.FishHook;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * 釣魚本身。一竿只會上來一種東西：沒有徵兆就是原版漁獲，完全不動；有徵兆就是那個東西。
 * 魚開始靠近時就先決定好，玩家看浮標決定要不要拉。
 */
final class Anglers implements Listener {
    /** event 為 null 代表是特殊魚；兩個都是 null 代表這竿是原版漁獲。big 是大魚，泡泡會更多。 */
    record Plan(FishHook hook, Fish fish, double cm, boolean big, Happening event, String bait) {
        boolean nothing() { return fish == null && event == null; }

        boolean mythic() { return fish != null && fish.rarity() == Fish.Rarity.MYTHIC; }

        String sign() { return mythic() ? "mythic" : nothing() ? "none" : event == null ? "bubbles" : event.sign(); }
    }

    private record School(Location at, double radius, long until) {}

    private final FishingPlugin plugin;
    private final Random rng;
    private final Map<UUID, Plan> plans = new HashMap<>();
    /** 已經咬鉤、水域也夠大的浮標。 */
    private final Set<UUID> bitten = new HashSet<>();
    private final List<School> schools = new ArrayList<>();
    private final Bobber bobber;

    Anglers(FishingPlugin plugin, Random rng) {
        this.plugin = plugin;
        this.rng = rng;
        bobber = new Bobber(plugin);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFish(PlayerFishEvent e) {
        FishHook hook = e.getHook();
        if (Bobber.lured(e.getState())) {
            plans.computeIfAbsent(hook.getUniqueId(), k -> plan(e.getPlayer(), hook));
            return;
        }
        switch (e.getState()) {
            case FISHING -> {
                FishHook old = out.put(e.getPlayer().getUniqueId(), hook);
                if (old != null) held.remove(old.getUniqueId());
                if (inSchool(hook.getLocation()) || inSchool(e.getPlayer().getLocation())) {
                    hook.setApplyLure(false);
                    hook.setWaitTime(5, 25);
                }
            }
            case BITE -> {
                Plan p = plans.computeIfAbsent(hook.getUniqueId(), k -> plan(e.getPlayer(), hook));
                // 水域夠不夠大在這一刻定案。之後浮標會被往下拖，水淺時拖到底就不算開放水域，不能因此反悔
                if (!fits(hook)) return;
                bitten.add(hook.getUniqueId());
                sign(p, true);
            }
            case CAUGHT_FISH -> {
                Plan p = plans.remove(hook.getUniqueId());
                if (bitten.remove(hook.getUniqueId()) && p != null && !p.nothing()) land(e, p);
            }
            // 沒拉到、收竿、勾到別的：這次就算了，下一條重新決定
            default -> {
                plans.remove(hook.getUniqueId());
                bitten.remove(hook.getUniqueId());
            }
        }
    }

    private boolean fits(FishHook hook) {
        return hook.isInOpenWater() || !plugin.settings().getBoolean("open-water-only", true) || hole(hook) || small(hook.getLocation());
    }

    /** 高空和終界的池子可以小一點。 */
    private boolean small(Location at) {
        boolean end = at.getWorld().getEnvironment() == org.bukkit.World.Environment.THE_END;
        return (end || plugin.high(at)) && SmallPool.at(at);
    }

    private boolean hole(FishHook hook) { return plugin.settings().getBoolean("ice-fishing", true) && IceHole.at(hook.getLocation()); }

    boolean allowed(Player p) {
        List<String> worlds = plugin.settings().getStringList("worlds");
        // 終界可以整個關掉；地獄只有岩漿釣得到，由 Lava 管
        if (p.getWorld().getEnvironment() == org.bukkit.World.Environment.THE_END && !plugin.settings().getBoolean("end-fishing", true)) return false;
        return (worlds.isEmpty() || worlds.contains(p.getWorld().getName())) && p.hasPermission("fishing.use");
    }

    // ==================== 決定釣到什麼 ====================

    private Plan plan(Player p, FishHook hook) {
        // 沒中也要記下來，不然咬鉤時又會多抽一次
        Plan nothing = new Plan(hook, null, 0, false, null, "");
        if (!allowed(p) || !fits(hook)) return nothing;
        // 管理員用 /fishing next 指定的，不看機率和條件
        String id = forced.remove(p.getUniqueId());
        if (id != null && plugin.fish.containsKey(id)) return bite(p, hook, plugin.fish.get(id), null);
        if (id != null && plugin.happenings.containsKey(id)) return new Plan(hook, null, 0, false, plugin.happenings.get(id), "");
        ConfigurationSection bait = bait(p);
        Fish.Spot at = Fish.Spot.of(hook.getWorld(), hook.getLocation().getBlock().getBiome(), hole(hook), plugin.high(hook.getLocation()));
        Luck luck = Luck.of(plugin, p);
        double threat = plugin.odds.cast("threat") * times(bait, "threat"), surprise = plugin.odds.cast("surprise") * times(bait, "surprise");
        double roll = rng.nextDouble() * 100;
        for (Happening.Kind k : new Happening.Kind[]{Happening.Kind.ABSURD, Happening.Kind.THREAT, Happening.Kind.SURPRISE}) {
            double chance = switch (k) {
                case ABSURD -> plugin.odds.cast("absurd") * times(bait, "absurd");
                case THREAT -> luck.threat(threat, surprise);
                case SURPRISE -> luck.surprise(threat, surprise);
            };
            if (roll < chance) {
                Happening h = plugin.happens(k, at, rng);
                return h == null ? nothing : new Plan(hook, null, 0, false, h, baitKind(p));
            }
            roll -= chance;
        }
        boolean chum = plugin.tackle.chummed(hook.getLocation()), hot = plugin.rumors.here(at);
        if (hot) plugin.rumors.arrive(p);
        // 窩料和好魚況不相乘，取比較好的
        double more = Math.max(chum ? plugin.tackle.chum("fish", 1.4) : 1, hot ? plugin.rumors.number("fish", 1.3) : 1), local = Math.max(chum ? plugin.tackle.chum("local", 5) : 1, hot ? plugin.rumors.number("local", 3) : 1);
        if (roll >= plugin.odds.cast("fish") * times(bait, "fish") * more) return nothing;
        Fish.Spot pretend = bait == null ? null : Fish.pretend(at, bait.getString("time", ""), bait.getString("weather", ""));
        // 身上有尋魚單，而且牠就住在這裡
        Fish wanted = plugin.tackle.sought(p, at, pretend);
        if (wanted != null && rng.nextDouble() * 100 < plugin.settings().getDouble("seek-chance." + wanted.rarity().key(), 0)) return bite(p, hook, wanted, bait);
        Fish f = plugin.fishHere(at, pretend, null, times(bait, "rare") * luck.rare(), true, local);
        return f == null ? nothing : bite(p, hook, f, bait);
    }

    /** 岩漿裡的這一條是什麼。null 是沒有魚，只有一點雜物。怪事不會從岩漿上來，牠們會被燒死。 */
    Plan lava(Player p, FishHook hook) {
        String id = forced.get(p.getUniqueId());
        if (id != null && plugin.fish.containsKey(id)) {
            forced.remove(p.getUniqueId());
            return bite(p, hook, plugin.fish.get(id), null);
        }
        ConfigurationSection bait = bait(p);
        Fish.Spot at = Fish.Spot.of(hook.getWorld(), hook.getLocation().getBlock().getBiome(), false, false);
        boolean hot = plugin.rumors.here(at);
        if (hot) plugin.rumors.arrive(p);
        if (rng.nextDouble() * 100 >= plugin.settings().getDouble("nether.fish", 40) * times(bait, "fish") * (hot ? plugin.rumors.number("fish", 1.3) : 1)) return null;
        Fish wanted = plugin.tackle.sought(p, at, null);
        if (wanted != null && rng.nextDouble() * 100 < plugin.settings().getDouble("seek-chance." + wanted.rarity().key(), 0)) return bite(p, hook, wanted, bait);
        Fish f = plugin.fishHere(at, null, null, times(bait, "rare") * Luck.of(plugin, p).rare(), true, hot ? plugin.rumors.number("local", 3) : 1);
        return f == null ? null : bite(p, hook, f, bait);
    }

    /** 從岩漿拉上來。 */
    void haul(Player p, Plan plan, Location from) {
        useBait(p, plan.bait);
        ItemStack i = plugin.items.fish(plan.fish, plan.big ? plan.cm : 0);
        if (plan.big) plugin.items.sign(i, p.getName());
        plugin.toss(p, from, i, Lava.LIFT);
        caught(p, plan);
    }

    private final Map<UUID, String> forced = new HashMap<>();

    void next(Player p, String id) { forced.put(p.getUniqueId(), id); }

    private Plan bite(Player p, FishHook hook, Fish f, ConfigurationSection bait) {
        double cm = f.grow(rng, times(bait, "size") * Luck.of(plugin, p).size());
        boolean mythic = f.rarity() == Fish.Rarity.MYTHIC;
        if (mythic) woken(p, hook);
        return new Plan(hook, f, cm, mythic || f.grade(cm) >= plugin.settings().getDouble("big-from", 0.7), null, baitKind(p));
    }

    /** 神話魚靠近：全服都聽得到，釣到之前不說是誰的什麼魚。 */
    private void woken(Player p, FishHook hook) {
        Text.send(p, "mythic-near");
        boolean all = plugin.settings().getBoolean("announce", true);
        for (Player o : Bukkit.getOnlinePlayers()) {
            if (!o.equals(p) && !all) continue;
            if (!o.equals(p)) Text.send(o, "mythic-woken");
            o.playSound(o.getLocation(), "minecraft:block.conduit.activate", 1f, 0.5f);
            o.playSound(o.getLocation(), "minecraft:block.bell.resonate", 0.8f, 0.6f);
        }
    }

    private static double times(ConfigurationSection bait, String key) { return bait == null ? 1 : bait.getDouble(key, 1); }

    /** 副手拿著魚餌才算。沒有就是空字串。 */
    private String baitKind(Player p) {
        String k = plugin.items.kind(p.getInventory().getItemInOffHand());
        return k.startsWith("bait:") ? k : "";
    }

    /** 魚靠近時用了哪種餌就扣哪種，中途收進背包也一樣。 */
    private void useBait(Player p, String kind) {
        if (kind.isEmpty()) return;
        ItemStack held = p.getInventory().getItemInOffHand();
        if (plugin.items.kind(held).equals(kind)) {
            held.setAmount(held.getAmount() - 1);
            return;
        }
        for (int i = 0; i < p.getInventory().getSize(); i++) {
            ItemStack x = p.getInventory().getItem(i);
            if (!plugin.items.kind(x).equals(kind)) continue;
            x.setAmount(x.getAmount() - 1);
            return;
        }
    }

    private ConfigurationSection bait(Player p) {
        String k = baitKind(p);
        return k.startsWith("bait:") ? plugin.settings().getConfigurationSection("baits." + k.substring(5)) : null;
    }

    private void land(PlayerFishEvent e, Plan plan) {
        Player p = e.getPlayer();
        Location water = plan.hook.getLocation();
        boolean instead = plugin.settings().getBoolean("instead-of-vanilla", true);
        // 釣到特別的才扣一個餌
        useBait(p, plan.bait);
        if (plan.event != null) {
            if (instead) {
                // 取消這次收竿，原版就不會給漁獲；浮標要自己收
                e.setCancelled(true);
                plan.hook.remove();
            }
            happen(p, water, plan.event);
            return;
        }
        ItemStack i = plugin.items.fish(plan.fish, plan.big ? plan.cm : 0);
        if (plan.big) plugin.items.sign(i, p.getName());
        // 直接換掉原版那條，飛上岸的樣子和經驗都跟原版一樣
        if (instead && e.getCaught() instanceof Item vanilla) vanilla.setItemStack(i);
        else plugin.toss(p, water, i);
        caught(p, plan);
    }

    void happen(Player p, Location water, Happening h) {
        // 名字一定先講，不然一團亂的時候不知道是什麼
        String say = Text.pick(h.say()).replace("%player%", p.getName());
        p.sendMessage("§f" + h.title(p) + (say.isEmpty() ? "" : "　§7" + say));
        if (plugin.settings().getBoolean("event-title", true)) p.sendTitle("", "§f" + h.title(p), 4, 45, 14);
        if (h.announce() && plugin.settings().getBoolean("announce", true)) {
            for (Player o : Bukkit.getOnlinePlayers()) if (!o.equals(p)) Text.send(o, "announce", p.getName(), h.title(p));
        }
        plugin.records.met(p, h);
        plugin.actions.play(new Scene(h, p, water.clone(), Fish.Spot.of(water.getWorld(), water.getBlock().getBiome(), false, false)));
    }

    private void caught(Player p, Plan plan) {
        // 天上的魚帶一點雲上來
        if (plan.fish.places().stream().anyMatch(Fish.Place::high)) Actions.particle(plan.hook.getLocation().add(0, 0.2, 0), "cloud", 14, 0.35);
        Text.send(p, plan.big ? "caught-big" : "caught", Text.pick(plan.fish.name()), plan.cm);
        if (plan.mythic()) {
            Location at = p.getLocation();
            at.getWorld().strikeLightningEffect(plan.hook.getLocation());
            Actions.particle(at.clone().add(0, 1, 0), "end_rod", 120, 1.2);
            for (Player o : plugin.settings().getBoolean("announce", true) ? Bukkit.getOnlinePlayers() : List.of(p)) o.playSound(o.getLocation(), "minecraft:ui.toast.challenge_complete", 1f, 0.8f);
        } else if (plan.big) p.playSound(p.getLocation(), "minecraft:entity.player.levelup", 0.5f, 1.6f);
        plugin.records.caught(p, plan.fish, plan.cm, plan.big);
        plugin.tackle.found(p, plan.fish);
    }

    // ==================== 魚線 ====================

    /** 每個人現在拋出去的浮標，和勾著東西的那條線。 */
    private final Map<UUID, FishHook> out = new HashMap<>();
    private final Map<UUID, org.bukkit.entity.Entity> held = new HashMap<>();

    /** 重新拋一個浮標勾在牠身上。人已經又拋竿、收起釣竿或離太遠就算了。 */
    void attach(Player p, org.bukkit.entity.Entity e) {
        FishHook now = out.get(p.getUniqueId());
        if (!p.isOnline() || p.isDead() || !e.isValid() || now != null && now.isValid() || !rod(p)) return;
        if (!p.getWorld().equals(e.getWorld()) || p.getLocation().distanceSquared(e.getLocation()) > 30 * 30) return;
        FishHook line = bobber.cast(p);
        if (line == null) return;
        line.setHookedEntity(e);
        out.put(p.getUniqueId(), line);
        held.put(line.getUniqueId(), e);
    }

    private static boolean rod(Player p) {
        return p.getInventory().getItemInMainHand().getType() == Material.FISHING_ROD || p.getInventory().getItemInOffHand().getType() == Material.FISHING_ROD;
    }

    /** 收掉手上的線，/fishing test 用。 */
    void reel(Player p) {
        FishHook now = out.remove(p.getUniqueId());
        if (now != null) now.remove();
    }

    /** 勾著的東西不見了，線就收掉，不會掉回水裡自己開始釣。 */
    private void lines() {
        out.values().removeIf(h -> {
            org.bukkit.entity.Entity e = held.get(h.getUniqueId());
            if (h.isValid() && (e == null || e.isValid())) return false;
            held.remove(h.getUniqueId());
            h.remove();
            return true;
        });
    }

    // ==================== 徵兆 ====================

    void tick(int age) {
        lines();
        if (age % 4 != 0) return;
        plans.values().removeIf(p -> !p.hook.isValid());
        if (!bitten.isEmpty()) bitten.retainAll(plans.keySet());
        if (!bobber.told) for (FishHook h : out.values()) {
            if (plans.containsKey(h.getUniqueId()) || held.containsKey(h.getUniqueId()) || !bobber.near(h)) continue;
            if (h.getShooter() instanceof Player p) plans.put(h.getUniqueId(), plan(p, h));
        }
        ambient = age % 20 == 0;
        if (age % 40 == 0) plugin.tackle.bubbles();
        for (Plan p : plans.values()) sign(p, false);
        long now = System.currentTimeMillis();
        schools.removeIf(s -> s.until < now);
        for (School s : schools) for (int i = 0; i < 6; i++) {
            double a = rng.nextDouble() * Math.PI * 2, r = Math.sqrt(rng.nextDouble()) * s.radius * 0.6;
            s.at.getWorld().spawnParticle(Particle.SPLASH, s.at.clone().add(Math.cos(a) * r, 0.2, Math.sin(a) * r), 6, 0.2, 0.1, 0.2, 0);
        }
    }

    private static final Particle.DustOptions DARK = new Particle.DustOptions(Color.fromRGB(0x14202E), 1.8f);

    /** 徵兆的聲音每秒一次就好，粒子才是一直有。 */
    private boolean ambient;
    private double turn;

    /** strong 是咬鉤的那一下，會有聲音。 */
    private void sign(Plan p, boolean strong) {
        if (!plugin.settings().getBoolean("signs", true) || p.nothing() || !bitten.contains(p.hook.getUniqueId()) && !fits(p.hook)) return;
        Location at = p.hook.getLocation().add(0, 0.15, 0);
        int n = strong ? 5 : 1;
        switch (p.sign()) {
            case "none" -> {}
            case "smoke" -> {
                Actions.particle(at, "smoke", 4 * n, 0.12);
                if (strong || ambient) at.getWorld().playSound(at, strong ? "minecraft:entity.tnt.primed" : "minecraft:block.fire.extinguish", strong ? 0.8f : 0.25f, 1.4f);
            }
            case "sparkle" -> {
                Actions.particle(at, "glow", 2 * n, 0.25);
                if (strong) at.getWorld().playSound(at, "minecraft:block.amethyst_block.chime", 1f, 1.2f);
            }
            case "strange" -> {
                Actions.particle(at, "note", n, 0.4);
                Actions.particle(at, "witch", 3 * n, 0.3);
                if (strong) at.getWorld().playSound(at, "minecraft:entity.chicken.egg", 1f, 0.5f);
            }
            case "mythic" -> {
                // 水面安靜下來，一圈光慢慢轉
                for (int i = 0; i < 10 * (strong ? 3 : 1); i++) {
                    double a = Math.PI * 2 * i / 10 + turn, r = strong ? 0.6 + i * 0.08 : 1.3;
                    at.getWorld().spawnParticle(Particle.END_ROD, at.clone().add(Math.cos(a) * r, 0.05, Math.sin(a) * r), 0, 0, strong ? 0.25 : 0.06, 0, 1);
                }
                turn += 0.25;
                if (strong || ambient) at.getWorld().playSound(at, "minecraft:block.conduit.ambient", strong ? 2f : 1f, 0.6f);
            }
            case "bubbles" -> {
                // 很密的泡泡；大魚更誇張，還會濺水
                Actions.particle(at, "bubble_pop", (p.big ? 22 : 12) * (strong ? 3 : 1), p.big ? 0.6 : 0.4);
                Actions.particle(at, "splash", (p.big ? 14 : 4) * n, p.big ? 0.6 : 0.35);
                if (p.big && ambient || strong) at.getWorld().playSound(at, "minecraft:block.bubble_column.upwards_ambient", p.big ? 0.7f : 0.4f, p.big ? 0.6f : 1.2f);
            }
            default -> {
                // 浮標周圍一圈水色變深
                at.getWorld().spawnParticle(Particle.DUST, at, 14 * (strong ? 2 : 1), 0.75, 0.03, 0.75, 0, DARK);
                Actions.particle(at, "squid_ink", n, 0.3);
                if (strong) at.getWorld().playSound(at, "minecraft:entity.elder_guardian.ambient", 0.5f, 0.6f);
            }
        }
    }

    // ==================== 魚群 ====================

    void school(Location at, int seconds, double radius) { schools.add(new School(at.clone(), radius, System.currentTimeMillis() + seconds * 1000L)); }

    private boolean inSchool(Location at) {
        long now = System.currentTimeMillis();
        for (School s : schools) if (s.until > now && s.at.getWorld().equals(at.getWorld()) && s.at.distanceSquared(at) < s.radius * s.radius) return true;
        return false;
    }

    void clear() {
        for (FishHook h : out.values()) if (held.containsKey(h.getUniqueId())) h.remove();
        out.clear();
        held.clear();
        plans.clear();
        bitten.clear();
        schools.clear();
    }
}
