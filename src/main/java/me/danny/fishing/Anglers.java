package me.danny.fishing;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Entity;
import org.bukkit.entity.FishHook;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * 釣魚本身。原版那份漁獲完全不動，這裡只決定「額外多出什麼」。
 * 魚開始靠近時就先決定好，並在浮標旁邊給徵兆；玩家可以選擇不拉。
 */
final class Anglers implements Listener {
    /** event 為 null 代表是特殊魚；兩個都是 null 代表這次沒有額外的東西。 */
    record Plan(FishHook hook, Fish fish, Happening event) {
        boolean nothing() { return fish == null && event == null; }

        String sign() { return nothing() ? "none" : event == null ? "bubbles" : event.sign(); }
    }

    private record School(Location at, double radius, long until) {}

    private final FishingPlugin plugin;
    private final Random rng;
    private final Map<UUID, Plan> plans = new HashMap<>();
    private final List<School> schools = new ArrayList<>();

    Anglers(FishingPlugin plugin, Random rng) {
        this.plugin = plugin;
        this.rng = rng;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onFish(PlayerFishEvent e) {
        FishHook hook = e.getHook();
        switch (e.getState()) {
            case FISHING -> {
                if (inSchool(hook.getLocation()) || inSchool(e.getPlayer().getLocation())) {
                    hook.setApplyLure(false);
                    hook.setWaitTime(5, 25);
                }
            }
            case LURED -> plans.computeIfAbsent(hook.getUniqueId(), k -> plan(e.getPlayer(), hook));
            case BITE -> {
                Plan p = plans.computeIfAbsent(hook.getUniqueId(), k -> plan(e.getPlayer(), hook));
                sign(p, true);
            }
            case CAUGHT_FISH -> {
                Plan p = plans.remove(hook.getUniqueId());
                if (p != null && !p.nothing() && fits(hook)) land(e.getPlayer(), hook.getLocation(), p);
            }
            // 沒拉到、收竿、勾到別的：這次就算了，下一條重新決定
            default -> plans.remove(hook.getUniqueId());
        }
    }

    private boolean fits(FishHook hook) { return hook.isInOpenWater() || !plugin.settings().getBoolean("open-water-only", true); }

    boolean allowed(Player p) {
        List<String> worlds = plugin.settings().getStringList("worlds");
        return (worlds.isEmpty() || worlds.contains(p.getWorld().getName())) && p.hasPermission("fishing.use");
    }

    // ==================== 決定釣到什麼 ====================

    private Plan plan(Player p, FishHook hook) {
        // 沒中也要記下來，不然咬鉤時又會多抽一次
        Plan nothing = new Plan(hook, null, null);
        if (!allowed(p) || !fits(hook)) return nothing;
        ConfigurationSection bait = bait(p);
        Fish.Spot at = Fish.Spot.of(hook.getWorld(), hook.getLocation().getBlock().getBiome());
        double roll = rng.nextDouble() * 100;
        for (Happening.Kind k : new Happening.Kind[]{Happening.Kind.ABSURD, Happening.Kind.THREAT, Happening.Kind.SURPRISE}) {
            String key = switch (k) {
                case ABSURD -> "absurd";
                case THREAT -> "threat";
                case SURPRISE -> "surprise";
            };
            double chance = plugin.settings().getDouble("chance." + key, 5) * times(bait, key);
            if (roll < chance) {
                Happening h = plugin.happens(k, at, rng);
                return h == null ? nothing : new Plan(hook, null, h);
            }
            roll -= chance;
        }
        if (roll >= plugin.settings().getDouble("chance.fish", 20) * times(bait, "fish")) return nothing;
        Fish f = plugin.randomFish(at, null, times(bait, "rare"));
        return f == null ? nothing : new Plan(hook, f, null);
    }

    private static double times(ConfigurationSection bait, String key) { return bait == null ? 1 : bait.getDouble(key, 1); }

    /** 副手拿著魚餌才算。 */
    private ConfigurationSection bait(Player p) {
        String k = plugin.items.kind(p.getInventory().getItemInOffHand());
        return k.startsWith("bait:") ? plugin.settings().getConfigurationSection("baits." + k.substring(5)) : null;
    }

    private void land(Player p, Location water, Plan plan) {
        ConfigurationSection bait = bait(p);
        // 有釣到特別的才扣一個餌
        if (bait != null) p.getInventory().getItemInOffHand().setAmount(p.getInventory().getItemInOffHand().getAmount() - 1);
        if (plan.event != null) happen(p, water, plan.event);
        else catchFish(p, water, plan.fish, times(bait, "size"));
    }

    void happen(Player p, Location water, Happening h) {
        String say = Text.pick(h.say()).replace("%player%", p.getName());
        if (!say.isEmpty()) p.sendMessage("§7" + say);
        if (h.announce() && plugin.settings().getBoolean("announce", true)) {
            for (Player o : Bukkit.getOnlinePlayers()) if (!o.equals(p)) Text.send(o, "announce", p.getName(), h.title(p));
        }
        plugin.records.met(p, h);
        plugin.actions.play(new Scene(h, p, water.clone(), Fish.Spot.of(water.getWorld(), water.getBlock().getBiome())));
    }

    void catchFish(Player p, Location water, Fish f, double luck) {
        double cm = f.grow(rng, luck), big = plugin.settings().getDouble("big-from", 0.7);
        boolean huge = f.grade(cm) >= big;
        ItemStack i = plugin.items.fish(f, huge ? cm : 0);
        plugin.toss(p, water, i);
        Text.send(p, huge ? "caught-big" : "caught", Text.pick(f.name()), cm);
        if (huge) p.playSound(p.getLocation(), "minecraft:entity.player.levelup", 0.5f, 1.6f);
        plugin.records.caught(p, f, cm, huge);
    }

    // ==================== 徵兆 ====================

    void tick(int age) {
        if (age % 4 != 0) return;
        plans.values().removeIf(p -> !p.hook.isValid());
        for (Plan p : plans.values()) sign(p, false);
        long now = System.currentTimeMillis();
        schools.removeIf(s -> s.until < now);
        for (School s : schools) for (int i = 0; i < 6; i++) {
            double a = rng.nextDouble() * Math.PI * 2, r = Math.sqrt(rng.nextDouble()) * s.radius * 0.6;
            s.at.getWorld().spawnParticle(Particle.SPLASH, s.at.clone().add(Math.cos(a) * r, 0.2, Math.sin(a) * r), 6, 0.2, 0.1, 0.2, 0);
        }
    }

    /** strong 是咬鉤的那一下，會有聲音。 */
    private void sign(Plan p, boolean strong) {
        if (!plugin.settings().getBoolean("signs", true) || p.nothing() || !fits(p.hook)) return;
        Location at = p.hook.getLocation().add(0, 0.15, 0);
        int n = strong ? 5 : 1;
        switch (p.sign()) {
            case "none" -> {}
            case "smoke" -> {
                Actions.particle(at, "smoke", 4 * n, 0.12);
                at.getWorld().playSound(at, strong ? "minecraft:entity.tnt.primed" : "minecraft:block.fire.extinguish", strong ? 0.8f : 0.12f, 1.4f);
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
            case "bubbles" -> Actions.particle(at, "bubble_pop", 6 * n, 0.35);
            default -> {
                Actions.particle(at, "squid_ink", 2 * n, 0.3);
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
        plans.clear();
        schools.clear();
    }
}
