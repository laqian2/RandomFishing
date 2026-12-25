package me.danny.fishing;

import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** 正在發生的一件事：誰釣到的、在哪裡、還有哪些東西活著。 */
final class Scene {
    final Happening what;
    final Player player;
    /** 浮標的位置。 */
    final Location water;
    final Fish.Spot spot;
    /** 這件事生出來、還沒解決的怪。 */
    final Set<UUID> alive = new HashSet<>();
    /** 所有動作都做完了。 */
    boolean played;
    boolean hadBeasts;
    /** 中途死掉就沒有獎品。 */
    boolean died;
    boolean closed;
    /** 怪都解決之後過了幾秒。 */
    int quiet;
    /** 沒有怪的威脅，撐過這麼多秒才算活下來。 */
    int calm = 6;
    /** 魚線已經勾在某隻身上了，一竿只勾一隻。 */
    boolean hooked;
    /** 甩上岸的木桶砸在哪裡。 */
    Location smashed;

    Scene(Happening what, Player player, Location water, Fish.Spot spot) {
        this.what = what;
        this.player = player;
        this.water = water;
        this.spot = spot;
    }

    boolean near(double r) {
        return player.isOnline() && !player.isDead() && player.getWorld().equals(water.getWorld()) && player.getLocation().distanceSquared(water) < r * r;
    }
}
