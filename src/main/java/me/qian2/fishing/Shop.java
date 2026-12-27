package me.qian2.fishing;

import me.qian2.shared.Text;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.MerchantRecipe;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/** 魚販的貨和收大魚。商團裡的和漁夫村民共用這裡，不碰商團的類別。 */
final class Shop {
    /** 一批貨。wanted 是這批特別想收、只要一半數量的魚；local 是想收哪幾個地方的魚。 */
    record Shelf(List<MerchantRecipe> trades, Fish wanted, List<String> local) {}

    private final FishingPlugin plugin;
    private final Random rng;

    Shop(FishingPlugin plugin, Random rng) {
        this.plugin = plugin;
        this.rng = rng;
    }

    Shelf stock(boolean sea) {
        ConfigurationSection c = plugin.trades;
        Fish want = choose(rng.nextInt(3) == 0 ? Fish.Rarity.UNCOMMON : Fish.Rarity.COMMON);
        List<Map<?, ?>> lines = new ArrayList<>(c.getMapList("trades"));
        // 不能在地獄釣魚，抗火釣竿就是白買
        if (plugin.shut.contains("nether")) lines.removeIf(m -> Boolean.TRUE.equals(m.get("nether")));
        List<MerchantRecipe> out = new ArrayList<>();
        int most = c.getInt("offers", 9) + (sea ? c.getInt("offers-by-the-sea", 3) : 0);
        boolean used = false;
        // 每一類先各擺幾樣，剩下的位置再隨便抽
        java.util.Deque<String> first = new java.util.ArrayDeque<>();
        ConfigurationSection each = c.getConfigurationSection("shelf");
        if (each != null) for (String k : each.getKeys(false)) for (int i = Math.min(54, each.getInt(k)); i > 0; i--) first.add(k);
        while (out.size() < most && !lines.isEmpty()) {
            String only = first.poll();
            double[] w = lines.stream().mapToDouble(m -> only != null && !only.equals(String.valueOf(m.get("kind"))) || !sea && Boolean.TRUE.equals(m.get("sea")) ? 0 : m.get("weight") instanceof Number n ? n.doubleValue() : 10).toArray();
            if (java.util.Arrays.stream(w).sum() <= 0) {
                // 這一類沒有了，換下一類
                if (only != null) continue;
                break;
            }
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
        MerchantRecipe book = book();
        if (book != null) out.add(book);
        return new Shelf(out, used ? want : null, plugin.basket.choose());
    }

    /** 實體圖鑑，每趟都有，排在最後。關掉或寫錯就是 null。 */
    MerchantRecipe book() {
        String take = plugin.trades.getString("book.take", "");
        if (take.isBlank() || !plugin.settings().getBoolean("fishing-book", true)) return null;
        try {
            MerchantRecipe r = new MerchantRecipe(plugin.items.blankBook(), 0, plugin.trades.getInt("book.times", 8), false, 0, 0f);
            String[] costs = take.split("\\+");
            for (int i = 0; i < Math.min(2, costs.length); i++) r.addIngredient(cost(costs[i].trim(), null));
            return r;
        } catch (RuntimeException e) {
            plugin.getLogger().warning("trades.yml > book 看不懂，先不賣｜skipped: " + e.getMessage());
            return null;
        }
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
        else {
            // 地獄和終界的，有人釣到過才開口要
            List<Fish> near = all.stream().filter(f -> recent.contains(f.id()) || !Tackle.far(f, "nether") && !Tackle.far(f, "end")).toList();
            if (!near.isEmpty()) all = near;
        }
        return all.isEmpty() ? null : all.get(rng.nextInt(all.size()));
    }

    private ItemStack cost(String text, Fish want) {
        String[] p = text.split("\\s+");
        int n = p.length > 1 ? Integer.parseInt(p[1]) : 1;
        ItemStack i;
        if (p[0].equals("scale")) i = plugin.items.scale();
        else if (p[0].startsWith("fish:")) i = plugin.items.fish(plugin.fish.get(p[0].substring(5)));
        else if (java.util.Arrays.stream(Fish.Rarity.values()).noneMatch(x -> x.key().equals(p[0]))) {
            // 原版物品
            i = plugin.items.roll(p[0]).get(0);
        } else {
            Fish.Rarity rarity = Fish.Rarity.valueOf(p[0].toUpperCase(java.util.Locale.ROOT));
            Fish f = want != null ? want : choose(rarity);
            if (f == null) throw new IllegalArgumentException("沒有這種稀有度的魚｜no fish of this rarity");
            i = plugin.items.fish(f);
            if (want != null) n = (n + 1) / 2;
        }
        i.setAmount(Math.max(1, Math.min(i.getMaxStackSize(), n)));
        return i;
    }

    /** 魚的說明或語言變了，舊攤位要的還是以前的樣子，玩家手上的會對不上。打開前把要的東西換成現在的，順序和次數不動。 */
    void renew(org.bukkit.inventory.Merchant shop) {
        List<MerchantRecipe> all = new ArrayList<>(shop.getRecipes());
        boolean any = false;
        for (int i = 0; i < all.size(); i++) {
            MerchantRecipe r = all.get(i);
            List<ItemStack> take = new ArrayList<>(r.getIngredients());
            boolean mine = false;
            for (int j = 0; j < take.size(); j++) {
                ItemStack old = take.get(j), now = null;
                String kind = plugin.items.kind(old);
                if (kind.equals("scale")) now = plugin.items.scale();
                else if (kind.startsWith("fish:") && plugin.fish.containsKey(kind.substring(5))) now = plugin.items.fish(plugin.fish.get(kind.substring(5)));
                if (now == null || now.isSimilar(old)) continue;
                now.setAmount(old.getAmount());
                take.set(j, now);
                mine = true;
            }
            if (!mine) continue;
            MerchantRecipe fresh = new MerchantRecipe(r.getResult(), r.getUses(), r.getMaxUses(), r.hasExperienceReward(), r.getVillagerExperience(), r.getPriceMultiplier(), r.getDemand(), r.getSpecialPrice());
            fresh.setIngredients(take);
            all.set(i, fresh);
            any = true;
        }
        if (any) shop.setRecipes(all);
    }

    // ==================== 交大魚 ====================

    /** 手上這條可不可以直接交。 */
    boolean big(ItemStack hand) { return plugin.items.length(hand) > 0 && plugin.items.kind(hand).startsWith("fish:"); }

    /** 身上有沒有大魚。 */
    boolean carries(Player p) {
        for (ItemStack i : p.getInventory().getStorageContents()) if (big(i)) return true;
        return false;
    }

    /** 蹲下拿著大魚：不賣，做成標本。有做就回傳 true。 */
    boolean mount(Player p) {
        ItemStack hand = p.getInventory().getItemInMainHand();
        if (!p.isSneaking() || !plugin.settings().getBoolean("trophies", true) || !big(hand)) return false;
        Fish f = plugin.fish.get(plugin.items.kind(hand).substring(5));
        if (f == null) return false;
        double cm = plugin.items.length(hand);
        // 還沒有人釣過就沒有紀錄，不能說是最大
        double record = plugin.records.record(f);
        ItemStack done = plugin.items.trophy(f, cm, hand, p.getName(), record > 0 && cm >= record - 0.01);
        hand.setAmount(hand.getAmount() - 1);
        plugin.hand(p, done);
        Text.send(p, "trophy-done", Text.pick(f.name()), cm);
        p.playSound(p.getLocation(), "minecraft:entity.item_frame.add_item", 1f, 0.8f);
        return true;
    }

    /** 收下手上的大魚。sold 記每個人這趟交了幾條。 */
    void handIn(Player p, Map<UUID, Integer> sold) {
        ItemStack hand = p.getInventory().getItemInMainHand();
        double cm = plugin.items.length(hand);
        Fish f = plugin.fish.get(plugin.items.kind(hand).substring(5));
        if (f == null) return;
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

    /** 改過魚的名字、說明或語言之後，舊的魚會對不上交易。打開魚販前換成現在的樣子。魚餌、圖鑑和信只補上材質的標記。 */
    void refresh(Player p) {
        for (int i = 0; i < p.getInventory().getSize(); i++) {
            ItemStack old = p.getInventory().getItem(i);
            String kind = plugin.items.kind(old);
            if (kind.isEmpty()) continue;
            if (!kind.startsWith("fish:") && !kind.equals("scale")) {
                if (plugin.items.dress(old, kind)) p.getInventory().setItem(i, old);
                continue;
            }
            Fish f = kind.equals("scale") ? null : plugin.fish.get(kind.substring(5));
            if (f == null && !kind.equals("scale")) continue;
            double cm = plugin.items.length(old);
            ItemStack now = f == null ? plugin.items.scale() : plugin.items.fish(f, cm);
            if (cm > 0) plugin.items.copySign(old, now);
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
}
