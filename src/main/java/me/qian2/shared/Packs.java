package me.qian2.shared;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.function.UnaryOperator;

/**
 * 放很多檔案的資料夾：一個檔案可以寫一種或很多種，最外層的名字就是代號，檔名和子資料夾隨便取。
 * 寫錯的檔案只少那一份，其他照常。
 */
public final class Packs {
    /** 一種東西和它寫在哪個檔案。 */
    public record Entry(String id, String file, ConfigurationSection s) {}

    /** 使用者的值和現在內建的值算不算一樣。 */
    public interface Same { boolean same(String key, Object mine, Object built); }

    private final Plugin plugin;
    private final Updates updates;
    /** 剛搬過的檔案剩下什麼。 */
    private final Map<String, String> done = new HashMap<>();

    public Packs(Plugin plugin, Updates updates) {
        this.plugin = plugin;
        this.updates = updates;
    }

    // ==================== 讀 ====================

    /** 把內建的檔案放出去。使用者刪掉或搬走的不會再長回來，整個資料夾刪掉才會全部重來。 */
    public void ship(List<String> names) {
        Map<String, Boolean> fresh = new HashMap<>();
        for (String n : names) {
            boolean all = fresh.computeIfAbsent(n.substring(0, n.indexOf('/') + 1), f -> !at(f).isDirectory());
            if (all || at(n).exists() || !at(".defaults/" + n).exists()) updates.sync(n);
        }
    }

    /** 資料夾裡所有 .yml 的路徑，內建的照原本的順序排前面，其他照檔名。 */
    public List<String> files(String folder, List<String> names) {
        Set<String> out = new LinkedHashSet<>();
        for (String n : names) if (n.startsWith(folder + "/") && at(n).isFile()) out.add(n);
        walk(folder, 0, out);
        return new ArrayList<>(out);
    }

    private void walk(String path, int deep, Set<String> out) {
        File[] in = at(path).listFiles();
        if (in == null || deep > 5) return;
        Arrays.sort(in);
        for (File f : in) {
            String n = path + "/" + f.getName();
            if (f.getName().startsWith(".")) continue;
            if (f.isDirectory()) walk(n, deep + 1, out);
            else if (n.toLowerCase(Locale.ROOT).endsWith(".yml")) out.add(n);
        }
    }

    /**
     * 資料夾裡的每一種東西，關掉的不算。同一個代號寫了兩次時用後面的，所以使用者自己的檔案贏過內建的。
     * lone 是舊的寫法才有的欄位：最外層有它，整個檔案就是一種，代號是檔名。沒有這種舊寫法就給 null。
     */
    public Map<String, Entry> read(String folder, List<String> names, String lone) {
        Map<String, Entry> out = new LinkedHashMap<>();
        for (String n : files(folder, names)) {
            YamlConfiguration y;
            try {
                y = parse(text(at(n)));
            } catch (IOException | InvalidConfigurationException | RuntimeException e) {
                boolean ours = names.contains(n);
                plugin.getLogger().warning(n + " 格式有錯，" + (ours ? "先用內建的" : "先略過") + "。常見原因：少了空格、少了引號、用了全形冒號。");
                plugin.getLogger().warning(n + " is not valid, " + (ours ? "using the built-in one" : "skipped") + ". Check spaces, quotes, and colons. " + e.getMessage());
                if (!ours) continue;
                try {
                    y = parse(updates.fresh(n));
                } catch (IOException | InvalidConfigurationException x) {
                    continue;
                }
            }
            if (!y.getBoolean("enabled", true)) continue;
            if (lone != null && y.contains(lone) && !y.isConfigurationSection(lone)) {
                put(out, new Entry(stem(n), n, y));
                continue;
            }
            for (String id : y.getKeys(false)) {
                ConfigurationSection s = y.getConfigurationSection(id);
                if (s != null) {
                    if (s.getBoolean("enabled", true)) put(out, new Entry(id, n, s));
                } else if (!id.equals("enabled")) plugin.getLogger().warning(n + " > " + id + " 沒有內容或少了縮排，先略過｜nothing under it or not indented, skipped");
            }
        }
        return out;
    }

    private void put(Map<String, Entry> out, Entry e) {
        Entry old = out.put(e.id, e);
        if (old != null) plugin.getLogger().warning(e.id + " 寫了兩次，用 " + e.file + " 的，不用 " + old.file + " 的｜" + e.id + " is written twice, using the one in " + e.file + ", not " + old.file);
    }

