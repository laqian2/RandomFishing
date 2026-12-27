package me.qian2.fishing;

import me.qian2.shared.Text;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** 圖鑑：一本原版的書，/fishing 直接翻開。目錄可以點，沒釣過的只給提示。 */
final class Book {
    /** 目錄一頁幾章；清單一頁幾條。 */
    static final int LINES = 10, ROWS = 8;
    static final String INK = "#3B3A36", SOFT = "#746F62", PALE = "#CFC3A6", GOLD = "#8A6A1E", LINK = "#3F6573", DONE = "#5E7A45";
    private static final String ANYWHERE = "anywhere";
    static final Map<Fish.Rarity, String> SHADE = Map.of(Fish.Rarity.COMMON, "#55524A", Fish.Rarity.UNCOMMON, "#8A6F2E", Fish.Rarity.RARE, "#3F6F78", Fish.Rarity.LEGENDARY, "#7A5078", Fish.Rarity.MYTHIC, "#93504F");

    private final FishingPlugin plugin;
    /** 看書的人有沒有材質包。 */
    private boolean drawn;

    Book(FishingPlugin plugin) { this.plugin = plugin; }

    /** 這本是誰的。mine 是自己在看自己的。 */
    record Owner(UUID id, String name, boolean mine) {
        /** 換頁的指令：看別人的書時要一直停在那個人的。 */
        String turn(String chapter) { return mine ? (chapter.isEmpty() ? "" : " book " + chapter) : " read" + (chapter.isEmpty() ? "" : " " + chapter); }
    }

    static Owner self(Player p) { return new Owner(p.getUniqueId(), p.getName(), true); }

    void open(Player p, String chapter) {
        drawn = plugin.looks.wears(p);
        show(p, pages(p, chapter));
    }

    /** 翻別人的圖鑑。 */
    void open(Player p, Owner of, String chapter) {
        drawn = plugin.looks.wears(p);
        show(p, "here".equals(chapter) ? pages(of, null) : pages(of, chapter));
    }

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

    /** 寫在實體書裡的內容：讀的時候會翻最新的，這份只在插件拿掉之後才看得到。 */
    String keepsake(Player p) {
        Records r = plugin.records;
        List<String> names = plugin.fish.values().stream().filter(f -> r.best(p.getUniqueId(), f) > 0).map(f -> Text.pick(f.name())).toList();
        List<String> out = new ArrayList<>(List.of(page(List.of(bold(Text.say("book-title") + "\n", INK), t(p.getName() + "\n\n", SOFT), t(Text.say("book-fish", names.size(), plugin.fish.size()) + "\n", INK), t(Text.say("book-events", r.met(p.getUniqueId()), plugin.happenings.size()), INK)))));
        for (int i = 0; i < names.size(); i += 12) out.add(page(List.of(t(String.join("\n", names.subList(i, Math.min(names.size(), i + 12))), INK))));
        return "written_book_content={title:\"" + Text.say("book-title").replace("\"", "") + "\",author:\"" + p.getName() + "\",pages:[" + String.join(",", out.stream().map(x -> "{raw:" + x + "}").toList()) + "]}";
    }

    // ==================== 頁面 ====================

    /** 封面加目錄。chapter 是地點代號、events 或 here。每章是一本，點了會換書，所以加再多魚也翻得完。 */
    List<String> pages(Player p, String chapter) {
        if ("here".equals(chapter)) {
            Fish.Spot at = Fish.Spot.of(p.getWorld(), p.getLocation().getBlock().getBiome(), IceHole.near(p.getLocation()), plugin.high(p.getLocation()));
            return fish(self(p), Text.say("book-here"), null, plugin.fish.values().stream().filter(f -> f.lives(at)).toList());
        }
        return pages(self(p), chapter);
    }

    private List<String> pages(Owner p, String chapter) {
        if (chapter == null) return cover(p);
        if (chapter.equals("events")) return events(p);
        Map<String, List<Fish>> all = chapters();
        if (!all.containsKey(chapter)) return cover(p);
        List<String> order = new ArrayList<>(all.keySet());
        int i = order.indexOf(chapter) + 1;
        return fish(p, title(chapter), i < order.size() ? order.get(i) : null, all.get(chapter));
    }

