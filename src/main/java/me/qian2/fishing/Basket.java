package me.qian2.fishing;

import me.qian2.shared.Text;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.MerchantRecipe;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * 拿著魚對魚販右鍵就是賣：交易裡有收這種魚就打開交易；是他這趟想收的地方的魚，換當地特產；其他的湊滿幾種，換一份小東西。
 * 蹲下是做標本用的，蹲著拿普通的魚也照樣收，只是不看交易裡有沒有。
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

    /** 拿著手上這條右鍵會怎樣。 */
    enum Way { TRADE, LOCAL, SHORT, MIX, NONE }

    /** 交易裡有沒有在收這種魚，換完的那格不算。 */
    static boolean traded(FishingPlugin plugin, ItemStack fish, List<MerchantRecipe> trades) {
        String kind = plugin.items.kind(fish);
        for (MerchantRecipe r : trades) if (r.getUses() < r.getMaxUses()) for (ItemStack i : r.getIngredients()) if (plugin.items.kind(i).equals(kind)) return true;
        return false;
    }

    /** 手上這條算哪一組，沒有就是 null。交滿的不算。 */
    private String group(Fish f, List<String> local, Ledger done) {
        for (String k : local) {
            List<String> from = from(k);
            if (done.times("local_" + k) < plugin.trades.getInt("local.times", 2) && f.places().stream().anyMatch(x -> from.contains(x.id()))) return k;
        }
        return null;
    }

    /** 先看交易，再看地方特產，最後才當雜魚。給提示用，不會動到東西。 */
    Way way(Player p, List<String> local, Ledger done, List<MerchantRecipe> trades) {
        ItemStack hand = p.getInventory().getItemInMainHand();
        if (traded(plugin, hand, trades)) return Way.TRADE;
        Fish f = plain(hand);
        if (f == null) return Way.NONE;
        String k = group(f, local, done);
        if (k != null && of(p, k, trades).values().stream().mapToInt(n -> n).sum() >= take("local", 3)) return Way.LOCAL;
        if (!plugin.trades.getString("mix.give", "").isBlank() && done.times("mix") < plugin.trades.getInt("mix.times", 3) && kinds(p, trades).size() >= take("mix", 5)) return Way.MIX;
        return k == null ? Way.NONE : Way.SHORT;
    }

    /** 身上屬於這一組的魚，哪一格拿幾條。交易裡在收的另外留著，手上那條一定算。 */
    private Map<Integer, Integer> of(Player p, String k, List<MerchantRecipe> trades) {
        List<String> from = from(k);
        int need = take("local", 3), held = p.getInventory().getHeldItemSlot();
        Map<Integer, Integer> slots = new LinkedHashMap<>();
        for (int slot : slots(p)) {
            ItemStack i = p.getInventory().getItem(slot);
            Fish x = plain(i);
            if (need <= 0 || x == null || x.places().stream().noneMatch(y -> from.contains(y.id())) || slot != held && traded(plugin, i, trades)) continue;
            int n = Math.min(need, i.getAmount());
            slots.put(slot, n);
            need -= n;
        }
        return slots;
    }

    /** 拿著魚右鍵。收下了就回傳 true，不要再打開交易；沒收就說還差什麼，然後照常打開。 */
    boolean offer(Player p, List<String> local, Ledger done, List<MerchantRecipe> trades) {
        ItemStack hand = p.getInventory().getItemInMainHand();
        if (!plugin.items.kind(hand).startsWith("fish:") || plugin.items.length(hand) > 0) return false;
        boolean sneak = p.isSneaking();
        if (sneak) trades = List.of();
        else if (traded(plugin, hand, trades)) return false;
        Fish f = plain(hand);
        if (f == null) {
            Text.send(p, "basket-rare");
            return false;
        }
        String k = group(f, local, done);
        if (k != null) {
            Map<Integer, Integer> slots = of(p, k, trades);
            int have = slots.values().stream().mapToInt(n -> n).sum(), need = take("local", 3);
            if (have >= need) {
                if (swap(p, slots, give(k))) {
                    done.add("local_" + k);
                    Text.send(p, "local-done", name(k));
                }
                return true;
            }
            // 湊不滿一組，看能不能當雜魚收；也不行就說還差幾條
            if (mix(p, done, false, trades)) return true;
            Text.send(p, "local-short", name(k), need - have);
            return sneak;
        }
        boolean full = local.stream().anyMatch(x -> f.places().stream().anyMatch(y -> from(x).contains(y.id())));
        if (mix(p, done, !full, trades)) return true;
        if (full) Text.send(p, "local-full");
        return sneak;
    }

    /** 不同種的魚各在哪一格。交易裡在收的另外留著。 */
    private Map<String, Integer> kinds(Player p, List<MerchantRecipe> trades) {
        int need = take("mix", 5);
        Map<String, Integer> kinds = new LinkedHashMap<>();
        for (int slot : slots(p)) {
            ItemStack i = p.getInventory().getItem(slot);
            Fish x = plain(i);
            if (x != null && kinds.size() < need && !traded(plugin, i, trades)) kinds.putIfAbsent(x.id(), slot);
        }
        return kinds;
    }

    /** 不同種的魚各一條，湊滿就換。say 是換不成時要不要說原因。 */
    private boolean mix(Player p, Ledger done, boolean say, List<MerchantRecipe> trades) {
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
        Map<String, Integer> kinds = kinds(p, trades);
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
            // 設定裡關掉的地方不用提醒
            if (part(k) != null && part(k).getStringList("from").stream().anyMatch(plugin.shut::contains)) continue;
            if (part(k) == null || from(k).isEmpty()) plugin.getLogger().warning("trades.yml > local > " + k + " 的 from 沒有寫對地點，先跳過｜has no known place in from, skipped");
        }
    }

}
