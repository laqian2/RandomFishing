package me.qian2.fishing;

import me.qian2.shared.Text;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Creeper;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Entity;
import org.bukkit.entity.FallingBlock;
import org.bukkit.entity.Fox;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityCombustEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityInteractEvent;
import org.bukkit.event.entity.EntityTransformEvent;
import org.bukkit.event.entity.ExplosionPrimeEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.PotionSplashEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 釣上來的怪、TNT 和鐵砧。這裡保證三件事：
 * 不破壞任何方塊、只傷玩家不傷動物村民和擺設、時間到了自己消失。
 */
final class Beasts implements Listener {
    static final class Beast {
        final Entity e;
        final Scene scene;
        int seconds;
        /** 附近沒有人幾秒了。 */
        int alone;
        BossBar bar;
        /** 本來不會打人的動物，撲上去的傷害；0 是不撲。 */
        double chase;
        /** 音波這類不看攻擊力的招式，改成這個傷害；負的代表不改。 */
        double hit = -1;
        List<String> drops = List.of();
        /** 身上一直冒的粒子，null 是沒有。 */
        String aura;

        Beast(Entity e, Scene scene, int seconds) {
            this.e = e;
            this.scene = scene;
            this.seconds = seconds;
        }
    }

    private final FishingPlugin plugin;
    private final NamespacedKey mark;
    private final Map<UUID, Beast> all = new HashMap<>();
    final List<Scene> scenes = new ArrayList<>();
    /** 領地插件若擋掉生怪，放行自己的。 */
    boolean spawning;

    Beasts(FishingPlugin plugin) {
        this.plugin = plugin;
        mark = new NamespacedKey(plugin, "beast");
    }

    /** 納入管理。counts 為 false 的（鐵砧、TNT）不影響獎品。 */
    Beast track(Entity e, Scene scene, int seconds, boolean counts) {
        temporary(e);
        Beast b = new Beast(e, scene, seconds);
        all.put(e.getUniqueId(), b);
        if (counts) {
            scene.alive.add(e.getUniqueId());
            scene.hadBeasts = true;
        }
        return b;
    }

    /** 我們生的臨時實體都要過這裡：不存檔，而且認得出來，萬一留下來也掃得掉。 */
    void temporary(Entity e) {
        e.setPersistent(false);
        // 不佔原版的生怪名額，附近的生怪塔照常運作。時間到或沒人了我們自己會收
        if (e instanceof Mob m) m.setRemoveWhenFarAway(false);
        e.getPersistentDataContainer().set(mark, PersistentDataType.BYTE, (byte) 1);
    }

    /** 有我們的記號、卻已經沒人管的。 */
    private boolean stray(Entity e) {
        return e.getPersistentDataContainer().has(mark, PersistentDataType.BYTE) && !all.containsKey(e.getUniqueId()) && (plugin.stall == null || !plugin.stall.owns(e));
    }

    /** 只在開機時掃一次，之後靠載入區塊時檢查。 */
    void sweep() { for (org.bukkit.World w : Bukkit.getWorlds()) for (Entity e : w.getEntities()) if (stray(e)) e.remove(); }

    void bar(Beast b, String name, BarColor color) { b.bar = Bukkit.createBossBar(name, color, BarStyle.SOLID); }

    private Beast of(Entity e) {
        if (e == null) return null;
        if (e instanceof Projectile p && p.getShooter() instanceof Entity s) e = s;
        return all.get(e.getUniqueId());
    }

    int count() { return all.size(); }

    /** 這件事裡還活著的第一隻；沒有就是 null。 */
    Entity first(Scene s) {
        for (Beast b : all.values()) if (b.scene == s && s.alive.contains(b.e.getUniqueId()) && b.e.isValid()) return b.e;
        return null;
    }

    void clear() {
        for (Beast b : all.values()) {
            if (b.bar != null) b.bar.removeAll();
            b.e.remove();
        }
        all.clear();
        scenes.clear();
    }

    private void drop(Beast b) {
        all.remove(b.e.getUniqueId());
        b.scene.alive.remove(b.e.getUniqueId());
        if (b.bar != null) b.bar.removeAll();
    }