    /** 每條魚放在牠的第一個地點那章，不重複算。 */
    Map<String, List<Fish>> chapters() {
        Map<String, List<Fish>> out = new LinkedHashMap<>();
        for (String id : plugin.places.keySet()) out.put(id, new ArrayList<>());
        out.put(ANYWHERE, new ArrayList<>());
        for (Fish f : plugin.fish.values()) out.get(f.places().stream().map(Fish.Place::id).filter(out::containsKey).findFirst().orElse(ANYWHERE)).add(f);
        out.values().removeIf(List::isEmpty);
        return out;
    }

    String title(String chapter) { return chapter.equals(ANYWHERE) ? Text.say("where-any") : Text.pick(plugin.places.get(chapter).name()); }

    private List<String> cover(Owner p) {
        Records r = plugin.records;
        int kinds = r.kinds(p.id()), best = (int) plugin.fish.values().stream().filter(f -> stars(f, r.best(p.id(), f)) == 3).count();
        Page.Bit gold = Page.text("★★★ " + best, GOLD).with(hover(Text.say("book-stars-about")));
        Page c = new Page().add(Page.bold(Text.say("book-title"), INK)).ends(List.of(Page.text(Page.fit(p.name(), Page.WIDE - gold.wide() - 4), SOFT)), gold);
        c.bar(part(kinds, plugin.fish.size()), DONE);
        c.add(Page.text(Text.say("book-fish", kinds, plugin.fish.size()), INK)).add(Page.text(Text.say("book-events", r.met(p.id()), plugin.happenings.size()), INK)).gap();
        if (p.mine()) c.add(go("→ " + Text.say("book-here"), " here"));
        c.add(turn("→ " + Text.say("book-places"), 2)).add(go("→ " + Text.say("book-met"), p.turn("events")));
        if (p.mine()) c.add(go("→ " + Text.say("guide"), " help"));
        if (p.mine() && (plugin.stall != null || plugin.fisherman.open())) c.gap().add(Page.text(Text.say(plugin.stall != null ? "book-trade-caravan" : "book-trade-villager"), SOFT));
        List<String> out = new ArrayList<>(List.of(c.done()));
        List<Map.Entry<String, List<Fish>>> all = new ArrayList<>(chapters().entrySet());
        for (int i = 0; i < all.size(); i += LINES) {
            c = new Page().add(Page.bold(Text.say("book-places"), INK)).gap();
            for (Map.Entry<String, List<Fish>> e : all.subList(i, Math.min(all.size(), i + LINES))) {
                int got = got(p, e.getValue()), of = e.getValue().size();
                String name = title(e.getKey()), color = got == of ? DONE : LINK;
                Page.Bit n = Page.text(got == of ? "✔" : got + "/" + of, got == of ? DONE : SOFT);
                c.ends(List.of(go(Page.fit(name, Page.WIDE - n.wide() - 4), p.turn(e.getKey()), color).with(hover(name + "\n" + got + "/" + of))), n);
            }
            out.add(c.foot(turn(Text.say("book-cover"), 1), between("book-cover", i + LINES < all.size() ? "book-more" : null), i + LINES < all.size() ? turn(Text.say("book-more"), out.size() + 2) : Page.gap(0)).done());
        }
        return out;
    }

    /** 一章的魚：先是清單，再一種一頁。 */
    private List<String> fish(Owner p, String title, String next, List<Fish> in) {
        List<Fish> order = new ArrayList<>(in);
        order.sort(java.util.Comparator.comparing(Fish::rarity));
        int lists = Math.max(1, (order.size() + ROWS - 1) / ROWS), got = got(p, order);
        List<String> out = new ArrayList<>();
        for (int i = 0; i < lists; i++) {
            Page c = head(title, got, order.size());
            for (int j = i * ROWS; j < Math.min(order.size(), (i + 1) * ROWS); j++) row(c, p, order.get(j), 1 + lists + j);
            if (order.isEmpty()) c.add(Page.text(Text.say("book-none"), SOFT));
            boolean more = i + 1 < lists;
            String key = more ? "book-more" : next == null ? null : "book-next";
            Page.Bit right = more ? turn(Text.say(key), i + 2) : next == null ? Page.gap(0) : go(Text.say(key), p.turn(next)).with(hover(title(next)));
            out.add(c.foot(go(Text.say("book-cover"), p.turn("")), between("book-cover", key), right).done());
        }
        for (int j = 0; j < order.size(); j++) out.add(entry(p, order.get(j), 1 + j / ROWS, j > 0 ? lists + j : 0, j + 1 < order.size() ? lists + j + 2 : 0));
        return out;
    }

