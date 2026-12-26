package me.qian2.fishing;

import me.qian2.shared.Text;
import org.bukkit.Bukkit;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Drowned;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;
import java.util.Random;
import java.util.regex.Pattern;

/**
 * 瓶中信。寫信時只記座標，不碰世界；拿著信走近了才把箱子埋進自然地面，附近有建築就換位置。
 */
final class Letters implements Listener {
    /** 自然地面。加工過的石頭和磚都不算。 */
    private static final Pattern EARTH = Pattern.compile("(GRASS_BLOCK|PODZOL|MYCELIUM|(COARSE_|ROOTED_)?DIRT|MUD|CLAY|(RED_)?SAND|GRAVEL|SNOW_BLOCK|STONE|DEEPSLATE|(RED_)?SANDSTONE|GRANITE|DIORITE|ANDESITE|TUFF|CALCITE|TERRACOTTA|MOSS_BLOCK)");
    /** 野外會出現、但不是地面的東西。 */
    private static final Pattern WILD = Pattern.compile("(CAVE_|VOID_)?AIR|WATER|LAVA|.*_LEAVES|.*_LOG|.*_WOOD|(PACKED_|BLUE_)?ICE|SNOW|.*GRASS|.*FERN|KELP(_PLANT)?|.*SEAGRASS|.*CORAL.*|SEA_PICKLE|.*MUSHROOM.*|CACTUS.*|BAMBOO.*|MANGROVE_ROOTS|MUDDY_MANGROVE_ROOTS|VINE|BEE_NEST|PUMPKIN|MELON|LILY_PAD|SUGAR_CANE|DEAD_BUSH|BUSH|FIREFLY_BUSH|LEAF_LITTER|WILDFLOWERS|PINK_PETALS|DANDELION|POPPY|.*_TULIP|OXEYE_DAISY|CORNFLOWER|AZURE_BLUET|ALLIUM|BLUE_ORCHID|LILY_OF_THE_VALLEY|SUNFLOWER|LILAC|ROSE_BUSH|PEONY|SWEET_BERRY_BUSH|.*_ORE|MAGMA_BLOCK|.*TERRACOTTA|OBSIDIAN|MOSS_CARPET|.*AZALEA.*|BIG_DRIPLEAF.*|SMALL_DRIPLEAF|HANGING_ROOTS|SUSPICIOUS_.*|TURTLE_EGG|COCOA");

    private final FishingPlugin plugin;
    private final Random rng;
    private final YamlConfiguration data;
    private final NamespacedKey tag;

    Letters(FishingPlugin plugin, Random rng, YamlConfiguration data) {
        this.plugin = plugin;
        this.rng = rng;
        this.data = data;
        tag = new NamespacedKey(plugin, "letter");
    }

    static boolean earth(Material m) { return EARTH.matcher(m.name()).matches(); }
    static boolean natural(Material m) { return earth(m) || !m.name().startsWith("STRIPPED") && WILD.matcher(m.name()).matches(); }

    /** 挑一個不在海中間的地點，寫成信。沒載入的地方會直接用地形產生器算，不會載入區塊。 */
    void write(Player p, Location water) { plugin.toss(p, water, compose(water)); }

    ItemStack compose(Location water) {
        World w = water.getWorld();
        ConfigurationSection c = plugin.settings().getConfigurationSection("letter");
        List<Integer> d = c.getIntegerList("distance");
        int near = d.size() == 2 ? d.get(0) : 100, far = d.size() == 2 ? d.get(1) : 400, x = 0, z = 0;
        for (int i = 0; i < 60; i++) {
            double a = rng.nextDouble() * Math.PI * 2, r = near + rng.nextDouble() * Math.max(1, far - near);
            x = (int) Math.round(water.getX() + Math.cos(a) * r);
            z = (int) Math.round(water.getZ() + Math.sin(a) * r);
            String b = w.getBiome(x, w.getSeaLevel(), z).getKey().getKey();
            if (!b.contains("ocean") && !b.contains("river") && !keepOut(w.getName(), x, z, 0) && w.getWorldBorder().isInside(new Location(w, x, w.getSeaLevel(), z))) break;
        }
        int id = data.getInt("letters.next", 1);
        data.set("letters.next", id + 1);
        String k = "letters.open." + id;
        data.set(k + ".world", w.getName());
        data.set(k + ".x", x);
        data.set(k + ".z", z);
        List<String> notes = c.getStringList("notes");
        String note = notes.isEmpty() ? "" : notes.get(rng.nextInt(notes.size()));
        data.set(k + ".note", note);
        plugin.changed = true;
        return plugin.items.letter(String.valueOf(id), note, x, z);
    }

