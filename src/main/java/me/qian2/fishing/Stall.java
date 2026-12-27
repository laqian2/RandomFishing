package me.qian2.fishing;

import me.qian2.shared.Text;
import me.qian2.caravan.api.CaravanApi;
import me.qian2.caravan.api.CaravanStockEvent;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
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

/** 商團裡的魚販，同時來好幾團時每位各記各的。只有裝了 RandomCaravan 2.27.3 以上才會載入這個類別。 */
final class Stall implements Listener {
    private static final String ID = "fishmonger", TAG = CaravanStockEvent.TAG + ID;
    /** 記得最近幾趟。不在場上的超過這麼多，最舊的就忘掉。 */
    private static final int VISITS = 100;
    /** 1.8.0 的魚販離營地中心最多幾格。 */
    private static final double NEAR = 16;

    /**
     * 一位魚販。visit 是這一趟的編號，寫在商團的代號裡，跟著貨架走：
     * 趕路的商隊走遠再遇到、駐點重開，都是換一個新的商人，但編號一樣。想收什麼、每人交了幾條大魚都記在編號底下。
     */
    private record Monger(WanderingTrader trader, String visit, Sign sign) {}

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
            if (age % 20 == 0) m.sign.look(wanted(m.visit));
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
        Monger known = here.get(t.getUniqueId());
        if (known != null || !t.isValid()) return known;
        for (String tag : t.getScoreboardTags()) {
            if (!tag.startsWith(TAG)) continue;
            String visit = tag.length() > TAG.length() + 1 ? tag.substring(TAG.length() + 1) : before(t.getLocation());
            Monger m = new Monger(t, visit, new Sign(plugin, t));
            here.put(t.getUniqueId(), m);
            return m;
        }
        return null;
    }

    // ==================== 每一趟記的事 ====================

    @EventHandler
    public void onStock(CaravanStockEvent e) {
        if (!plugin.settings().getBoolean("fishmonger", true)) return;
        Shop.Shelf s = plugin.shop.stock(e.getTheme() != null && e.getTheme().matches(".*(ocean|beach|river|swamp|mangrove).*"));
        // 用時間當編號，舊的排前面
        long now = System.currentTimeMillis();
        while (plugin.data.contains("visits." + Long.toString(now, 36))) now++;
        String visit = Long.toString(now, 36);
        plugin.data.set("visits." + visit + ".wants", s.wanted() == null ? "" : s.wanted().id());
        plugin.data.set("visits." + visit + ".local", s.local());
        plugin.changed = true;
        forget();
        e.addStall(ID + "_" + visit, Text.pick(plugin.trades.getString("name", "魚販 | Fishmonger")), s.trades());
    }

    private void forget() {
        ConfigurationSection all = plugin.data.getConfigurationSection("visits");
        if (all == null) return;
        List<String> old = new ArrayList<>(all.getKeys(false));
        for (Monger m : here.values()) old.remove(m.visit);
        old.sort(null);
        for (int i = 0; i < old.size() - VISITS; i++) all.set(old.get(i), null);
    }

    /** 這趟特別想收的魚，沒有就是 null。 */
    private Fish wanted(String visit) { return plugin.fish.get(plugin.data.getString("visits." + visit + ".wants", "")); }

    /** 這趟想收哪些地方的魚。1.15.0 以前進的貨沒有記，現在補抽。 */
    private List<String> local(String visit) {
        String k = "visits." + visit + ".local";
        if (!plugin.data.contains(k)) {
            plugin.data.set(k, plugin.basket.choose());
            plugin.changed = true;
        }
        return plugin.data.getStringList(k);
    }

    private Basket.Ledger ledger(String visit, Player p) {
        String path = "visits." + visit + ".gave." + p.getUniqueId() + ".";
        return new Basket.Ledger() {
            @Override
            public int times(String what) { return plugin.data.getInt(path + what); }

            @Override
            public void add(String what) {
                plugin.data.set(path + what, times(what) + 1);
                plugin.changed = true;
            }
        };
    }

    // ---- 1.8.0 進的貨沒有編號，用位置認

    /** 給他補一個編號。商團換貨以後就用不到了。 */
    private String before(Location at) {
        String visit = "0_" + at.getBlockX() + "_" + at.getBlockZ();
        if (plugin.data.contains("visits." + visit)) return visit;
        String fish = camp(at);
        plugin.data.set("visits." + visit + ".wants", fish == null ? "" : fish);
        plugin.changed = true;
        return visit;
    }

    /** 離這裡最近的營地想收的魚；一樣近就看比較新的。 */
    private String camp(Location at) {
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

    /** 是不是魚販。 */
    boolean sells(Entity e) { return here.containsKey(e.getUniqueId()); }

    /** 拿著手上這條右鍵會怎樣。 */
    Basket.Way way(Player p, Entity e) {
        Monger m = here.get(e.getUniqueId());
        return m == null ? Basket.Way.NONE : plugin.basket.way(p, local(m.visit), ledger(m.visit, p), m.trader.getRecipes());
    }

    // ==================== 交易 ====================

    /** 排在商團自己的檢查後面，被通緝鎖住交易的人不會跑到這裡。 */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onClick(PlayerInteractEntityEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || !(e.getRightClicked() instanceof WanderingTrader t)) return;
        Monger m = met(t);
        if (m == null) return;
        Player p = e.getPlayer();
        if (plugin.shop.mount(p)) {
            e.setCancelled(true);
            return;
        }
        if (plugin.shop.big(p.getInventory().getItemInMainHand())) {
            e.setCancelled(true);
            String path = "visits." + m.visit + ".big." + p.getUniqueId();
            int had = plugin.data.getInt(path);
            Map<UUID, Integer> sold = new HashMap<>(Map.of(p.getUniqueId(), had));
            plugin.shop.handIn(p, sold);
            if (sold.get(p.getUniqueId()) != had) {
                plugin.data.set(path, sold.get(p.getUniqueId()));
                plugin.changed = true;
            }
            return;
        }
        List<String> local = local(m.visit);
        Basket.Ledger done = ledger(m.visit, p);
        if (plugin.basket.offer(p, local, done, t.getRecipes())) {
            e.setCancelled(true);
            return;
        }
        plugin.shop.refresh(p);
        plugin.shop.renew(t);
        Fish w = wanted(m.visit);
        // 那一格換完了就不用再講。一次只說一件事，想收的講過了才講傳聞
        if (!plugin.basket.tell(p, w != null && m.sign.asks(w) != null ? w : null, local, done)) plugin.rumors.hear(p);
    }
}
