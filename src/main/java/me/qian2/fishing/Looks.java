package me.qian2.fishing;

import me.qian2.shared.Text;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 材質包：內建的魚、魚餌、鱗片、圖鑑和信有自己的圖，預設關閉。開了以後玩家進來會問一次，按否也能玩，看到的是原版的樣子。
 * 檔案在 GitHub，網址和驗證碼跟著插件版本走（textures.yml），所以圖改版時玩家的遊戲會自己換新。
 */
final class Looks implements Listener {
    /** 固定的編號，送新版時會取代舊的。 */
    private static final UUID PACK = UUID.nameUUIDFromBytes("randomfishing:textures".getBytes(StandardCharsets.UTF_8));

    private final FishingPlugin plugin;
    /** 魚的代號和它畫圖時的外觀。使用者換掉外觀的魚就不套用。 */
    private final Map<String, String> drawn = new HashMap<>();
    /** 雜物的圖和它畫圖時的外觀。 */
    private final Map<String, String> things = new HashMap<>();
    private String url = "";
    private byte[] sha1 = {};
    /** 已經套用好的人。 */
    private final Set<UUID> wearing = new HashSet<>();

    Looks(FishingPlugin plugin) {
        this.plugin = plugin;
        try (InputStream in = plugin.getResource("textures.yml")) {
            if (in == null) return;
            YamlConfiguration y = YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
            url = y.getString("url", "");
            sha1 = HexFormat.of().parseHex(y.getString("sha1", ""));
            for (String k : y.getConfigurationSection("fish").getKeys(false)) drawn.put(k, y.getString("fish." + k));
            for (String k : y.getConfigurationSection("things").getKeys(false)) things.put(k, y.getString("things." + k));
        } catch (IOException | RuntimeException e) {
            plugin.getLogger().warning("材質包資料讀不到，先不用｜Textures are unavailable: " + e);
            drawn.clear();
            things.clear();
        }
    }

    boolean on() { return plugin.settings().getBoolean("textures", false) && sha1.length == 20; }

    /** 這條魚有沒有專屬的圖。 */
    boolean has(Fish f) { return look(f).equals(drawn.get(f.id())); }

    /** 這樣雜物有沒有專屬的圖。使用者換掉外觀的就不套用。 */
    boolean has(String thing, String item) { return item.replaceFirst("^minecraft:", "").replaceAll("[^a-z0-9_].*", "").equals(things.get(thing)); }

    private static String look(Fish f) { return (f.model() == null ? f.item() : f.model()).replaceAll("[^a-z0-9_].*", ""); }

    /** 這個人看得到新圖嗎。 */
    boolean wears(Player p) { return wearing.contains(p.getUniqueId()); }

    private void offer(Player p) { p.addResourcePack(PACK, url, sha1, Text.say("textures-ask"), false); }

    /** 管理員打開或關掉。寫回 config.yml，註解不動，場上的人馬上生效。 */
    void set(boolean on) throws IOException {
        boolean before = on();
        File f = new File(plugin.getDataFolder(), "config.yml");
        String s = Files.readString(f.toPath()), line = "textures: " + on;
        Files.writeString(f.toPath(), s.matches("(?s)(^|.*\\n)textures:.*") ? s.replaceFirst("(?m)^textures:.*$", line) : s + "\n" + line + "\n");
        plugin.settings().set("textures", on);
        if (before != on()) changed();
    }

    /** 開關變了，場上的人跟著換。 */
    void changed() {
        for (Player p : plugin.getServer().getOnlinePlayers()) {
            if (on()) offer(p);
            else p.removeResourcePack(PACK);
        }
        if (!on()) wearing.clear();
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        // 等他真的進來再做
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (!p.isOnline()) return;
            // 舊版釣到的魚和雜物換成新的格式，才疊得起來，也才有圖
            plugin.shop.refresh(p);
            if (on()) offer(p);
        }, 20L);
    }

    @EventHandler
    public void onStatus(PlayerResourcePackStatusEvent e) {
        if (!PACK.equals(e.getID())) return;
        switch (e.getStatus()) {
            case SUCCESSFULLY_LOADED -> wearing.add(e.getPlayer().getUniqueId());
            case ACCEPTED, DOWNLOADED -> {}
            default -> wearing.remove(e.getPlayer().getUniqueId());
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) { wearing.remove(e.getPlayer().getUniqueId()); }
}