    // ==================== 每刻與每秒 ====================

    void tick(int age) {
        for (Beast b : new ArrayList<>(all.values())) {
            if (!b.e.isValid()) {
                // 沒有死亡就不見了：和平難度、走太遠、被指令清掉。不算打贏
                if (b.scene.alive.contains(b.e.getUniqueId())) b.scene.closed = true;
                // 區塊卸載又載回來的話牠可能還在，所以一定要真的移除
                b.e.remove();
                drop(b);
                continue;
            }
            if (b.chase > 0 && age % 10 == 0) pounce(b, age);
            if (b.bar != null && age % 5 == 0) show(b);
            if (b.aura != null && age % 4 == 0) Actions.particle(b.e.getLocation().add(0, b.e.getHeight() / 2, 0), b.aura, 5, 0.35);
        }
        if (age % 20 != 0) return;
        int most = Math.max(1, plugin.settings().getInt("limits.alone-seconds", 10));
        for (Beast b : new ArrayList<>(all.values())) if (--b.seconds <= 0 || (b.alone = watched(b.e) ? 0 : b.alone + 1) >= most) {
            b.e.getWorld().spawnParticle(Particle.CLOUD, b.e.getLocation().add(0, b.e.getHeight() / 2, 0), 12, 0.4, 0.4, 0.4, 0.02);
            b.e.remove();
            // 拖到牠自己走掉，不算贏
            if (b.scene.alive.contains(b.e.getUniqueId())) b.scene.closed = true;
            drop(b);
        }
        for (Scene s : new ArrayList<>(scenes)) {
            if (s.closed) scenes.remove(s);
            else if (!s.alive.isEmpty()) s.quiet = 0;
            // 等兩秒，史萊姆死掉到分裂出小隻中間有空檔
            else if (s.played && (s.hadBeasts ? ++s.quiet > 2 : --s.calm <= 0)) {
                scenes.remove(s);
                reward(s);
            }
        }
    }

    /** 64 格內還有人在。大家都下線、死掉或走遠了，牠就不用留著。 */
    private static boolean watched(Entity e) {
        for (Player p : e.getWorld().getPlayers()) if (!p.isDead() && p.getLocation().distanceSquared(e.getLocation()) < 64 * 64) return true;
        return false;
    }

    private void reward(Scene s) {
        if (s.died || s.what.prize().isEmpty() || !s.near(64)) return;
        for (ItemStack i : plugin.items.rollAll(s.what.prize(), s.spot)) {
            plugin.hand(s.player, i);
            plugin.records.gift(s.player, i);
        }
        Text.send(s.player, "survived", s.what.title(s.player));
        s.player.playSound(s.player.getLocation(), "minecraft:entity.player.levelup", 0.6f, 1.4f);
    }

    private void show(Beast b) {
        if (!(b.e instanceof LivingEntity l)) return;
        b.bar.setProgress(Math.max(0, Math.min(1, l.getHealth() / Math.max(1, plugin.actions.value(l, "max_health", 20)))));
        for (Player p : Bukkit.getOnlinePlayers()) {
            boolean close = p.getWorld().equals(l.getWorld()) && p.getLocation().distanceSquared(l.getLocation()) < 48 * 48;
            if (close) b.bar.addPlayer(p);
            else b.bar.removePlayer(p);
        }
    }

    /** 河豚、雞這種不會打人的，由這裡讓牠們跳過去撞人。 */
    private void pounce(Beast b, int age) {
        if (!(b.e instanceof LivingEntity l)) return;
        // 魚上岸不會乾死
        l.setRemainingAir(l.getMaximumAir());
        Player to = null;
        double best = 24 * 24;
        for (Player p : l.getWorld().getPlayers()) {
            double d = p.getLocation().distanceSquared(l.getLocation());
            if (Actions.playing(p) && d < best) { best = d; to = p; }
        }
        if (to == null) return;
        Vector way = to.getLocation().toVector().subtract(l.getLocation().toVector()).setY(0);
        double far = way.length();
        if (age % 20 == 0 && far > 0.1) l.setVelocity(way.multiply(Math.min(0.9, 0.25 + far * 0.05) / far).setY(0.42));
        double reach = 0.8 + l.getWidth() / 2;
        if (far < reach + 0.4 && Math.abs(to.getLocation().getY() - l.getLocation().getY()) < l.getHeight() + 1) {
            to.damage(b.chase * plugin.danger(), l);
        }
    }

