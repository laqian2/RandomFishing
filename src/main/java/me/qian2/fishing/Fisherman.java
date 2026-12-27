package me.qian2.fishing;

import me.qian2.shared.Text;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Merchant;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 沒裝商團時的魚販：原版的漁夫村民。蹲下右鍵，或拿著特殊魚、鱗片右鍵，就開魚販的攤子。
 * 平常的右鍵還是原版交易，村民本身完全沒被改動。
 */
final class Fisherman implements Listener {
    /** 每個人各有一批貨，過一陣子換新的。 */
    private record Visit(Merchant shop, Fish wanted, List<String> local, Map<String, Integer> done, long until) implements Basket.Ledger {
        @Override public int times(String what) { return done.getOrDefault(what, 0); }

        @Override public void add(String what) { done.merge(what, 1, Integer::sum); }
    }

    private final FishingPlugin plugin;
    private final Map<UUID, Visit> visits = new HashMap<>();
    private final Map<UUID, Integer> sold = new HashMap<>();

    Fisherman(FishingPlugin plugin) { this.plugin = plugin; }

    /** 沒開攤也賣圖鑑嗎。 */
    boolean books() { return String.valueOf(plugin.settings().get("villager-fishmonger")).equalsIgnoreCase("auto") && plugin.shop.book() != null; }

    /** 拿著手上這條右鍵會怎樣。還沒看過攤子的，不知道他收什麼。 */
    Basket.Way way(Player p) {
        Visit v = visits.get(p.getUniqueId());
        return v == null || v.until < System.currentTimeMillis() ? Basket.Way.NONE : plugin.basket.way(p, v.local, v, v.shop.getRecipes());
    }

    /** auto 是沒裝商團才開；on 一直開；off 關掉。YAML 會把 on 和 off 讀成 true 和 false。 */
    boolean open() {
        String m = String.valueOf(plugin.settings().get("villager-fishmonger")).toLowerCase(java.util.Locale.ROOT);
        return m.equals("on") || m.equals("true") || m.equals("auto") && plugin.stall == null;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onClick(PlayerInteractEntityEvent e) {
        if (!(e.getRightClicked() instanceof Villager v) || v.getProfession() != Villager.Profession.FISHERMAN || !v.isAdult()) return;
        Player p = e.getPlayer();
        // 有沒有開攤都會做標本
        if (p.isSneaking() && plugin.settings().getBoolean("trophies", true) && plugin.shop.big(p.getInventory().getItemInMainHand())) {
            e.setCancelled(true);
            if (e.getHand() == EquipmentSlot.HAND) plugin.shop.mount(p);
            return;
        }
        if (!open()) {
            if (e.getHand() == EquipmentSlot.HAND) plugin.rumors.hear(p);
            bookOnly(e, p);
            return;
        }
        ItemStack hand = p.getInventory().getItemInMainHand();
        String kind = plugin.items.kind(hand);
        if (!p.isSneaking() && !kind.startsWith("fish:") && !kind.equals("scale")) {
            if (e.getHand() == EquipmentSlot.HAND) plugin.rumors.hear(p);
            return;
        }
        // 兩隻手各觸發一次，都要擋，不然副手那次會打開原版交易
        e.setCancelled(true);
        if (e.getHand() != EquipmentSlot.HAND) return;
        Visit now = visits.get(p.getUniqueId());
        if (now == null || now.until < System.currentTimeMillis()) {
            Shop.Shelf s = plugin.shop.stock(true);
            Merchant m = merchant(Text.pick(plugin.trades.getString("name", "魚販 | Fishmonger")));
            m.setRecipes(s.trades());
            now = new Visit(m, s.wanted(), s.local(), new HashMap<>(), System.currentTimeMillis() + Math.max(1, plugin.settings().getLong("villager-restock-minutes", 60)) * 60000L);
            visits.put(p.getUniqueId(), now);
            sold.remove(p.getUniqueId());
        }
        if (plugin.shop.big(hand)) {
            plugin.shop.handIn(p, sold);
            return;
        }
        if (plugin.basket.offer(p, now.local, now, now.shop.getRecipes())) return;
        plugin.shop.refresh(p);
        if (!plugin.basket.tell(p, now.wanted, now.local, now)) plugin.rumors.hear(p);
        p.openMerchant(now.shop, true);
    }

    /** 有商團的時候魚販的生意歸商團，漁夫只賣圖鑑。設成 off 就什麼都不賣。 */
    private void bookOnly(PlayerInteractEntityEvent e, Player p) {
        String m = String.valueOf(plugin.settings().get("villager-fishmonger")).toLowerCase(java.util.Locale.ROOT);
        org.bukkit.inventory.MerchantRecipe r = p.isSneaking() && m.equals("auto") ? plugin.shop.book() : null;
        if (r == null) return;
        e.setCancelled(true);
        if (e.getHand() != EquipmentSlot.HAND) return;
        Merchant shop = merchant(Text.say("book-title"));
        shop.setRecipes(java.util.List.of(r));
        p.openMerchant(shop, true);
    }

    /** 帶標題的寫法已經被標記為舊的，哪天拿掉了就用沒有標題的。 */
    private static Merchant merchant(String title) {
        try {
            return Bukkit.createMerchant(title);
        } catch (NoSuchMethodError e) {
            return Bukkit.createMerchant();
        }
    }

    void clear() {
        visits.clear();
        sold.clear();
    }
}
