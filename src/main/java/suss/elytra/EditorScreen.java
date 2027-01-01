package suss.elytra;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;

import java.util.*;

/** Редактор: ЛКМ рисует, ПКМ берёт цвет. */
public class EditorScreen extends Screen {
    private static final int[] COLORS = {
            0x1D1D21, 0x474F52, 0x9D9D97, 0xF9FFFE, 0x835432, 0xB02E26, 0xF9801D, 0xFED83D,
            0x80C71F, 0x5E7C16, 0x169C9C, 0x3AB3DA, 0x3C44AA, 0x8932B8, 0xC74EBD, 0xF38BAA};
    // грани: x, y, ширина, высота в развёртке левого крыла
    private static final int[][] FACES = {{36, 2, 10, 20}, {24, 2, 10, 20}, {22, 2, 2, 20},
            {34, 2, 2, 20}, {24, 0, 10, 2}, {34, 0, 10, 2}};
    private static final String[] FACE_NAMES = {"Снаружи", "Внутри", "Край 1", "Край 2", "Верх", "Низ"};
    private static final Item[] TOOLS = {Items.BRUSH, Items.GLASS, Items.SPONGE, Items.WATER_BUCKET};
    private static final String[] TOOL_NAMES = {"Кисть", "Ластик (прозрачность)", "Вернуть оригинал", "Заливка"};
    private static final Deque<Integer> recent = new ArrayDeque<>();

    private final Screen parent;
    private final Deque<int[]> undo = new ArrayDeque<>(), redo = new ArrayDeque<>();
    private int wing, face, tool, brush = 1;
    private boolean symmetry, changed;
    private int color = 0xB02E26;
    private float hue = 0f, sat = 0.78f, val = 0.69f;
    private int drag; // 1 - холст, 2 - квадрат цвета, 3 - полоса оттенка
    private double lastX, lastY;
    private TextFieldWidget hex;