    private static String stem(String n) { return n.substring(n.lastIndexOf('/') + 1, n.length() - 4); }

    // ==================== 從舊的寫法搬過來 ====================

    /**
     * 以前寫在 from 裡的東西搬到新的檔案。使用者改過、加上、刪掉的都帶過去，沒動過的用新版。原本的檔案留一份在 backup。
     * pick 從舊檔案挑出「代號: 內容」。cut 把搬走的部分從文字裡拿掉：沒有東西要搬就回傳 null，整份都不要了就回傳空字串。
     * names 是內建的新檔案，other 是自己加的東西放哪裡。
     */
    public void move(String from, Function<YamlConfiguration, ConfigurationSection> pick, UnaryOperator<String> cut, List<String> names, String other, Same same) {
        File mine = at(from), kept = at(".defaults/" + from);
        if (!mine.exists()) return;
        try {
            String text = text(mine), left = cut.apply(text);
            if (left == null) return;
            ConfigurationSection now = pick.apply(parse(text)), before = kept.exists() ? pick.apply(parse(text(kept))) : null;
            // 同一個檔案接連搬好幾段時，只留最原本的那一份
            if (!text.equals(done.get(from))) {
                File backup = at("backup/before-split/" + from);
                for (int i = 2; backup.exists(); i++) backup = at("backup/before-split/" + from.replace(".yml", "-" + i + ".yml"));
                backup.getParentFile().mkdirs();
                Files.copy(mine.toPath(), backup.toPath());
            }
            done.put(from, left);
            boolean first = names.stream().noneMatch(n -> at(n).exists());
            for (String n : names) if (!at(n).exists()) updates.sync(n);
            int changes = now == null ? 0 : carry(now, before, names, other, same, first);
            if (left.isBlank()) {
                Files.delete(mine.toPath());
                Files.deleteIfExists(kept.toPath());
            } else {
                Files.writeString(mine.toPath(), left);
                String old = kept.exists() ? cut.apply(text(kept)) : null;
                if (old != null) Files.writeString(kept.toPath(), old);
            }
            boolean many = other.contains("/");
            String to = many ? other.substring(0, other.indexOf('/')) : other;
            plugin.getLogger().info(from + " 的內容搬到 " + to + (many ? " 資料夾了" : " 了") + (changes == 0 ? "" : "，你改過的 " + changes + " 項都保留") + "，舊檔在 backup/before-split｜moved from " + from + " to " + (many ? "the " + to + " folder" : to)
                    + (changes == 0 ? "" : ", kept your " + changes + " changes") + ", old file is in backup/before-split");
        } catch (IOException | InvalidConfigurationException | RuntimeException e) {
            plugin.getLogger().warning(from + " 沒有搬過去，舊檔還在｜not moved, the old file is untouched: " + e.getMessage());
        }
    }

    private int carry(ConfigurationSection now, ConfigurationSection before, List<String> names, String other, Same same, boolean first) throws IOException, InvalidConfigurationException {
        Map<String, YamlConfiguration> open = new LinkedHashMap<>();
        Map<String, String> where = new HashMap<>();
        for (String n : names) if (at(n).exists()) {
            YamlConfiguration y = parse(text(at(n)));
            open.put(n, y);
            // 關掉的範例不算內建的
            for (String id : y.getKeys(false)) if (y.getBoolean(id + ".enabled", true)) where.putIfAbsent(id, n);
        }
        if (!open.containsKey(other)) open.put(other, at(other).exists() ? parse(text(at(other))) : new YamlConfiguration());
        Set<String> touched = new LinkedHashSet<>();
        int n = 0;
        // 他刪掉的
        if (before != null) for (String k : before.getKeys(true)) {
            if (now.contains(k)) continue;
            String f = where.get(k.split("\\.")[0]);
            int dot = k.lastIndexOf('.');
            if (f == null || dot >= 0 && !now.contains(k.substring(0, dot)) || !open.get(f).contains(k)) continue;
            open.get(f).set(k, null);
            touched.add(f);
            n++;
        }
        // 第一次搬又看不出改過什麼時，以前也是只有他檔案裡寫的才算數
        else if (first && other.contains("/")) for (Map.Entry<String, String> e : where.entrySet()) {
            YamlConfiguration y = open.get(e.getValue());
            if (now.contains(e.getKey())) continue;
            y.set(e.getKey(), null);
            touched.add(e.getValue());
            n++;
        }
        for (String id : now.getKeys(false)) {
            String f = where.getOrDefault(id, other);
            YamlConfiguration y = open.get(f);
            Set<String> leaves = new LinkedHashSet<>();
            if (now.isConfigurationSection(id)) for (String k : now.getConfigurationSection(id).getKeys(true)) leaves.add(id + "." + k);
            else leaves.add(id);
            List<String> changed = new ArrayList<>();
            for (String k : leaves) {
                if (now.isConfigurationSection(k)) continue;
                Object was = before == null ? y.get(k) : before.get(k);
                if (!Objects.equals(now.get(k), was) && !(before == null && was != null && same.same(k, now.get(k), was))) changed.add(k);
            }
            if (changed.isEmpty()) continue;
            // 新版已經沒有的東西，使用者改過就整件留下，不要只剩半件
            boolean whole = !y.contains(id);
            for (String k : whole ? leaves : changed) if (!now.isConfigurationSection(k)) y.set(k, now.get(k));
            touched.add(f);
            n += whole ? 1 : changed.size();
        }
        for (String f : touched) {
            at(f).getParentFile().mkdirs();
            open.get(f).save(at(f));
        }
        return n;
    }

