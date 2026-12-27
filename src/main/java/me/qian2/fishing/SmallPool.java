package me.qian2.fishing;

import me.qian2.shared.Sky;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;

/**
 * 小池子：高空（空島和高山頂）和終界地方小、水要自己帶，不用像原版那麼大。
 * 浮標周圍 5×5 裡有 9 格水就夠，深兩格、上面淨空。
 * 旁邊只能是水、完整方塊、樹葉或空氣。陷阱門、柵欄這些一出現就不算，跟冰洞一樣。
 */
final class SmallPool {
    private static final int WATER = 9;

    private SmallPool() {}

    /** 夠不夠高、頭上有沒有遮住。Y 到了 from，或在離地 above 格以上的空島上都算。先看高度，大部分的地方到這裡就結束。 */
    static boolean high(Location at, int from, int above) {
        World w = at.getWorld();
        int y = at.getBlockY();
        if (w.getEnvironment() != World.Environment.NORMAL || y < Math.min(from, w.getSeaLevel() + above) || w.getHighestBlockYAt(at) > y + 1) return false;
        if (y >= from) return true;
        return Sky.afloat(w, at.getBlockX(), y, at.getBlockZ()) >= above;
    }

    static boolean at(Location bobber) {
        Block c = bobber.getBlock();
        if (c.getType() != Material.WATER) c = c.getRelative(BlockFace.DOWN);
        if (c.getType() != Material.WATER || c.getRelative(BlockFace.DOWN).getType() != Material.WATER) return false;
        if (!c.getRelative(0, 1, 0).isEmpty() || !c.getRelative(0, 2, 0).isEmpty()) return false;
        int water = 0;
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) {
            Material m = c.getRelative(x, 0, z).getType();
            if (m == Material.WATER) water++;
            else if (!m.isOccluding() && !m.isAir() && !Tag.LEAVES.isTagged(m)) return false;
        }
        return water >= WATER;
    }
}
