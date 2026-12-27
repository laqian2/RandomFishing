package me.qian2.fishing;

import me.qian2.shared.Text;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** oddities 資料夾裡的一件事：威脅、驚喜或離譜。 */
record Happening(String id, Kind kind, String name, String say, double weight, String sign, boolean announce, String world, List<Map<?, ?>> steps, List<String> prize, org.bukkit.Material icon) {
    enum Kind { THREAT, SURPRISE, ABSURD }

    String title(org.bukkit.entity.Player p) { return title(p.getName()); }

    String title(String who) { return Text.pick(name).replace("%player%", who); }

    static Happening parse(String id, ConfigurationSection s) {
        Kind kind;
        try {
            kind = Kind.valueOf(s.getString("kind", "").trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("kind 要寫 threat、surprise 或 absurd｜kind must be threat, surprise or absurd");
        }
        List<Map<?, ?>> steps = s.getMapList("do");
        if (steps.isEmpty()) throw new IllegalArgumentException("缺少 do｜missing do");
        for (Map<?, ?> m : steps) Actions.Args.verb(m);
        return new Happening(id, kind, s.getString("name", id), s.getString("say", ""), s.getDouble("weight", 10),
                s.getString("sign", kind == Kind.SURPRISE ? "sparkle" : kind == Kind.ABSURD ? "strange" : "dark").toLowerCase(Locale.ROOT),
                s.getBoolean("announce", kind == Kind.ABSURD), s.getString("world", "any"), new ArrayList<>(steps), s.getStringList("prize"), org.bukkit.Material.matchMaterial(s.getString("icon", "")));
    }
}
