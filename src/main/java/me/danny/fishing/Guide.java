package me.danny.fishing;

import net.md_5.bungee.api.ChatColor;
import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.HoverEvent;
import net.md_5.bungee.api.chat.TextComponent;
import net.md_5.bungee.api.chat.hover.content.Text;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static me.danny.fishing.Text.pick;
import static me.danny.fishing.Text.say;

/** 指令說明：聊天裡的文字，點了就執行，游標停著會看到細節。後台看到的是一樣的字，只是不能點。 */
final class Guide {
    /** 指令、說明文字的代號。 */
    private static final String[][] EVERYONE = {{"", "book"}, {" here", "here"}, {" top", "top"}, {" book events", "met"}};
    private static final String[][] ADMIN = {{" test", "test"}, {" next", "next"}, {" give", "give"}, {" chance", "chance"}, {" textures", "textures"}, {" reload", "reload"}, {" update", "update"}};
    private static final String TITLE = "#F2EFE6", LINK = "#A9C7D8", PLAIN = "#DAD7CE", SOFT = "#8F8C84";
    /** 聊天背景是深色的，所以比圖鑑裡的亮。 */
    private static final Map<Fish.Rarity, String> SHADE = Map.of(Fish.Rarity.COMMON, PLAIN, Fish.Rarity.UNCOMMON, "#DCC98A", Fish.Rarity.RARE, "#8FC0CC", Fish.Rarity.LEGENDARY, "#C9A3C7", Fish.Rarity.MYTHIC, "#CB9494");

    private static final String PAGE = "https://github.com/laqian2/RandomFishing";

    private final FishingPlugin plugin;

    Guide(FishingPlugin plugin) { this.plugin = plugin; }

    // ==================== 指令 ====================

    void open(CommandSender to, String topic, String chapter) {
        boolean admin = to.hasPermission("fishing.admin");
        to.sendMessage("");
        if (admin && to instanceof Player p && (topic.equals("test") || topic.equals("next") || topic.equals("give"))) {
            if (chapter == null) choose(p, topic);
            else fish(p, topic, chapter);
            return;
        }
        commands(to, "guide", EVERYONE);
        if (admin) commands(to, "guide-admin", ADMIN);
        page(to);
    }

