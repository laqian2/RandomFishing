package me.qian2.fishing;

import me.qian2.shared.AutoUpdate;
import me.qian2.shared.Chest;
import me.qian2.shared.Packs;
import me.qian2.shared.Text;
import me.qian2.shared.Updates;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.MerchantInventory;
import org.bukkit.inventory.MerchantRecipe;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

public final class FishingPlugin extends JavaPlugin implements Listener {
    static final String[] FILES = {"config.yml", "advanced.yml", "trades.yml"};
    /** 內建的檔案，順序就是圖鑑的順序。新的檔案要加在這裡。 */
    private static final List<String> PLACES = paths("places", "overworld", "other_worlds", "example"), BAITS = paths("baits", "baits", "example");
    private static final List<String> FISH = paths("fish", "anywhere", "ocean", "deep_ocean", "warm_sea", "icy_sea", "shore", "river", "plains", "forest", "cherry", "swamp", "jungle", "desert", "snow", "high", "ice_hole", "mountain", "cave", "dark_forest", "mushroom", "oddball", "nether", "end", "mythic", "example"),
            ODDITIES = paths("oddities", "threat", "surprise", "absurd", "example");

    private static List<String> paths(String folder, String... names) { return java.util.stream.Stream.of(names).map(n -> folder + "/" + n + ".yml").toList(); }


    final Random rng = new Random();
    final Map<String, Fish> fish = new LinkedHashMap<>();
    final Map<String, Fish.Place> places = new LinkedHashMap<>();
    final Map<String, Happening> happenings = new LinkedHashMap<>();
    final Updates updates = new Updates(this);
    private final Packs packs = new Packs(this, updates);
    final AutoUpdate updater = new AutoUpdate(this, getFile(), this::settings, "fishing.admin", (to, k, a) -> Text.say(k, a));
    YamlConfiguration data;
    YamlConfiguration trades;
    Items items;
    Actions actions;
    Beasts beasts;
    Anglers anglers;
    Letters letters;
    Records records;
    Looks looks;
    Volumes volumes;
    /** 沒裝商團就是 null。 */
    Stall stall;
    Shop shop;
    Fisherman fisherman;
    final Tips tips = new Tips(this);
    Basket basket;
    Tackle tackle;
    Rumors rumors;
    Lava lava;
    /** 設定裡關掉的地點，那裡的魚也不算在圖鑑裡。 */
    final java.util.Set<String> shut = new java.util.HashSet<>();
    Odds odds;
    /** data.yml 有東西要存。 */
    volatile boolean changed;
    private final Object saving = new Object();
    private int saves, written;
    private YamlConfiguration settings;
    private int age;

    /** 給 FishingApi 用的。 */
    public String rumor() { return rumors.say(rng); }

    /** 目前這個 jar。 */
    @EventHandler
    public void onJoin(PlayerJoinEvent e) { updater.greet(e.getPlayer()); }

    @Override
    public void onEnable() {
        data = YamlConfiguration.loadConfiguration(dataFile());
        looks = new Looks(this);
        odds = new Odds(this);
        items = new Items(this, rng);
        actions = new Actions(this, rng);
        beasts = new Beasts(this);
        anglers = new Anglers(this, rng);
        letters = new Letters(this, rng, data);
        records = new Records(this, rng, data);
        volumes = new Volumes(this);
        shop = new Shop(this, rng);
        fisherman = new Fisherman(this);
        basket = new Basket(this, rng);
        tackle = new Tackle(this, rng);
        rumors = new Rumors(this);
        lava = new Lava(this, rng);
        load();
        for (Listener l : new Listener[]{new Chest.Guard(), this, beasts, anglers, letters, fisherman, volumes, looks, tackle, lava}) getServer().getPluginManager().registerEvents(l, this);
        if (getServer().getPluginManager().isPluginEnabled("RandomCaravan")) {
            try {
                stall = Stall.join(this);
                getLogger().info("已接上旅行商團，會多一位魚販｜Linked with RandomCaravan");
            } catch (LinkageError e) {
                getLogger().warning("旅行商團太舊，要 2.27.3 以上才有魚販｜RandomCaravan 2.27.3 or newer is needed for the fishmonger");
            }
        }
        // 上次當機或重載留下來的先清掉
        beasts.sweep();
        getServer().getScheduler().runTaskTimer(this, this::tick, 1L, 1L);
        // 開機半分鐘後看一次新版，之後每天一次
        getServer().getScheduler().runTaskTimer(this, updater::check, 600L, 1728000L);
        getLogger().info("Ready. " + fish.size() + " fish, " + happenings.size() + " events. Made by qian2");
    }

