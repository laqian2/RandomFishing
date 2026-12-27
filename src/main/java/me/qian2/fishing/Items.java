package me.qian2.fishing;

import me.qian2.shared.Text;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.components.CustomModelDataComponent;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/** 所有物品。底子都是原版物品，拔掉插件後照樣能吃、能烤、能用。 */
final class Items {
    /** 材質包看這個決定畫哪一條。沒裝的人看到原版的樣子。 */
    private static final String LOOK = "custom_model_data";
    private final FishingPlugin plugin;
    private final Random rng;
    /** 這是什麼：fish:moonfish、bait:big、scale、letter:3。 */
    final NamespacedKey kind;
    /** 大魚的長度，公分。 */
    final NamespacedKey length;
    /** 大魚是誰、哪一天釣到的，做標本時寫上去。 */
    private final NamespacedKey catcher;

    Items(FishingPlugin plugin, Random rng) {
        this.plugin = plugin;
        this.rng = rng;
        kind = new NamespacedKey(plugin, "kind");
        length = new NamespacedKey(plugin, "length");
        catcher = new NamespacedKey(plugin, "catcher");
    }

    String kind(ItemStack i) {
        if (i == null || !i.hasItemMeta()) return "";
        String k = i.getItemMeta().getPersistentDataContainer().get(kind, PersistentDataType.STRING);
        return k == null ? "" : k;
    }

    /** 大魚的長度；一般大小回傳 0。 */
    double length(ItemStack i) {
        if (i == null || !i.hasItemMeta()) return 0;
        Double d = i.getItemMeta().getPersistentDataContainer().get(length, PersistentDataType.DOUBLE);
        return d == null ? 0 : d;
    }

    private ItemStack make(String id, String base, String name, String rarity, List<String> lore, String... more) {
        String look = picture(id);
        if (plugin.looks.has(look, base)) {
            more = java.util.Arrays.copyOf(more, more.length + 1);
            more[more.length - 1] = LOOK + "={strings:[\"randomfishing:" + look + "\"]}";
        }
        return colored(id, base, name, null, rarity, lore, more);
    }

    /** 雜物用哪張圖。信和圖鑑每一份的代號都不同，圖是同一張。 */
    private static String picture(String kind) {
        if (kind.startsWith("bait:")) return "bait_" + kind.substring(5);
        if (kind.startsWith("book:")) return "fish_book";
        if (kind.startsWith("letter:")) return "bottled_letter";
        if (kind.startsWith("keepsake:")) return "opened_letter";
        if (kind.startsWith("seek")) return "seek_note";
        if (kind.equals("bottle")) return "sealed_bottle";
        return kind.replace('-', '_');
    }

    /** 舊版做的魚餌、圖鑑和信還沒有標記，直接補上去，寫在上面的東西都不動。有補才回傳 true。 */
    boolean dress(ItemStack i, String kind) {
        String look = picture(kind);
        if (kind.startsWith("fish:") || !plugin.looks.has(look, i.getType().getKey().getKey())) return false;
        ItemMeta meta = i.getItemMeta();
        if (meta.hasCustomModelDataComponent()) return false;
        CustomModelDataComponent c = meta.getCustomModelDataComponent();
        c.setStrings(List.of("randomfishing:" + look));
        meta.setCustomModelDataComponent(c);
        i.setItemMeta(meta);
        return true;
    }

    private ItemStack colored(String id, String base, String name, String color, String rarity, List<String> lore, String... more) {
        StringBuilder s = new StringBuilder(base.contains(":") ? base : "minecraft:" + base).append("[custom_name=").append(Text.component(name, color));
        if (rarity != null) s.append(",rarity=").append(rarity);
        List<String> lines = lore.stream().filter(l -> !l.isEmpty()).map(l -> l.startsWith("{text:") ? l : Text.component(l, "gray")).toList();
        if (!lines.isEmpty()) s.append(",lore=[").append(String.join(",", lines)).append(']');
        for (String m : more) if (m != null) s.append(',').append(m);
        ItemStack item = Bukkit.getItemFactory().createItemStack(s.append(']').toString());
        ItemMeta meta = item.getItemMeta();
        meta.getPersistentDataContainer().set(kind, PersistentDataType.STRING, id);
        item.setItemMeta(meta);
        return item;
    }

