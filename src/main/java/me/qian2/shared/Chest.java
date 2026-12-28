package me.qian2.shared;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

/** 管理員的測試箱子。東西只出不進，拿走的是複製品，所以拿不完也放不進去。沒人開著時不做任何事。 */
public final class Chest {
    /** 一格。look 翻到那頁才做；click 回傳 true 就重做這一格，隨機的東西拿走後會換一件新的。 */
    public record Slot(Supplier<ItemStack> look, Click click) {}

    public interface Click { boolean on(Player p, ItemStack shown, ClickType how); }

    /** 哪個插件、要什麼權限、怎麼查文字。 */
    public record Owner(Plugin plugin, String permission, UnaryOperator<String> say) {}

    private static final int ROOM = 45, BEFORE = 45, BACK = 48, HOW = 49, EXTRA = 50, AFTER = 53;
    private static final Map<UUID, Chest> OPEN = new HashMap<>();

    private final Owner owner;
    private final Inventory inv;
    private final List<Slot> slots;
    private final List<String> how;
    private final Consumer<Player> back;
    private final ItemStack[] shown = new ItemStack[ROOM];
    /** 最下面那一排、說明旁邊多放的一格，每一頁都在。沒有是 null。 */
    private Slot extra;
    private int page;
    /** 已經要換頁或關掉了，連點不算。 */
    private boolean left;

    private Chest(Owner owner, String title, List<Slot> slots, List<String> how, Consumer<Player> back) {
        this.owner = owner;
        this.slots = slots;
        this.how = how;
        this.back = back;
        inv = Bukkit.createInventory(null, 54, title);
    }

    /** 打開一頁。how 是用法說明，back 是上一層，最外層填 null。 */
    public static void open(Owner owner, Player p, String title, List<Slot> slots, List<String> how, Consumer<Player> back) { open(owner, p, title, slots, how, back, null); }

    /** extra 是最下面那一排、說明旁邊多放的一格，不要就填 null。 */
    public static void open(Owner owner, Player p, String title, List<Slot> slots, List<String> how, Consumer<Player> back, Slot extra) {
        Chest c = new Chest(owner, title, slots, how, back);
        c.extra = extra;
        c.fill();
        p.openInventory(c.inv);
        OPEN.put(p.getUniqueId(), c);
    }