    @Override
    public void onDisable() {
        Chest.closeAll();
        if (beasts != null) beasts.clear();
        if (anglers != null) anglers.clear();
        if (lava != null) lava.clear();
        if (stall != null) stall.clear();
        if (data != null) save(true);
    }

    private void tick() {
        age++;
        beasts.tick(age);
        anglers.tick(age);
        lava.tick();
        if (stall != null) stall.tick(age);
        tips.tick(age);
        if (age % 20 == 0) letters.everySecond();
        // 一分鐘存一次，當機最多少一分鐘
        if (age % 1200 == 0 && changed) save(false);
    }

    private File dataFile() { return new File(getDataFolder(), "data.yml"); }

    /** 內容在主執行緒先抄好，寫檔案放背景。now 是關機用的，寫完才回來。 */
    private void save(boolean now) {
        String text = data.saveToString();
        int turn = ++saves;
        changed = false;
        if (now) write(text, turn);
        else getServer().getScheduler().runTaskAsynchronously(this, () -> write(text, turn));
    }

    /** 先寫到旁邊再換上去，寫到一半當機也不會弄壞原本的。舊的晚到就不寫。 */
    private void write(String text, int turn) {
        synchronized (saving) {
            if (turn < written) return;
            File to = dataFile(), part = new File(getDataFolder(), "data.yml.tmp");
            try {
                Files.createDirectories(getDataFolder().toPath());
                Files.writeString(part.toPath(), text);
                Files.move(part.toPath(), to.toPath(), StandardCopyOption.REPLACE_EXISTING);
                written = turn;
            } catch (IOException e) {
                // 下一分鐘再試
                changed = true;
                getLogger().warning("data.yml 存不起來｜Could not save data.yml: " + e);
            }
        }
    }

    // ==================== 設定檔 ====================

    /** advanced.yml 加 config.yml，沒寫的用內建值補。 */
    YamlConfiguration settings() { return settings; }

    double danger() { return Math.max(0, Math.min(5, settings.getDouble("danger", 1))); }

    private YamlConfiguration read(String name) {
        updates.sync(name);
        YamlConfiguration y = new YamlConfiguration();
        try {
            y.load(new File(getDataFolder(), name));
            return y;
        } catch (IOException | InvalidConfigurationException e) {
            getLogger().warning(name + " 格式有錯，先用預設值。常見原因：少了空格、少了引號、用了全形冒號。");
            getLogger().warning(name + " is not valid, using defaults. Check spaces, quotes, and colons. " + e.getMessage());
            return builtIn(name);
        }
    }

    private YamlConfiguration builtIn(String name) {
        try (InputStream in = getResource(name)) {
            return YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new IllegalStateException(name, e);
        }
    }