    /** 一般大小的魚都長一樣，才能疊在一起、也才能拿去交易。 */
    ItemStack fish(Fish f) { return fish(f, 0); }

    ItemStack fish(Fish f, double cm) {
        boolean big = cm > 0;
        List<String> about = new ArrayList<>(List.of(Text.pick(f.lore())));
        if (big) about.add(Text.say("length", cm));
        String[] eat = f.eat().split(" ");
        // 跟原版的藥水寫一樣：「抗火 (0:10)」，好的藍色、壞的紅色。名字用原版的翻譯，玩家看到的是他自己的語言
        if (eat.length == 2) {
            int s = Integer.parseInt(eat[1]);
            var type = org.bukkit.Registry.EFFECT.get(org.bukkit.NamespacedKey.minecraft(eat[0]));
            boolean bad = type != null && type.getCategory() == org.bukkit.potion.PotionEffectTypeCategory.HARMFUL;
            about.add("{text:\"\",italic:false,color:\"" + (bad ? "red" : "blue") + "\",extra:[{translate:\"effect.minecraft." + eat[0] + "\"},\" (" + s / 60 + ":" + String.format(java.util.Locale.ROOT, "%02d", s % 60) + ")\"]}");
        }
        ItemStack i = colored("fish:" + f.id(), f.item(), Text.pick(f.name()), f.rarity() == Fish.Rarity.MYTHIC ? "#CB9494" : null, f.rarity().vanilla, about,
                f.model() == null ? null : "item_model=\"minecraft:" + f.model() + "\"", big || f.glint() ? "enchantment_glint_override=true" : null, big ? "max_stack_size=1" : null, plugin.looks.has(f) ? LOOK + "={strings:[\"randomfishing:" + f.id() + "\"]}" : null,
                eat.length == 2 ? "consumable={on_consume_effects:[{type:\"minecraft:apply_effects\",effects:[{id:\"minecraft:" + eat[0] + "\",duration:" + Integer.parseInt(eat[1]) * 20 + "}]}]}" : null);
        if (!big) return i;
        ItemMeta meta = i.getItemMeta();
        meta.getPersistentDataContainer().set(length, PersistentDataType.DOUBLE, cm);
        i.setItemMeta(meta);
        return i;
    }

    /** 記下是誰哪一天釣到的。 */
    void sign(ItemStack fish, String who) { sign(fish, who, java.time.LocalDate.now().toString()); }

    private void sign(ItemStack fish, String who, String day) {
        ItemMeta m = fish.getItemMeta();
        m.getPersistentDataContainer().set(catcher, PersistentDataType.STRING, day + " " + who);
        fish.setItemMeta(m);
    }

    /** 日期和名字。1.16.0 以前釣到的沒有記，回傳 null。 */
    private String[] signed(ItemStack fish) {
        String s = fish.getItemMeta().getPersistentDataContainer().get(catcher, PersistentDataType.STRING);
        return s == null || !s.contains(" ") ? null : s.split(" ", 2);
    }

    /** 換成新的樣子時，把釣到的人抄過去。 */
    void copySign(ItemStack from, ItemStack to) {
        String[] s = signed(from);
        if (s != null) sign(to, s[1], s[0]);
    }

