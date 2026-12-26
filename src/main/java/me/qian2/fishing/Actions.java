package me.qian2.fishing;

import me.qian2.shared.Text;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Registry;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.boss.BarColor;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Ageable;
import org.bukkit.entity.Bee;
import org.bukkit.entity.Creeper;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.ExperienceOrb;
import org.bukkit.entity.FallingBlock;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Phantom;
import org.bukkit.entity.Player;
import org.bukkit.entity.Slime;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.entity.Warden;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/** events.yml 的 do：每一行是一個動作，從上到下做。寫法在 docs/CUSTOMIZE.md。 */
final class Actions {
    static final Set<String> VERBS = Set.of("mob", "tower", "tnt", "anvils", "effect", "pull", "siren", "zap", "freeze", "hurt", "give", "xp",
            "school", "thief", "letter", "sound", "particle", "wait", "rain", "lightning", "fireworks", "block", "rainbow");

    private final FishingPlugin plugin;
    private final Random rng;

    Actions(FishingPlugin plugin, Random rng) {
        this.plugin = plugin;
        this.rng = rng;
    }

    void play(Scene s) {
        plugin.beasts.scenes.add(s);
        run(s, 0);
    }

    private void run(Scene s, int from) {
        List<Map<?, ?>> steps = s.what.steps();
        for (int i = from; i < steps.size(); i++) {
            Args a = new Args(steps.get(i));
            if (a.verb.equals("wait")) {
                int next = i + 1;
                Bukkit.getScheduler().runTaskLater(plugin, () -> run(s, next), Math.max(1, a.num("wait", 20)));
                return;
            }
            // 人跑掉了就不用演完
            if (!s.player.isOnline()) {
                s.closed = true;
                return;
            }
            try {
                act(s, a);
            } catch (RuntimeException | LinkageError e) {
                plugin.getLogger().log(java.util.logging.Level.WARNING, "events.yml > " + s.what.id() + " > " + a.verb + " 做不出來，先跳過｜skipped", e);
            }
        }
        s.played = true;
    }

    /** 一行動作的參數。 */
    static final class Args {
        final Map<?, ?> m;
        final String verb;

        Args(Map<?, ?> m) {
            this.m = m;
            verb = verb(m);
        }

        /** 使用者可能把參數寫在動作前面，所以整行找。 */
        static String verb(Map<?, ?> m) {
            for (Object k : m.keySet()) if (VERBS.contains(String.valueOf(k))) return String.valueOf(k);
            throw new IllegalArgumentException("看不懂這個動作｜unknown action: " + m);
        }

        boolean has(String k) { return m.containsKey(k); }
        String text(String k, String or) { return m.get(k) == null ? or : String.valueOf(m.get(k)); }
        double dec(String k, double or) { return m.get(k) instanceof Number n ? n.doubleValue() : or; }
        boolean yes(String k) { return Boolean.TRUE.equals(m.get(k)); }

        /** 單一數字，或 [最少, 最多]。 */
        int num(String k, int or) {
            if (m.get(k) instanceof Number n) return n.intValue();
            if (m.get(k) instanceof List<?> l && l.size() == 2 && l.get(0) instanceof Number a && l.get(1) instanceof Number b)
                return a.intValue() + (int) (Math.random() * (b.intValue() - a.intValue() + 1));
            return or;
        }

        List<String> list(String k) {
            if (m.get(k) instanceof List<?> l) return l.stream().map(String::valueOf).toList();
            return m.get(k) == null ? List.of() : List.of(String.valueOf(m.get(k)));
        }
    }

    // ==================== 動作 ====================

