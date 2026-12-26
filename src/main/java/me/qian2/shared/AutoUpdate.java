package me.qian2.shared;

import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.io.DataInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;
import java.util.function.Supplier;
import java.util.jar.JarFile;

/**
 * 去 GitHub 看有沒有新版。下載的 jar 放進伺服器內建的更新資料夾，下次重開由伺服器自己換上，
 * 執行中的 jar 不會動到。網路和檔案都在背景做，不會卡住伺服器。
 */
public final class AutoUpdate {
    /** 發布新版只要更新 repo 裡 release 的 version.yml 和 jar。測試時才換成別的地方。 */
    public static String source = "https://raw.githubusercontent.com/laqian2/%s/main/release/";

    /** 照這個人的語言把代號變成文字。 */
    public interface Words { String say(CommandSender to, String key, Object... args); }

    private static final int BIGGEST = 20 * 1024 * 1024;

    /** needs 是最低的 Minecraft 版本。 */
    public record Release(String version, String needs, String sha256, List<String> notes) {}

    private final Plugin plugin;
    private final File file;
    private final Supplier<ConfigurationSection> settings;
    private final String permission;
    private final Words words;
    private HttpClient http;
    /** 有比較新的版本；沒有就是 null。 */
    private volatile Release found;
    /** 已經下載好、等重開的版本。 */
    private volatile String ready;
    private volatile boolean busy;
    private String told = "";
    private boolean complained;

    /** file 是插件自己的 jar。settings 要有 updates 和 language。permission 是誰會收到通知。 */
    public AutoUpdate(Plugin plugin, File file, Supplier<ConfigurationSection> settings, String permission, Words words) {
        this.plugin = plugin;
        this.file = file;
        this.settings = settings;
        this.permission = permission;
        this.words = words;
    }

    /** off、notify 或 auto。YAML 會把 off 讀成 false；never 這類別的寫法也當成 off。 */
    private String mode() {
        String m = String.valueOf(settings.get().get("updates")).toLowerCase(java.util.Locale.ROOT);
        return m.equals("auto") || m.equals("true") ? "auto" : m.equals("notify") ? "notify" : "off";
    }

    /** 定時檢查。 */
    public void check() {
        if (!mode().equals("off")) run(null, mode().equals("auto"));
    }

    /** 同系列的插件一起更新：叫每一個已安裝的檢查自己。後面有 only 就只管自己，也才不會互相叫個不停。 */
    public void all(CommandSender s, String[] args) {
        if (args.length > 1 && args[1].equalsIgnoreCase("only")) {
            now(s);
            return;
        }
        s.sendMessage("§7" + words.say(s, "update-checking"));
        now(s);
        for (Plugin o : Bukkit.getPluginManager().getPlugins()) {
            if (o == plugin || !o.isEnabled() || !o.getName().startsWith("Random") || !o.getDescription().getAuthors().contains("qian2")) continue;
            for (String c : o.getDescription().getCommands().keySet()) {
                try {
                    Bukkit.dispatchCommand(s, o.getName().toLowerCase(java.util.Locale.ROOT) + ":" + c + " update only");
                } catch (RuntimeException e) {
                    // 別人出錯，不影響其他的
                    plugin.getLogger().warning(o.getName() + ": " + e);
                }
                break;
            }
        }
    }

    /** 好幾個插件一起回報，前面要寫是誰。 */
    private void say(CommandSender to, String key, Object... detail) { to.sendMessage("§f" + plugin.getName() + "　§7" + words.say(to, key, detail)); }

    /** 管理員打 update：馬上檢查，有新版就下載。 */
    private void now(CommandSender s) {
        if (busy) say(s, "update-busy");
        else {
            run(s, true);
        }
    }

    /** 管理員上線時提醒。 */
    public void greet(Player p) {
        Release r = found;
        if (r == null || mode().equals("off") || !p.hasPermission(permission)) return;
        say(p, r.version.equals(ready) ? "update-ready" : "update-found", r.version);
        for (String n : r.notes) p.sendMessage("§7- " + n);
    }

