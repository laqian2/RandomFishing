package me.qian2.fishing;

import me.qian2.shared.Text;
import java.util.ArrayList;
import java.util.List;

/**
 * 書的一頁。玩家開不開 Unicode 字型，伺服器看不到，英文數字的寬度又差很多。
 * 所以中文的書直接指定 Unicode 字型，每個人看到的都一樣寬；英文的照預設字型。
 * 會自己對齊、換行，太長就先拿掉空行，換頁的連結一定在最下面一行。
 */
final class Page {
    static final int WIDE = 114, TALL = 14, ICON = 8;
    /** 英文數字每個字多寬，從空白開始。 */
    private static final String ASCII = "42466662444626266666666666225656766666666466666666666666666464663666665662653666666646666664247";

    /** Unicode 字型的寬度。 */
    private static final String UNICODE = "41344441224423244344444444223434444444444344444444444444444242442444443443343444444434444443134";

    private static final String INKED = ",color:\"" + Book.INK + "\"";

    /** 一小段字。wide 是寬度，json 是遊戲看的內容。 */
    record Bit(String json, String text, boolean bold, int wide) {
        /** 加上點擊或游標說明。 */
        Bit with(String more) { return more.isEmpty() ? this : new Bit(Book.with(json, more), text, bold, wide); }
    }

    private record Line(List<Bit> bits, boolean gap) {
        int rows() { return gap ? 1 : wrap(bits); }
    }

    private final List<Line> lines = new ArrayList<>();
    private List<Bit> foot = List.of();

    static Bit text(String s, String color) { return new Bit(Book.t(s, color), s, false, wide(s, false)); }

    static Bit bold(String s, String color) { return new Bit(Book.bold(s, color), s, true, wide(s, true)); }

    static Bit icon(Fish f, boolean drawn) { return new Bit(Icons.of(f, drawn), "", false, ICON); }

    /** 剛好這麼寬的空白：一般空白 4，粗體空白 5，湊不出來就取接近的。 */
    static Bit gap(int wide) {
        int n = Math.max(0, wide);
        for (int b = 0; b * 5 <= n; b++) if ((n - b * 5) % 4 == 0) return space((n - b * 5) / 4, b);
        return space(n / 4, 0);
    }

    private static Bit space(int plain, int bold) {
        String a = plain > 0 ? "\"" + " ".repeat(plain) + "\"" : "", b = bold > 0 ? "{text:\"" + " ".repeat(bold) + "\",bold:true}" : "";
        return new Bit(a + (a.isEmpty() || b.isEmpty() ? "" : ",") + b, " ", false, plain * 4 + bold * 5);
    }

    Page add(Bit... bits) {
        lines.add(new Line(List.of(bits), false));
        return this;
    }

    Page gap() {
        lines.add(new Line(List.of(), true));
        return this;
    }

    /** 左邊一段、右邊一段，中間撐開。 */
    Page ends(List<Bit> left, Bit right) {
        List<Bit> l = new ArrayList<>(left);
        l.add(gap(WIDE - left.stream().mapToInt(Bit::wide).sum() - right.wide));
        l.add(right);
        lines.add(new Line(l, false));
        return this;
    }

    /** 進度條，part 是 0 到 1。有一點點就至少亮一格，全滿才會亮滿。 */
    Page bar(double part, String color) {
        // 兩種字型的方塊寬度不同，格數跟著換，長度才會一樣
        int all = 108 / wide('█'), n = part <= 0 ? 0 : part >= 1 ? all : Math.max(1, Math.min(all - 1, (int) Math.round(part * all)));
        return n == 0 ? add(text("█".repeat(all), Book.PALE)) : n == all ? add(text("█".repeat(all), color)) : add(text("█".repeat(n), color), text("█".repeat(all - n), Book.PALE));
    }

    Page foot(Bit... bits) {
        foot = List.of(bits);
        return this;
    }

    int rows() { return lines.stream().mapToInt(Line::rows).sum() + (foot.isEmpty() ? 0 : 1); }

    String done() {
        for (int i = lines.size() - 1; i >= 0 && rows() > TALL; i--) if (lines.get(i).gap) lines.remove(i);
        while (!foot.isEmpty() && rows() < TALL) gap();
        List<String> out = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            if (i > 0) out.add("\"\\n\"");
            for (Bit b : lines.get(i).bits) out.add(b.json);
        }
        if (!foot.isEmpty()) out.add("\"\\n\"");
        for (Bit b : foot) out.add(b.json);
        // 整頁預設墨色，每段就不用再寫一次，伺服器讀起來比較快
        out.removeIf(String::isEmpty);
        return "{text:\"\"" + INKED + (Text.english() ? "" : ",font:\"minecraft:uniform\"") + ",extra:[" + String.join(",", out).replace(INKED, "") + "]}";
    }

    // ==================== 量字 ====================

    static int wide(int c) {
        boolean english = Text.english();
        if (c >= 32 && c < 127) return (english ? ASCII : UNICODE).charAt(c - 32) - '0';
        if (!english) return switch (c) {
            case '×', '…', '←', '→' -> 4;
            case '█' -> 5;
            case '☆' -> 7;
            case '★', '✔' -> 8;
            default -> 9;
        };
        return switch (c) {
            case '★', '☆', '←', '→', '…' -> 8;
            case '✔' -> 7;
            case '×', 'é', 'è', 'á', 'ó', 'ñ', 'ü', 'ö' -> 6;
            default -> 9;
        };
    }

    static int wide(String s, boolean bold) { return s.codePoints().map(c -> wide(c) + (bold ? 1 : 0)).sum(); }

    /** 放不下就截短，後面加點點點。 */
    static String fit(String s, int wide) {
        if (wide(s, false) <= wide) return s;
        StringBuilder b = new StringBuilder();
        int n = wide('…');
        for (int c : s.codePoints().toArray()) {
            if ((n += wide(c)) > wide) break;
            b.appendCodePoint(c);
        }
        return b.toString().stripTrailing() + "…";
    }

    /** 照原版的規則換行：先在空白斷，沒有空白就直接斷。回傳幾行。 */
    private static int wrap(List<Bit> bits) {
        int rows = 1, x = 0, since = -1;
        for (Bit b : bits) {
            if (b.text.isEmpty()) x += b.wide;
            else if (b.text.isBlank()) {
                x += b.wide;
                since = 0;
            } else for (int c : b.text.codePoints().toArray()) {
                int w = wide(c) + (b.bold ? 1 : 0);
                if (x + w > WIDE && c != ' ') {
                    rows++;
                    // 從上一個空白之後的字搬到下一行
                    x = Math.max(0, since);
                    since = -1;
                }
                x += w;
                if (c == ' ') since = 0;
                else if (since >= 0) since += w;
            }
        }
        return rows;
    }
}
