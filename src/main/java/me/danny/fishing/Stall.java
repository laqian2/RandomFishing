package me.danny.fishing;

import me.danny.caravan.api.CaravanApi;
import me.danny.caravan.api.CaravanStockEvent;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.entity.WanderingTrader;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 商團裡的魚販。只有裝了 RandomCaravan 2.19 以上才會載入這個類別。 */
final class Stall implements Listener {
    private static final String ID = "fishmonger";
    private final FishingPlugin plugin;
    /** 這趟特別想收的魚。 */
    private String wanted;
    private final Sign sign;
    /** 這趟每人已經交了幾條大魚。 */
    private final Map<UUID, Integer> sold = new HashMap<>();

    private Stall(FishingPlugin plugin) {
        this.plugin = plugin;
        wanted = plugin.data.getString("wanted");
        sign = new Sign(plugin, ID);
    }

    static Stall join(FishingPlugin plugin) {
        // 舊版商團沒有這個，會在這裡丟出 LinkageError
        CaravanStockEvent.getHandlerList();
        Stall s = new Stall(plugin);
        Bukkit.getPluginManager().registerEvents(s, plugin);
        s.sign.find();
        return s;
    }

    void tick(int age) { sign.tick(age, wanted); }

    void clear() { sign.clear(); }

    boolean owns(org.bukkit.entity.Entity e) { return sign.owns(e); }

    ItemStack goods(String what) { return CaravanApi.item(what); }

    /** 商團生出商人之後才貼標籤，所以晚一刻再認。 */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSpawn(CreatureSpawnEvent e) {
        if (e.getEntity() instanceof WanderingTrader t) Bukkit.getScheduler().runTask(plugin, () -> sign.met(t));
    }

    @EventHandler
    public void onStock(CaravanStockEvent e) {
        if (!plugin.settings().getBoolean("fishmonger", true)) return;
        Shop.Shelf s = plugin.shop.stock(e.getTheme() != null && e.getTheme().matches(".*(ocean|beach|river|swamp|mangrove).*"));
        sold.clear();
        wanted = s.wanted() == null ? null : s.wanted().id();
        plugin.data.set("wanted", wanted);
        plugin.changed = true;
        e.addStall(ID, Text.pick(plugin.trades.getString("name", "魚販 | Fishmonger")), s.trades());
    }

    /** 排在商團自己的檢查後面，被通緝鎖住交易的人不會跑到這裡。 */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onClick(PlayerInteractEntityEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || !e.getRightClicked().getScoreboardTags().contains(CaravanStockEvent.TAG + ID)) return;
        Player p = e.getPlayer();
        if (plugin.shop.big(p.getInventory().getItemInMainHand())) {
            e.setCancelled(true);
            plugin.shop.handIn(p, sold);
            return;
        }
        plugin.shop.refresh(p);
        Fish w = wanted == null ? null : plugin.fish.get(wanted);
        if (w != null) Text.send(p, "wants", Text.pick(w.name()));
    }
}