    private void act(Scene s, Args a) {
        World w = s.water.getWorld();
        switch (a.verb) {
            case "mob" -> {
                int n = Math.max(1, Math.min(plugin.settings().getInt("limits.mobs", 24), a.num("count", 1)));
                for (int i = 0; i < n && plugin.beasts.count() < plugin.settings().getInt("limits.mobs-total", 120); i++) mob(s, a, i);
            }
            case "tower" -> {
                // 由下往上疊。有寫 count 就從名單裡隨機挑幾隻，順序也隨機
                List<String> stack = new ArrayList<>(a.list("tower"));
                if (a.has("count")) {
                    java.util.Collections.shuffle(stack, rng);
                    stack = stack.subList(0, Math.max(1, Math.min(stack.size(), a.num("count", 5))));
                }
                Entity under = null;
                for (String type : stack) {
                    Entity e = spawn(s, a, type, launch(s, a, 0), under == null);
                    if (under == null) line(s, e);
                    if (under != null) under.addPassenger(e);
                    under = e;
                }
            }
            case "tnt" -> {
                for (int i = 0; i < a.num("tnt", 1); i++) {
                    int fuse = a.num("fuse", 50) + i * 6;
                    TNTPrimed t = w.spawn(s.water.clone().add(0, 0.4, 0), TNTPrimed.class, x -> {
                        x.setFuseTicks(fuse);
                        x.setYield((float) a.dec("power", 3));
                        x.setIsIncendiary(false);
                    });
                    plugin.beasts.track(t, s, 20, false);
                    t.setVelocity(fling(s.water, s.player.getLocation(), i == 0 ? 0 : 0.06, 0.05));
                    line(s, t);
                }
            }
            case "anvils" -> {
                for (int i = 0; i < a.num("anvils", 10); i++) Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    if (!s.near(80)) return;
                    if (a.text("from", "sky").equals("water")) {
                        lob(s, a, Material.ANVIL, 2.4);
                        return;
                    }
                    Location at = above(s.player, 2.2, 11);
                    // 天花板低的時候掉得短，所以每格的傷害要高一點，才不會不痛不癢
                    double fall = Math.max(1, at.getY() - s.player.getLocation().getY() - 1), most = a.dec("damage", 16);
                    // 只用 Spigot 也有的做法
                    FallingBlock f = w.spawnFallingBlock(at, Material.ANVIL.createBlockData());
                    f.setDropItem(false);
                    f.setHurtEntities(true);
                    f.setDamagePerBlock((float) (Math.max(1.6, most * 0.8 / fall) * plugin.danger()));
                    f.setMaxDamage((int) Math.max(1, most * plugin.danger()));
                    plugin.beasts.track(f, s, 10, false);
                }, i * 5L + 1);
            }
            case "block" -> {
                Material m = Material.matchMaterial(a.text("block", "barrel"));
                if (m == null || !m.isBlock()) throw new IllegalArgumentException("沒有這種方塊｜unknown block: " + a.text("block", ""));
                lob(s, a, m, 0.8);
            }
            case "rainbow" -> rainbow(s, a.num("rainbow", 15));
            case "effect" -> {
                PotionEffectType type = Registry.EFFECT.get(NamespacedKey.minecraft(a.text("effect", "")));
                if (type == null) throw new IllegalArgumentException("沒有這種效果｜unknown effect: " + a.text("effect", ""));
                PotionEffect fx = new PotionEffect(type, a.num("seconds", 10) * 20, Math.max(0, a.num("level", 1) - 1));
                for (Player p : around(s, a.dec("radius", 0))) p.addPotionEffect(fx);
            }
            case "pull" -> {
                Vector to = s.water.toVector().subtract(s.player.getLocation().toVector());
                double far = Math.max(0.5, to.length());
                s.player.setVelocity(to.multiply(Math.min(2.2, 0.35 + far * 0.11) * a.dec("pull", 1) / far).setY(0.45));
                w.playSound(s.player.getLocation(), "minecraft:entity.fishing_bobber.retrieve", 1f, 0.5f);
            }
            case "siren" -> siren(s, a.num("siren", 6) * 2, a.dec("escape", 14));
            case "zap" -> zap(s, a);
            case "freeze" -> {
                // 原版規則：穿任何一件皮革裝備就不怕冷
                for (ItemStack i : s.player.getInventory().getArmorContents()) if (i != null && i.getType().name().startsWith("LEATHER_")) return;
                // 凍傷值每刻退 2，超過 140 才會結霜扣血
                s.player.setFreezeTicks(s.player.getMaxFreezeTicks() + a.num("freeze", 10) * 40);
            }
            case "hurt" -> s.player.damage(a.dec("hurt", 4) * plugin.danger(), DamageSource.builder(DamageType.MAGIC).build());
            case "give" -> {
                for (ItemStack i : plugin.items.rollAll(a.list("give"), s.spot)) {
                    plugin.toss(s.player, s.water, i);
                    plugin.records.gift(s.player, i);
                }
            }
            case "xp" -> {
                int left = a.num("xp", 50), each = Math.max(1, left / 12);
                for (; left > 0; left -= each) {
                    int worth = Math.min(left, each);
                    ExperienceOrb o = w.spawn(s.water.clone().add(0, 0.3, 0), ExperienceOrb.class, x -> x.setExperience(worth));
                    o.setVelocity(new Vector(rng.nextGaussian() * 0.15, 0.4, rng.nextGaussian() * 0.15));
                }
            }
            case "school" -> plugin.anglers.school(s.water, a.num("school", 30), a.dec("radius", 16));
            case "thief" -> {
                ItemStack fish = first(plugin.items.rollAll(List.of(a.text("steals", "fish:any")), s.spot));
                Entity e = spawn(s, a, a.text("thief", "fox"), s.player.getLocation().add(1, 0, 1), true);
                if (e instanceof LivingEntity l && l.getEquipment() != null && fish != null) {
                    l.getEquipment().setItemInMainHand(fish);
                    l.getEquipment().setItemInMainHandDropChance(0f);
                }
            }
            case "letter" -> plugin.letters.write(s.player, s.water);
            case "sound" -> w.playSound(a.yes("far") ? s.player.getLocation() : s.water, name(a.text("sound", "")), (float) a.dec("volume", 1), (float) a.dec("pitch", 1));
            case "particle" -> particle(a.yes("player") ? s.player.getLocation().add(0, 1, 0) : s.water.clone().add(0, 0.4, 0), a.text("particle", "splash"), a.num("count", 30), a.dec("spread", 0.6));
            case "lightning" -> w.strikeLightningEffect(s.water);
            case "rain" -> rain(s, a);
            case "fireworks" -> {
                for (int i = 0; i < a.num("fireworks", 3); i++) Bukkit.getScheduler().runTaskLater(plugin, () -> firework(s.water), i * 12L + 1);
            }
            default -> throw new IllegalArgumentException(a.verb);
        }
    }

    private static ItemStack first(List<ItemStack> l) { return l.isEmpty() ? null : l.get(0); }

    private static String name(String sound) { return sound.contains(":") ? sound : "minecraft:" + sound; }

    static boolean playing(Player p) {
        return !p.isDead() && (p.getGameMode() == GameMode.SURVIVAL || p.getGameMode() == GameMode.ADVENTURE);
    }

    private List<Player> around(Scene s, double r) {
        if (r <= 0) return List.of(s.player);
        List<Player> out = new ArrayList<>();
        for (Player p : s.water.getWorld().getPlayers()) if (p.equals(s.player) || p.getLocation().distanceSquared(s.water) < r * r) out.add(p);
        return out;
    }

    /** 需要額外資料的粒子原本會噴錯誤，換成水花。 */
    static void particle(Location at, String id, int count, double spread) {
        Particle p;
        try {
            p = Particle.valueOf(id.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            p = Particle.SPLASH;
        }
        if (p.getDataType() != Void.class) p = Particle.SPLASH;
        at.getWorld().spawnParticle(p, at, count, spread, spread * 0.6, spread, 0.02);
    }

    // ==================== 生怪 ====================

    /** 從水裡甩到人身邊的初速。reach 是每格要多少速度：生物在空中減速快，TNT 幾乎不減速。 */
    private Vector fling(Location from, Location to, double spread, double reach) {
        double dx = to.getX() - from.getX(), dy = to.getY() - from.getY(), dz = to.getZ() - from.getZ(), flat = Math.sqrt(dx * dx + dz * dz);
        double push = Math.min(1.9, flat * reach) / Math.max(0.1, flat);
        return new Vector(dx * push + rng.nextGaussian() * spread, Math.min(1.1, 0.4 + flat * 0.02 + Math.max(0, dy) * 0.07), dz * push + rng.nextGaussian() * spread);
    }

    private Location launch(Scene s, Args a, int i) {
        return switch (a.text("from", "water")) {
            case "sky" -> above(s.player, 3, a.dec("height", 8) + rng.nextDouble() * 3);
            case "around" -> {
                double turn = Math.PI * 2 * i / Math.max(1, a.num("count", 1)) + rng.nextDouble();
                Location at = s.player.getLocation().add(Math.cos(turn) * 4, 0, Math.sin(turn) * 4);
                // 卡在牆裡或懸空就改從水裡出來
                yield at.getBlock().isPassable() && at.clone().add(0, 1, 0).getBlock().isPassable() ? at : s.water.clone().add(0, 0.4, 0);
            }
            default -> s.water.clone().add(0, 0.4, 0);
        };
    }

    /** 頭頂上方附近的一個空位。有天花板就停在天花板底下，不會生在屋頂上或牆裡。 */
    private Location above(Player p, double spread, double height) {
        Location feet = p.getLocation(), side = feet.clone().add(rng.nextGaussian() * spread, 0, rng.nextGaussian() * spread);
        // 旁邊是牆就改成正上方
        Location base = clear(side, 2) >= 2 ? side : feet;
        return base.clone().add(0, Math.max(1.9, clear(base, height)), 0);
    }

    /** 從腳往上數，有幾格是空的，最多數到 height。 */
    private static double clear(Location feet, double height) {
        for (int up = 1; up <= Math.ceil(height); up++) if (!feet.clone().add(0, up, 0).getBlock().isPassable()) return Math.min(height, up - 1);
        return height;
    }

    private void mob(Scene s, Args a, int i) {
        Entity e = spawn(s, a, a.text("mob", "drowned"), launch(s, a, i), true);
        if (!a.text("from", "water").equals("sky") && !a.yes("stay")) e.setVelocity(fling(s.water, s.player.getLocation(), a.num("count", 1) > 1 ? 0.13 : 0, 0.12));
        if (a.has("rides")) {
            Entity mount = spawn(s, new Args(Map.of("mob", a.text("rides", "chicken"))), a.text("rides", "chicken"), e.getLocation(), true);
            mount.setVelocity(e.getVelocity());
            mount.addPassenger(e);
            // 拉得動的是下面那隻
            e = mount;
        }
        if (!a.text("from", "water").equals("around")) line(s, e);
    }

    /** 魚線真的勾在釣上來的東西身上，再收一次竿還能把牠扯過來。一竿一條線，所以一群裡只勾第一隻。 */
    private void line(Scene s, Entity e) {
        if (s.hooked || !plugin.settings().getBoolean("hook-line", true)) return;
        s.hooked = true;
        // 等這次收竿結束，舊的浮標收掉了再勾
        Bukkit.getScheduler().runTaskLater(plugin, () -> plugin.anglers.attach(s.player, e), 2L);
    }

    /** 把方塊從水裡拋到人身邊，照原版掉落方塊的重力算初速。天花板低就拋低一點。 */
    private void lob(Scene s, Args a, Material m, double spread) {
        Location from = s.water.clone().add(0, 0.6, 0), to = s.player.getLocation().add(rng.nextGaussian() * spread, 0, rng.nextGaussian() * spread);
        // 站在高處的話要先飛過那個高度，再從頭上掉下來
        double up = to.getY() - from.getY(), room = Math.max(1.6, Math.min(7, clear(s.player.getLocation(), 7)));
        double peak = Math.max(Math.max(0, up) + 1, Math.min(Math.max(0, up) + room, clear(from, Math.max(0, up) + room)));
        double drop = peak - up;
        int ticks = (int) Math.max(14, Math.sqrt(peak * 50) + Math.sqrt(drop * 50));
        double reach = 0, sink = 0, slow = 1, v = 0;
        for (int t = 0; t < ticks; t++) {
            v -= 0.04;
            sink += v;
            v *= 0.98;
            reach += slow;
            slow *= 0.98;
        }
        FallingBlock f = from.getWorld().spawnFallingBlock(from, m.createBlockData());
        f.setDropItem(false);
        double most = a.dec("damage", 0) * plugin.danger();
        f.setHurtEntities(most > 0);
        if (most > 0) {
            f.setDamagePerBlock((float) Math.max(1.6, most * 0.8 / Math.max(1, drop - 1)));
            f.setMaxDamage((int) Math.max(1, most));
        }
        f.setVelocity(new Vector((to.getX() - from.getX()) / reach, (to.getY() - from.getY() - sink) / reach, (to.getZ() - from.getZ()) / reach));
        plugin.beasts.track(f, s, 10, false);
        from.getWorld().playSound(from, "minecraft:entity.fishing_bobber.splash", 0.6f, 0.7f);
        line(s, f);
    }

    private Entity spawn(Scene s, Args a, String type, Location at, boolean lead) {
        EntityType t = EntityType.fromName(type);
        if (t == null || !t.isSpawnable()) throw new IllegalArgumentException("沒有這種生物｜unknown mob: " + type);
        String nbt = a.text("nbt", null);
        Entity e;
        plugin.beasts.spawning = true;
        try {
            e = nbt != null && lead ? Bukkit.getEntityFactory().createEntitySnapshot("{id:\"minecraft:" + type + "\"," + nbt + "}").createEntity(at) : at.getWorld().spawnEntity(at, t);
        } finally {
            plugin.beasts.spawning = false;
        }
        boolean gift = a.yes("keep");
        // 送你的動物就是普通動物，會留下來、會存檔
        Beasts.Beast b = gift ? null : plugin.beasts.track(e, s, a.num("seconds", plugin.settings().getInt("limits.mob-seconds", 180)), true);
        if (!(e instanceof LivingEntity l)) return e;
        l.setCanPickupItems(false);
        if (gift && e instanceof Mob m) m.setRemoveWhenFarAway(false);
        if (lead) dress(s, a, l, b);
        double danger = gift ? 1 : plugin.danger();
        if (danger != 1) set(l, "attack_damage", value(l, "attack_damage", 0) * danger);
        if (!gift && !a.yes("harmless") && !a.verb.equals("thief")) anger(l, s.player);
        return e;
    }

    private void dress(Scene s, Args a, LivingEntity l, Beasts.Beast b) {
        if (a.has("name")) {
            l.setCustomName(Text.pick(a.text("name", "")).replace("%player%", s.player.getName()));
            l.setCustomNameVisible(!a.yes("invisible"));
        }
        if (l instanceof Slime slime && a.has("size")) slime.setSize(a.num("size", 2));
        if (l instanceof Phantom ph && a.has("size")) ph.setSize(a.num("size", 1));
        if (a.has("scale")) set(l, "scale", a.dec("scale", 1));
        if (a.has("damage")) set(l, "attack_damage", a.dec("damage", 6));
        if (a.has("speed")) set(l, "movement_speed", a.dec("speed", 0.25));
        if (a.has("sturdy")) set(l, "knockback_resistance", a.dec("sturdy", 0.5));
        if (a.has("health")) {
            set(l, "max_health", Math.min(1024, a.dec("health", 20)));
            l.setHealth(value(l, "max_health", 20));
        }
        if (l instanceof Ageable g) {
            if (a.yes("baby")) g.setBaby();
            else if (a.has("baby") || !a.yes("keep")) g.setAdult();
        }
        if (l instanceof Creeper c) {
            if (a.yes("powered")) c.setPowered(true);
            if (a.has("power")) c.setExplosionRadius(a.num("power", 3));
        }
        l.setInvisible(a.yes("invisible"));
        l.setSilent(a.yes("silent"));
        l.setGlowing(a.yes("glowing"));
        EntityEquipment q = l.getEquipment();
        if (q != null) {
            for (String slot : new String[]{"hand", "offhand", "head", "chest", "legs", "feet"}) {
                if (!a.has(slot)) continue;
                ItemStack i = a.text(slot, "").equals("player") ? skull(s.player) : first(plugin.items.roll(a.text(slot, "")));
                if (i == null) continue;
                switch (slot) {
                    case "hand" -> { q.setItemInMainHand(i); q.setItemInMainHandDropChance(0f); }
                    case "offhand" -> { q.setItemInOffHand(i); q.setItemInOffHandDropChance(0f); }
                    case "head" -> { q.setHelmet(i); q.setHelmetDropChance(0f); }
                    case "chest" -> { q.setChestplate(i); q.setChestplateDropChance(0f); }
                    case "legs" -> { q.setLeggings(i); q.setLeggingsDropChance(0f); }
                    default -> { q.setBoots(i); q.setBootsDropChance(0f); }
                }
            }
        }
        if (b == null) return;
        b.chase = a.dec("chase", 0);
        b.aura = a.text("aura", null);
        b.hit = a.dec("ranged", -1);
        b.drops = a.list("drops");
        if (a.has("bar")) plugin.beasts.bar(b, Text.pick(a.text("bar", "")).replace("%player%", s.player.getName()), s.what.kind() == Happening.Kind.ABSURD ? BarColor.YELLOW : BarColor.BLUE);
    }

    private static ItemStack skull(Player p) {
        ItemStack i = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta m = (SkullMeta) i.getItemMeta();
        m.setOwningPlayer(p);
        i.setItemMeta(m);
        return i;
    }

    private void anger(LivingEntity l, Player at) {
        if (!playing(at)) return;
        if (l instanceof Bee bee) bee.setAnger(1200);
        if (l instanceof Warden w) w.setAnger(at, 150);
        if (l instanceof Mob m) m.setTarget(at);
    }

    private static AttributeInstance attribute(LivingEntity l, String key) {
        Attribute a = Registry.ATTRIBUTE.get(NamespacedKey.minecraft(key));
        return a == null ? null : l.getAttribute(a);
    }

    double value(LivingEntity l, String key, double or) {
        AttributeInstance i = attribute(l, key);
        return i == null ? or : i.getValue();
    }

    private static void set(LivingEntity l, String key, double v) {
        AttributeInstance i = attribute(l, key);
        if (i != null) i.setBaseValue(v);
    }

    // ==================== 幾個原版沒有的 ====================

    /** 海妖的歌：每半秒往水裡推一下，離得夠遠就聽不到了。 */
    private void siren(Scene s, int beats, double escape) {
        s.calm = Math.max(s.calm, beats / 2 + 2);
        for (int i = 0; i < beats; i++) {
            boolean verse = i % 4 == 0;
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (s.closed || s.died || !s.near(escape) || !playing(s.player)) return;
                Vector to = s.water.clone().subtract(0, 1.5, 0).toVector().subtract(s.player.getLocation().toVector());
                if (to.lengthSquared() > 1) s.player.setVelocity(s.player.getVelocity().multiply(0.6).add(to.normalize().multiply(0.34)));
                particle(s.player.getLocation().add(0, 1.6, 0), "note", 2, 0.4);
                if (verse) s.water.getWorld().playSound(s.water, "minecraft:entity.dolphin.ambient_water", 1.5f, 0.6f);
            }, i * 10L + 1);
        }
    }

    /** 放電：有寫 charge 就先蓄力給人反應。打掉牠或跑遠就電不到；電到了會跳到附近還沒被電過的下一個人。 */
    private void zap(Scene s, Args a) {
        Entity by = plugin.beasts.first(s);
        if (by == null && s.hadBeasts) return;
        int charge = a.num("charge", 0);
        if (charge > 0) s.water.getWorld().playSound(by == null ? s.water : by.getLocation(), "minecraft:entity.guardian.attack", 2f, 1.3f);
        for (int t = 0; t < charge; t += 4) {
            double grow = 0.3 + 1.2 * t / charge;
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (by == null || by.isValid()) particle(by == null ? s.water : by.getLocation().add(0, 0.5, 0), "electric_spark", 14, grow);
            }, t + 1L);
        }
        if (charge == 0) strike(s, a, by);
        else Bukkit.getScheduler().runTaskLater(plugin, () -> strike(s, a, by), charge + 1L);
    }

    private void strike(Scene s, Args a, Entity by) {
        if (by != null && !by.isValid() || !s.near(80)) return;
        Set<Player> done = new HashSet<>();
        Location from = by == null ? s.water.clone().add(0, 0.5, 0) : by.getLocation().add(0, 0.5, 0);
        double escape = a.dec("escape", 0);
        Player next = escape > 0 && s.player.getLocation().distanceSquared(from) > escape * escape ? null : s.player;
        if (next == null) from.getWorld().playSound(from, "minecraft:block.fire.extinguish", 0.8f, 1.6f);
        for (int jump = 0; next != null && jump <= a.num("zap", 3); jump++) {
            Player hit = next;
            Location to = hit.getLocation().add(0, 1, 0);
            Vector way = to.toVector().subtract(from.toVector());
            for (double t = 0; t <= 1; t += 0.06) from.getWorld().spawnParticle(Particle.ELECTRIC_SPARK, from.clone().add(way.clone().multiply(t)), 2, 0.05, 0.05, 0.05, 0);
            if (playing(hit)) {
                hit.damage(a.dec("damage", 10) * plugin.danger(), DamageSource.builder(DamageType.LIGHTNING_BOLT).build());
                if (a.has("stun")) hit.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, a.num("stun", 3) * 20, 3));
            }
            from.getWorld().playSound(to, "minecraft:entity.lightning_bolt.impact", 0.6f, 1.6f);
            done.add(hit);
            from = to;
            next = null;
            double best = a.dec("reach", 6) * a.dec("reach", 6);
            for (Player p : to.getWorld().getPlayers()) {
                double d = p.getLocation().distanceSquared(hit.getLocation());
                if (!done.contains(p) && playing(p) && d < best) { best = d; next = p; }
            }
        }
    }

    /** 真的噴濺藥水從破掉的桶子飛出來，顏色和圖示都是原版的。只潑玩家，見 Beasts.onSplash。 */
    private void rain(Scene s, Args a) {
        List<String> brews = a.list("rain");
        for (int i = 0; i < a.num("count", 4); i++) {
            String[] p = brews.get(rng.nextInt(brews.size())).trim().split("\\s+");
            if (Registry.EFFECT.get(NamespacedKey.minecraft(p[0])) == null) throw new IllegalArgumentException("沒有這種效果｜unknown effect: " + p[0]);
            int level = p.length > 1 ? Integer.parseInt(p[1]) : 1, seconds = p.length > 2 ? Integer.parseInt(p[2]) : 8;
            String nbt = "{id:\"minecraft:splash_potion\",Item:{id:\"minecraft:splash_potion\",count:1,components:{\"minecraft:potion_contents\":{custom_effects:[{id:\"minecraft:" + p[0] + "\",amplifier:" + (level - 1) + "b,duration:" + seconds * 20 + "}]}}}}";
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (!s.near(48)) return;
                Location at = (s.smashed == null ? s.water : s.smashed).clone().add(0, 1, 0);
                Entity e = Bukkit.getEntityFactory().createEntitySnapshot(nbt).createEntity(at);
                plugin.beasts.track(e, s, 10, false);
                double way = rng.nextDouble() * Math.PI * 2, far = 0.05 + rng.nextDouble() * 0.12;
                // 桶子沒上岸就從水裡潑向人
                e.setVelocity(s.smashed == null ? fling(s.water, s.player.getLocation(), 0.05, 0.05) : new Vector(Math.cos(way) * far, 0.45, Math.sin(way) * far));
                at.getWorld().playSound(at, "minecraft:entity.splash_potion.throw", 1f, 0.8f);
            }, i * 10L + 1);
        }
    }

    /** 由外到內七道，降過飽和。 */
    private static final int[] BANDS = {0xC98A86, 0xD6A884, 0xDDD09A, 0x9DBE9B, 0x8FB4C4, 0x8E97BE, 0xA892B8};

    /** 一道橫在眼前的彩虹，一頭落在浮標上。 */
    private void rainbow(Scene s, int seconds) {
        Vector ahead = s.water.toVector().subtract(s.player.getLocation().toVector()).setY(0);
        if (ahead.lengthSquared() < 0.01) ahead = new Vector(1, 0, 0);
        ahead.normalize();
        Vector side = new Vector(-ahead.getZ(), 0, ahead.getX());
        Location middle = s.water.clone().add(side.clone().multiply(8));
        for (int beat = 0; beat < seconds * 2; beat++) {
            // 前兩秒從浮標那頭慢慢長出來
            double grown = Math.min(1, (beat + 1) / 4.0);
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (!s.near(64)) return;
                for (int band = 0; band < BANDS.length; band++) {
                    double r = 9 - band * 0.32;
                    Particle.DustOptions paint = new Particle.DustOptions(Color.fromRGB(BANDS[band]), 2f);
                    for (int i = 0; i <= 34 * grown; i++) {
                        double turn = Math.PI * (1 - i / 34.0);
                        Location at = middle.clone().add(side.clone().multiply(Math.cos(turn) * r)).add(0, Math.sin(turn) * r, 0);
                        at.getWorld().spawnParticle(Particle.DUST, at, 1, 0.05, 0.05, 0.05, 0, paint, true);
                    }
                }
            }, beat * 10L + 1);
        }
    }

    private void firework(Location at) {
        at.getWorld().spawn(at.clone().add(rng.nextGaussian(), 0.5, rng.nextGaussian()), org.bukkit.entity.Firework.class, f -> {
            org.bukkit.inventory.meta.FireworkMeta m = f.getFireworkMeta();
            Color[] c = {Color.fromRGB(0xA9C7D8), Color.fromRGB(0xD9B8C4), Color.fromRGB(0xE6D9A8), Color.fromRGB(0xB7CDB0)};
            m.addEffect(org.bukkit.FireworkEffect.builder().with(org.bukkit.FireworkEffect.Type.BALL_LARGE).withColor(c[rng.nextInt(4)], c[rng.nextInt(4)]).withFade(Color.WHITE).trail(true).build());
            m.setPower(1);
            f.setFireworkMeta(m);
            f.setPersistent(false);
        });
    }
}