    /** 整個檔案就是一種的舊寫法，改成外面多一層代號。只改使用者沒搬走的內建檔案。 */
    public void wrap(String name, String lone) {
        for (String n : List.of(name, ".defaults/" + name)) try {
            if (!at(n).exists()) continue;
            String text = text(at(n));
            YamlConfiguration y = parse(text);
            if (!y.contains(lone) || y.isConfigurationSection(lone)) continue;
            StringBuilder out = new StringBuilder();
            boolean head = true;
            for (String line : text.replace("\uFEFF", "").replace("\r\n", "\n").split("\n", -1)) {
                if (head && !line.isBlank() && !line.startsWith("#")) {
                    out.append(stem(name)).append(":\n");
                    head = false;
                }
                out.append(head || line.isBlank() ? "" : "  ").append(line).append('\n');
            }
            Files.writeString(at(n).toPath(), out.toString());
        } catch (IOException | InvalidConfigurationException | RuntimeException e) {
            // 讀不懂就別動，後面讀的時候會說哪裡錯
        }
    }

    /** 從文字裡拿掉一整段，例如 merchants.types，其他一個字都不動。沒有這段就是 null。 */
    public static String cut(String text, String path) {
        String[] want = path.split("\\.");
        List<String> out = new ArrayList<>(), notes = new ArrayList<>();
        int[] at = new int[want.length];
        int deep = 0, skip = -1;
        boolean found = false;
        for (String line : text.replace("\uFEFF", "").split("\n", -1)) {
            String s = line.stripLeading();
            int indent = line.length() - s.length();
            boolean blank = s.isBlank(), note = s.startsWith("#");
            if (skip >= 0) {
                // 靠左的註解要看下一行才知道是不是還在這一段裡
                if (blank || note && indent <= skip) notes.add(line);
                else if (!note && (indent > skip || indent == skip && s.startsWith("- "))) notes.clear();
                if (blank || note || indent > skip || indent == skip && s.startsWith("- ")) continue;
                skip = -1;
                out.addAll(notes);
                notes.clear();
            }
            if (!blank && !note) {
                while (deep > 0 && indent <= at[deep - 1]) deep--;
                if (deep < want.length && (deep == 0 ? indent == 0 : indent > at[deep - 1]) && s.matches("(['\"]?)" + java.util.regex.Pattern.quote(want[deep]) + "\\1\\s*:.*\\s*")) {
                    if (deep == want.length - 1) {
                        skip = indent;
                        found = true;
                        continue;
                    }
                    at[deep++] = indent;
                }
            }
            out.add(line);
        }
        if (skip >= 0) out.addAll(notes);
        return found ? String.join("\n", out) : null;
    }

    private File at(String name) { return new File(plugin.getDataFolder(), name); }

    private static String text(File f) throws IOException { return new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8); }

    private static YamlConfiguration parse(String text) throws InvalidConfigurationException {
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString(text.replace("\uFEFF", ""));
        return y;
    }
}
