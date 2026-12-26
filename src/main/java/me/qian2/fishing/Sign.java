package me.qian2.fishing;

import me.qian2.shared.Text;
import org.bukkit.Location;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.TextDisplay;
import org.bukkit.entity.WanderingTrader;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.MerchantRecipe;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** 一位魚販頭上飄著他這趟特別想收的魚和數量。原版的展示實體，不存檔；收夠了或他走了就收掉。 */
final class Sign {
    private final FishingPlugin plugin;
    private final WanderingTrader trader;
    private ItemDisplay icon;
    private TextDisplay text;
    /** 現在寫著什麼，一樣就不用重畫。 */
    private String shown;

    Sign(FishingPlugin plugin, WanderingTrader trader) {
        this.plugin = plugin;
        this.trader = trader;
    }

    /** 每秒看一次要不要換字。wanted 是 null 就收掉。 */
    void look(Fish wanted) {
        ItemStack ask = wanted == null || !plugin.settings().getBoolean("fishmonger-sign", true) ? null : asks(wanted);
        if (ask == null) {
            clear();
            return;
        }
        String say = Text.say("wants-sign", Text.pick(wanted.name()), ask.getAmount());
        if (say.equals(shown) && icon.isValid() && text.isValid()) return;
        clear();
        draw(ask, say);
    }

    /** 那一格還換得到，就回傳他要的魚和數量；賣完了是 null。 */
    ItemStack asks(Fish f) {
        for (MerchantRecipe r : trader.getRecipes()) {
            if (r.getUses() >= r.getMaxUses()) continue;
            for (ItemStack i : r.getIngredients()) if (plugin.items.kind(i).equals("fish:" + f.id())) return i;
        }
        return null;
    }

    private void draw(ItemStack ask, String say) {
        Location at = trader.getLocation();
        ItemStack one = ask.clone();
        one.setAmount(1);
        icon = at.getWorld().spawn(above(at, 3.45), ItemDisplay.class, d -> {
            d.setItemStack(one);
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.GUI);
            d.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(0.55f, 0.55f, 0.55f), new Quaternionf()));
            floating(d);
        });
        text = at.getWorld().spawn(above(at, 2.8), TextDisplay.class, d -> {
            d.setText("§f" + say);
            floating(d);
        });
        shown = say;
    }

    private void floating(Display d) {
        plugin.beasts.temporary(d);
        d.setBillboard(Display.Billboard.VERTICAL);
        d.setTeleportDuration(3);
        d.setViewRange(0.5f);
    }

    /** 名牌在 2.5 格左右，這兩個排在它上面。 */
    private static Location above(Location feet, double up) {
        Location l = feet.clone().add(0, up, 0);
        l.setYaw(0);
        l.setPitch(0);
        return l;
    }

    /** 他在營地裡會走動，用傳送跟著，不騎在他身上，才不會害商團搬不動他。 */
    void follow() {
        if (shown == null) return;
        Location at = above(trader.getLocation(), 2.8);
        if (!at.getWorld().equals(text.getWorld()) || at.distanceSquared(text.getLocation()) < 0.0004) return;
        text.teleport(at);
        icon.teleport(at.add(0, 0.65, 0));
    }

    boolean owns(org.bukkit.entity.Entity e) { return e.equals(icon) || e.equals(text); }

    void clear() {
        if (icon != null) icon.remove();
        if (text != null) text.remove();
        icon = null;
        text = null;
        shown = null;
    }
}
