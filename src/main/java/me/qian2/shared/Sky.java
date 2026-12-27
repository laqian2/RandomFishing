package me.qian2.shared;

import org.bukkit.HeightMap;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.World;

import java.util.EnumSet;
import java.util.Set;

/**
 * 有空島的世界，最高的方塊不一定是地面。這裡分得出浮在半空的島和真正的山：
 * 底下空著、往旁邊看得到天的是島；山洞往旁邊看是石頭。
 * 平常的地形比一次高度就結束，頭上真的有東西時才往下找。只看已經載入的區塊。
 */
public final class Sky {
    /** 比人高多少才值得往下找、底下要空幾格才算浮著、往旁邊看多遠、最厚幾格。 */
    private static final int OVER = 12, GAP = 8, SIDE = 64, THICK = 64;
    private static final Set<Material> EARTH = EnumSet.noneOf(Material.class);
    /** 山上也有，但人也常拿來蓋平台，只有這些不能算是島。 */
    private static final Set<Material> MAYBE = EnumSet.of(Material.WATER, Material.LAVA, Material.COBBLESTONE, Material.MOSSY_COBBLESTONE, Material.OBSIDIAN, Material.SNOW_BLOCK, Material.PACKED_ICE);

    private Sky() {}

    /**
     * 站在 near 這個高度的人，(x, z) 的地面在哪一格。沒有空島擋在上面時就是最高的方塊。
     * leaves 是樹葉也算。區塊要先載入。
     */
    public static int top(World w, int x, int z, double near, boolean leaves) {
        int top = w.getHighestBlockYAt(x, z, leaves ? HeightMap.MOTION_BLOCKING : HeightMap.MOTION_BLOCKING_NO_LEAVES);
        if (top <= near + OVER || w.getEnvironment() != World.Environment.NORMAL) return top;
        // 島可能不只一層
        for (int i = 0; i < 4 && top > near + OVER; i++) {
            int under = under(w, x, top, z, leaves);
            if (under == NONE) break;
            top = under;
        }
        return top;
    }

    /** 這一格所在的地浮在多高：離底下的地面幾格。不是浮著的就是 0。 */
    public static int afloat(World w, int x, int y, int z) {
        if (w.getEnvironment() != World.Environment.NORMAL) return 0;
        int under = below(w, x, y, z, false);
        return under == NONE ? 0 : y - under;
    }

    private static final int NONE = Integer.MIN_VALUE;

    /** 同一柱在找營地的那一刻會問好幾次，記四分之一秒。 */
    private static final long[] ASKED = new long[4096], FRESH = new long[4096];
    private static final int[] UNDER = new int[4096];

    private static int under(World w, int x, int y, int z, boolean leaves) {
        long key = ((long) x & 0x3ffffff) << 38 | ((long) z & 0x3ffffff) << 12 | (y & 0x3ff) << 2 | (w.getName().hashCode() & 1) << 1 | (leaves ? 1 : 0), now = System.nanoTime();
        int at = (int) ((key * 0x9E3779B97F4A7C15L) >>> 52);
        if (ASKED[at] == key && FRESH[at] - now > 0) return UNDER[at];
        UNDER[at] = below(w, x, y, z, leaves);
        ASKED[at] = key;
        FRESH[at] = now + 250_000_000L;
        return UNDER[at];
    }

    /** 從 y 往下穿過這塊地，底下是空的就回傳更下面那層地面；是實心的山、山洞或人蓋的就是 NONE。 */
    private static int below(World w, int x, int y, int z, boolean leaves) {
        int floor = w.getMinHeight(), gap = 0, solid = 0;
        boolean earth = false;
        for (; y > floor; y--) {
            Material m = w.getType(x, y, z);
            boolean leaf = Tag.LEAVES.isTagged(m);
            if (m.isSolid() && !leaf || m == Material.WATER || m == Material.LAVA || leaf && leaves && gap >= GAP) {
                if (gap >= GAP && earth) return open(w, x, y + gap / 2 + 1, z) ? y : NONE;
                // 人蓋的平台和屋頂照舊算地面，才不會跑到機器底下
                if (!natural(m)) return NONE;
                if (++solid > THICK) return NONE;
                earth |= !MAYBE.contains(m);
                gap = 0;
            } else gap++;
        }
        return NONE;
    }

