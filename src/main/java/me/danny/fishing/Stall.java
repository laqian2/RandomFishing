package me.danny.fishing;

import me.danny.caravan.api.CaravanApi;
import me.danny.caravan.api.CaravanStockEvent;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.MerchantRecipe;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/** 商團裡的魚販。只有裝了 RandomCaravan 2.18 以上才會載入這個類別。 */
final class Stall implements Listener {
    private static final String ID = "fishmonger";
    private final FishingPlugin plugin;
    private final Random rng;
    /** 這趟特別想收的魚，只要一半數量。 */
    private String wanted;
    /** 這趟每人已經交了幾條大魚。 */
    private final Map<UUID, Integer> sold = new HashMap<>();

    Stall(FishingPlugin plugin, Random rng) {
        this.plugin = plugin;
        this.rng = rng;
        wanted = plugin.data.getString("wanted");
    }

    ItemStack goods(String what) { return CaravanApi.item(what); }

    @EventHandler
    public void onStock(CaravanStockEvent e) {
        if (!plugin.settings().getBoolean("fishmonger", true)) return;
        boolean sea = e.getTheme() != null && e.getTheme().matches(".*(ocean|beach|river|swamp|mangrove).*");
        sold.clear();
        ConfigurationSection c = plugin.trades;
        Fish want = choose(rng.nextInt(3) == 0 ? Fish.Rarity.UNCOMMON : Fish.Rarity.COMMON);
        wanted = want == null ? null : want.id();
        plugin.data.set("wanted", wanted);
        plugin.changed = true;
        List<Map<?, ?>> lines = new ArrayList<>(c.getMapList("trades"));
        List<MerchantRecipe> out = new ArrayList<>();
        int most = c.getInt("offers", 9) + (sea ? c.getInt("offers-by-the-sea", 3) : 0);
        boolean used = false;
        while (out.size() < most && !lines.isEmpty()) {
            double[] w = lines.stream().mapToDouble(m -> !sea && Boolean.TRUE.equals(m.get("sea")) ? 0 : m.get("weight") instanceof Number n ? n.doubleValue() : 10).toArray();
            if (java.util.Arrays.stream(w).sum() <= 0) break;
            Map<?, ?> m = lines.remove(FishingPlugin.pick(w, rng));
            try {
                boolean here = !used && want != null && String.valueOf(m.get("take")).startsWith(want.rarity().key() + " ");
                MerchantRecipe r = recipe(m, here ? want : null);
                if (r == null) continue;
                // 特別想收的排第一個
                if (here) out.add(0, r);
                else out.add(r);
                used |= here;
            } catch (RuntimeException x) {
                plugin.getLogger().warning("trades.yml 有一行看不懂，先跳過｜Skipped a line: " + m + " (" + x.getMessage() + ")");
            }
        }
        e.addStall(ID, Text.pick(c.getString("name", "魚販 | Fishmonger")), out);
    }

    /** take 是「common 4」「fish:moonfish 2」「scale 3」，兩樣用 + 接起來。 */
    private MerchantRecipe recipe(Map<?, ?> m, Fish want) {
        List<ItemStack> got = plugin.items.roll(String.valueOf(m.get("give")));
        // 商團關掉了這類商品，這格就不擺
        if (got.isEmpty()) return null;
        MerchantRecipe r = new MerchantRecipe(got.get(0), 0, m.get("times") instanceof Number n ? n.intValue() : 2, false, 0, 0f);
        String[] costs = String.valueOf(m.get("take")).split("\\+");
        for (int i = 0; i < Math.min(2, costs.length); i++) r.addIngredient(cost(costs[i].trim(), i == 0 ? want : null));
        return r;
    }

    /** 魚種太多，隨便挑會湊不到。大多從全服最近釣過的裡面挑。 */
    private Fish choose(Fish.Rarity rarity) {
        List<Fish> all = plugin.fish.values().stream().filter(f -> f.rarity() == rarity).toList();
        java.util.Set<String> recent = plugin.records.recent();
        List<Fish> known = all.stream().filter(f -> recent.contains(f.id())).toList();
        if (!known.isEmpty() && rng.nextDouble() * 100 < plugin.trades.getDouble("recent-share", 80)) all = known;
        return all.isEmpty() ? null : all.get(rng.nextInt(all.size()));
    }

