package me.danny.fishing;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** 圖鑑：一本原版的書，/fishing 直接翻開。目錄可以點，沒釣過的只給提示。 */
final class Book {
    /** 一頁放得下幾個名字。 */
    static final int LINES = 10;
    static final String INK = "#3B3A36", SOFT = "#7A766B", LINK = "#3F6573", DONE = "#5E7A45";
    private static final String ANYWHERE = "anywhere";
    static final Map<Fish.Rarity, String> SHADE = Map.of(Fish.Rarity.COMMON, "#55524A", Fish.Rarity.UNCOMMON, "#8A6F2E", Fish.Rarity.RARE, "#3F6F78", Fish.Rarity.LEGENDARY, "#7A5078", Fish.Rarity.MYTHIC, "#93504F");

    private final FishingPlugin plugin;

    Book(FishingPlugin plugin) { this.plugin = plugin; }

    void open(Player p, String chapter) { show(p, pages(p, chapter)); }

    static void show(Player p, List<String> pages) {
        String s = "minecraft:written_book[written_book_content={title:\"Fishing\",author:\"RandomFishing\",pages:[" + String.join(",", pages.stream().map(x -> "{raw:" + x + "}").toList()) + "]}]";
        p.openBook(Bukkit.getItemFactory().createItemStack(s));
    }

    // ==================== 組件 ====================

    static String t(String text, String color) { return "{text:\"" + text.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + "\",color:\"" + color + "\"}"; }

    static String bold(String text, String color) { return with(t(text, color), "bold:true"); }

    static String link(String text, String color, int page) { return with(t(text, color), "click_event:{action:\"change_page\",page:" + page + "}"); }

    /** 換到另一本：點了等於打 /fishing 後面接這串。 */
    static String open(String text, String color, String args) { return with(t(text, color), "click_event:{action:\"run_command\",command:\"/fishing" + args + "\"}"); }

    static String with(String component, String more) { return component.substring(0, component.length() - 1) + "," + more + "}"; }

    static String page(List<String> parts) { return "{text:\"\",extra:[" + String.join(",", parts) + "]}"; }

    // ==================== 頁面 ====================

    /** 封面加目錄。chapter 是地點代號、events 或 here。每章是一本，點了會換書，所以加再多魚也翻得完。 */
    List<String> pages(Player p, String chapter) {
        if (chapter == null) return cover(p);
        if (chapter.equals("events")) return events(p);
        if (chapter.equals("here")) {
            Fish.Spot at = Fish.Spot.of(p.getWorld(), p.getLocation().getBlock().getBiome());
            return fish(p, Text.say("book-here"), plugin.fish.values().stream().filter(f -> f.lives(at)).toList());
        }
        List<Fish> in = chapters().get(chapter);
        return in == null ? cover(p) : fish(p, title(chapter), in);
    }

    /** 每條魚放在牠的第一個地點那章，不重複算。 */
    Map<String, List<Fish>> chapters() {
        Map<String, List<Fish>> out = new LinkedHashMap<>();
        for (String id : plugin.places.keySet()) out.put(id, new ArrayList<>());
        out.put(ANYWHERE, new ArrayList<>());
        for (Fish f : plugin.fish.values()) out.get(f.places().isEmpty() ? ANYWHERE : f.places().get(0).id()).add(f);
        out.values().removeIf(List::isEmpty);
        return out;
    }

    String title(String chapter) { return chapter.equals(ANYWHERE) ? Text.say("where-any") : Text.pick(plugin.places.get(chapter).name()); }

    private List<String> cover(Player p) {
        Records r = plugin.records;
        List<String> out = new ArrayList<>();
        List<String> l = new ArrayList<>();
        l.add(bold(Text.say("book-title") + "\n", INK));
        l.add(t(p.getName() + "\n\n", SOFT));
        l.add(t(Text.say("book-fish", r.kinds(p), plugin.fish.size()) + "\n", INK));
        l.add(t(Text.say("book-events", r.met(p), plugin.happenings.size()) + "\n\n", INK));
        l.add(open("→ " + Text.say("book-here") + "\n", LINK, " here"));
        l.add(link("→ " + Text.say("book-places") + "\n", LINK, 2));
        l.add(open("→ " + Text.say("book-met") + "\n", LINK, " book events"));
        l.add(open("→ " + Text.say("guide") + "\n", LINK, " help"));
        if (plugin.stall != null || plugin.fisherman.open()) l.add(t("\n" + Text.say(plugin.stall != null ? "book-trade-caravan" : "book-trade-villager"), SOFT));
        out.add(page(l));
        List<Map.Entry<String, List<Fish>>> all = new ArrayList<>(chapters().entrySet());
        for (int i = 0; i < all.size(); i += LINES) {
            l = new ArrayList<>(List.of(bold(Text.say("book-places") + "\n", INK)));
            for (Map.Entry<String, List<Fish>> c : all.subList(i, Math.min(all.size(), i + LINES))) {
                long got = c.getValue().stream().filter(f -> r.best(p, f) > 0).count();
                l.add(open(title(c.getKey()) + " " + got + "/" + c.getValue().size() + "\n", got == c.getValue().size() ? DONE : LINK, " book " + c.getKey()));
            }
            out.add(page(l));
        }
        return out;
    }