    /**
     * 標本。底子是紙，不能吃也不會被烤掉，外觀用那條魚的，放進展示框就像掛了一條魚。
     * 沒有記是誰釣的，就寫收藏的人。
     */
    ItemStack trophy(Fish f, double cm, ItemStack from, String owner, boolean best) {
        String[] by = from == null ? null : signed(from);
        String look = (f.model() == null ? f.item() : f.model()).replaceFirst("^minecraft:", "").replaceAll("\\[.*", "");
        List<String> about = new ArrayList<>(List.of(Text.pick(f.lore()), by == null ? Text.say("trophy-owner", owner) : Text.say("trophy-by", by[1], by[0])));
        if (best) about.add(Text.say("trophy-best"));
        return colored("trophy:" + f.id(), "paper", Text.say("trophy", Text.pick(f.name()), cm), f.rarity() == Fish.Rarity.MYTHIC ? "#CB9494" : null, f.rarity().vanilla, about,
                "item_model=\"minecraft:" + look + "\"", "max_stack_size=1", f.glint() ? "enchantment_glint_override=true" : null, plugin.looks.has(f) ? LOOK + "={strings:[\"randomfishing:" + f.id() + "\"]}" : null);
    }

    ItemStack bait(String id) {
        ConfigurationSection s = plugin.settings().getConfigurationSection("baits." + id);
        if (s == null) throw new IllegalArgumentException("沒有這種魚餌｜no such bait: " + id);
        return make("bait:" + id, s.getString("item", "slime_ball"), Text.pick(s.getString("name", id)), null, List.of(Text.pick(s.getString("lore", "")), Text.say("bait-use")));
    }

    ItemStack scale() {
        ConfigurationSection s = plugin.settings().getConfigurationSection("scale");
        return make("scale", s.getString("item", "prismarine_shard"), Text.pick(s.getString("name")), "uncommon", List.of(Text.pick(s.getString("lore", ""))));
    }

    /** 撒在水面上的窩料。 */
    ItemStack chum() { return make("chum", Tackle.CHUM, Text.say("chum"), null, List.of(Text.say("chum-about"), Text.say("chum-use"))); }

    /** 還沒翻開的尋魚單。 */
    ItemStack seek() { return make("seek", Tackle.NOTE, Text.say("seek"), null, List.of(Text.say("seek-about"))); }

    ItemStack seek(Fish f) {
        return make("seek:" + f.id(), Tackle.NOTE, Text.say("seek-of", Text.pick(f.name())), f.rarity().vanilla, List.of(Book.habitat(f), Text.say("seek-use")), "max_stack_size=1");
    }

    /** 還沒打開的瓶中信。打開才決定埋在哪裡。 */
    ItemStack bottle() { return make("bottle", Tackle.BOTTLE, Text.say("bottle"), null, List.of(Text.say("bottle-about"))); }

    /** 魚販賣的，還沒寫上名字。 */
    ItemStack blankBook() { return make("blank-book", "book", Text.say("book-blank"), null, List.of(Text.say("book-blank-about")), "enchantment_glint_override=true"); }

    /** 某個人的圖鑑。內容照 uuid 去查，所以轉手、抄寫之後還是那個人的。 */
    ItemStack volume(Player p) {
        return make("book:" + p.getUniqueId(), "written_book", Text.say("book-item", p.getName()), null, List.of(Text.say("book-item-about")), new Book(plugin).keepsake(p));
    }

    ItemStack letter(String id, String note, int x, int z) {
        return make("letter:" + id, "paper", Text.say("letter", id), null, List.of(Text.pick(note), Text.say("letter-at", x, z), Text.say("letter-how")), "max_stack_size=1");
    }

    /** 找到之後留作紀念的信，只是一張有編號的紙。 */
    ItemStack keepsake(String id, String note, int x, int z, String who, String day) {
        return make("keepsake:" + id, "paper", Text.say("letter", id), null, List.of(Text.pick(note), Text.say("letter-at", x, z), Text.say("letter-kept", who, day)), "max_stack_size=1");
    }

    // ==================== 設定檔裡的寫法 ====================

    /**
     * 「東西 數量 機率」：nautilus_shell 1-3 50%。數量和機率可以省略，用 / 隔開代表隨機挑一樣。
     * 東西可以是原版物品（可帶組件）、fish:代號、fish:稀有度、bait:代號、scale、chum、seek、bottle、chest:寶箱表、caravan:商團商品。
     * 沒中或做不出來就回傳空的。
     */
    List<ItemStack> roll(String line) { return roll(line, null); }

