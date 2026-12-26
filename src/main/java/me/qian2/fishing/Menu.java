package me.qian2.fishing;

import me.qian2.shared.Chest;
import me.qian2.shared.Text;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static me.qian2.shared.Text.pick;
import static me.qian2.shared.Text.say;

/** 測試箱子裡的內容：魚照地點分，還有魚餌和奇遇。next 是挑下一竿釣到什麼，不是拿東西。 */
final class Menu {
    /** 挑過的圖示。新加的奇遇不用寫在這裡，會自己從內容挑；想指定就在 events.yml 寫 icon。 */
    private static final Map<String, String> ICONS = Chest.table("""
            tnt=tnt tnt_bundle=tnt_minecart drowned_angler=trident puffer_rain=pufferfish guardian_curse=prismarine_crystals pulled_in=lead deep_giant=drowned_spawn_egg haunted_boots=leather_boots
            electric_eel=lightning_rod siren=music_disc_wait ink_bomb=ink_sac wet_hive=bee_nest cold_snap=ice chicken_jockey=chicken_spawn_egg ghost_crew=skeleton_skull wisps=soul_lantern
            phantoms=phantom_membrane sticky_slime=slime_ball drowned_choir=note_block potion_barrel=barrel
            letter=glass_bottle driftwood_crate=chest school=tropical_fish fish_thief=ocelot_spawn_egg wet_cat=cat_spawn_egg rainbow_sheep=pink_wool blue_axolotl=axolotl_bucket lost_allay=allay_spawn_egg
            baby_turtles=turtle_egg dolphin_thanks=dolphin_spawn_egg xp_bubbles=experience_bottle two_for_one=cod soggy_cake=cake lost_rod=fishing_rod sea_rainbow=gold_block drifting_disc=music_disc_cat lunch_box=bread
            creeper_party=creeper_head giant_puffer=pufferfish_bucket giant_chicken=feather mob_tower=zombie_head anvil_rain=anvil bat_bombers=creeper_spawn_egg mini_wardens=sculk_shrieker big_cow=leather
            another_you=player_head false_alarm=wither_skeleton_skull upside_down_flock=white_wool sky_pig=saddle ravager=ravager_spawn_egg
            """);

    private final FishingPlugin plugin;
    private final Chest.Owner owner;
    private final boolean next;

    Menu(FishingPlugin plugin, boolean next) {
        this.plugin = plugin;
        this.next = next;
        owner = new Chest.Owner(plugin, "fishing.admin", Text::say);
    }

    private String title(String of) { return say(next ? "guide-next" : "menu-title") + (of.isEmpty() ? "" : " - " + of); }

    private List<String> how(boolean fish) {
        if (next) return List.of(say("menu-next"));
        return fish ? List.of(say("menu-take"), say("menu-stack"), say("menu-big")) : List.of(say("menu-take"), say("menu-stack"));
    }

    void open(Player p) {
        Book b = new Book(plugin);
        List<Chest.Slot> l = new ArrayList<>();
        for (Map.Entry<String, List<Fish>> c : b.chapters().entrySet()) {
            String name = b.title(c.getKey());
            l.add(Chest.door(owner, () -> Chest.icon(plugin.items.fish(c.getValue().get(0)), name, say("menu-count", c.getValue().size())), x -> list(x, name, fish(c.getValue()), how(true), this::open)));
        }
        if (!next) {
            group(l, "guide-bait", baits());
            group(l, "guide-tackle", List.of(plugin.items::chum, () -> plugin.items.seek(), plugin.items::bottle));
            group(l, "guide-other", List.of(plugin.items::scale, plugin.items::blankBook));
        }
        l.addAll(kinds(this::open));
        list(p, "", l, List.of(say("menu-pick"), say("menu-search", next ? "next" : "menu")), null);
    }

    /** 一類東西。圖示用第一樣的樣子。 */
    private void group(List<Chest.Slot> l, String title, List<java.util.function.Supplier<ItemStack>> all) {
        if (all.isEmpty()) return;
        l.add(Chest.door(owner, () -> Chest.icon(all.get(0).get(), say(title), say("menu-count", all.size())), x -> list(x, say(title), new ArrayList<>(all.stream().map(s -> Chest.goods(owner, s)).toList()), how(false), this::open)));
    }

    /** 只有奇遇。 */
    void events(Player p) { list(p, say("kinds"), kinds(this::events), List.of(say("menu-pick")), null); }