    private void load() {
        // 1.22 以前地點和魚餌寫在 advanced.yml
        packs.move("advanced.yml", y -> y.getConfigurationSection("places"), t -> Packs.cut(t, "places"), PLACES, "places/custom.yml", (k, a, b) -> false);
        packs.move("advanced.yml", y -> y.getConfigurationSection("baits"), t -> Packs.cut(t, "baits"), BAITS, "baits/custom.yml", (k, a, b) -> false);
        YamlConfiguration all = new YamlConfiguration();
        for (String name : new String[]{"advanced.yml", "config.yml"}) {
            for (YamlConfiguration y : List.of(builtIn(name), read(name))) {
                for (String k : y.getKeys(true)) if (!y.isConfigurationSection(k)) all.set(k, y.get(k));
            }
        }
        packs.ship(PLACES);
        packs.ship(BAITS);
        for (Packs.Entry e : packs.read("baits", BAITS, null).values()) for (String k : e.s().getKeys(true)) if (!e.s().isConfigurationSection(k)) all.set("baits." + e.id() + "." + k, e.s().get(k));
        settings = all;
        reodds();
        Text.load(settings.getString("language", "zh_tw"), settings.getConfigurationSection("messages"));
        trades = read("trades.yml");
        places.clear();
        each(packs.read("places", PLACES, null), (id, s) -> places.put(id, Fish.Place.parse(id, s)));
        fish.clear();
        happenings.clear();
        // 1.19.0 以前全部寫在 fish.yml 和 events.yml
        packs.move("fish.yml", y -> y, t -> "", FISH, "fish/custom.yml", (k, a, b) -> false);
        packs.move("events.yml", FishingPlugin::flat, t -> "", ODDITIES, "oddities/custom.yml", (k, a, b) -> false);
        packs.ship(FISH);
        packs.ship(ODDITIES);
        each(packs.read("fish", FISH, null), (id, s) -> {
            Fish f = Fish.parse(id, s, places);
            // 實際做一次，寫錯的在這裡就會發現
            items.fish(f, f.max());
            fish.put(id, f);
        });
        // 關掉的地方釣不到，留在圖鑑裡就永遠集不滿
        shut.clear();
        for (Fish.Place p : places.values()) if (closed(p)) shut.add(p.id());
        fish.values().removeIf(f -> !f.places().isEmpty() && f.places().stream().allMatch(p -> shut.contains(p.id())));
        places.keySet().removeAll(shut);
        each(packs.read("oddities", ODDITIES, null), (id, s) -> happenings.put(id, Happening.parse(id, s)));
        fisherman.clear();
        basket.check();
        rumors.reset();
        updates.report();
    }

    private boolean closed(Fish.Place p) {
        return p.world().equals("nether") && !settings.getBoolean("nether-fishing", true) || p.world().equals("end") && !settings.getBoolean("end-fishing", true)
                || p.high() && !settings.getBoolean("high-fishing", true) || p.ice() && !settings.getBoolean("ice-fishing", true);
    }

    /** 設定裡的機率變了，重新算好放著。 */
    void reodds() { odds.load(builtIn("config.yml")); }

    private interface Part { void read(String id, ConfigurationSection s); }

    /** 壞掉的一項跳過就好，後台會說是哪一項、哪裡錯。 */
    private void each(Map<String, Packs.Entry> all, Part part) {
        for (Packs.Entry e : all.values()) try {
            part.read(e.id(), e.s());
        } catch (RuntimeException x) {
            getLogger().warning(e.file() + " > " + e.id() + " 有錯，先跳過｜skipped: " + x.getMessage());
        }
    }

    /** 以前的 events.yml 照種類分成三段，現在種類寫在每一件事裡。 */
    private static ConfigurationSection flat(YamlConfiguration y) {
        YamlConfiguration out = new YamlConfiguration();
        for (Happening.Kind k : Happening.Kind.values()) {
            String name = k.name().toLowerCase(Locale.ROOT);
            ConfigurationSection part = y.getConfigurationSection(name);
            if (part == null) continue;
            for (String p : part.getKeys(true)) if (!part.isConfigurationSection(p)) out.set(p, part.get(p));
            for (String id : part.getKeys(false)) if (part.isConfigurationSection(id)) out.set(id + ".kind", name);
        }
        return out;
    }

    // ==================== 抽籤 ====================

