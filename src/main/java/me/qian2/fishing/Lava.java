package me.qian2.fishing;

import me.qian2.shared.Text;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Statistic;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.ExperienceOrb;
import org.bukkit.entity.FishHook;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.Repairable;

import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * 地獄釣魚。釣竿有抗火，浮標就會浮在岩漿上。
 * 原版的浮標不認岩漿，會一直沉，硬托住會抖。但它勾到東西時會乖乖跟著，玩家的畫面也是照這個算，
 * 所以在岩漿面上放一個看不見的點讓它勾著。等魚、咬鉤、漁獲原版都不管，全部在這裡。
 * 沒有人在地獄釣魚時，這裡什麼都不做。
 */
final class Lava implements Listener {
    private enum Phase { FLYING, WAITING, NEAR, BITING }

    private static final class Cast {
        final FishHook hook;
        final ItemStack rod;
        final boolean proof;
        Phase phase = Phase.FLYING;
        ItemDisplay buoy;
        Location top;
        int left, age;
        /** 魚從哪個方向游過來。 */
        double angle;
        Anglers.Plan plan;

        Cast(FishHook hook, ItemStack rod) {
            this.hook = hook;
            this.rod = rod;
            proof = rod.getEnchantmentLevel(Enchantment.FIRE_PROTECTION) > 0;
        }
    }

    /** 岩漿面的高度，浮標再高一點點，才不會一直著火。 */
    private static final double SURFACE = 0.93;

    /** 漁獲往上拋多少，飛到人的時候剛好落到腳邊。 */
    static final double LIFT = 0.3;

    private final FishingPlugin plugin;
    private final Random rng;
    private final Map<UUID, Cast> casts = new HashMap<>();
    private final Map<UUID, Long> warned = new HashMap<>();

    Lava(FishingPlugin plugin, Random rng) {
        this.plugin = plugin;
        this.rng = rng;
    }

    private boolean on() { return plugin.settings().getBoolean("nether-fishing", true); }

    private int number(String key, int normal) { return Math.max(1, plugin.settings().getInt("nether." + key, normal)); }

    // ==================== 拋竿和收竿 ====================

    /** 排在 Anglers 前面，收竿的時候由這裡接走。 */
    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onFish(PlayerFishEvent e) {
        Player p = e.getPlayer();
        if (e.getState() == PlayerFishEvent.State.FISHING) {
            if (p.getWorld().getEnvironment() != World.Environment.NETHER || !on() || !plugin.anglers.allowed(p)) return;
            forget(p.getUniqueId());
            EquipmentSlot hand = e.getHand() == null ? EquipmentSlot.HAND : e.getHand();
            casts.put(p.getUniqueId(), new Cast(e.getHook(), p.getInventory().getItem(hand).clone()));
            return;
        }
        Cast c = casts.get(p.getUniqueId());
        if (c == null || c.buoy == null || !c.hook.equals(e.getHook())) return;
        // 原版會以為是勾到東西，把那個點拉過來
        e.setCancelled(true);
        Anglers.Plan plan = c.phase == Phase.BITING ? c.plan : null;
        Location at = c.top.clone().add(0, 0.2, 0);
        boolean bite = c.phase == Phase.BITING;
        c.hook.remove();
        forget(p.getUniqueId());
        p.getWorld().playSound(p.getLocation(), "minecraft:entity.fishing_bobber.retrieve", 1f, 0.5f);
        if (!bite) return;
        wear(p, e.getHand() == null ? EquipmentSlot.HAND : e.getHand());
        if (plan != null) plugin.anglers.haul(p, plan, at);
        else for (ItemStack i : plugin.items.rollAll(List.of(plugin.settings().getString("nether.junk", "bone 2")), null)) plugin.toss(p, at, i, LIFT);
        Actions.particle(at, "lava", 8, 0.3);
        p.getWorld().spawn(p.getLocation().add(0, 0.5, 0), ExperienceOrb.class, o -> o.setExperience(1 + rng.nextInt(6)));
        if (plan != null) p.incrementStatistic(Statistic.FISH_CAUGHT);
    }

    /** 收到東西磨損 1 點，照耐久附魔的機率，跟原版一樣。 */
    private void wear(Player p, EquipmentSlot hand) {
        ItemStack rod = p.getInventory().getItem(hand);
        if (p.getGameMode() == GameMode.CREATIVE || rod == null || rod.getType() != Material.FISHING_ROD) return;
        ItemMeta m = rod.getItemMeta();
        if (m.isUnbreakable() || rng.nextInt(rod.getEnchantmentLevel(Enchantment.UNBREAKING) + 1) != 0 || !(m instanceof Damageable d)) return;
        d.setDamage(d.getDamage() + 1);
        if (d.getDamage() >= (d.hasMaxDamage() ? d.getMaxDamage() : Material.FISHING_ROD.getMaxDurability())) {
            p.getInventory().setItem(hand, null);
            p.getWorld().playSound(p.getLocation(), "minecraft:entity.item.break", 0.8f, 1f);
            return;
        }
        rod.setItemMeta(m);
        p.getInventory().setItem(hand, rod);
    }