    /** 看過的地方記一秒，找營地時同一帶會問上千次。4×4×8 格算同一處。 */
    private static final long[] SEEN = new long[512], UNTIL = new long[512];
    private static final boolean[] OPEN = new boolean[512];

    /** 往四邊平平看出去，走得到露天的地方。 */
    private static boolean open(World w, int x, int y, int z) {
        long key = ((long) (x >> 2) & 0xffffff) << 40 | ((long) (z >> 2) & 0xffffff) << 16 | (y >> 3 & 0xff) << 8 | w.getName().hashCode() & 0xff, now = System.nanoTime();
        int at = (int) ((key * 0x9E3779B97F4A7C15L) >>> 55);
        if (SEEN[at] == key && UNTIL[at] - now > 0) return OPEN[at];
        SEEN[at] = key;
        UNTIL[at] = now + 1_000_000_000L;
        return OPEN[at] = look(w, x, y, z);
    }

    private static boolean look(World w, int x, int y, int z) {
        for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) for (int i = 2; i <= SIDE; i += 2) {
            int px = x + d[0] * i, pz = z + d[1] * i;
            if (!w.isChunkLoaded(px >> 4, pz >> 4) || w.getType(px, y, pz).isOccluding()) break;
            if (w.getHighestBlockYAt(px, pz, HeightMap.MOTION_BLOCKING) <= y) return true;
        }
        return false;
    }

    private static boolean natural(Material m) {
        if (EARTH.isEmpty()) for (Material k : Material.values()) {
            if (k.isLegacy() || !k.isBlock()) continue;
            String n = k.name();
            if (Tag.DIRT.isTagged(k) || Tag.BASE_STONE_OVERWORLD.isTagged(k) || Tag.SAND.isTagged(k) || Tag.LEAVES.isTagged(k) || Tag.LOGS.isTagged(k) && !n.startsWith("STRIPPED") || Tag.ICE.isTagged(k)
                    || n.endsWith("_ORE") || n.endsWith("TERRACOTTA") && !n.contains("GLAZED") || n.startsWith("RAW_") || Set.of("GRASS_BLOCK", "DIRT", "COARSE_DIRT", "ROOTED_DIRT", "PODZOL", "MYCELIUM", "MUD", "STONE", "GRANITE", "DIORITE", "ANDESITE", "SAND", "RED_SAND", "ICE", "PACKED_ICE", "BLUE_ICE", "SMOOTH_SANDSTONE", "SMOOTH_RED_SANDSTONE", "WATER", "LAVA", "GRAVEL", "CLAY", "SNOW", "SNOW_BLOCK", "POWDER_SNOW", "SANDSTONE", "RED_SANDSTONE", "CALCITE",
                    "DRIPSTONE_BLOCK", "POINTED_DRIPSTONE", "COBBLESTONE", "MOSSY_COBBLESTONE", "MOSS_BLOCK", "PALE_MOSS_BLOCK", "MAGMA_BLOCK", "OBSIDIAN", "BASALT", "SMOOTH_BASALT", "AMETHYST_BLOCK", "BEE_NEST", "PUMPKIN", "MELON",
                    "BROWN_MUSHROOM_BLOCK", "RED_MUSHROOM_BLOCK", "MUSHROOM_STEM", "MANGROVE_ROOTS", "CACTUS", "BAMBOO", "BIG_DRIPLEAF", "DIRT_PATH", "FARMLAND").contains(n)) EARTH.add(k);
        }
        return EARTH.contains(m);
    }
}
