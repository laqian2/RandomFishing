package me.danny.fishing;

import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** 指令說明：一本可以點的書。不用打字，點名字就執行；游標停著會看到細節和原本的指令。 */
final class Guide {
    /** 指令、說明文字的代號。 */
    private static final String[][] EVERYONE = {{"", "book"}, {" here", "here"}, {" top", "top"}, {" book events", "met"}};
    private static final String[][] ADMIN = {{" help test", "test"}, {" help next", "next"}, {" help give", "give"}, {" reload", "reload"}, {" update", "update"}};

    private final FishingPlugin plugin;

    Guide(FishingPlugin plugin) { this.plugin = plugin; }

    /** 後台沒有書可以翻，一行一個。 */
    static void print(CommandSender to, boolean admin) {
        Text.send(to, "guide");
        for (String[][] part : admin ? new String[][][]{EVERYONE, ADMIN} : new String[][][]{EVERYONE}) {
            for (String[] c : part) to.sendMessage("§f" + typed(c) + "  §7" + Text.say("guide-" + c[1] + "-about"));
        }
    }

    /** 自己打的時候要打什麼。 */
    private static String typed(String[] c) { return "/fishing" + c[0].replace(" help", "") + (c[0].startsWith(" help") ? " " + Text.say("guide-" + c[1] + "-type") : ""); }

    void open(Player p, String topic, String chapter) { Book.show(p, pages(p, topic, chapter)); }

    List<String> pages(Player p, String topic, String chapter) {
        if (p.hasPermission("fishing.admin")) switch (topic) {
            case "test" -> { return events(p, "test", Happening.Kind.values()); }
            case "next", "give" -> { return chapter == null ? choose(topic) : chosen(p, topic, chapter); }
            default -> {}
        }
        List<String> out = new ArrayList<>(List.of(commands("guide", EVERYONE, p.hasPermission("fishing.admin") ? Book.link("\n" + Text.say("guide-admin") + " →", Book.LINK, 2) : null)));
        if (p.hasPermission("fishing.admin")) out.add(commands("guide-admin", ADMIN, Book.link("← " + Text.say("guide"), Book.LINK, 1)));
        return out;
    }

    /** 一條指令兩行：能點的名字，下面一行小字說明。 */
    private static String commands(String title, String[][] all, String foot) {
        List<String> l = new ArrayList<>(List.of(Book.bold(Text.say(title) + "\n", Book.INK)));
        if (title.equals("guide")) l.add(Book.t(Text.say("guide-how") + "\n\n", Book.SOFT));
        for (String[] c : all) {
            l.add(hint(Book.open("▸ " + Text.say("guide-" + c[1]) + "\n", Book.LINK, c[0]), typed(c)));
            l.add(Book.t("   " + Text.say("guide-" + c[1] + "-short") + "\n", Book.SOFT));
        }
        if (foot != null) l.add(foot);
        return Book.page(l);
    }

    private static String hint(String component, String text) { return text.isEmpty() ? component : Book.with(component, "hover_event:{action:\"show_text\",value:" + Book.t(text, "gray") + "}"); }

    // ==================== 挑一個 ====================

    /** 先挑哪一類。 */
    private List<String> choose(String topic) {
        List<String[]> rows = new ArrayList<>();
        if (topic.equals("next")) for (Happening.Kind k : Happening.Kind.values()) rows.add(new String[]{Text.say("kind-" + low(k)), low(k)});
        else rows.add(new String[]{Text.say("guide-bait"), "bait"});
        for (String c : new Book(plugin).chapters().keySet()) rows.add(new String[]{new Book(plugin).title(c), c});
        List<String> links = new ArrayList<>();
        for (String[] r : rows) links.add(Book.open("▸ " + r[0] + "\n", Book.LINK, " help " + topic + " " + r[1]));
        return paged(Text.say("guide-" + topic), links, "", Text.say("guide"));
    }

    private List<String> chosen(Player p, String topic, String chapter) {
        if (topic.equals("next")) for (Happening.Kind k : Happening.Kind.values()) if (low(k).equals(chapter)) return events(p, "next", k);
        List<String> links = new ArrayList<>();
        String title;
        if (chapter.equals("bait") && topic.equals("give")) {
            title = Text.say("guide-bait");
            ConfigurationSection baits = plugin.settings().getConfigurationSection("baits");
            if (baits != null) for (String b : baits.getKeys(false)) links.add(hint(Book.open(Text.pick(baits.getString(b + ".name", b)) + "\n", Book.INK, " give bait:" + b + " 8"), Text.pick(baits.getString(b + ".lore", ""))));
            links.add(hint(Book.open(Text.say("guide-scale") + "\n", Book.INK, " give scale 8"), "/fishing give scale 8"));
        } else {
            List<Fish> in = new Book(plugin).chapters().get(chapter);
            if (in == null) return choose(topic);
            title = new Book(plugin).title(chapter);
            in.sort(java.util.Comparator.comparing(Fish::rarity));
            for (Fish f : in) links.add(hint(Book.open(Text.pick(f.name()) + "\n", Book.SHADE.get(f.rarity()), " " + topic + " " + f.id()), Text.say("rarity-" + f.rarity().key()) + "\n" + Book.habitat(f)));
        }
        return paged(title, links, " " + topic, Text.say("guide-" + topic));
    }

    private List<String> events(Player p, String topic, Happening.Kind... kinds) {
        List<String> out = new ArrayList<>();
        for (Happening.Kind k : kinds) {
            List<String> links = new ArrayList<>();
            for (Happening h : plugin.happenings.values()) {
                if (h.kind() == k) links.add(hint(Book.open(h.title(p) + "\n", Book.INK, " " + topic + " " + h.id()), Text.pick(h.say()) + "\n/fishing " + topic + " " + h.id()));
            }
            // 直接發生的那本從指令頁來，指定下一竿的從分類頁來
            boolean test = topic.equals("test");
            out.addAll(paged(Text.say("guide-" + topic) + "・" + Text.say("kind-" + low(k)), links, test ? "" : " next", Text.say(test ? "guide" : "guide-next")));
        }
        return out;
    }

    private static List<String> paged(String title, List<String> links, String back, String backName) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i == 0 || i < links.size(); i += Book.LINES) {
            List<String> l = new ArrayList<>(List.of(Book.bold(title + "\n\n", Book.INK)));
            l.addAll(links.subList(i, Math.min(links.size(), i + Book.LINES)));
            l.add(Book.open("\n← " + backName, Book.LINK, " help" + back));
            out.add(Book.page(l));
        }
        return out;
    }

    private static String low(Happening.Kind k) { return k.name().toLowerCase(Locale.ROOT); }
}