    private void run(CommandSender s, boolean download) {
        if (busy) return;
        busy = true;
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            String key, detail = "";
            try {
                Release r = parse(new String(get("version.yml", 64 * 1024), StandardCharsets.UTF_8), settings.get().getString("language"));
                if (!newer(r.version, plugin.getDescription().getVersion())) {
                    found = null;
                    key = "update-latest";
                    detail = plugin.getDescription().getVersion();
                } else if (newer(r.needs, Bukkit.getBukkitVersion())) {
                    key = "update-server-old";
                    detail = "Minecraft " + r.needs;
                } else {
                    found = r;
                    detail = r.version;
                    key = "update-found";
                    // 下載後還沒重開又出更新的版本，就再抓一次
                    if (download && !r.version.equals(ready)) {
                        fetch(r);
                        ready = r.version;
                    }
                    if (r.version.equals(ready)) key = "update-ready";
                }
            } catch (TooOld e) {
                found = null;
                key = "update-server-old";
                detail = e.getMessage();
            } catch (IOException | InvalidConfigurationException | RuntimeException e) {
                key = "update-failed";
                // 連不上的錯誤訊息看不懂，寫出連不到哪裡就好
                detail = e instanceof java.net.http.HttpTimeoutException || e instanceof java.net.ConnectException || e.getMessage() == null ? "github.com" : e.getMessage();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                busy = false;
                return;
            }
            busy = false;
            String k = key, d = detail;
            // 伺服器正在關就不用說了
            if (plugin.isEnabled()) Bukkit.getScheduler().runTask(plugin, () -> tell(s, k, d));
        });
    }

    private void tell(CommandSender s, String key, String detail) {
        boolean news = key.equals("update-found") || key.equals("update-ready");
        if (s != null) {
            say(s, key, detail);
            if (news) for (String n : found.notes) s.sendMessage("§7- " + n);
        }
        // 每天檢查到同一版，不用一直講
        if (news && s == null && (key + detail).equals(told)) return;
        if (news) {
            told = key + detail;
            plugin.getLogger().info(words.say(null, key, detail));
            if (s == null) for (Player p : Bukkit.getOnlinePlayers()) greet(p);
        } else if (s == null && !key.equals("update-latest") && !complained) {
            // 沒網路的伺服器每天都會失敗，講一次就好
            complained = true;
            plugin.getLogger().info(words.say(null, key, detail));
        }
    }

    private byte[] get(String name, int most) throws IOException, InterruptedException {
        if (http == null) http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).followRedirects(HttpClient.Redirect.NORMAL).build();
        HttpResponse<InputStream> a = http.send(HttpRequest.newBuilder(URI.create(source.replace("%s", plugin.getName()) + name)).timeout(Duration.ofSeconds(60))
                .header("User-Agent", plugin.getName() + "/" + plugin.getDescription().getVersion()).build(), HttpResponse.BodyHandlers.ofInputStream());
        try (InputStream in = a.body()) {
            if (a.statusCode() != 200) throw new IOException("HTTP " + a.statusCode());
            byte[] b = in.readNBytes(most + 1);
            if (b.length > most) throw new IOException("file too big");
            return b;
        }
    }

    /** 下載並檢查是完整的、而且真的是這個插件的那一版，才放進更新資料夾。 */
    private void fetch(Release r) throws IOException, InterruptedException {
        byte[] jar = get(plugin.getName() + ".jar", BIGGEST);
        if (!hash(jar).equalsIgnoreCase(r.sha256)) throw new IOException("the download does not match. Will try again later");
        Path temp = plugin.getDataFolder().toPath().resolve("update.tmp");
        Files.createDirectories(temp.getParent());
        try {
            Files.write(temp, jar);
            try (JarFile f = new JarFile(temp.toFile())) {
                if (f.getEntry("plugin.yml") == null) throw new IOException("not a plugin");
                YamlConfiguration y = YamlConfiguration.loadConfiguration(new InputStreamReader(f.getInputStream(f.getEntry("plugin.yml")), StandardCharsets.UTF_8));
                if (!plugin.getName().equals(y.getString("name")) || !r.version.equals(y.getString("version"))) throw new IOException("wrong plugin or version");
                fits(f, y);
            }
            File folder = Bukkit.getUpdateFolderFile();
            if (Bukkit.getUpdateFolder().isEmpty()) throw new IOException("the update folder is turned off in bukkit.yml");
            Files.createDirectories(folder.toPath());
            // Spigot 用檔名對應，所以要跟現在的檔名一樣
            Files.move(temp, folder.toPath().resolve(file.getName()), StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    /** 這台伺服器跑不動的新版。 */
    private static final class TooOld extends IOException {
        TooOld(String needs) { super(needs); }
    }

    /** version.yml 寫錯了也擋得住：直接看 jar 需要的 Minecraft 和 Java。不合就留在現在的版本。 */
    private static void fits(JarFile f, YamlConfiguration y) throws IOException {
        String api = y.getString("api-version", "0");
        if (newer(api, Bukkit.getBukkitVersion())) throw new TooOld("Minecraft " + api);
        java.util.zip.ZipEntry main = f.getEntry(y.getString("main", "").replace('.', '/') + ".class");
        if (main == null) throw new IOException("not a plugin");
        try (DataInputStream in = new DataInputStream(f.getInputStream(main))) {
            in.skipNBytes(6);
            // class 檔的第 7、8 個位元組，65 是 Java 21
            int java = in.readUnsignedShort() - 44;
            if (java > Runtime.version().feature()) throw new TooOld("Java " + java);
        }
    }

    public static Release parse(String text, String language) throws InvalidConfigurationException {
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString(text);
        String version = y.getString("version"), sha = y.getString("sha256"), needs = y.getString("needs");
        if (version == null || sha == null) throw new InvalidConfigurationException("version.yml is not valid");
        List<String> notes = y.getStringList("notes." + (language != null && language.startsWith("zh") ? "zh" : "en"));
        return new Release(version, needs == null ? "0" : needs, sha, notes.stream().limit(5).map(n -> n.length() > 80 ? n.substring(0, 80) : n).toList());
    }

    /** a 是不是比 b 新。只看開頭的數字，例如 26.3-R0.1-SNAPSHOT 就是 26.3。 */
    public static boolean newer(String a, String b) {
        int[] x = numbers(a), y = numbers(b);
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int d = (i < x.length ? x[i] : 0) - (i < y.length ? y[i] : 0);
            if (d != 0) return d > 0;
        }
        return false;
    }

    private static int[] numbers(String v) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("^\\d{1,6}(?:\\.\\d{1,6})*").matcher(v.trim());
        return m.find() ? java.util.Arrays.stream(m.group().split("\\.")).mapToInt(Integer::parseInt).toArray() : new int[0];
    }

    public static String hash(byte[] b) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(b));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