    private void forget(UUID who) {
        Cast c = casts.remove(who);
        if (c != null && c.buoy != null) c.buoy.remove();
    }

    void clear() {
        for (Cast c : casts.values()) if (c.buoy != null) {
            c.hook.remove();
            c.buoy.remove();
        }
        casts.clear();
    }

    // ==================== 每刻 ====================

    void tick() {
        if (casts.isEmpty()) return;
        for (Iterator<Map.Entry<UUID, Cast>> all = casts.entrySet().iterator(); all.hasNext(); ) {
            Map.Entry<UUID, Cast> one = all.next();
            Cast c = one.getValue();
            Player p = Bukkit.getPlayer(one.getKey());
            // 人走遠、換手、斷線、死掉時，浮標原版會自己收，點跟著收
            if (p == null || !c.hook.isValid() || c.buoy != null && !c.buoy.isValid()) {
                if (c.buoy != null) {
                    c.buoy.remove();
                    c.hook.remove();
                }
                all.remove();
                continue;
            }
            if (c.phase == Phase.FLYING) {
                if (land(p, c)) all.remove();
            } else step(p, c);
        }
    }

    /** 還在飛。碰到岩漿就浮起來；回傳 true 是不用再看它了。 */
    private boolean land(Player p, Cast c) {
        if (++c.age > 200 || c.hook.getHookedEntity() != null) return true;
        Block b = c.hook.getLocation().getBlock();
        if (b.getType() != Material.LAVA) return c.hook.isOnGround();
        // 飛得快會先鑽進去一點，往上找到面
        for (int i = 0; i < 4 && b.getRelative(BlockFace.UP).getType() == Material.LAVA; i++) b = b.getRelative(BlockFace.UP);
        if (!b.getRelative(BlockFace.UP).isEmpty()) return true;
        if (!c.proof) {
            long now = System.currentTimeMillis();
            if (now - warned.getOrDefault(p.getUniqueId(), 0L) > 20000) {
                warned.put(p.getUniqueId(), now);
                Tips.bar(p, "§7" + Text.say("lava-hot"));
            }
            return true;
        }
        Location at = c.hook.getLocation();
        c.top = new Location(at.getWorld(), at.getX(), b.getY() + SURFACE, at.getZ());
        c.buoy = at.getWorld().spawn(c.top, ItemDisplay.class, d -> {
            plugin.beasts.temporary(d);
            d.setTeleportDuration(3);
        });
        c.hook.setHookedEntity(c.buoy);
        c.hook.setFireTicks(0);
        Actions.particle(c.top, "lava", 5, 0.2);
        at.getWorld().playSound(c.top, "minecraft:block.lava.pop", 1f, 0.9f);
        rest(p, c);
        return false;
    }

    /** 開始等下一條。跟原版一樣 5 到 30 秒，魚餌附魔每級少 5 秒。 */
    private void rest(Player p, Cast c) {
        c.phase = Phase.WAITING;
        c.plan = null;
        int least = number("wait-min", 5) * 20, most = Math.max(least, number("wait-max", 30) * 20);
        c.left = Math.max(20, least + rng.nextInt(most - least + 1) - 100 * c.rod.getEnchantmentLevel(Enchantment.LURE));
    }

    private void step(Player p, Cast c) {
        c.age++;
        if (c.hook.getFireTicks() > 0) c.hook.setFireTicks(0);
        if (--c.left <= 0) switch (c.phase) {
            case WAITING -> {
                c.phase = Phase.NEAR;
                c.left = 30 + rng.nextInt(50);
                c.angle = rng.nextDouble() * Math.PI * 2;
                c.plan = plugin.anglers.lava(p, c.hook);
            }
            case NEAR -> {
                c.phase = Phase.BITING;
                c.left = 25 + rng.nextInt(20);
                Actions.particle(c.top, "lava", c.plan == null ? 6 : 14, 0.3);
                c.top.getWorld().playSound(c.top, "minecraft:entity.fishing_bobber.splash", 0.5f, 0.6f);
                c.top.getWorld().playSound(c.top, "minecraft:block.lava.pop", 1f, 0.6f);
                if (c.plan != null && c.plan.mythic()) c.top.getWorld().playSound(c.top, "minecraft:block.conduit.ambient", 2f, 0.6f);
            }
            default -> {
                // 沒拉到，下一條重新決定
                rest(p, c);
            }
        }
        if (c.phase == Phase.NEAR) approach(c);
        if (c.age % 3 != 0) return;
        double y = switch (c.phase) {
            // 咬住了，一直往下扯
            case BITING -> -0.28 - 0.12 * rng.nextDouble();
            default -> Math.sin(c.age * 0.12) * 0.03;
        };
        c.buoy.teleport(c.top.clone().add(0, y, 0));
    }

