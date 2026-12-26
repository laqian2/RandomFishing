package me.qian2.fishing;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;

/**
 * 冰洞。洞太小，原版不算開放水域，但冰釣本來就是在小洞裡釣。
 * 條件：水至少兩格深、上面是空的、浮標周圍 5×5 有幾塊冰，其他只能是水或完整的方塊。
 * 陷阱門、告示牌、箱子這些一出現就不算，自動釣魚機才不會變成冰洞。
 */
final class IceHole {
    private static final int ICE = 5, OTHER = 12;

    private IceHole() {}

    static boolean at(Location bobber) {
        Block c = bobber.getBlock();
        if (c.getType() != Material.WATER) c = c.getRelative(BlockFace.DOWN);
        if (c.getType() != Material.WATER || c.getRelative(BlockFace.DOWN).getType() != Material.WATER) return false;
        if (!c.getRelative(0, 1, 0).isEmpty() || !c.getRelative(0, 2, 0).isEmpty()) return false;
        int ice = 0, other = 0;
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) {
            Material m = c.getRelative(x, 0, z).getType();
            if (m == Material.WATER) continue;
            if (ice(m)) ice++;
            else if (!m.isOccluding() || ++other > OTHER) return false;
        }
        return ice >= ICE;
    }

    /** 這個人旁邊有沒有冰，翻「這裡釣得到什麼」時用。 */
    static boolean near(Location at) {
        Block b = at.getBlock();
        for (int y = 0; y >= -2; y--) for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) if (ice(b.getRelative(x, y, z).getType())) return true;
        return false;
    }

    /** 霜冰走過就會化掉，不算。 */
    private static boolean ice(Material m) { return m == Material.ICE || m == Material.PACKED_ICE || m == Material.BLUE_ICE; }
}