    static int pick(double[] w, Random rng) {
        double sum = 0;
        for (double x : w) sum += Math.max(0, x);
        double r = rng.nextDouble() * sum;
        for (int i = 0; i < w.length; i++) {
            r -= Math.max(0, w[i]);
            if (r < 0) return i;
        }
        return 0;
    }

    /** 跟 fishHere 一樣，但不會抽到神話魚。獎品和偷魚賊用。 */
    Fish randomFish(Fish.Spot at, Fish.Rarity only, double luck) { return fishHere(at, only, luck, only == Fish.Rarity.MYTHIC); }

    /** 這裡算不算高空。 */
    boolean high(org.bukkit.Location at) { return settings.getBoolean("high-fishing", true) && SmallPool.high(at, settings.getInt("high-from", 180), settings.getInt("high-above", 30)); }

    /** 這裡釣得到的魚裡抽一條。luck 讓少見以上的更容易出現；at 為 null 代表哪裡的都可以。 */
    Fish fishHere(Fish.Spot at, Fish.Rarity only, double luck, boolean mythic) { return fishHere(at, null, only, luck, mythic, 1); }

    /** pretend 是魚餌假裝的時間和天氣，神話魚不會上當；chum 是窩料讓當地的魚多幾倍。 */
    Fish fishHere(Fish.Spot at, Fish.Spot pretend, Fish.Rarity only, double luck, boolean mythic, double chum) {
        List<Fish> pool = new ArrayList<>();
        for (Fish f : fish.values()) if ((at == null || f.lives(at) || pretend != null && f.rarity() != Fish.Rarity.MYTHIC && f.lives(pretend)) && (only == null || f.rarity() == only) && (mythic || f.rarity() != Fish.Rarity.MYTHIC)) pool.add(f);
        if (pool.isEmpty()) return null;
        // 先抽稀有度，再抽魚，這樣某地魚種多寡不會影響稀有度的機率
        Fish.Rarity r = only;
        if (r == null) {
            boolean[] here = new boolean[Fish.Rarity.values().length];
            for (Fish f : pool) here[f.rarity().ordinal()] = true;
            double[] w = odds.split(here);
            for (int i = 0; i < w.length; i++) if (i != Fish.Rarity.COMMON.ordinal()) w[i] *= luck;
            if (java.util.Arrays.stream(w).sum() <= 0) return null;
            r = Fish.Rarity.values()[pick(w, rng)];
        }
        Fish.Rarity rarity = r;
        List<Fish> same = pool.stream().filter(f -> f.rarity() == rarity).toList();
        if (same.isEmpty()) return null;
        // 當地的魚優先，不然走到哪都是同一批
        double here = at == null ? 1 : settings.getDouble("local-bonus", 3);
        double fooled = settings.getDouble("fooled-bonus", 4);
        return same.get(pick(same.stream().mapToDouble(f -> (f.local() ? here * chum : 1) * (pretend != null && !f.lives(at) ? fooled : 1)).toArray(), rng));
    }

    Happening happens(Happening.Kind kind, Fish.Spot at, Random rng) {
        List<Happening> pool = happenings.values().stream().filter(h -> h.kind() == kind && h.weight() > 0 && (h.world().equals("any") || h.world().equals(at.world()))).toList();
        return pool.isEmpty() ? null : pool.get(pick(pool.stream().mapToDouble(Happening::weight).toArray(), rng));
    }

    // ==================== 給東西 ====================

    /** 跟原版一樣從水裡甩到腳邊。 */
    void toss(Player p, Location water, ItemStack i) { toss(p, water, i, 0); }

    /** lift 是至少要往上多少。從岩漿拉上來的要飛得到腳邊，掉在半路就撿不到了。 */
    void toss(Player p, Location water, ItemStack i, double lift) {
        Item drop = water.getWorld().dropItem(water, i);
        double dx = p.getLocation().getX() - water.getX(), dy = p.getLocation().getY() - water.getY(), dz = p.getLocation().getZ() - water.getZ();
        drop.setVelocity(new Vector(dx * 0.1, dy * 0.1 + Math.max(lift, Math.sqrt(Math.sqrt(dx * dx + dy * dy + dz * dz)) * 0.08), dz * 0.1));
        drop.setPickupDelay(5);
        // 岩漿和火燒不掉，不會白釣
        drop.setInvulnerable(true);
    }

