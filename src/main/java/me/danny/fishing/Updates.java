package me.danny.fishing;

import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 更新插件時自動換新設定檔。.defaults 資料夾存著上次放出去的原廠檔，用來分辨使用者改了什麼：
 * 沒改過就整份換新；改過就用新版當底，再套回使用者改的那幾項。
 */
final class Updates {
    private final FishingPlugin plugin;
    private final List<String> unsure = new ArrayList<>();

    Updates(FishingPlugin plugin) { this.plugin = plugin; }

    /** 確保檔案存在而且是最新的。出任何問題都保留使用者原本的檔案。 */
    void sync(String name) {
        File file = new File(plugin.getDataFolder(), name), kept = new File(plugin.getDataFolder(), ".defaults/" + name);
        try {
            String fresh;
            try (InputStream in = plugin.getResource(name)) {
                if (in == null) return;
                fresh = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            }
            if (!file.exists()) {
                write(file, fresh);
                write(kept, fresh);
                return;
            }
            String mine = text(file);
            if (same(mine, fresh)) {
                if (!kept.exists() || !same(text(kept), fresh)) write(kept, fresh);
                return;
            }
            String before = kept.exists() ? text(kept) : null;
            if (before == null) {
                unsure.add(name);
                return;
            }
            if (same(before, fresh)) return;
            if (same(before, mine)) {
                write(file, fresh);
                write(kept, fresh);
                plugin.getLogger().info(name + " 已更新｜updated");
                return;
            }
            YamlConfiguration merged = parse(fresh);
            int changes = carry(parse(before), parse(mine), merged);
            File backup = new File(plugin.getDataFolder(), "backup/" + name);
            backup.getParentFile().mkdirs();
            Files.copy(file.toPath(), backup.toPath(), StandardCopyOption.REPLACE_EXISTING);
            if (changes == 0) write(file, fresh);
            else merged.save(file);
            write(kept, fresh);
            plugin.getLogger().info(name + " 已更新，你改過的 " + changes + " 項都保留，舊檔在 backup 資料夾｜updated, kept your " + changes + " changes, old file is in backup");
        } catch (IOException | InvalidConfigurationException | RuntimeException e) {
            plugin.getLogger().warning(name + " 沒有更新，先用你原本的檔案｜not updated, keeping your file: " + e.getMessage());
        }
    }

    /** 分不出有沒有改過的檔案，最後一次講完。 */
    void report() {
        if (unsure.isEmpty()) return;
        String list = String.join(", ", unsure);
        unsure.clear();
        plugin.getLogger().warning("這些檔案不是新版，看不出你有沒有改過，所以沒動：" + list + "。想換成新版，刪掉它們再打 /fishing reload");
        plugin.getLogger().warning("These files are not current and may hold your edits, so they were left alone: " + list + ". To get the new versions, delete them and run /fishing reload");
    }

    /** 把使用者改過、加上、刪掉的項目套到新版上，回傳共幾項。 */
    static int carry(YamlConfiguration before, YamlConfiguration mine, YamlConfiguration fresh) {
        int n = 0;
        for (String k : before.getKeys(true)) {
            if (mine.contains(k)) continue;
            int dot = k.lastIndexOf('.');
            if (dot < 0 || mine.contains(k.substring(0, dot))) n++;
            fresh.set(k, null);
        }
        for (String k : mine.getKeys(true)) {
            if (mine.isConfigurationSection(k) || before.contains(k) && Objects.equals(before.get(k), mine.get(k))) continue;
            n++;
            int dot = k.lastIndexOf('.');
            String parent = dot < 0 ? null : k.substring(0, dot);
            // 新版拿掉了整件商品，但使用者改過它：整件留下，不要只剩半件
            if (parent != null && before.isConfigurationSection(parent) && !fresh.isConfigurationSection(parent)) {
                for (String all : mine.getKeys(true)) if (all.startsWith(parent + ".") && !mine.isConfigurationSection(all)) fresh.set(all, mine.get(all));
            }
            fresh.set(k, mine.get(k));
        }
        return n;
    }

    private static YamlConfiguration parse(String text) throws IOException, InvalidConfigurationException {
        File f = File.createTempFile("fishing", ".yml");
        try {
            Files.writeString(f.toPath(), text);
            YamlConfiguration y = new YamlConfiguration();
            y.load(f);
            return y;
        } finally {
            Files.deleteIfExists(f.toPath());
        }
    }

    private static String text(File f) throws IOException { return new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8); }

    private static void write(File f, String text) throws IOException {
        f.getParentFile().mkdirs();
        Files.writeString(f.toPath(), text);
    }

    /** 記事本會改換行和加 BOM，不算有改過。 */
    private static String clean(String s) { return s.replace("\r\n", "\n").replace("\uFEFF", "").stripTrailing(); }

    private static boolean same(String a, String b) { return clean(a).equals(clean(b)); }
}