    /** 名字或代號裡有這幾個字的。 */
    void search(Player p, String what) {
        String w = what.toLowerCase(Locale.ROOT);
        List<Chest.Slot> l = fish(plugin.fish.values().stream().filter(f -> f.id().contains(w) || pick(f.name()).toLowerCase(Locale.ROOT).contains(w)).toList());
        for (Happening h : plugin.happenings.values()) if (h.id().contains(w) || h.title(p).toLowerCase(Locale.ROOT).contains(w)) l.add(event(h));
        // 指定下一竿的箱子只能挑魚和奇遇
        if (!next) for (java.util.function.Supplier<ItemStack> s : things()) {
            ItemStack i = s.get();
            if (plugin.items.kind(i).contains(w) || i.getItemMeta().getDisplayName().toLowerCase(Locale.ROOT).contains(w)) l.add(Chest.goods(owner, s));
        }
        if (l.isEmpty()) Text.send(p, "menu-none", what);
        else list(p, what, l, how(true), this::open);
    }

    private void list(Player p, String name, List<Chest.Slot> l, List<String> how, java.util.function.Consumer<Player> back) { Chest.open(owner, p, title(name), l, how, back); }

    private List<Chest.Slot> kinds(java.util.function.Consumer<Player> back) {
        List<Chest.Slot> l = new ArrayList<>();
        for (Happening.Kind k : Happening.Kind.values()) {
            List<Happening> all = plugin.happenings.values().stream().filter(h -> h.kind() == k).toList();
            if (all.isEmpty()) continue;
            String name = say("kind-" + k.name().toLowerCase(Locale.ROOT));
            Material m = face(k);
            l.add(Chest.door(owner, () -> Chest.icon(m, name, say("menu-count", all.size())), x -> list(x, name, new ArrayList<>(all.stream().map(this::event).toList()), List.of(say(next ? "menu-next" : "menu-happen")), back)));
        }
        return l;
    }

    private List<Chest.Slot> fish(List<Fish> all) {
        List<Chest.Slot> l = new ArrayList<>();
        for (Fish f : all.stream().sorted(Comparator.comparing(Fish::rarity)).toList()) {
            if (next) l.add(new Chest.Slot(() -> plugin.items.fish(f), (p, i, how) -> choose(p, f.id(), pick(f.name()))));
            else l.add(new Chest.Slot(() -> plugin.items.fish(f), (p, i, how) -> {
                Chest.take(owner, p, how.isRightClick() ? plugin.items.fish(f, f.max()) : i, how);
                return false;
            }));
        }
        return l;
    }

    private List<java.util.function.Supplier<ItemStack>> baits() {
        List<java.util.function.Supplier<ItemStack>> l = new ArrayList<>();
        ConfigurationSection all = plugin.settings().getConfigurationSection("baits");
        if (all != null) for (String b : all.getKeys(false)) l.add(() -> plugin.items.bait(b));
        return l;
    }

    /** 魚以外拿得到的東西，搜尋用。 */
    private List<java.util.function.Supplier<ItemStack>> things() {
        List<java.util.function.Supplier<ItemStack>> l = baits();
        l.addAll(List.of(plugin.items::chum, () -> plugin.items.seek(), plugin.items::bottle, plugin.items::scale, plugin.items::blankBook));
        return l;
    }

    private static Material face(Happening.Kind k) {
        return switch (k) {
            case THREAT -> Material.TNT;
            case SURPRISE -> Material.CHEST;
            case ABSURD -> Material.JUKEBOX;
        };
    }

    /** 自己寫的，再來是挑過的，再來看會生什麼怪、給什麼東西。 */
    private static Material face(Happening h) {
        if (h.icon() != null && h.icon().isItem()) return h.icon();
        List<String> names = new ArrayList<>();
        names.add(ICONS.get(h.id()));
        for (Map<?, ?> m : h.steps()) for (String k : List.of("mob", "thief", "block", "give")) {
            Object x = m.get(k) instanceof List<?> l && !l.isEmpty() ? l.get(0) : m.get(k);
            if (x != null) names.add(k.equals("mob") || k.equals("thief") ? x + "_spawn_egg" : String.valueOf(x));
        }
        return Chest.material(face(h.kind()), names.toArray(String[]::new));
    }

    private Chest.Slot event(Happening h) {
        java.util.function.Supplier<ItemStack> look = () -> Chest.icon(face(h), h.title("?"), pick(h.say()), "§8" + h.id());
        return new Chest.Slot(look, (p, i, how) -> next ? choose(p, h.id(), h.title(p)) : Chest.act(owner, look, () -> plugin.test(p, h), null).click().on(p, i, how));
    }

    private boolean choose(Player p, String id, String name) {
        return Chest.act(owner, null, () -> {
            plugin.anglers.next(p, id);
            Text.send(p, "next-set", name);
        }, null).click().on(p, null, org.bukkit.event.inventory.ClickType.LEFT);
    }
}