    // ==================== 爆炸 ====================

    /** 原版的爆炸整個取消，改成只傷玩家的版本：方塊、展示框、地上的東西都不會動。 */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPrime(ExplosionPrimeEvent e) {
        Beast b = of(e.getEntity());
        if (b == null) return;
        e.setCancelled(true);
        blast(e.getEntity().getLocation().add(0, 0.5, 0), e.getRadius());
        // 爆掉算解決了
        drop(b);
        e.getEntity().remove();
    }

    /** 保險：萬一還是炸了，也不能少任何方塊。 */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onExplode(EntityExplodeEvent e) {
        if (of(e.getEntity()) != null) e.blockList().clear();
    }

    void blast(Location at, double radius) {
        at.getWorld().spawnParticle(Particle.EXPLOSION_EMITTER, at, 1);
        at.getWorld().playSound(at, "minecraft:entity.generic.explode", 2f, 0.9f);
        for (Player p : at.getWorld().getPlayers()) {
            if (!Actions.playing(p)) continue;
            double far = p.getLocation().add(0, 0.9, 0).distance(at);
            double hurt = blastDamage(far, radius, plugin.settings().getDouble("limits.blast", 40));
            if (hurt <= 0) continue;
            // 躲在牆後面只受一點波及，跟原版一樣
            boolean behind = at.getWorld().rayTraceBlocks(at, p.getEyeLocation().toVector().subtract(at.toVector()).normalize(), Math.max(0.1, p.getEyeLocation().distance(at)), org.bukkit.FluidCollisionMode.NEVER, true) != null;
            p.damage(hurt * (behind ? 0.15 : 1) * plugin.danger(), DamageSource.builder(DamageType.EXPLOSION).withDamageLocation(at).build());
            Vector push = p.getLocation().toVector().subtract(at.toVector());
            double power = (1 - far / (2 * radius)) * (behind ? 0.2 : 1.1);
            if (push.lengthSquared() < 0.01) continue;
            Vector v = p.getVelocity().add(push.normalize().multiply(power).setY(0.25 + power * 0.35));
            // 十幾隻苦力怕一起爆的時候，擊退不能一直疊上去
            v.setY(Math.min(0.9, v.getY()));
            p.setVelocity(v.length() > 1.8 ? v.normalize().multiply(1.8) : v);
        }
    }

    /** 原版的爆炸傷害公式，加上上限。 */
    static double blastDamage(double far, double radius, double most) {
        double impact = 1 - far / (2 * radius);
        return impact <= 0 ? 0 : Math.min(most, (impact * impact + impact) / 2 * 7 * 2 * radius + 1);
    }

    // ==================== 規矩 ====================

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onSpawn(CreatureSpawnEvent e) { if (spawning) e.setCancelled(false); }

    /** 不搬方塊、不破門、鐵砧不留在地上。 */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onChange(EntityChangeBlockEvent e) {
        if (of(e.getEntity()) == null) return;
        e.setCancelled(true);
        if (e.getEntity() instanceof FallingBlock f) {
            boolean anvil = f.getBlockData().getMaterial() == Material.ANVIL;
            if (!anvil) all.get(f.getUniqueId()).scene.smashed = f.getLocation();
            f.getWorld().playSound(f.getLocation(), anvil ? "minecraft:block.anvil.land" : "minecraft:block.wood.break", anvil ? 0.5f : 1.5f, anvil ? 1f : 0.7f);
            // 碎掉的樣子，才看得出來砸過
            f.getWorld().spawnParticle(Particle.BLOCK, f.getLocation().add(0, 0.4, 0), 40, 0.35, 0.3, 0.35, 0, f.getBlockData());
            f.remove();
        }
    }

