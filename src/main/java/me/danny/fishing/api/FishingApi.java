package me.danny.fishing.api;

import me.danny.fishing.FishingPlugin;
import org.bukkit.Bukkit;

/** 給其他插件用的。 For other plugins. */
public final class FishingApi {
    private FishingApi() {}

    /**
     * 一句傳聞，說這幾天哪裡魚多，照伺服器的語言。沒有的時候是 null。只能在主執行緒呼叫。
     * One line of gossip about where fish are plentiful these days, in the server's language, or null. Main thread only.
     */
    public static String rumor() { return Bukkit.getPluginManager().getPlugin("RandomFishing") instanceof FishingPlugin p && p.isEnabled() ? p.rumor() : null; }
}