    private ItemStack cost(String text, Fish want) {
        String[] p = text.split("\\s+");
        int n = p.length > 1 ? Integer.parseInt(p[1]) : 1;
        ItemStack i;
        if (p[0].equals("scale")) i = plugin.items.scale();
        else if (p[0].startsWith("fish:")) i = plugin.items.fish(plugin.fish.get(p[0].substring(5)));
        else {
            Fish.Rarity rarity = Fish.Rarity.valueOf(p[0].toUpperCase(java.util.Locale.ROOT));
            Fish f = want != null ? want : choose(rarity);
            if (f == null) throw new IllegalArgumentException("沒有這種稀有度的魚｜no fish of this rarity");
            i = plugin.items.fish(f);
            if (want != null) n = (n + 1) / 2;
        }
        i.setAmount(Math.max(1, Math.min(i.getMaxStackSize(), n)));
        return i;
    }

    // ==================== 交大魚 ====================

    /** 排在商團自己的檢查後面，被通緝鎖住交易的人不會跑到這裡。 */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onClick(PlayerInteractEntityEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || !e.getRightClicked().getScoreboardTags().contains(CaravanStockEvent.TAG + ID)) return;
        Player p = e.getPlayer();
        ItemStack hand = p.getInventory().getItemInMainHand();
        double cm = plugin.items.length(hand);
        String kind = plugin.items.kind(hand);
        Fish f = cm > 0 && kind.startsWith("fish:") ? plugin.fish.get(kind.substring(5)) : null;
        if (f == null) {
            refresh(p);
            Fish w = wanted == null ? null : plugin.fish.get(wanted);
            if (w != null) Text.send(p, "wants", Text.pick(w.name()));
            return;
        }
        e.setCancelled(true);
        int most = plugin.trades.getInt("big.per-visit", 3), done = sold.getOrDefault(p.getUniqueId(), 0);
        if (done >= most) {
            Text.send(p, "big-enough", most);
            return;
        }
        List<String> prize = prize(plugin.trades.getMapList("big.prizes"), f.grade(cm) + plugin.trades.getDouble("big.bonus." + f.rarity().key(), 0));
        List<ItemStack> got = plugin.items.rollAll(prize, null);
        // 做不出獎品就不能收走人家的魚
        if (got.isEmpty()) {
            Text.send(p, "big-no");
            return;
        }
        hand.setAmount(hand.getAmount() - 1);
        sold.put(p.getUniqueId(), done + 1);
        for (ItemStack i : got) plugin.hand(p, i);
        Text.send(p, "big-sold", Text.pick(f.name()), cm);
        p.playSound(p.getLocation(), "minecraft:entity.wandering_trader.yes", 1f, 1f);
    }

    /** 改過魚的名字、說明或語言之後，舊的魚會對不上交易。打開魚販前換成現在的樣子。 */
    private void refresh(Player p) {
        for (int i = 0; i < p.getInventory().getSize(); i++) {
            ItemStack old = p.getInventory().getItem(i);
            String kind = plugin.items.kind(old);
            if (!kind.startsWith("fish:") && !kind.equals("scale") || plugin.items.length(old) > 0) continue;
            Fish f = kind.equals("scale") ? null : plugin.fish.get(kind.substring(5));
            if (f == null && !kind.equals("scale")) continue;
            ItemStack now = f == null ? plugin.items.scale() : plugin.items.fish(f);
            if (now.isSimilar(old)) continue;
            now.setAmount(old.getAmount());
            p.getInventory().setItem(i, now);
        }
    }

    /** 從最高的門檻往下找。 */
    static List<String> prize(List<Map<?, ?>> prizes, double grade) {
        Map<?, ?> best = null;
        double at = -1;
        for (Map<?, ?> m : prizes) if (m.get("from") instanceof Number n && n.doubleValue() <= grade && n.doubleValue() > at) {
            best = m;
            at = n.doubleValue();
        }
        return best == null || !(best.get("give") instanceof List<?> l) ? List.of() : l.stream().map(String::valueOf).toList();
    }

    static Stall join(FishingPlugin plugin, Random rng) {
        Stall s = new Stall(plugin, rng);
        Bukkit.getPluginManager().registerEvents(s, plugin);
        return s;
    }
}