    /** 魚游過來：一道煙往浮標靠近。有特別的東西時，浮標旁邊會冒火；越大越多。 */
    private void approach(Cast c) {
        World w = c.top.getWorld();
        c.angle += (rng.nextDouble() - 0.5) * 0.12;
        double far = 0.1 * c.left;
        Location wake = c.top.clone().add(Math.cos(c.angle) * far, 0.05, Math.sin(c.angle) * far);
        if (wake.clone().add(0, -0.5, 0).getBlock().getType() == Material.LAVA) w.spawnParticle(Particle.SMOKE, wake, 2, 0.06, 0, 0.06, 0.005);
        if (c.plan == null || !plugin.settings().getBoolean("signs", true) || c.age % 4 != 0) return;
        Location at = c.top.clone().add(0, 0.1, 0);
        if (c.plan.mythic()) {
            for (int i = 0; i < 10; i++) {
                double a = Math.PI * 2 * i / 10 + c.age * 0.06;
                w.spawnParticle(Particle.SOUL_FIRE_FLAME, at.clone().add(Math.cos(a) * 1.3, 0, Math.sin(a) * 1.3), 0, 0, 0.03, 0, 1);
            }
            return;
        }
        Actions.particle(at, "small_flame", c.plan.big() ? 10 : 4, c.plan.big() ? 0.6 : 0.4);
        if (c.plan.big()) Actions.particle(at, "lava", 2, 0.4);
        if (c.age % 20 == 0) w.playSound(at, "minecraft:block.lava.ambient", 0.5f, 1.3f);
    }

    // ==================== 鐵砧 ====================

    /** 釣竿加抗火的附魔書。原版不給貼，其他附魔照原版算好的結果，再把抗火加上去。 */
    @EventHandler(priority = EventPriority.HIGH)
    public void onAnvil(PrepareAnvilEvent e) {
        ItemStack rod = e.getInventory().getItem(0), book = e.getInventory().getItem(1);
        if (rod == null || book == null || rod.getType() != Material.FISHING_ROD || rod.getAmount() != 1 || book.getType() != Material.ENCHANTED_BOOK || !on()) return;
        int add = book.getItemMeta() instanceof EnchantmentStorageMeta m ? m.getStoredEnchantLevel(Enchantment.FIRE_PROTECTION) : 0, has = rod.getEnchantmentLevel(Enchantment.FIRE_PROTECTION);
        if (add <= 0) return;
        int level = Math.min(Enchantment.FIRE_PROTECTION.getMaxLevel(), add == has ? add + 1 : Math.max(add, has));
        if (level == has) return;
        ItemStack made = e.getResult();
        boolean vanilla = made != null && made.getType() == Material.FISHING_ROD;
        ItemStack out = vanilla ? made.clone() : rod.clone();
        // 已經讓別的插件或創造模式貼好了
        if (vanilla && out.getEnchantmentLevel(Enchantment.FIRE_PROTECTION) >= level) return;
        int cost = level;
        ItemMeta m = out.getItemMeta();
        m.addEnchant(Enchantment.FIRE_PROTECTION, level, true);
        if (vanilla) cost += e.getView().getRepairCost();
        else {
            int before = work(rod), other = work(book);
            cost += before + other;
            String name = e.getView().getRenameText();
            if (name != null && !name.isBlank() && !name.equals(m.hasDisplayName() ? m.getDisplayName() : "")) {
                m.setDisplayName(name);
                cost++;
            }
            if (m instanceof Repairable r) r.setRepairCost(Math.max(before, other) * 2 + 1);
        }
        out.setItemMeta(m);
        e.setResult(out);
        int price = Math.max(1, Math.min(39, cost));
        e.getView().setRepairCost(price);
        // 原版在這之後會把價錢歸零，晚一刻再寫一次
        if (e.getView().getPlayer() instanceof Player p) Bukkit.getScheduler().runTask(plugin, () -> {
            if (p.getOpenInventory().equals(e.getView()) && out.equals(e.getInventory().getItem(2))) e.getView().setRepairCost(price);
        });
    }

    private static int work(ItemStack i) { return i.getItemMeta() instanceof Repairable r && r.hasRepairCost() ? r.getRepairCost() : 0; }
}
