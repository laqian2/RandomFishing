package me.qian2.fishing;

import me.qian2.shared.Text;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * 拿著魚對魚販蹲下右鍵：他這趟想收的地方的魚，換當地特產；其他的湊滿幾種，換一份小東西。
 * 原版的交易格只認得一種魚，「哪一種都可以」只能用交的。稀有以上和大魚不會被收走。
 */
final class Basket {
    /** 每個人這趟交過幾次。商團的記在存檔裡，漁夫的記在記憶體裡。 */
    interface Ledger {
        int times(String what);

        void add(String what);
    }

    private final FishingPlugin plugin;
    private final Random rng;

    Basket(FishingPlugin plugin, Random rng) {
        this.plugin = plugin;
        this.rng = rng;
    }

    private ConfigurationSection part(String id) { return plugin.trades.getConfigurationSection("local.goods." + id); }

    /** 這趟想收哪幾組地方的魚。 */
    List<String> choose() {
        ConfigurationSection all = plugin.trades.getConfigurationSection("local.goods");
        List<String> left = all == null ? new ArrayList<>() : new ArrayList<>(all.getKeys(false)), out = new ArrayList<>();
        left.removeIf(k -> part(k) == null || from(k).isEmpty() || give(k).isBlank());
        for (int n = plugin.trades.getInt("local.groups", 3); n > 0 && !left.isEmpty(); n--) {
            double[] w = left.stream().mapToDouble(k -> part(k).getDouble("weight", 10)).toArray();
            if (java.util.Arrays.stream(w).noneMatch(x -> x > 0)) break;
            out.add(left.remove(FishingPlugin.pick(w, rng)));
        }
        return out;
    }

    private String give(String id) { return part(id) == null ? "" : part(id).getString("give", ""); }

    /** 這一組的地點，設定裡沒有的就略過。 */
    private List<String> from(String id) { return part(id) == null ? List.of() : part(id).getStringList("from").stream().filter(plugin.places::containsKey).toList(); }

    /** 全名，把每個地點都寫出來。 */
    private String full(String id) { return String.join(Text.mark("book-or"), from(id).stream().map(x -> Text.pick(plugin.places.get(x).name())).toList()); }

    /** 聊天裡用的短名，沒寫就用全名。 */
    private String name(String id) {
        String s = part(id) == null ? "" : Text.pick(part(id).getString("name", ""));
        return s.isEmpty() ? full(id) : s;
    }

    /** 上次跟這個人說了什麼、什麼時候說的。 */
    private record Told(String what, long at) {}

    private final Map<UUID, Told> told = new HashMap<>();
    private static final long AGAIN = 10 * 60000;

    /** 打開交易時講他想收什麼，每種做法一個顏色，細節停在字上看。同樣的話十分鐘內不重複，沒有說就回傳 false。 */
    boolean tell(Player p, Fish wanted, List<String> local, Ledger done) {
        int most = plugin.trades.getInt("local.times", 2);
        List<String> open = local.stream().filter(k -> !from(k).isEmpty() && done.times("local_" + k) < most).toList();
        String fish = wanted == null ? "" : Text.pick(wanted.name()), places = String.join(Text.mark("book-or"), open.stream().map(this::name).toList());
        // 身上有大魚的人才需要知道大魚怎麼處理
        boolean big = plugin.shop.carries(p);
        if (fish.isEmpty() && places.isEmpty() && !big) return false;
        String what = fish + "/" + places + "/" + big;
        long now = System.currentTimeMillis();
        told.values().removeIf(x -> now - x.at > AGAIN);
        Told last = told.get(p.getUniqueId());
        if (last != null && last.what.equals(what)) return false;
        told.put(p.getUniqueId(), new Told(what, now));
        String all = open.isEmpty() ? "" : Text.say("shop-basket-how", take("local", 3)) + "\n§8" + String.join("\n§8", open.stream().map(this::full).toList());
        Guide.wants(p, fish, places, all, big, plugin.settings().getBoolean("trophies", true));
        return true;
    }

    private int take(String what, int normal) { return Math.max(1, Math.min(36, plugin.trades.getInt(what + ".take", normal))); }

    /** 可以這樣交的魚。 */
    private Fish plain(ItemStack i) {
        String kind = plugin.items.kind(i);
        Fish f = kind.startsWith("fish:") ? plugin.fish.get(kind.substring(5)) : null;
        return f == null || plugin.items.length(i) > 0 || f.rarity().ordinal() > Fish.Rarity.UNCOMMON.ordinal() ? null : f;
    }

