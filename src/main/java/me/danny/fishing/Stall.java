package me.danny.fishing;

import me.danny.caravan.api.CaravanApi;
import me.danny.caravan.api.CaravanStockEvent;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.WanderingTrader;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 商團裡的魚販，同時來好幾團時每位各記各的。只有裝了 RandomCaravan 2.19 以上才會載入這個類別。 */
final class Stall implements Listener {
    private static final String ID = "fishmonger", TAG = CaravanStockEvent.TAG + ID;
    /** 記得最近幾個營地想收什麼。駐點的商團重開後不會重新進貨，要靠這個認回來。 */
    private static final int CAMPS = 32;
    /** 魚販離營地中心最多幾格。 */
    private static final double NEAR = 16;

    /** 一位魚販：頭上的牌子、特別想收的魚、每人已經交了幾條大魚。 */
    private record Monger(WanderingTrader trader, String wanted, Sign sign, Map<UUID, Integer> sold) {}

    private final FishingPlugin plugin;
    private final Map<UUID, Monger> here = new HashMap<>();

    private Stall(FishingPlugin plugin) { this.plugin = plugin; }

    static Stall join(FishingPlugin plugin) {
        // 舊版商團沒有這個，會在這裡丟出 LinkageError
        CaravanStockEvent.getHandlerList();
        Stall s = new Stall(plugin);
        Bukkit.getPluginManager().registerEvents(s, plugin);
        // 插件比商團晚啟動時，魚販可能已經在場上了，只找這一次
        for (World w : Bukkit.getWorlds()) for (WanderingTrader t : w.getEntitiesByClass(WanderingTrader.class)) s.met(t);
        return s;
    }

    void tick(int age) {
        if (here.isEmpty() || age % 2 != 0) return;
        for (var i = here.values().iterator(); i.hasNext(); ) {
            Monger m = i.next();
            // 他走了或區塊卸載了，牌子馬上收
            if (!m.trader.isValid()) {
                m.sign.clear();
                i.remove();
                continue;
            }
            if (age % 20 == 0) m.sign.look(plugin.fish.get(m.wanted));
            m.sign.follow();
        }
    }

    void clear() {
        for (Monger m : here.values()) m.sign.clear();
        here.clear();
    }

    boolean owns(Entity e) {
        for (Monger m : here.values()) if (m.sign.owns(e)) return true;
        return false;
    }

    ItemStack goods(String what) { return CaravanApi.item(what); }

    /** 商團生出商人之後才貼標籤，所以晚一刻再認。平常不搜尋。 */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSpawn(CreatureSpawnEvent e) {
        if (e.getEntity() instanceof WanderingTrader t) Bukkit.getScheduler().runTask(plugin, () -> met(t));
    }

    /** 是我們的魚販就記下來；不是就回傳 null。 */
    private Monger met(WanderingTrader t) {
        if (!t.isValid() || !t.getScoreboardTags().contains(TAG)) return null;
        return here.computeIfAbsent(t.getUniqueId(), id -> {
            Sign sign = new Sign(plugin, t);
            String w = wanted(t.getLocation());
            Fish f = w == null ? null : plugin.fish.get(w);
            // 貨架上沒有這種魚，就是別人的紀錄
            return new Monger(t, f != null && sign.asks(f) != null ? w : "", sign, new HashMap<>());
        });
    }

    // ==================== 每個營地想收什麼 ====================

    @EventHandler
    public void onStock(CaravanStockEvent e) {
        if (!plugin.settings().getBoolean("fishmonger", true)) return;
        Shop.Shelf s = plugin.shop.stock(e.getTheme() != null && e.getTheme().matches(".*(ocean|beach|river|swamp|mangrove).*"));
        remember(e.getCamp(), s.wanted() == null ? "" : s.wanted().id());
        e.addStall(ID, Text.pick(plugin.trades.getString("name", "魚販 | Fishmonger")), s.trades());
    }

    /** 一行是「x z 魚 世界」，新的在後面。同一個地方只留最新的。世界名稱可能有空格，放最後。 */
    private void remember(Location camp, String fish) {
        List<String> all = new ArrayList<>(plugin.data.getStringList("camps"));
        all.removeIf(l -> away(l, camp) < 1);
        all.add(camp.getBlockX() + " " + camp.getBlockZ() + " " + (fish.isEmpty() ? "-" : fish) + " " + camp.getWorld().getName());
        plugin.data.set("camps", all.size() > CAMPS ? new ArrayList<>(all.subList(all.size() - CAMPS, all.size())) : all);
        plugin.changed = true;
    }

    /** 離這裡最近的營地想收的魚；一樣近就看比較新的。 */
    private String wanted(Location at) {
        String best = null;
        double least = NEAR;
        for (String l : plugin.data.getStringList("camps")) {
            double d = away(l, at);
            if (d > least) continue;
            least = d;
            best = l.split(" ", 4)[2];
        }
        // 1.7 以前全服只記一條
        return best == null ? plugin.data.getString("wanted") : best;
    }

    /** 不同世界或看不懂的一行，當成無限遠。 */
    private static double away(String line, Location at) {
        String[] p = line.split(" ", 4);
        if (p.length < 4 || !p[3].equals(at.getWorld().getName())) return Double.MAX_VALUE;
        try {
            return Math.hypot(Integer.parseInt(p[0]) - at.getBlockX(), Integer.parseInt(p[1]) - at.getBlockZ());
        } catch (NumberFormatException e) {
            return Double.MAX_VALUE;
        }
    }

    // ==================== 交易 ====================

    /** 排在商團自己的檢查後面，被通緝鎖住交易的人不會跑到這裡。 */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onClick(PlayerInteractEntityEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || !(e.getRightClicked() instanceof WanderingTrader t)) return;
        Monger m = met(t);
        if (m == null) return;
        Player p = e.getPlayer();
        if (plugin.shop.big(p.getInventory().getItemInMainHand())) {
            e.setCancelled(true);
            plugin.shop.handIn(p, m.sold);
            return;
        }
        plugin.shop.refresh(p);
        Fish w = plugin.fish.get(m.wanted);
        // 那一格換完了就不用再講
        if (w != null && m.sign.asks(w) != null) Text.send(p, "wants", Text.pick(w.name()));
    }
}