    /** 一章的魚：先是清單，再一種一頁。 */
    private List<String> fish(Player p, String title, List<Fish> in) {
        Records r = plugin.records;
        List<Fish> order = new ArrayList<>(in);
        order.sort(java.util.Comparator.comparing(Fish::rarity));
        int lists = Math.max(1, (order.size() + LINES - 1) / LINES);
        List<String> out = new ArrayList<>();
        for (int i = 0; i < lists; i++) {
            List<String> l = new ArrayList<>(List.of(bold(title + "\n", INK)));
            for (int j = i * LINES; j < Math.min(order.size(), (i + 1) * LINES); j++) {
                Fish f = order.get(j);
                l.add(link((r.best(p, f) > 0 ? Text.pick(f.name()) : "？？？") + "\n", r.best(p, f) > 0 ? SHADE.get(f.rarity()) : SOFT, 1 + lists + j));
            }
            if (order.isEmpty()) l.add(t(Text.say("book-none") + "\n", SOFT));
            l.add(open("\n" + Text.say("book-back"), LINK, ""));
            out.add(page(l));
        }
        for (int j = 0; j < order.size(); j++) out.add(page(entry(p, order.get(j), r, 1 + j / LINES)));
        return out;
    }

    private List<String> events(Player p) {
        List<String> out = new ArrayList<>();
        for (Happening.Kind k : Happening.Kind.values()) {
            List<Happening> all = plugin.happenings.values().stream().filter(h -> h.kind() == k).toList();
            for (int i = 0; i < all.size(); i += LINES) {
                List<String> l = new ArrayList<>(List.of(bold(Text.say("kind-" + k.name().toLowerCase(Locale.ROOT)) + "\n", INK)));
                for (Happening h : all.subList(i, Math.min(all.size(), i + LINES))) {
                    int n = plugin.records.times(p, h);
                    l.add(t(n > 0 ? h.title(p) + " ×" + n + "\n" : "？？？\n", n > 0 ? INK : SOFT));
                }
                l.add(open("\n" + Text.say("book-back"), LINK, ""));
                out.add(page(l));
            }
        }
        if (out.isEmpty()) out.add(page(List.of(open(Text.say("book-back"), LINK, ""))));
        return out;
    }

    private List<String> entry(Player p, Fish f, Records r, int list) {
        double mine = r.best(p, f);
        List<String> l = new ArrayList<>();
        l.add(bold((mine > 0 ? Text.pick(f.name()) : "？？？") + "\n", INK));
        l.add(t(Text.say("rarity-" + f.rarity().key()) + "\n\n", SHADE.get(f.rarity())));
        if (mine > 0) l.add(t(Text.pick(f.lore()) + "\n\n", SOFT));
        l.add(t(habitat(f) + "\n\n", INK));
        if (mine > 0) l.add(t(Text.say("book-mine", mine) + "\n", INK));
        if (r.holder(f) != null) l.add(t(Text.say("book-best", r.record(f), r.holder(f)) + "\n", INK));
        l.add(link("\n" + Text.say("book-list"), LINK, list));
        return l;
    }

    /** 在哪裡、什麼時候釣得到。 */
    static String habitat(Fish f) {
        List<String> l = new ArrayList<>();
        if (!f.hint().isEmpty()) l.add(Text.pick(f.hint()));
        else if (!f.places().isEmpty()) for (Fish.Place x : f.places()) l.add(Text.pick(x.name()));
        else l.add(Text.say(f.world().equals("end") ? "where-end" : f.world().equals("nether") ? "where-nether" : "where-any"));
        String where = String.join(Text.say("book-or"), l);
        l.clear();
        l.add(where);
        if (!f.time().equals("any")) l.add(Text.say("when-" + f.time()));
        if (!f.weather().equals("any")) l.add(Text.say("when-" + f.weather()));
        if (!f.moon().equals("any")) l.add(Text.say("when-" + f.moon()));
        return String.join(Text.say("book-comma"), l);
    }
}
