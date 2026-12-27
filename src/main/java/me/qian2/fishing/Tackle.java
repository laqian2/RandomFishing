package me.qian2.fishing;

import me.qian2.shared.Text;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** 拿在手上用的漁具：撒窩料、看尋魚單、拔開瓶子。 */
final class Tackle implements Listener {
    /** 這幾種東西平常右鍵沒有作用，或作用可以擋掉。 */
    static final String CHUM = "clay_ball", NOTE = "paper", BOTTLE = "glass_bottle";
    /** 全服同時最多幾處窩料。 */
    private static final int SPOTS = 40;

    private record Spot(Location at, long until) {}

    private final FishingPlugin plugin;
    private final Random rng;
    private final List<Spot> spots = new ArrayList<>();

    Tackle(FishingPlugin plugin, Random rng) {
        this.plugin = plugin;
        this.rng = rng;
    }

    double chum(String key, double normal) { return Math.max(0, plugin.settings().getDouble("chum." + key, normal)); }

    /** 這裡的水面有沒有撒過窩料。 */
    boolean chummed(Location at) {
        if (spots.isEmpty()) return false;
        double r = chum("radius", 10);
        long now = System.currentTimeMillis();
        for (Spot s : spots) if (s.until > now && s.at.getWorld().equals(at.getWorld()) && s.at.distanceSquared(at) <= r * r) return true;
        return false;
    }

    /** 每兩秒冒幾個泡，看得出撒在哪裡。沒有窩料時什麼都不做。 */
    void bubbles() {
        if (spots.isEmpty()) return;
        long now = System.currentTimeMillis();
        spots.removeIf(s -> s.until < now);
        double r = chum("radius", 10) * 0.7;
        for (Spot s : spots) {
            if (!s.at.getWorld().isChunkLoaded(s.at.getBlockX() >> 4, s.at.getBlockZ() >> 4)) continue;
            for (int i = 0; i < 4; i++) {
                double a = rng.nextDouble() * Math.PI * 2, d = Math.sqrt(rng.nextDouble()) * r;
                Actions.particle(s.at.clone().add(Math.cos(a) * d, 0.1, Math.sin(a) * d), "bubble_pop", 4, 0.25);
            }
        }
    }

    void clear() { spots.clear(); }

    @EventHandler(priority = EventPriority.HIGH)
    public void onUse(PlayerInteractEvent e) {
        ItemStack i = e.getItem();
        if (i == null || e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Material m = i.getType();
        if (m != Material.CLAY_BALL && m != Material.PAPER && m != Material.GLASS_BOTTLE) return;
        String kind = plugin.items.kind(i);
        if (!kind.equals("chum") && !kind.equals("seek") && !kind.equals("bottle") || e.useItemInHand() == Event.Result.DENY) return;
        Player p = e.getPlayer();
        Block b = e.getClickedBlock();
        // 對著箱子這類方塊，照原版先用方塊
        if (b != null && b.getType().isInteractable() && !p.isSneaking()) return;
        e.setUseItemInHand(Event.Result.DENY);
        if (!plugin.anglers.allowed(p)) return;
        switch (kind) {
            case "chum" -> scatter(p, i);
            case "seek" -> seek(p, i, e.getHand());
            default -> uncork(p, i);
        }
    }

    private void scatter(Player p, ItemStack i) {
        Block b = p.getTargetBlockExact(12, FluidCollisionMode.ALWAYS);
        if (b == null || b.getType() != Material.WATER) {
            Text.send(p, "chum-water");
            return;
        }
        Location at = b.getLocation().add(0.5, 0.9, 0.5);
        if (chummed(at)) {
            Text.send(p, "chum-already");
            return;
        }
        long now = System.currentTimeMillis();
        spots.removeIf(s -> s.until < now);
        if (spots.size() >= SPOTS) spots.remove(0);
        spots.add(new Spot(at, now + (long) (chum("minutes", 5) * 60000)));
        i.setAmount(i.getAmount() - 1);
        Actions.particle(at, "splash", 40, 0.8);
        at.getWorld().playSound(at, "minecraft:entity.fishing_bobber.splash", 0.6f, 0.8f);
        Text.send(p, "chum-done", Odds.show(chum("minutes", 5)));
    }

    /** 挑一種他還沒釣過的寫上去。神話魚不算，終界和地獄的，要人在那裡才會寫。 */
    private void seek(Player p, ItemStack blank, EquipmentSlot hand) {
        String world = switch (p.getWorld().getEnvironment()) {
            case THE_END -> "end";
            case NETHER -> "nether";
            default -> "";
        };
        List<Fish> left = plugin.fish.values().stream().filter(f -> f.rarity() != Fish.Rarity.MYTHIC && plugin.records.best(p, f) <= 0 && (far(f, "end") ? world.equals("end") : !far(f, "nether") || world.equals("nether"))).toList();
        if (left.isEmpty()) {
            Text.send(p, "seek-none");
            return;
        }
        Fish f = left.get(rng.nextInt(left.size()));
        ItemStack note = plugin.items.seek(f);
        if (blank.getAmount() > 1) {
            blank.setAmount(blank.getAmount() - 1);
            plugin.hand(p, note);
        } else p.getInventory().setItem(hand, note);
        Text.send(p, "seek-open", Text.pick(f.name()), Book.habitat(f));
        p.playSound(p.getLocation(), "minecraft:item.book.page_turn", 1f, 1.1f);
    }

    /** 只住在那個世界。 */
    static boolean far(Fish f, String world) { return f.world().equals(world) || !f.places().isEmpty() && f.places().stream().allMatch(x -> x.world().equals(world)); }

    private void uncork(Player p, ItemStack i) {
        if (p.getWorld().getEnvironment() != World.Environment.NORMAL) {
            Text.send(p, "bottle-where");
            return;
        }
        i.setAmount(i.getAmount() - 1);
        plugin.hand(p, plugin.letters.compose(p.getLocation()));
        p.playSound(p.getLocation(), "minecraft:item.bottle.empty", 1f, 1.2f);
        Text.send(p, "bottle-open");
    }

    /** 身上的尋魚單裡，在這裡釣得到的那一種。沒有就是 null。 */
    Fish sought(Player p, Fish.Spot at, Fish.Spot pretend) {
        for (ItemStack i : p.getInventory().getStorageContents()) {
            if (i == null || i.getType() != Material.PAPER) continue;
            String kind = plugin.items.kind(i);
            if (!kind.startsWith("seek:")) continue;
            Fish f = plugin.fish.get(kind.substring(5));
            if (f != null && f.rarity() != Fish.Rarity.MYTHIC && (f.lives(at) || pretend != null && f.lives(pretend))) return f;
        }
        return null;
    }

    /** 釣到了，單子用掉一張。 */
    void found(Player p, Fish f) {
        for (int slot = 0; slot < 36; slot++) {
            ItemStack i = p.getInventory().getItem(slot);
            if (i == null || i.getType() != Material.PAPER || !plugin.items.kind(i).equals("seek:" + f.id())) continue;
            i.setAmount(i.getAmount() - 1);
            p.getInventory().setItem(slot, i.getAmount() <= 0 ? null : i);
            Text.send(p, "seek-done", Text.pick(f.name()));
            return;
        }
    }
}