    /** config.yml 的 keep-out：「世界 x1 z1 x2 z2」。 */
    private boolean keepOut(String world, int x, int z, int margin) {
        for (String line : plugin.settings().getStringList("keep-out")) if (inside(line, world, x, z, margin)) return true;
        return false;
    }

    static boolean inside(String line, String world, int x, int z, int margin) {
        String[] p = line.trim().split("\\s+");
        if (p.length != 5 || !p[0].equals(world)) return false;
        try {
            int x1 = Integer.parseInt(p[1]), z1 = Integer.parseInt(p[2]), x2 = Integer.parseInt(p[3]), z2 = Integer.parseInt(p[4]);
            return x >= Math.min(x1, x2) - margin && x <= Math.max(x1, x2) + margin && z >= Math.min(z1, z2) - margin && z <= Math.max(z1, z2) + margin;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    /** 每秒：有人帶著信走近就埋箱子；埋好的冒一點粒子提示。 */
    void everySecond() {
        ConfigurationSection open = data.getConfigurationSection("letters.open");
        for (Player p : Bukkit.getOnlinePlayers()) {
            // 箱子被別人挖走了，信也會變成紀念
            if (data.isConfigurationSection("letters.found")) keep(p);
            if (open == null) continue;
            for (ItemStack i : p.getInventory().getContents()) {
                if (i == null || i.getType() != Material.PAPER) continue;
                String kind = plugin.items.kind(i);
                if (!kind.startsWith("letter:")) continue;
                ConfigurationSection l = open.getConfigurationSection(kind.substring(7));
                if (l == null || !p.getWorld().getName().equals(l.getString("world"))) continue;
                if (l.contains("y")) {
                    Location at = new Location(p.getWorld(), l.getInt("bx") + 0.5, l.getInt("top") + 1.1, l.getInt("bz") + 0.5);
                    if (at.distanceSquared(p.getLocation()) < 24 * 24) p.spawnParticle(Particle.WAX_ON, at, 5, 0.35, 0.15, 0.35, 0);
                } else if (Math.hypot(p.getLocation().getX() - l.getInt("x"), p.getLocation().getZ() - l.getInt("z")) < 24) bury(p, l, kind.substring(7));
            }
        }
    }

    private void bury(Player p, ConfigurationSection l, String id) {
        World w = p.getWorld();
        int x0 = l.getInt("x"), z0 = l.getInt("z");
        for (int r = 0; r <= 12; r += 2) for (int dx = -r; dx <= r; dx += 2) for (int dz = -r; dz <= r; dz += 2) {
            if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
            Block hole = hole(w, x0 + dx, z0 + dz);
            if (hole == null) continue;
            fill(hole, id);
            l.set("y", hole.getY());
            l.set("bx", hole.getX());
            l.set("bz", hole.getZ());
            l.set("top", w.getHighestBlockYAt(hole.getX(), hole.getZ(), HeightMap.OCEAN_FLOOR));
            plugin.changed = true;
            Text.send(p, "letter-near");
            return;
        }
        // 這一帶沒有能埋的地方（蓋滿了，或都是海）：箱子直接沖上岸，不動任何方塊
        for (ItemStack i : loot()) plugin.hand(p, i);
        Text.send(p, "letter-ashore");
        done(p, id);
    }

    /** 可以埋的那一格；不行就是 null。 */
    private Block hole(World w, int x, int z) {
        if (!w.isChunkLoaded(x >> 4, z >> 4) || keepOut(w.getName(), x, z, 4)) return null;
        int y = w.getHighestBlockYAt(x, z, HeightMap.OCEAN_FLOOR), deep = 1 + rng.nextInt(3);
        for (int down = 0; down <= deep + 1; down++) if (!earth(w.getBlockAt(x, y - down, z).getType())) return null;
        // 附近 7 格內有任何人造的東西就不埋
        for (int dx = -7; dx <= 7; dx++) for (int dz = -7; dz <= 7; dz++) {
            if (!w.isChunkLoaded((x + dx) >> 4, (z + dz) >> 4)) return null;
            int top = w.getHighestBlockYAt(x + dx, z + dz, HeightMap.WORLD_SURFACE);
            for (int down = 0; down <= 5; down++) if (!natural(w.getBlockAt(x + dx, top - down, z + dz).getType())) return null;
        }
        Block b = w.getBlockAt(x, y - deep, z);
        // 四周也要是實心的，免得箱子露在懸崖邊；不跟別的箱子連在一起
        for (org.bukkit.block.BlockFace f : new org.bukkit.block.BlockFace[]{org.bukkit.block.BlockFace.NORTH, org.bukkit.block.BlockFace.SOUTH, org.bukkit.block.BlockFace.EAST, org.bukkit.block.BlockFace.WEST}) {
            if (!b.getRelative(f).getType().isSolid()) return null;
        }
        return b;
    }

    private List<ItemStack> loot() { return plugin.items.rollAll(plugin.settings().getStringList("letter.loot"), null); }

    private void fill(Block b, String id) {
        b.setType(Material.CHEST);
        Chest c = (Chest) b.getState();
        boolean trap = rng.nextDouble() * 100 < plugin.settings().getDouble("letter.trap-chance", 12);
        c.getPersistentDataContainer().set(tag, PersistentDataType.STRING, (trap ? "trap:" : "good:") + id);
        c.update(true, false);
        if (trap) return;
        Chest placed = (Chest) b.getState();
        java.util.List<Integer> slots = new java.util.ArrayList<>();
        for (int i = 0; i < 27; i++) slots.add(i);
        java.util.Collections.shuffle(slots, rng);
        int n = 0;
        for (ItemStack i : loot()) if (n < 27) placed.getBlockInventory().setItem(slots.get(n++), i);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onOpen(InventoryOpenEvent e) {
        Location at = e.getInventory().getLocation();
        if (at != null && e.getPlayer() instanceof Player p) found(p, at.getBlock());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) { found(e.getPlayer(), e.getBlock()); }

    private void found(Player p, Block b) {
        if (b.getType() != Material.CHEST || !(b.getState() instanceof Chest c)) return;
        String t = c.getPersistentDataContainer().get(tag, PersistentDataType.STRING);
        if (t == null) return;
        c.getPersistentDataContainer().remove(tag);
        c.update(true, false);
        if (t.startsWith("trap:")) {
            Text.send(p, "letter-trap");
            Location at = p.getLocation();
            Bukkit.getScheduler().runTask(plugin, () -> {
                p.closeInventory();
                for (int i = 0; i < 2; i++) at.getWorld().spawn(at.clone().add(rng.nextGaussian(), 0, rng.nextGaussian()), Drowned.class, d -> {
                    d.setPersistent(false);
                    d.setTarget(p);
                });
            });
        } else Text.send(p, "letter-found");
        done(p, t.substring(5));
    }

    /** 找到了：信不收走，變成寫著誰在哪天找到的紀念品，不再發光也不再指路。 */
    private void done(Player p, String id) {
        ConfigurationSection l = data.getConfigurationSection("letters.open." + id);
        if (l == null) return;
        String f = "letters.found." + id;
        data.set(f + ".x", l.getInt("x"));
        data.set(f + ".z", l.getInt("z"));
        data.set(f + ".note", l.getString("note", ""));
        data.set(f + ".who", p.getName());
        data.set(f + ".day", java.time.LocalDate.now().toString());
        data.set("letters.open." + id, null);
        plugin.changed = true;
        keep(p);
    }

    /** 身上已經找到的信換成紀念品，換好就不用再記。 */
    private void keep(Player p) {
        for (int i = 0; i < p.getInventory().getSize(); i++) {
            ItemStack old = p.getInventory().getItem(i);
            if (old == null || old.getType() != Material.PAPER) continue;
            String kind = plugin.items.kind(old);
            ConfigurationSection l = kind.startsWith("letter:") ? data.getConfigurationSection("letters.found." + kind.substring(7)) : null;
            if (l == null) continue;
            String id = kind.substring(7);
            p.getInventory().setItem(i, plugin.items.keepsake(id, l.getString("note", ""), l.getInt("x"), l.getInt("z"), l.getString("who", ""), l.getString("day", "")));
            data.set("letters.found." + id, null);
            plugin.changed = true;
        }
    }
}