    public EditorScreen(Screen parent) {
        super(Text.literal("suss elytra"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        button("Крыло: " + (wing == 0 ? "левое" : "правое"), 126, 22, 98, () -> wing ^= 1);
        for (int i = 0; i < FACES.length; i++) {
            int index = i;
            button(FACE_NAMES[i], 126 + i % 2 * 50, 44 + i / 2 * 22, 48, () -> face = index).active = face != i;
        }
        for (int i = 0; i < TOOLS.length; i++) {
            int index = i;
            button("", 126 + i * 25, 114, 23, () -> tool = index).setTooltip(Tooltip.of(Text.literal(TOOL_NAMES[i])));
        }
        button("Размер кисти: " + brush, 126, 138, 98, () -> brush = brush % 3 + 1);
        button("Симметрия: " + (symmetry ? "вкл" : "выкл"), 126, 160, 98, () -> symmetry = !symmetry);
        button("Отмена", 126, 182, 48, () -> history(undo, redo));
        button("Повтор", 176, 182, 48, () -> history(redo, undo));
        button("Сброс", 126, 204, 48, () -> {
            remember();
            System.arraycopy(Paint.original, 0, Paint.pixels, 0, Paint.pixels.length);
        });
        button("Готово", 176, 204, 48, this::close);
        button("Раскраска: " + (Paint.enabled ? "вкл" : "выкл"), 232, 204, 110, () -> {
            Paint.enabled = !Paint.enabled;
            changed = true;
        });
        hex = new TextFieldWidget(textRenderer, 232, 122, 86, 20, Text.literal("Код цвета"));
        hex.setMaxLength(7);
        hex.setText(String.format("#%06X", color));
        hex.setChangedListener(text -> {
            if (text.matches("#?[0-9a-fA-F]{6}") && !text.equalsIgnoreCase(String.format("#%06X", color))) {
                pick(Integer.parseInt(text.replace("#", ""), 16));
            }
        });
        addDrawableChild(hex);
    }

    private ButtonWidget button(String text, int x, int y, int w, Runnable action) {
        return addDrawableChild(ButtonWidget.builder(Text.literal(text), b -> {
            action.run();
            clearAndInit();
        }).dimensions(x, y, w, 20).build());
    }

    /** Выбор готового цвета: переставляет и ползунки. */
    private void pick(int rgb) {
        color = rgb;
        float r = (rgb >> 16 & 255) / 255f, g = (rgb >> 8 & 255) / 255f, b = (rgb & 255) / 255f;
        float max = Math.max(r, Math.max(g, b)), d = max - Math.min(r, Math.min(g, b));
        val = max;
        sat = max == 0 ? 0 : d / max;
        if (d != 0) {
            float h = max == r ? (g - b) / d : max == g ? 2 + (b - r) / d : 4 + (r - g) / d;
            hue = (h / 6 + 1) % 1;
        }
    }

    private void slide(double mx, double my) {
        if (drag == 2) {
            sat = (float) MathHelper.clamp((mx - 232) / 96, 0, 1);
            val = 1 - (float) MathHelper.clamp((my - 22) / 96, 0, 1);
        } else {
            hue = (float) MathHelper.clamp((my - 22) / 96, 0, 0.999);
        }
        color = MathHelper.hsvToRgb(hue, sat, val) & 0xFFFFFF;
        hex.setText(String.format("#%06X", color));
    }

    private int cell() {
        return Math.max(2, Math.min(16, Math.min(110 / FACES[face][2], (height - 52) / FACES[face][3])));
    }

    private boolean onCanvas(double mx, double my) {
        return mx >= 8 && my >= 36 && mx < 8 + FACES[face][2] * cell() && my < 36 + FACES[face][3] * cell();
    }

    private void history(Deque<int[]> from, Deque<int[]> to) {
        if (from.isEmpty()) return;
        to.push(Paint.pixels.clone());
        System.arraycopy(from.pop(), 0, Paint.pixels, 0, Paint.pixels.length);
        changed = true;
    }

    private void remember() {
        if (undo.size() >= 50) undo.removeLast();
        undo.push(Paint.pixels.clone());
        redo.clear();
        changed = true;
    }

    private void set(int x, int y) {
        int[] f = FACES[face];
        if (x < 0 || y < 0 || x >= f[2] || y >= f[3]) return;
        int i = (f[1] + y + wing * 32) * 64 + f[0] + x;
        for (int target : symmetry ? new int[]{i, Paint.mirror(i)} : new int[]{i}) {
            Paint.pixels[target] = tool == 1 ? 0 : tool == 2 ? Paint.original[target] : 0xFF000000 | color;
        }
        Paint.enabled = true;
    }

    private void fill(int x, int y, int from) {
        int[] f = FACES[face];
        if (x < 0 || y < 0 || x >= f[2] || y >= f[3]) return;
        if (Paint.pixels[(f[1] + y + wing * 32) * 64 + f[0] + x] != from) return;
        set(x, y);
        fill(x + 1, y, from);
        fill(x - 1, y, from);
        fill(x, y + 1, from);
        fill(x, y - 1, from);
    }

    /** Ведёт линию от прошлой точки, чтобы при быстром движении не было дыр. */
    private void stroke(double mx, double my) {
        int cell = cell(), steps = (int) (Math.max(Math.abs(mx - lastX), Math.abs(my - lastY)) / cell) + 1;
        for (int s = 1; s <= steps; s++) {
            int x = (int) Math.floor((lastX + (mx - lastX) * s / steps - 8) / cell);
            int y = (int) Math.floor((lastY + (my - lastY) * s / steps - 36) / cell);
            for (int dx = 0; dx < brush; dx++) {
                for (int dy = 0; dy < brush; dy++) set(x + dx, y + dy);
            }
        }
        lastX = mx;
        lastY = my;
    }

    private void used() {
        recent.remove(color);
        recent.addFirst(color);
        if (recent.size() > 8) recent.removeLast();
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (super.mouseClicked(click, doubled)) return true;
        double mx = click.x(), my = click.y();
        drag = 0;
        if (my >= 22 && my < 118 && mx >= 232 && mx < 346) {
            drag = mx < 328 ? 2 : mx >= 332 ? 3 : 0;
            if (drag != 0) slide(mx, my);
            return true;
        }
        int col = (int) Math.floor((mx - 232) / 14);
        if (col >= 0 && col < 8 && my >= 146 && my < 174) {
            pick(COLORS[(my < 160 ? 0 : 8) + col]);
            clearAndInit();
            return true;
        }
        if (col >= 0 && col < recent.size() && my >= 180 && my < 194) {
            pick(new ArrayList<>(recent).get(col));
            clearAndInit();
            return true;
        }
        if (!onCanvas(mx, my)) return false;
        int x = (int) ((mx - 8) / cell()), y = (int) ((my - 36) / cell());
        int argb = Paint.pixels[(FACES[face][1] + y + wing * 32) * 64 + FACES[face][0] + x];
        if (click.button() == 1) {
            if (argb >>> 24 != 0) pick(argb & 0xFFFFFF);
            clearAndInit();
            return true;
        }
        remember();
        if (tool == 0) used();
        if (tool == 3) {
            used();
            if (argb != (0xFF000000 | color)) fill(x, y, argb);
        } else {
            drag = 1;
            lastX = mx;
            lastY = my;
            stroke(mx, my);
        }
        return true;
    }

    @Override
    public boolean mouseDragged(Click click, double dx, double dy) {
        if (drag == 1) stroke(click.x(), click.y());
        else if (drag > 1) slide(click.x(), click.y());
        else return super.mouseDragged(click, dx, dy);
        return true;
    }

    private void checker(DrawContext context, int x, int y, int s, int argb, boolean odd) {
        context.fill(x, y, x + s, y + s, odd ? 0xFF808080 : 0xFF606060);
        context.fill(x, y, x + s, y + s, argb);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(textRenderer, "Раскраска элитр", width / 2, 8, 0xFFFFFFFF);
        int[] f = FACES[face];
        int cell = cell();
        context.drawTextWithShadow(textRenderer, FACE_NAMES[face], 8, 24, 0xFFFFFFFF);
        for (int y = 0; y < f[3]; y++) {
            for (int x = 0; x < f[2]; x++) {
                checker(context, 8 + x * cell, 36 + y * cell, cell,
                        Paint.pixels[(f[1] + y + wing * 32) * 64 + f[0] + x], (x + y) % 2 == 0);
            }
        }
        for (int i = 0; i < TOOLS.length; i++) {
            context.drawItem(new ItemStack(TOOLS[i]), 129 + i * 25, 116);
            if (i == tool) context.drawStrokedRectangle(126 + i * 25, 114, 23, 20, 0xFFFFFF55);
        }
        // квадрат насыщенность/яркость и полоса оттенка
        for (int x = 0; x < 24; x++) {
            for (int y = 0; y < 24; y++) {
                context.fill(232 + x * 4, 22 + y * 4, 236 + x * 4, 26 + y * 4,
                        0xFF000000 | MathHelper.hsvToRgb(hue, x / 23f, 1 - y / 23f));
            }
        }
        for (int y = 0; y < 48; y++) {
            context.fill(332, 22 + y * 2, 344, 24 + y * 2, 0xFF000000 | MathHelper.hsvToRgb(y / 48f, 1, 1));
        }
        int px = 232 + (int) (sat * 95), py = 22 + (int) ((1 - val) * 95);
        context.drawStrokedRectangle(px - 2, py - 2, 5, 5, val > 0.5f ? 0xFF000000 : 0xFFFFFFFF);
        context.drawStrokedRectangle(330, 21 + (int) (hue * 96), 16, 3, 0xFFFFFFFF);
        context.fill(322, 122, 344, 142, 0xFF000000 | color);
        List<Integer> last = new ArrayList<>(recent);
        for (int i = 0; i < 16 + last.size(); i++) {
            int x = 232 + i % 8 * 14, y = i < 16 ? 146 + i / 8 * 14 : 180;
            context.fill(x, y, x + 13, y + 13, 0xFF000000 | (i < 16 ? COLORS[i] : last.get(i - 16)));
        }
        // оба крыла, вид сзади или изнутри
        int u = face == 1 ? 24 : 36;
        for (int w = 0; w < 2; w++) {
            for (int y = 0; y < 20; y++) {
                for (int x = 0; x < 10; x++) {
                    int argb = Paint.pixels[(2 + y + w * 32) * 64 + u + x];
                    int sx = 350 + (w * 11 + x) * 3, sy = 22 + y * 3;
                    context.fill(sx, sy, sx + 3, sy + 3, argb);
                }
            }
        }
    }

    @Override
    public void close() {
        if (changed) Paint.save();
        client.setScreen(parent);
    }
}