    /** 直接放進背包，滿了就掉在腳邊。 */
    void hand(Player p, ItemStack i) {
        for (ItemStack left : p.getInventory().addItem(i).values()) p.getWorld().dropItem(p.getLocation(), left);
    }

    /** 原版交易只看物品種類，月光魚會被當成鱈魚收走。只要對方不是指名要特殊魚，就擋下來。 */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onTrade(InventoryClickEvent e) {
        if (!(e.getInventory() instanceof MerchantInventory shop) || e.getSlotType() != InventoryType.SlotType.RESULT) return;
        MerchantRecipe r = shop.getSelectedRecipe();
        if (r == null) return;
        for (int slot = 0; slot < 2; slot++) {
            String mine = items.kind(shop.getItem(slot));
            if (mine.isEmpty() || r.getIngredients().stream().anyMatch(x -> items.kind(x).equals(mine))) continue;
            e.setCancelled(true);
            Text.send(e.getWhoClicked(), "not-a-cod");
            return;
        }
    }

    // ==================== 指令 ====================

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] args) {
        boolean admin = s.hasPermission("fishing.admin");
        String what = args.length == 0 ? "book" : args[0].toLowerCase(Locale.ROOT);
        Player p = s instanceof Player x ? x : null;
        switch (what) {
            case "book" -> {
                if (p != null) new Book(this).open(p, args.length > 1 ? args[1].toLowerCase(Locale.ROOT) : null);
                else records.top(s);
            }
            case "here" -> {
                if (p != null) new Book(this).open(p, "here");
            }
            case "rumor" -> {
                if (p != null) rumors.tell(p);
            }
            case "top" -> records.top(s);
            // 書裡的連結用的，翻到正在看的那本的下一章
            case "read" -> {
                if (p != null) volumes.turn(p, args.length > 1 ? args[1].toLowerCase(Locale.ROOT) : null);
            }
            case "clear" -> {
                if (!admin) {
                    Text.send(s, "no-permission");
                    return true;
                }
                beasts.clear();
                Text.send(s, "cleared");
            }
            case "test" -> {
                if (!admin) { Text.send(s, "no-permission"); return true; }
                Happening h = args.length > 1 ? happenings.get(args[1].toLowerCase(Locale.ROOT)) : null;
                if (p == null || h == null) { if (p == null) new Guide(this).open(s); else new Menu(this, false).events(p); return true; }
                test(p, h);
            }
            case "next" -> {
                if (!admin) { Text.send(s, "no-permission"); return true; }
                String id = args.length > 1 ? args[1].toLowerCase(Locale.ROOT) : "";
                if (p == null || !fish.containsKey(id) && !happenings.containsKey(id)) {
                    if (p == null) new Guide(this).open(s);
                    else if (id.isEmpty()) new Menu(this, true).open(p);
                    else new Menu(this, true).search(p, String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length)));
                    return true;
                }
                anglers.next(p, id);
                Text.send(p, "next-set", Text.pick(fish.containsKey(id) ? fish.get(id).name() : happenings.get(id).name()).replace("%player%", p.getName()));
            }
            case "give" -> {
                if (!admin) { Text.send(s, "no-permission"); return true; }
                if (p == null || args.length < 2) { if (p == null) new Guide(this).open(s); else new Menu(this, false).open(p); return true; }
                String line = String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length));
                List<ItemStack> got = fish.containsKey(args[1]) && args.length > 2 && args[2].equals("big") ? List.of(items.fish(fish.get(args[1]), fish.get(args[1]).max()))
                        : items.rollAll(List.of(fish.containsKey(args[1]) ? "fish:" + line : line), null);
                if (got.isEmpty()) Text.send(s, "give-none");
                got.forEach(i -> hand(p, i));
            }
            case "update" -> {
                if (admin) updater.all(s, args);
                else Text.send(s, "no-permission");
            }
            case "menu", "items" -> {
                if (!admin) { Text.send(s, "no-permission"); return true; }
                if (p == null) { new Guide(this).open(s); return true; }
                if (args.length > 1) new Menu(this, false).search(p, String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length)));
                else new Menu(this, false).open(p);
            }
            case "luck" -> Luck.tell(this, s);
            case "chance" -> {
                if (admin) odds.command(s, args);
                else Text.send(s, "no-permission");
            }
            case "textures" -> {
                if (!admin) { Text.send(s, "no-permission"); return true; }
                String to = args.length > 1 ? args[1].toLowerCase(Locale.ROOT) : "";
                if (to.equals("on") || to.equals("off")) try {
                    looks.set(to.equals("on"));
                } catch (java.io.IOException e) {
                    getLogger().warning("config.yml 寫不進去｜Could not write config.yml: " + e);
                }
                Text.send(s, looks.on() ? "textures-on" : "textures-off");
            }
            case "reload" -> {
                if (!admin) { Text.send(s, "no-permission"); return true; }
                boolean before = looks.on();
                Chest.closeAll();
                load();
                if (before != looks.on()) looks.changed();
                Text.send(s, "reloaded", fish.size(), happenings.size());
            }
            default -> new Guide(this).open(s);
        }
        return true;
    }

    /** 管理員測試：馬上發生一件奇遇。 */
    void test(Player p, Happening h) {
        anglers.reel(p);
        anglers.happen(p, water(p), h);
    }

    /** 測試時把事情放在眼前的水面；附近沒水就放在前方 5 格。 */
    private static Location water(Player p) {
        org.bukkit.block.Block b = p.getTargetBlockExact(24, org.bukkit.FluidCollisionMode.ALWAYS);
        if (b != null && b.isLiquid()) return b.getLocation().add(0.5, 0.9, 0.5);
        Vector ahead = p.getLocation().getDirection().setY(0);
        return p.getLocation().add(ahead.lengthSquared() < 0.01 ? new Vector(5, 0, 0) : ahead.normalize().multiply(5));
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String alias, String[] args) {
        boolean admin = s.hasPermission("fishing.admin");
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            out.addAll(List.of("here", "luck", "rumor", "top", "help"));
            if (admin) out.addAll(List.of("menu", "clear", "test", "next", "give", "chance", "textures", "update", "reload"));
        } else if (args.length == 2 && admin) {
            if (args[0].equalsIgnoreCase("textures")) out.addAll(List.of("on", "off"));
            if (args[0].equalsIgnoreCase("chance")) {
                out.addAll(Odds.names());
                out.add("default");
            }
            if (args[0].equalsIgnoreCase("test")) out.addAll(happenings.keySet());
            if (args[0].equalsIgnoreCase("next")) {
                out.addAll(fish.keySet());
                out.addAll(happenings.keySet());
            }
            if (args[0].equalsIgnoreCase("give")) {
                out.addAll(fish.keySet());
                out.addAll(List.of("scale", "chum", "seek", "bottle"));
                ConfigurationSection b = settings.getConfigurationSection("baits");
                if (b != null) for (String k : b.getKeys(false)) out.add("bait:" + k);
            }
        } else if (args.length == 3 && admin && args[0].equalsIgnoreCase("give") && fish.containsKey(args[1])) out.add("big");
        else if (args.length == 3 && admin && args[0].equalsIgnoreCase("chance") && Odds.names().contains(args[1].toLowerCase(Locale.ROOT))) out.add("default");
        String typed = args[args.length - 1].toLowerCase(Locale.ROOT);
        out.removeIf(o -> !o.startsWith(typed));
        return out;
    }
}