    List<ItemStack> roll(String line, Fish.Spot at) {
        String[] any = line.split(" / ");
        String s = any[rng.nextInt(any.length)].trim();
        double chance = 100;
        int low = 1, high = 1;
        for (int i; (i = s.lastIndexOf(' ')) > 0; s = s.substring(0, i).trim()) {
            String last = s.substring(i + 1);
            if (last.matches("[0-9.]+%")) chance = Double.parseDouble(last.substring(0, last.length() - 1));
            else if (last.matches("\\d+(-\\d+)?")) {
                String[] n = last.split("-");
                low = Integer.parseInt(n[0]);
                high = Integer.parseInt(n[n.length - 1]);
            } else break;
        }
        if (rng.nextDouble() * 100 >= chance) return List.of();
        int left = low + rng.nextInt(Math.max(1, high - low + 1));
        List<ItemStack> out = new ArrayList<>();
        while (left > 0) {
            ItemStack one = one(s, at);
            if (one == null) break;
            // 一次一份的東西（盲盒、大魚）逐個重抽，其他的直接疊起來
            int n = s.startsWith("caravan:") || s.matches("fish:(any|common|uncommon|rare|legendary|mythic)") ? 1 : Math.min(left, one.getMaxStackSize());
            if (n > 1) one.setAmount(n);
            left -= Math.max(1, one.getAmount());
            out.add(one);
        }
        return out;
    }

    private ItemStack one(String s, Fish.Spot at) {
        switch (s) {
            case "scale" -> { return scale(); }
            case "chum" -> { return chum(); }
            case "seek" -> { return seek(); }
            case "bottle" -> { return bottle(); }
            default -> {}
        }
        int i = s.indexOf(':');
        String type = i < 0 || s.indexOf('[') >= 0 && s.indexOf('[') < i ? "" : s.substring(0, i), rest = s.substring(i + 1);
        switch (type) {
            case "bait":
                return bait(rest);
            case "trophy": {
                Fish f = plugin.fish.get(rest);
                return f == null ? null : trophy(f, f.max(), null, "RandomFishing", false);
            }
            case "fish": {
                Fish f = plugin.fish.get(rest);
                if (f == null) f = plugin.randomFish(at, rest.equals("any") ? null : Fish.Rarity.valueOf(rest.toUpperCase(Locale.ROOT)), 1);
                return f == null ? null : fish(f);
            }
            case "chest":
                return Bukkit.getItemFactory().createItemStack("minecraft:chest[custom_name=" + Text.component(Text.say("sealed-chest"), null) + ",container_loot={loot_table:\"minecraft:chests/" + rest + "\"}]");
            case "caravan": {
                ItemStack goods = plugin.stall == null ? null : plugin.stall.goods(rest);
                if (goods != null) return goods;
                // 沒裝商團，或商團關掉了這類商品：換成原版的東西
                String other = plugin.settings().getString("without-caravan." + rest.replace(' ', '-'));
                List<ItemStack> got = other == null ? List.of() : roll(other, at);
                return got.isEmpty() ? null : got.get(0);
            }
            default:
                // 物品名稱也可以寫「中文 | English」
                s = java.util.regex.Pattern.compile("\"([^\"]*\\|[^\"]*)\"").matcher(s).replaceAll(m -> java.util.regex.Matcher.quoteReplacement("\"" + Text.pick(m.group(1)) + "\""));
                return Bukkit.getItemFactory().createItemStack(s.contains(":") && type.length() > 0 ? s : "minecraft:" + s);
        }
    }

    List<ItemStack> rollAll(List<String> lines, Fish.Spot at) {
        List<ItemStack> out = new ArrayList<>();
        for (String l : lines) {
            try {
                out.addAll(roll(l, at));
            } catch (RuntimeException e) {
                plugin.getLogger().warning("做不出這樣東西｜Could not make: " + l + " (" + e.getMessage() + ")");
            }
        }
        return out;
    }
}