    /** 蹲下拿著魚。有處理就回傳 true，不要再打開交易。 */
    boolean offer(Player p, List<String> local, Ledger done) {
        ItemStack hand = p.getInventory().getItemInMainHand();
        if (!p.isSneaking() || !plugin.items.kind(hand).startsWith("fish:") || plugin.items.length(hand) > 0) return false;
        Fish f = plain(hand);
        if (f == null) {
            Text.send(p, "basket-rare");
            return true;
        }
        boolean mine = false, full = false;
        for (String k : local) {
            List<String> from = from(k);
            if (f.places().stream().noneMatch(x -> from.contains(x.id()))) continue;
            mine = true;
            if (done.times("local_" + k) >= plugin.trades.getInt("local.times", 2)) {
                full = true;
                continue;
            }
            int need = take("local", 3);
            Map<Integer, Integer> slots = new LinkedHashMap<>();
            for (int slot : slots(p)) {
                ItemStack i = p.getInventory().getItem(slot);
                Fish x = plain(i);
                if (need <= 0 || x == null || x.places().stream().noneMatch(y -> from.contains(y.id()))) continue;
                int n = Math.min(need, i.getAmount());
                slots.put(slot, n);
                need -= n;
            }
            if (need > 0) {
                // 湊不滿一組，看能不能當雜魚收；也不行就說還差幾條
                if (mix(p, done, false)) return true;
                Text.send(p, "local-short", name(k), need);
                return true;
            }
            if (swap(p, slots, give(k))) {
                done.add("local_" + k);
                Text.send(p, "local-done", name(k));
            }
            return true;
        }
        if (mix(p, done, !full)) return true;
        if (mine) Text.send(p, "local-full");
        return true;
    }

    /** 不同種的魚各一條，湊滿就換。say 是換不成時要不要說原因。 */
    private boolean mix(Player p, Ledger done, boolean say) {
        String give = plugin.trades.getString("mix.give", "");
        if (give.isBlank()) {
            if (say) Text.send(p, "mix-off");
            return false;
        }
        if (done.times("mix") >= plugin.trades.getInt("mix.times", 3)) {
            if (say) Text.send(p, "mix-full");
            return false;
        }
        int need = take("mix", 5);
        Map<String, Integer> kinds = new LinkedHashMap<>();
        for (int slot : slots(p)) {
            Fish x = plain(p.getInventory().getItem(slot));
            if (x != null && kinds.size() < need) kinds.putIfAbsent(x.id(), slot);
        }
        if (kinds.size() < need) {
            if (say) Text.send(p, "mix-short", need, need - kinds.size());
            return false;
        }
        Map<Integer, Integer> slots = new LinkedHashMap<>();
        for (int slot : kinds.values()) slots.put(slot, 1);
        if (swap(p, slots, give)) {
            done.add("mix");
            Text.send(p, "mix-done", need);
        }
        return true;
    }

    /** 手上的先算，再照背包順序。副手和裝備格不碰。 */
    private static List<Integer> slots(Player p) {
        List<Integer> l = new ArrayList<>();
        l.add(p.getInventory().getHeldItemSlot());
        for (int i = 0; i < 36; i++) if (i != p.getInventory().getHeldItemSlot()) l.add(i);
        return l;
    }

    /** 先把東西做出來再收魚，做不出來就不能拿走人家的魚。 */
    private boolean swap(Player p, Map<Integer, Integer> slots, String give) {
        List<ItemStack> got = plugin.items.rollAll(List.of(give), null);
        if (got.isEmpty()) {
            Text.send(p, "big-no");
            return false;
        }
        slots.forEach((slot, n) -> {
            ItemStack i = p.getInventory().getItem(slot);
            i.setAmount(i.getAmount() - n);
            p.getInventory().setItem(slot, i.getAmount() <= 0 ? null : i);
        });
        for (ItemStack i : got) plugin.hand(p, i);
        p.playSound(p.getLocation(), "minecraft:entity.wandering_trader.yes", 1f, 1f);
        return true;
    }

    /** 設定檔有寫錯的先在後台講，不用等到有人來換。 */
    void check() {
        told.clear();
        ConfigurationSection all = plugin.trades.getConfigurationSection("local.goods");
        if (all != null) for (String k : all.getKeys(false)) {
            if (part(k) == null || from(k).isEmpty()) plugin.getLogger().warning("trades.yml > local > " + k + " 的 from 沒有寫對地點，先跳過｜has no known place in from, skipped");
        }
    }

}
