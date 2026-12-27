package me.qian2.fishing;

import me.qian2.shared.Text;
import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.bukkit.entity.WanderingTrader;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.RayTraceResult;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 看著魚販或漁夫時，在快捷欄上面說右鍵會怎樣。手上沒有特殊魚的，同一句十分鐘才說一次，不打擾平常找村民交易的人。 */
final class Tips {
    private static final long AGAIN = 10 * 60000;
    private final FishingPlugin plugin;
    /** 正在看的那句。 */
    private final Map<UUID, String> now = new HashMap<>();
    private final Map<UUID, Long> told = new HashMap<>();

    Tips(FishingPlugin plugin) { this.plugin = plugin; }

    /** 半秒一次。 */
    void tick(int age) {
        if (age % 10 != 0 || !plugin.settings().getBoolean("hints", true)) return;
        for (Player p : plugin.getServer().getOnlinePlayers()) {
            if (p.getGameMode() == GameMode.SPECTATOR) continue;
            ItemStack hand = p.getInventory().getItemInMainHand();
            boolean fish = plugin.items.kind(hand).startsWith("fish:");
            // 說過了又沒拿魚的，連附近都不用找
            if (!fish && !now.containsKey(p.getUniqueId()) && lately(p)) continue;
            String s = say(p, hand, fish);
            String old = now.get(p.getUniqueId());
            if (s == null) {
                // 只提一次的那句讓它自己淡掉
                if (old != null && !old.equals(Text.say("hint-near"))) bar(p, "");
                now.remove(p.getUniqueId());
                continue;
            }
            // 快捷欄的字兩秒多就淡掉，一直看著的要補
            if (s.equals(old) && age % 40 != 0) continue;
            now.put(p.getUniqueId(), s);
            bar(p, "§7" + s);
        }
    }

    private boolean lately(Player p) { return System.currentTimeMillis() - told.getOrDefault(p.getUniqueId(), 0L) < AGAIN; }

    private String say(Player p, ItemStack hand, boolean fish) {
        Entity near = null, faced = null;
        Location eye = p.getEyeLocation();
        double least = 3.5;
        for (Entity e : p.getNearbyEntities(6, 3, 6)) {
            if (!buyer(e)) continue;
            near = e;
            RayTraceResult r = e.getBoundingBox().rayTrace(eye.toVector(), eye.getDirection(), least);
            if (r == null) continue;
            least = r.getHitPosition().distance(eye.toVector());
            faced = e;
        }
        if (faced != null && p.getWorld().rayTraceBlocks(eye, eye.getDirection(), least, FluidCollisionMode.NEVER, true) != null) faced = null;
        boolean open = plugin.fisherman.open();
        if (faced == null) {
            // 拿著魚走到漁夫旁邊，提一次就好
            if (!fish || !(near instanceof Villager) || !open || lately(p)) return null;
            told.put(p.getUniqueId(), System.currentTimeMillis());
            return Text.say("hint-near");
        }
        boolean villager = faced instanceof Villager;
        if (fish && plugin.shop.big(hand)) {
            boolean mount = plugin.settings().getBoolean("trophies", true);
            return villager && !open ? Text.say(mount ? "hint-mount" : "hint-elsewhere") : Text.say(mount ? "hint-big" : "hint-big-sell");
        }
        if (fish && villager && !open) return Text.say("hint-elsewhere");
        if (fish) return Text.say(switch (villager ? plugin.fisherman.way(p) : plugin.stall.way(p, faced)) {
            case TRADE -> "hint-trade";
            case LOCAL -> "hint-local";
            case MIX -> "hint-mix";
            case SHORT -> "hint-short";
            case NONE -> "hint-shop";
        });
        if (!villager) return null;
        String s = open ? "hint-stall" : plugin.fisherman.books() ? "hint-book" : null;
        if (s == null) return null;
        s = Text.say(s);
        if (!s.equals(now.get(p.getUniqueId())) && lately(p)) return null;
        told.put(p.getUniqueId(), System.currentTimeMillis());
        return s;
    }

    private boolean buyer(Entity e) {
        // 奇遇裡扮成漁夫的人有自己的攤子
        if (e.getScoreboardTags().contains("random_encounter")) return false;
        return e instanceof Villager v ? v.getProfession() == Villager.Profession.FISHERMAN && v.isAdult() : e instanceof WanderingTrader && plugin.stall != null && plugin.stall.sells(e);
    }

    void forget(UUID id) {
        now.remove(id);
        told.remove(id);
    }

    private static void bar(Player p, String s) { p.spigot().sendMessage(ChatMessageType.ACTION_BAR, TextComponent.fromLegacyText(s)); }
}
