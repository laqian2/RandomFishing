package me.danny.fishing;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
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
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * 釣魚本身。一竿只會上來一種東西：沒有徵兆就是原版漁獲，完全不動；有徵兆就是那個東西。
 * 魚開始靠近時就先決定好，玩家看浮標決定要不要拉。
 */
final class Anglers implements Listener {
    /** event 為 null 代表是特殊魚；兩個都是 null 代表這竿是原版漁獲。big 是大魚，泡泡會更多。 */
    record Plan(FishHook hook, Fish fish, double cm, boolean big, Happening event, String bait) {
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

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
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
                if (p != null && !p.nothing() && fits(hook)) land(e, p);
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
        Plan nothing = new Plan(hook, null, 0, false, null, "");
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
                return h == null ? nothing : new Plan(hook, null, 0, false, h, baitKind(p));
            }
            roll -= chance;
        }
        if (roll >= plugin.settings().getDouble("chance.fish", 20) * times(bait, "fish")) return nothing;
        Fish f = plugin.randomFish(at, null, times(bait, "rare"));
        if (f == null) return nothing;
        double cm = f.grow(rng, times(bait, "size"));
        return new Plan(hook, f, cm, f.grade(cm) >= plugin.settings().getDouble("big-from", 0.7), null, baitKind(p));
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
        // 直接換掉原版那條，飛上岸的樣子和經驗都跟原版一樣
        if (instead && e.getCaught() instanceof Item vanilla) vanilla.setItemStack(i);
        else plugin.toss(p, water, i);
        caught(p, plan);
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

    private void caught(Player p, Plan plan) {
        Text.send(p, plan.big ? "caught-big" : "caught", Text.pick(plan.fish.name()), plan.cm);
        if (plan.big) p.playSound(p.getLocation(), "minecraft:entity.player.levelup", 0.5f, 1.6f);
        plugin.records.caught(p, plan.fish, plan.cm, plan.big);
    }

    // ==================== 徵兆 ====================

    void tick(int age) {
        if (age % 4 != 0) return;
        plans.values().removeIf(p -> !p.hook.isValid());
        ambient = age % 20 == 0;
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

    /** strong 是咬鉤的那一下，會有聲音。 */
    private void sign(Plan p, boolean strong) {
        if (!plugin.settings().getBoolean("signs", true) || p.nothing() || !fits(p.hook)) return;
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
        plans.clear();
        schools.clear();
    }
}
