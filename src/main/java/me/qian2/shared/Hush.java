package me.qian2.shared;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.metadata.MetadataValue;
import org.bukkit.plugin.Plugin;

/**
 * 不同插件的人物不要搶話。誰閒聊了一句，就在聽到的玩家身上記下時間，其他插件開口前先看一眼。
 * 只放在記憶體裡，對方沒裝或太舊就等於沒有這回事。
 */
public final class Hush {
    private static final String KEY = "random_small_talk";
    private static final double HEARS = 16 * 16;

    private Hush() {}

    /** 這裡剛有人閒聊。 */
    public static void spoke(Plugin by, Location at) {
        FixedMetadataValue now = new FixedMetadataValue(by, System.currentTimeMillis());
        for (Player p : at.getWorld().getPlayers()) if (p.getLocation().distanceSquared(at) < HEARS) p.setMetadata(KEY, now);
    }

    /** 這附近有人在 seconds 秒內聽過別的插件的人物閒聊。自己的不算，自己有自己的間隔。 */
    public static boolean busy(Plugin me, Location at, double seconds) {
        long since = System.currentTimeMillis() - (long) (seconds * 1000);
        for (Player p : at.getWorld().getPlayers()) if (p.getLocation().distanceSquared(at) < HEARS) for (MetadataValue v : p.getMetadata(KEY)) if (v.getOwningPlugin() != me && v.asLong() > since) return true;
        return false;
    }
}