    /** 設定重讀或插件關閉時全部收掉，不然箱子會變成普通箱子。 */
    public static void closeAll() {
        List<UUID> all = new ArrayList<>(OPEN.keySet());
        OPEN.clear();
        for (UUID id : all) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) p.closeInventory();
        }
    }

    // ==================== 組件 ====================

    /** 點了換到另一頁。 */
    public static Slot door(Owner o, Supplier<ItemStack> look, Consumer<Player> to) {
        return new Slot(look, (p, i, how) -> leave(o, p, false, () -> to.accept(p)));
    }

    /** 點了關掉箱子，然後發生一件事。右鍵另有用途就填 right。 */
    public static Slot act(Owner o, Supplier<ItemStack> look, Runnable what, Consumer<Player> right) {
        return new Slot(look, (p, i, how) -> right != null && how.isRightClick() ? leave(o, p, false, () -> right.accept(p)) : leave(o, p, true, what));
    }

    /** 點了就拿。 */
    public static Slot goods(Owner o, Supplier<ItemStack> look) {
        return new Slot(look, (p, i, how) -> {
            take(o, p, i, how);
            return true;
        });
    }

    public static void take(Owner o, Player p, ItemStack shown, ClickType how) {
        ItemStack i = shown.clone();
        if (how.isShiftClick()) i.setAmount(i.getMaxStackSize());
        // 放不下的就不給，免得掉滿地
        if (!p.getInventory().addItem(i).isEmpty()) p.sendMessage("§7" + o.say.apply("menu-full"));
        else p.playSound(p.getLocation(), "minecraft:entity.item.pickup", 0.4f, 1.4f);
    }

    /** 不能在點擊當下換箱子，等下一刻。 */
    private static boolean leave(Owner o, Player p, boolean shut, Runnable then) {
        Chest c = OPEN.get(p.getUniqueId());
        if (c != null) c.left = true;
        Bukkit.getScheduler().runTask(o.plugin, () -> {
            if (!p.isOnline()) return;
            if (shut) p.closeInventory();
            then.run();
        });
        return false;
    }

    public static ItemStack icon(Material m, String name, String... lore) { return icon(new ItemStack(m), name, lore); }

    /** 只拿來看的圖示：換上名字和說明，藏起數值。 */
    public static ItemStack icon(ItemStack base, String name, String... lore) {
        ItemStack i = base.clone();
        i.setAmount(1);
        ItemMeta m = i.getItemMeta();
        m.setDisplayName("§f" + name);
        List<String> lines = new ArrayList<>();
        for (String l : lore) if (l != null && !l.isEmpty()) lines.add("§7" + l);
        m.setLore(lines);
        // 新版多了會把說明一起藏掉的，要跳過
        for (ItemFlag f : ItemFlag.values()) if (!f.name().matches("HIDE_(LORE|CUSTOM_NAME|ITEM_NAME)")) m.addItemFlags(f);
        i.setItemMeta(m);
        return i;
    }

    /** 依序看這些名字，第一個真的能拿在手上的就當圖示，都不行就用 or。可以帶 minecraft: 和後面的 [ ]。 */
    public static Material material(Material or, String... names) {
        for (String s : names) {
            Material m = s == null ? null : Material.matchMaterial(s.trim().replaceFirst("[\\[ ].*", ""));
            if (m != null && m.isItem() && !m.isAir()) return m;
        }
        return or;
    }

    public static Map<String, String> table(String text) {
        Map<String, String> out = new HashMap<>();
        for (String s : text.trim().split("\\s+")) out.put(s.substring(0, s.indexOf('=')), s.substring(s.indexOf('=') + 1));
        return out;
    }

    // ==================== 內容 ====================

    private int pages() { return Math.max(1, (slots.size() + ROOM - 1) / ROOM); }

    private void fill() {
        inv.clear();
        for (int i = 0; i < ROOM; i++) draw(i);
        if (page > 0) inv.setItem(BEFORE, icon(Material.ARROW, owner.say.apply("menu-before")));
        if (page + 1 < pages()) inv.setItem(AFTER, icon(Material.ARROW, owner.say.apply("menu-after")));
        if (back != null) inv.setItem(BACK, icon(Material.OAK_DOOR, owner.say.apply("menu-back")));
        if (extra != null) inv.setItem(EXTRA, extra.look.get());
        List<String> lines = new ArrayList<>(how);
        if (pages() > 1) lines.add("§8" + (page + 1) + " / " + pages());
        inv.setItem(HOW, icon(Material.BOOK, owner.say.apply("menu-how"), lines.toArray(String[]::new)));
    }

    /** 做不出來的那一格放屏障，其他照常。 */
    private void draw(int i) {
        int n = page * ROOM + i;
        shown[i] = null;
        if (n >= slots.size()) return;
        try {
            shown[i] = slots.get(n).look.get();
            inv.setItem(i, shown[i] == null ? icon(Material.BARRIER, owner.say.apply("menu-nothing")) : shown[i]);
        } catch (RuntimeException | LinkageError e) {
            owner.plugin.getLogger().warning("測試箱子有一格做不出來｜Could not make an item for the test chest: " + e);
            inv.setItem(i, icon(Material.BARRIER, "?", String.valueOf(e.getMessage())));
        }
    }

    private void click(Player p, int slot, ClickType how) {
        if (left || how != ClickType.LEFT && how != ClickType.RIGHT && how != ClickType.SHIFT_LEFT && how != ClickType.SHIFT_RIGHT) return;
        if (slot == BACK && back != null) leave(owner, p, false, () -> back.accept(p));
        else if (slot == EXTRA && extra != null) extra.click.on(p, inv.getItem(EXTRA), how);
        else if (slot == BEFORE && page > 0 || slot == AFTER && page + 1 < pages()) {
            page += slot == AFTER ? 1 : -1;
            fill();
        } else if (slot >= 0 && slot < ROOM && shown[slot] != null && slots.get(page * ROOM + slot).click.on(p, shown[slot], how)) draw(slot);
    }

    public static final class Guard implements Listener {
        /** 開著測試箱子時，所有點擊都不照原版處理。 */
        @EventHandler(priority = EventPriority.LOWEST)
        public void onClick(InventoryClickEvent e) {
            Chest c = OPEN.isEmpty() ? null : OPEN.get(e.getWhoClicked().getUniqueId());
            if (c == null || !c.inv.equals(e.getInventory())) return;
            e.setCancelled(true);
            Player p = (Player) e.getWhoClicked();
            if (!p.hasPermission(c.owner.permission)) leave(c.owner, p, true, () -> {});
            else if (c.inv.equals(e.getClickedInventory())) c.click(p, e.getSlot(), e.getClick());
        }

        /** 別的插件把取消改回來也不行。 */
        @EventHandler(priority = EventPriority.HIGHEST)
        public void onClickAgain(InventoryClickEvent e) {
            Chest c = OPEN.isEmpty() ? null : OPEN.get(e.getWhoClicked().getUniqueId());
            if (c != null && c.inv.equals(e.getInventory())) e.setCancelled(true);
        }

        @EventHandler(priority = EventPriority.HIGHEST)
        public void onDrag(InventoryDragEvent e) {
            Chest c = OPEN.isEmpty() ? null : OPEN.get(e.getWhoClicked().getUniqueId());
            if (c != null && c.inv.equals(e.getInventory())) e.setCancelled(true);
        }

        /** 斷線也會走到這裡。 */
        @EventHandler
        public void onClose(InventoryCloseEvent e) {
            Chest c = OPEN.isEmpty() ? null : OPEN.get(e.getPlayer().getUniqueId());
            if (c != null && c.inv.equals(e.getInventory())) OPEN.remove(e.getPlayer().getUniqueId());
        }
    }
}