    /** 最後一行：點了打開 GitHub 頁面。後台不能點，直接印網址。 */
    private static void page(CommandSender to) {
        if (!(to instanceof Player)) {
            to.sendMessage(PAGE);
            return;
        }
        TextComponent line = text("GitHub", LINK);
        line.addExtra(text("　" + say("guide-github"), SOFT));
        line.setClickEvent(new ClickEvent(ClickEvent.Action.OPEN_URL, PAGE));
        line.setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, new Text(PAGE)));
        send(to, line);
    }

    /** 一行一個指令：要打的字，後面接它做什麼。 */
    private static void commands(CommandSender to, String title, String[][] all) {
        boolean clicks = to instanceof Player;
        TextComponent head = text(say(title), TITLE);
        if (clicks && title.equals("guide")) head.addExtra(text("　" + say("guide-how"), SOFT));
        send(to, head);
        for (String[] c : all) {
            String typed = "/fishing" + c[0];
            TextComponent line = text(typed, LINK);
            line.addExtra(text("　" + say("guide-" + c[1]), SOFT));
            send(to, link(line, typed, say("guide-click")));
        }
    }

    // ==================== 挑一個 ====================

    /** 奇遇和魚餌直接列出來點；魚太多，先挑地點。 */
    private void choose(Player p, String topic) {
        TextComponent head = text(say("guide-" + topic), TITLE);
        send(p, head);
        if (topic.equals("give")) row(p, say("guide-bait"), baits());
        else for (Happening.Kind k : Happening.Kind.values()) {
            List<TextComponent> l = new ArrayList<>();
            for (Happening h : plugin.happenings.values()) if (h.kind() == k) l.add(link(text(h.title(p), PLAIN), "/fishing " + topic + " " + h.id(), pick(h.say())));
            row(p, say("kind-" + k.name().toLowerCase(Locale.ROOT)), l);
        }
        if (!topic.equals("test")) {
            Book b = new Book(plugin);
            List<TextComponent> l = new ArrayList<>();
            for (String c : b.chapters().keySet()) l.add(link(text(b.title(c), LINK), "/fishing help " + topic + " " + c, ""));
            row(p, say("guide-fish"), l);
        }
        send(p, link(text("← " + say("guide"), LINK), "/fishing help", ""));
    }

    private List<TextComponent> baits() {
        List<TextComponent> l = new ArrayList<>();
        ConfigurationSection all = plugin.settings().getConfigurationSection("baits");
        if (all != null) for (String b : all.getKeys(false)) l.add(link(text(pick(all.getString(b + ".name", b)), PLAIN), "/fishing give bait:" + b + " 8", pick(all.getString(b + ".lore", ""))));
        l.add(link(text(say("guide-scale"), PLAIN), "/fishing give scale 8", ""));
        return l;
    }

    private void fish(Player p, String topic, String chapter) {
        Book b = new Book(plugin);
        List<Fish> in = b.chapters().get(chapter);
        if (in == null) {
            choose(p, topic);
            return;
        }
        in.sort(java.util.Comparator.comparing(Fish::rarity));
        List<TextComponent> l = new ArrayList<>();
        for (Fish f : in) l.add(link(text(pick(f.name()), SHADE.get(f.rarity())), "/fishing " + topic + " " + f.id(), say("rarity-" + f.rarity().key()) + "\n" + Book.habitat(f)));
        send(p, text(say("guide-" + topic), TITLE));
        row(p, b.title(chapter), l);
        send(p, link(text("← " + say("guide-" + topic), LINK), "/fishing " + topic, ""));
    }

    // ==================== 機率 ====================

    /** 現在的機率和預設值。點一行，指令會先打好在輸入列，補上數字就行。 */
    void odds(CommandSender to) {
        Odds o = plugin.odds;
        to.sendMessage("");
        TextComponent head = text(say("chance-casts"), TITLE);
        if (to instanceof Player) head.addExtra(text("　" + say("chance-how"), SOFT));
        send(to, head);
        for (String k : Odds.CASTS) odds(to, k, say("chance-" + k), PLAIN, o.cast(k), o.usual(k), o.cast(k));
        TextComponent rest = text(say("chance-vanilla"), SOFT);
        rest.addExtra(text("　" + Odds.show(o.vanilla()) + "%", SOFT));
        send(to, rest);
        send(to, text(say("chance-rarity"), TITLE));
        for (Fish.Rarity r : Fish.Rarity.values()) odds(to, r.key(), say("rarity-" + r.key()), SHADE.get(r), o.rarity(r), o.usual(r), o.rarity(r) * o.cast("fish") / 100);
        send(to, fill(text(say("chance-reset"), LINK), "/fishing chance default", ""));
    }

    private static void odds(CommandSender to, String key, String name, String shade, double now, double usual, double cast) {
        TextComponent line = text(name, shade);
        line.addExtra(text("　" + Odds.show(now) + "%", TITLE));
        String more = cast <= 0 ? say("chance-never") : say("chance-every", Odds.every(cast));
        if (!Odds.show(now).equals(Odds.show(usual))) more += "　" + say("chance-usual", Odds.show(usual));
        line.addExtra(text("　" + more, SOFT));
        send(to, fill(line, "/fishing chance " + key + " ", say("chance-usual", Odds.show(usual))));
    }

    // ==================== 組件 ====================

    /** 「標題　甲・乙・丙」，每個都能點。 */
    private static void row(Player p, String title, List<TextComponent> all) {
        TextComponent line = text(title + "　", SOFT);
        for (int i = 0; i < all.size(); i++) {
            if (i > 0) line.addExtra(text(" · ", SOFT));
            line.addExtra(all.get(i));
        }
        send(p, line);
    }

    private static TextComponent text(String s, String color) {
        TextComponent t = new TextComponent(s);
        t.setColor(ChatColor.of(color));
        return t;
    }

    private static TextComponent link(TextComponent t, String command, String about) {
        t.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command));
        t.setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, new Text(about.isEmpty() ? command : about + "\n§8" + command)));
        return t;
    }

    /** 只把指令打進輸入列，不會馬上執行。 */
    private static TextComponent fill(TextComponent t, String command, String about) {
        t.setClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, command));
        t.setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, new Text(about.isEmpty() ? command : about + "\n§8" + command)));
        return t;
    }

    private static void send(CommandSender to, TextComponent t) { to.spigot().sendMessage(t); }
}