    /** 清單的一行：釣過的有圖示、名字和星星，沒釣過的只說什麼時候才有。 */
    private void row(Page c, Owner p, Fish f, int page) {
        double cm = plugin.records.best(p.id(), f);
        String rare = Text.say("rarity-" + f.rarity().key()), more = click(page);
        if (cm <= 0) {
            String when = when(f);
            c.add(Page.text("？", SHADE.get(f.rarity())).with(more), Page.gap(4), Page.text(Page.fit(when.isEmpty() ? Text.say("book-unmet") : Text.say("book-unmet-when", when), 96), SOFT).with(more).with(hover(rare + "\n" + habitat(f))));
            return;
        }
        int n = stars(f, cm), room = Page.WIDE - Page.ICON - 8;
        String name = Text.pick(f.name());
        // 名字太長先省掉空的星星，還是放不下才截短
        boolean slim = Page.wide(name, false) > room - 24;
        Page.Bit star = rating(slim ? "★".repeat(n) : "★".repeat(n) + "☆".repeat(3 - n));
        c.ends(List.of(icon(f).with(more), Page.gap(4), Page.text(Page.fit(name, room - star.wide()), SHADE.get(f.rarity())).with(more).with(hover(name + "\n" + rare + "\n" + mine(p, cm)))), star);
    }

    private List<String> events(Owner p) {
        List<String> out = new ArrayList<>();
        int pages = 0;
        for (Happening.Kind k : Happening.Kind.values()) pages += (int) (plugin.happenings.values().stream().filter(h -> h.kind() == k).count() + ROWS - 1) / ROWS;
        for (Happening.Kind k : Happening.Kind.values()) {
            List<Happening> all = plugin.happenings.values().stream().filter(h -> h.kind() == k).toList();
            int got = (int) all.stream().filter(h -> plugin.records.times(p.id(), h) > 0).count();
            for (int i = 0; i < all.size(); i += ROWS) {
                Page c = head(Text.say("kind-" + k.name().toLowerCase(Locale.ROOT)), got, all.size());
                for (Happening h : all.subList(i, Math.min(all.size(), i + ROWS))) {
                    int n = plugin.records.times(p.id(), h);
                    if (n == 0) {
                        c.add(Page.text("？？？", SOFT));
                        continue;
                    }
                    String name = h.title(p.name());
                    Page.Bit times = Page.text("×" + n, SOFT);
                    c.ends(List.of(Page.text(Page.fit(name, Page.WIDE - times.wide() - 4), INK).with(hover(name))), times);
                }
                boolean more = out.size() + 1 < pages;
                out.add(c.foot(go(Text.say("book-cover"), p.turn("")), between("book-cover", more ? "book-more" : null), more ? turn(Text.say("book-more"), out.size() + 2) : Page.gap(0)).done());
            }
        }
        if (out.isEmpty()) out.add(new Page().foot(go(Text.say("book-cover"), p.turn(""))).done());
        return out;
    }

