package me.qian2.fishing;

import me.qian2.shared.Text;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.command.CommandSender;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/**
 * 幸運。跟原版釣魚一樣：玩家的幸運值加上釣竿的海洋的祝福。
 * 藥水、裝備詞條、副手的幸運物都會改玩家的幸運值，所以不管哪個插件給的都算。
 */
record Luck(double value, double rod, double body, double rare, double size, double swap) {
    static final Luck NONE = new Luck(0, 0, 0, 1, 1, 0);

    static Luck of(FishingPlugin plugin, Player p) {
        if (!plugin.settings().getBoolean("luck", true)) return NONE;
        AttributeInstance a = p.getAttribute(Attribute.LUCK);
        ItemStack rod = p.getInventory().getItemInMainHand();
        // 兩手都拿著釣竿時，原版用的是主手那支
        if (rod.getType() != Material.FISHING_ROD) rod = p.getInventory().getItemInOffHand();
        double body = a == null ? 0 : a.getValue(), sea = rod.getType() == Material.FISHING_ROD ? rod.getEnchantmentLevel(Enchantment.LUCK_OF_THE_SEA) : 0;
        double max = number(plugin, "max", 5), n = Math.max(-max, Math.min(max, body + sea));
        return new Luck(n, sea, body, Math.max(0.1, 1 + n * number(plugin, "rare", 0.12)), Math.max(0.1, 1 + n * number(plugin, "size", 0.06)), Math.max(-1, Math.min(1, n * number(plugin, "swap", 0.06))));
    }

    private static double number(FishingPlugin plugin, String key, double normal) { return Math.max(0, plugin.settings().getDouble("luck-effect." + key, normal)); }

    /** 有幾成的威脅換成驚喜；衰的時候反過來。兩個加起來不變。 */
    double threat(double threat, double surprise) { return swap >= 0 ? threat * (1 - swap) : threat + surprise * -swap; }

    double surprise(double threat, double surprise) { return threat + surprise - threat(threat, surprise); }

    /** /fishing luck：現在的幸運和效果。 */
    static void tell(FishingPlugin plugin, CommandSender s) {
        if (!(s instanceof Player p)) return;
        if (!plugin.settings().getBoolean("luck", true)) {
            Text.send(p, "luck-off");
            return;
        }
        Luck l = of(plugin, p);
        Text.send(p, "luck-now", Odds.show(l.value), Odds.show(l.rod), Odds.show(l.body), Odds.show(number(plugin, "max", 5)));
        if (l.value == 0) Text.send(p, "luck-none");
        else Text.send(p, l.value > 0 ? "luck-good" : "luck-bad", percent(l.rare - 1), percent(l.size - 1), percent(l.swap));
    }

    private static String percent(double d) { return String.valueOf(Math.round(Math.abs(d) * 100)); }
}
