package me.danny.fishing;

import org.bukkit.entity.Entity;
import org.bukkit.entity.FishHook;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerFishEvent;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;

/**
 * 浮標在 Paper 和 Spigot 上做法不同的地方，都在這裡。
 * Paper 有現成的寫法；Spigot 沒有，要直接問伺服器。問不到就少那個效果，其他照常。
 */
final class Bobber {
    /** 魚靠近時伺服器自己會通知，不用去看。只有 Paper 會。 */
    final boolean told = Arrays.stream(PlayerFishEvent.State.values()).anyMatch(Bobber::lured);
    private final FishingPlugin plugin;
    private Method handle;
    private Field left;
    private boolean blind, noLine;

    Bobber(FishingPlugin plugin) { this.plugin = plugin; }

    static boolean lured(PlayerFishEvent.State s) { return s.name().equals("LURED"); }

    /** 魚開始靠近這個浮標了沒。只給場上的浮標用。 */
    boolean near(FishHook hook) {
        if (blind) return false;
        try {
            if (handle == null) {
                handle = hook.getClass().getMethod("getHandle");
                left = handle.getReturnType().getDeclaredField("timeUntilHooked");
                left.setAccessible(true);
            }
            return left.getInt(handle.invoke(hook)) > 0;
        } catch (ReflectiveOperationException | RuntimeException e) {
            blind = true;
            plugin.getLogger().warning("這個版本看不到魚靠近，徵兆會等到咬鉤才出現｜Signs will only show at the bite on this version: " + e);
            return false;
        }
    }

    /** 從這個人手上拋出一個新的浮標。做不到就是 null。 */
    FishHook cast(Player p) {
        if (noLine) return null;
        try {
            return p.launchProjectile(FishHook.class);
        } catch (IllegalArgumentException spigot) {
            try {
                return byHand(p);
            } catch (ReflectiveOperationException | RuntimeException e) {
                noLine = true;
                plugin.getLogger().warning("這個版本不能把魚線勾在生物身上，先略過｜The line can't stay hooked to creatures on this version: " + e);
                return null;
            }
        }
    }

    private static FishHook byHand(Player p) throws ReflectiveOperationException {
        Object who = p.getClass().getMethod("getHandle").invoke(p);
        Object world = who.getClass().getMethod("level").invoke(who);
        Class<?> type = Class.forName("net.minecraft.world.entity.projectile.FishingHook", true, who.getClass().getClassLoader());
        for (Constructor<?> c : type.getConstructors()) {
            Class<?>[] a = c.getParameterTypes();
            // 人、世界、海洋祝福、魚餌附魔
            if (a.length != 4 || !a[0].isInstance(who) || !a[1].isInstance(world)) continue;
            Object hook = c.newInstance(who, world, 0, 0);
            Method add = Arrays.stream(world.getClass().getMethods()).filter(m -> m.getName().equals("addFreshEntity") && m.getParameterCount() == 1).findFirst().orElseThrow(NoSuchMethodException::new);
            if (!Boolean.TRUE.equals(add.invoke(world, hook))) return null;
            return (FishHook) (Entity) type.getMethod("getBukkitEntity").invoke(hook);
        }
        throw new NoSuchMethodException("FishingHook");
    }
}
