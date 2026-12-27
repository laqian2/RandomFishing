package me.qian2.fishing;

import me.qian2.shared.Text;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.Lectern;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 實體的圖鑑：原版的完成書，寫著是誰的。誰拿到都能翻，看到的是那個人最新的紀錄。放講台上也可以。 */
final class Volumes implements Listener {
    private final FishingPlugin plugin;
    /** 每個人現在翻的是誰的書，翻頁時才知道。 */
    private final Map<UUID, Book.Owner> reading = new HashMap<>();

    Volumes(FishingPlugin plugin) { this.plugin = plugin; }

    /** 主人不在線上時，書上還是要寫得出名字。 */
    private void remember(Player p) {
        String k = "names." + p.getUniqueId();
        if (p.getName().equals(plugin.data.getString(k))) return;
        plugin.data.set(k, p.getName());
        plugin.changed = true;
    }

    /** 翻到這個人正在看的那本的某一章。 */
    void turn(Player p, String chapter) {
        Book.Owner of = reading.get(p.getUniqueId());
        if (of == null) new Book(plugin).open(p, chapter);
        else new Book(plugin).open(p, of, chapter);
    }

    private void read(Player p, String kind) {
        UUID who;
        try {
            who = UUID.fromString(kind.substring(5));
        } catch (IllegalArgumentException e) {
            return;
        }
        if (who.equals(p.getUniqueId())) {
            reading.remove(who);
            remember(p);
            new Book(plugin).open(p, (String) null);
            return;
        }
        reading.put(p.getUniqueId(), new Book.Owner(who, plugin.data.getString("names." + who, "?"), false));
        turn(p, null);
    }

    /** 空白的書第一次翻開，就寫成翻的那個人的。所以可以買來送人。 */
    private void write(Player p, ItemStack blank, org.bukkit.inventory.EquipmentSlot hand) {
        remember(p);
        ItemStack mine = plugin.items.volume(p);
        if (blank.getAmount() > 1) {
            blank.setAmount(blank.getAmount() - 1);
            plugin.hand(p, mine);
        } else p.getInventory().setItem(hand, mine);
        Text.send(p, "book-written");
        p.playSound(p.getLocation(), "minecraft:item.book.page_turn", 1f, 1f);
        read(p, "book:" + p.getUniqueId());
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onUse(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Player p = e.getPlayer();
        Block b = e.getClickedBlock();
        // 講台上的書：右鍵看最新的，蹲下右鍵是原版畫面，才拿得下來
        if (b != null && b.getType() == Material.LECTERN && !p.isSneaking() && e.useInteractedBlock() != Event.Result.DENY && b.getState() instanceof Lectern l) {
            String on = plugin.items.kind(l.getInventory().getItem(0));
            if (on.startsWith("book:")) {
                e.setCancelled(true);
                if (e.getHand() == org.bukkit.inventory.EquipmentSlot.HAND) read(p, on);
                return;
            }
        }
        String kind = plugin.items.kind(e.getItem());
        if (!kind.startsWith("book:") && !kind.equals("blank-book") || e.useItemInHand() == Event.Result.DENY) return;
        // 對著箱子、書櫃、空講台這類方塊，照原版先用方塊
        if (b != null && b.getType().isInteractable() && !p.isSneaking()) return;
        e.setUseItemInHand(Event.Result.DENY);
        if (kind.equals("blank-book")) {
            write(p, e.getItem(), e.getHand());
            return;
        }
        read(p, kind);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        reading.remove(e.getPlayer().getUniqueId());
        plugin.tips.forget(e.getPlayer().getUniqueId());
    }
}
