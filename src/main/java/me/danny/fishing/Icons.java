package me.danny.fishing;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/** 書裡的小圖示：原版物品的圖，直接寫在文字裡，不用材質包。 */
final class Icons {
    /** 原圖是灰的，遊戲裡才上色的幾種。 */
    private static final Map<String, String> TINT = Map.of("lily_pad", "#5E8F45", "leaf_litter", "#9A6B3A", "leather_boots", "#A06540", "leather_helmet", "#A06540", "leather_chestplate", "#A06540", "leather_leggings", "#A06540");
    /** 圖示和物品名稱不一樣的。 */
    private static Map<String, String> odd;

    private Icons() {}

    /** drawn 是這個人看得到、這條魚也有的專屬圖。 */
    static String of(Fish f, boolean drawn) {
        if (drawn && f.icon().isEmpty()) return "{object:\"atlas\",atlas:\"minecraft:items\",sprite:\"randomfishing:item/" + f.id() + "\",color:\"white\"}";
        if (!f.icon().isEmpty()) return sprite(f.icon(), "white");
        String look = f.model() == null ? "" : f.model(), s = look.isEmpty() ? "" : find(look);
        // 沒有平面圖示的（旗幟、箱子這類）就用本體
        if (s.isEmpty()) s = find(look = f.item().replaceAll("[^a-z0-9_].*", ""));
        return sprite(s.isEmpty() ? "item/cod" : s, TINT.getOrDefault(look, "white"));
    }

    private static String sprite(String s, String color) {
        return "{object:\"atlas\",atlas:\"minecraft:" + (s.startsWith("block/") ? "blocks" : "items") + "\",sprite:\"minecraft:" + s + "\",color:\"" + color + "\"}";
    }

    private static String find(String item) {
        if (odd == null) odd = read();
        return odd.getOrDefault(item, "item/" + item);
    }

    private static Map<String, String> read() {
        Map<String, String> out = new HashMap<>();
        try (InputStream in = Icons.class.getResourceAsStream("/icons.txt")) {
            if (in == null) return out;
            BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            for (String l; (l = r.readLine()) != null; ) {
                int i = l.indexOf('=');
                if (i > 0 && !l.startsWith("#")) out.put(l.substring(0, i), l.substring(i + 1).trim());
            }
        } catch (IOException e) {
            // 讀不到就用物品名稱猜
        }
        return out;
    }
}