    /** 藥水只潑得到玩家。 */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSplash(PotionSplashEvent e) {
        if (of(e.getEntity()) == null) return;
        for (LivingEntity l : e.getAffectedEntities()) if (!(l instanceof Player p) || !Actions.playing(p)) e.setIntensity(l, 0);
    }

    /** 不踩壞農田和海龜蛋。 */
    @EventHandler(ignoreCancelled = true)
    public void onStep(EntityInteractEvent e) {
        if (of(e.getEntity()) != null && (e.getBlock().getType() == Material.FARMLAND || e.getBlock().getType() == Material.TURTLE_EGG)) e.setCancelled(true);
    }

    /** 白天釣到的殭屍和骷髏不會自己燒死。 */
    @EventHandler(ignoreCancelled = true)
    public void onBurn(EntityCombustEvent e) {
        if (e.getClass() == EntityCombustEvent.class && of(e.getEntity()) != null) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onTransform(EntityTransformEvent e) {
        Beast b = of(e.getEntity());
        if (b == null) return;
        if (e.getTransformReason() != EntityTransformEvent.TransformReason.SPLIT) e.setCancelled(true);
        else for (Entity kid : e.getTransformedEntities()) track(kid, b.scene, b.seconds, true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent e) {
        // 追到偷魚賊
        if (e.getEntity() instanceof Fox && e.getDamager() instanceof Player || e.getDamager() instanceof Projectile s && s.getShooter() instanceof Player && e.getEntity() instanceof Fox) {
            Beast thief = all.get(e.getEntity().getUniqueId());
            if (thief != null && thief.scene.what.kind() == Happening.Kind.SURPRISE) {
                e.setCancelled(true);
                caught(thief);
                return;
            }
        }
        Beast b = of(e.getDamager());
        if (b == null) return;
        if (!(e.getEntity() instanceof Player)) {
            // 自己人之間、和路過的怪物照原版；動物、村民、擺設不能受傷
            if (!(e.getEntity() instanceof Enemy) && of(e.getEntity()) == null) e.setCancelled(true);
            return;
        }
        if (b.hit >= 0 && e.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK) e.setDamage(b.hit * plugin.danger());
    }

    /** 摸到就吐出來，不用打死。 */
    private void caught(Beast b) {
        Location at = b.e.getLocation();
        for (ItemStack i : plugin.items.rollAll(b.drops, b.scene.spot)) {
            at.getWorld().dropItem(at, i);
            plugin.records.gift(b.scene.player, i);
        }
        if (b.e instanceof LivingEntity l && l.getEquipment() != null) {
            ItemStack stolen = l.getEquipment().getItemInMainHand();
            if (!stolen.getType().isAir()) {
                at.getWorld().dropItem(at, stolen);
                plugin.records.gift(b.scene.player, stolen);
            }
        }
        at.getWorld().spawnParticle(Particle.CLOUD, at.clone().add(0, 0.4, 0), 10, 0.3, 0.3, 0.3, 0.02);
        at.getWorld().playSound(at, "minecraft:entity.fox.screech", 1f, 1.2f);
        Text.send(b.scene.player, "thief-caught");
        b.e.remove();
        drop(b);
    }

    @EventHandler
    public void onDeath(EntityDeathEvent e) {
        Beast b = all.get(e.getEntity().getUniqueId());
        if (b == null) return;
        // 只掉設定檔寫的東西和原版會掉的，身上的道具不掉
        for (ItemStack i : plugin.items.rollAll(b.drops, b.scene.spot)) {
            e.getDrops().add(i);
            plugin.records.gift(b.scene.player, i);
        }
        drop(b);
    }

    @EventHandler
    public void onPlayerDeath(PlayerDeathEvent e) {
        for (Scene s : scenes) if (s.player.getUniqueId().equals(e.getEntity().getUniqueId())) s.died = true;
    }

    /** 這些怪不會存檔；萬一伺服器當機留下來，載入時清掉。 */
    @EventHandler
    public void onLoad(EntitiesLoadEvent e) {
        for (Entity x : e.getEntities()) if (stray(x)) x.remove();
    }
}