    /** 一條魚。back、forward 是 0 代表沒有。 */
    private String entry(Owner p, Fish f, int list, int back, int forward) {
        Records r = plugin.records;
        double cm = r.best(p.id(), f);
        String shade = SHADE.get(f.rarity());
        Page c = new Page();
        if (cm > 0) c.add(icon(f), Page.gap(4), Page.bold(Text.pick(f.name()), INK));
        else c.add(Page.bold("？？？", SOFT));
        Page.Bit rare = Page.text(Text.say("rarity-" + f.rarity().key()), shade);
        if (cm > 0) c.ends(List.of(rare), rating("★".repeat(stars(f, cm)) + "☆".repeat(3 - stars(f, cm)))).gap().add(Page.text(Text.pick(f.lore()), SOFT));
        else c.add(rare).gap().add(Page.text(Text.say("book-unmet"), SOFT));
        c.gap().add(Page.text(habitat(f), INK)).gap();
        if (cm > 0) {
            c.add(Page.text(Page.fit(mine(p, cm), Page.WIDE), INK));
            c.bar(Math.max(0.01, f.grade(cm)), shade).ends(List.of(Page.text(cm(f.min()), SOFT)), Page.text(cm(f.max()), SOFT));
        }
        if (r.holder(f) != null) {
            String top = Text.say("book-top", r.record(f), r.holder(f));
            c.add(Page.text(Page.fit(top, Page.WIDE), INK).with(hover(top)));
        }
        String a = Text.say("book-before"), m = Text.say("book-index"), z = Text.say("book-after");
        int left = Page.wide(a, false), mid = Page.wide(m, false), right = Page.wide(z, false), side = (Page.WIDE - mid) / 2;
        return c.foot(back > 0 ? turn(a, back) : Page.gap(left), Page.gap(side - left), turn(m, list), Page.gap(Page.WIDE - side - mid - right), forward > 0 ? turn(z, forward) : Page.gap(0)).done();
    }

    // ==================== 小零件 ====================

    private Page.Bit icon(Fish f) { return Page.icon(f, drawn && plugin.looks.has(f)); }

    /** 每一章的開頭：名字、進度條、幾分之幾。 */
    private static Page head(String title, int got, int of) {
        return new Page().add(Page.bold(Page.fit(title, Page.WIDE - title.length()), INK)).bar(part(got, of), DONE).add(Page.text(got + "/" + of, SOFT)).gap();
    }

    private static double part(int got, int of) { return of == 0 ? 0 : (double) got / of; }

    private int got(Owner p, List<Fish> in) { return (int) in.stream().filter(f -> plugin.records.best(p.id(), f) > 0).count(); }

    /** 一到三顆星，看釣過最大的有多接近這種魚的極限。沒釣過是 0。 */
    int stars(Fish f, double cm) {
        if (cm <= 0) return 0;
        List<Double> at = plugin.settings().getDoubleList("book-stars");
        return 1 + (int) at.stream().limit(2).filter(x -> f.grade(cm) >= x).count();
    }

    private static Page.Bit rating(String stars) { return Page.text(stars, GOLD).with(hover(Text.say("book-stars-about"))); }

    private static String mine(Owner p, double cm) { return p.mine() ? Text.say("book-yours", cm) : Text.say("book-their", p.name(), cm); }

    private static String cm(double n) { return n == Math.rint(n) ? String.valueOf((long) n) : String.valueOf(n); }

    private static String click(int page) { return "click_event:{action:\"change_page\",page:" + page + "}"; }

    private static String hover(String text) { return "hover_event:{action:\"show_text\",value:" + t(text, "white") + "}"; }

    private static Page.Bit turn(String text, int page) { return Page.text(text, LINK).with(click(page)); }

    private static Page.Bit go(String text, String args) { return go(text, args, LINK); }

    private static Page.Bit go(String text, String args, String color) { return Page.text(text, color).with("click_event:{action:\"run_command\",command:\"/fishing" + args + "\"}"); }

    /** 最下面一行左右兩個連結中間的空白。 */
    private static Page.Bit between(String left, String right) { return right == null ? Page.gap(0) : Page.gap(Page.WIDE - Page.wide(Text.say(left), false) - Page.wide(Text.say(right), false)); }

    /** 時間、天氣、月相，都不挑就是空的。 */
    private static String when(Fish f) {
        List<String> l = new ArrayList<>();
        for (String s : List.of(f.time(), f.weather(), f.moon())) if (!s.equals("any")) l.add(Text.say("when-" + s));
        return String.join(Text.mark("book-comma"), l);
    }

    /** 在哪裡、什麼時候釣得到。 */
    static String habitat(Fish f) {
        List<String> l = new ArrayList<>();
        if (!f.hint().isEmpty()) l.add(Text.pick(f.hint()));
        else if (!f.places().isEmpty()) for (Fish.Place x : f.places()) l.add(Text.pick(x.name()));
        else l.add(Text.say(f.world().equals("end") ? "where-end" : f.world().equals("nether") ? "where-nether" : "where-any"));
        String where = String.join(Text.mark("book-or"), l);
        String when = when(f);
        return when.isEmpty() ? where : where + Text.mark("book-comma") + when;
    }
}
