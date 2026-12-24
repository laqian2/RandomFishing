package me.danny.fishing;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** 圖鑑：一本原版的書，/fishing 直接翻開。目錄可以點，沒釣過的只給提示。 */
final class Book {
    /** 一頁放得下幾個名字。 */
    private static final int LINES = 10;
    private static final String INK = "#3B3A36", SOFT = "#7A766B", LINK = "#3F6573";
    private static final Map<Fish.Rarity, String> SHADE = Map.of(Fish.Rarity.COMMON, "#55524A", Fish.Rarity.UNCOMMON, "#8A6F2E", Fish.Rarity.RARE, "#3F6F78", Fish.Rarity.LEGENDARY, "#7A5078");

    private final FishingPlugin plugin;

    Book(FishingPlugin plugin) { this.plugin = plugin; }

    void open(Player p) {
        String s = "minecraft:written_book[written_book_content={title:\"Fishing\",author:\"RandomFishing\",pages:[" + String.join(",", pages(p).stream().map(x -> "{raw:" + x + "}").toList()) + "]}]";
        p.openBook(Bukkit.getItemFactory().createItemStack(s));
    }

    // ==================== 組件 ====================

    private static String t(String text, String color) { return "{text:\"" + text.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + "\",color:\"" + color + "\"}"; }

    private static String bold(String text, String color) { return with(t(text, color), "bold:true"); }

    private static String link(String text, String color, int page) { return with(t(text, color), "click_event:{action:\"change_page\",page:" + page + "}"); }

    private static String with(String component, String more) { return component.substring(0, component.length() - 1) + "," + more + "}"; }

    private static String page(List<String> parts) { return "{text:\"\",extra:[" + String.join(",", parts) + "]}"; }

    // ==================== 頁面 ====================

    /** 先排好每一頁的位置，目錄才知道要跳到哪裡。 */
    List<String> pages(Player p) {
        Records r = plugin.records;
        List<Fish> order = new ArrayList<>();
        for (Fish.Rarity x : Fish.Rarity.values()) for (Fish f : plugin.fish.values()) if (f.rarity() == x) order.add(f);
        List<List<Object>> lists = new ArrayList<>();
        List<String> titles = new ArrayList<>();
        for (Fish.Rarity x : Fish.Rarity.values()) split(lists, titles, Text.say("rarity-" + x.key()), order.stream().filter(f -> f.rarity() == x).toList());
        int firstEvents = lists.size();
        for (Happening.Kind k : Happening.Kind.values()) split(lists, titles, Text.say("kind-" + k.name().toLowerCase(Locale.ROOT)), plugin.happenings.values().stream().filter(h -> h.kind() == k).toList());
        // 第 1 頁封面，接著清單，最後一種魚一頁
        Map<String, Integer> at = new HashMap<>();
        for (int i = 0; i < order.size(); i++) at.put(order.get(i).id(), 2 + lists.size() + i);

        List<String> out = new ArrayList<>(), cover = new ArrayList<>();
        cover.add(bold(Text.say("book-title") + "\n", INK));
        cover.add(t(p.getName() + "\n\n", SOFT));
        cover.add(t(Text.say("book-fish", r.kinds(p), plugin.fish.size()) + "\n", INK));
        cover.add(t(Text.say("book-events", r.met(p), plugin.happenings.size()) + "\n\n", INK));
        String last = "";
        for (int i = 0; i < titles.size(); i++) {
            // 太長拆成好幾頁的，封面只列一次
            if (titles.get(i).equals(last)) continue;
            last = titles.get(i);
            cover.add(link("→ " + last + "\n", LINK, 2 + i));
        }
        out.add(page(cover));
        for (int i = 0; i < lists.size(); i++) {
            List<String> l = new ArrayList<>(List.of(bold(titles.get(i) + "\n", INK)));
            for (Object o : lists.get(i)) {
                if (o instanceof Fish f) l.add(link((r.best(p, f) > 0 ? Text.pick(f.name()) : "？？？") + "\n", r.best(p, f) > 0 ? SHADE.get(f.rarity()) : SOFT, at.get(f.id())));
                else if (o instanceof Happening h) {
                    int n = r.times(p, h);
                    l.add(t(n > 0 ? h.title(p) + " ×" + n + "\n" : "？？？\n", n > 0 ? INK : SOFT));
                }
            }
            l.add(link("\n" + Text.say("book-back"), LINK, 1));
            out.add(page(l));
        }
        for (Fish f : order) out.add(page(entry(p, f, r)));
        return out;
    }

    private static void split(List<List<Object>> lists, List<String> titles, String title, List<?> all) {
        for (int i = 0; i < all.size(); i += LINES) {
            lists.add(new ArrayList<>(all.subList(i, Math.min(all.size(), i + LINES))));
            titles.add(title);
        }
    }

    private List<String> entry(Player p, Fish f, Records r) {
        double mine = r.best(p, f);
        List<String> l = new ArrayList<>();
        l.add(bold((mine > 0 ? Text.pick(f.name()) : "？？？") + "\n", INK));
        l.add(t(Text.say("rarity-" + f.rarity().key()) + "\n\n", SHADE.get(f.rarity())));
        if (mine > 0) l.add(t(Text.pick(f.lore()) + "\n\n", SOFT));
        l.add(t(habitat(f) + "\n\n", INK));
        if (mine > 0) l.add(t(Text.say("book-mine", mine) + "\n", INK));
        if (r.holder(f) != null) l.add(t(Text.say("book-best", r.record(f), r.holder(f)) + "\n", INK));
        l.add(link("\n" + Text.say("book-back"), LINK, 1));
        return l;
    }

    /** 在哪裡、什麼時候釣得到。 */
    static String habitat(Fish f) {
        List<String> l = new ArrayList<>();
        l.add(!f.hint().isEmpty() ? Text.pick(f.hint()) : Text.say(f.world().equals("end") ? "where-end" : f.world().equals("nether") ? "where-nether" : "where-any"));
        if (!f.time().equals("any")) l.add(Text.say("when-" + f.time()));
        if (!f.weather().equals("any")) l.add(Text.say("when-" + f.weather()));
        return String.join(Text.say("book-comma"), l);
    }
}
