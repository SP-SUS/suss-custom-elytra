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

import java.util.ArrayDeque;
import java.util.Deque;

/** Редактор: ЛКМ рисует, ПКМ берёт цвет. Крылья зеркально повторяют друг друга. */
public class EditorScreen extends Screen {
    private static final int[] COLORS = {
            0x1D1D21, 0x474F52, 0x9D9D97, 0xF9FFFE, 0x835432, 0xB02E26, 0xF9801D, 0xFED83D,
            0x80C71F, 0x5E7C16, 0x169C9C, 0x3AB3DA, 0x3C44AA, 0x8932B8, 0xC74EBD, 0xF38BAA};
    private static final Item[] TOOLS = {Items.BRUSH, Items.SPONGE, Items.WATER_BUCKET};
    private static final String[] NAMES = {"Кисть", "Ластик (вернуть оригинал)", "Заливка"};
    private final Screen parent;
    private final Deque<int[]> history = new ArrayDeque<>();
    private int tool, color = 0xB02E26, cell, panel;
    private boolean changed;
    private TextFieldWidget hex;

    public EditorScreen(Screen parent) {
        super(Text.literal("suss elytra"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        cell = Math.max(4, Math.min((height - 50) / 22, (width - 250) / 24));
        panel = 20 + 24 * cell;
        for (int i = 0; i < TOOLS.length; i++) {
            int index = i;
            addDrawableChild(ButtonWidget.builder(Text.empty(), b -> tool = index)
                    .dimensions(panel + i * 24, 30, 22, 22).tooltip(Tooltip.of(Text.literal(NAMES[i]))).build());
        }
        hex = new TextFieldWidget(textRenderer, panel, 94, 116, 20, Text.literal("Код цвета"));
        hex.setMaxLength(7);
        hex.setText(String.format("#%06X", color));
        hex.setChangedListener(text -> {
            if (text.matches("#?[0-9a-fA-F]{6}")) color = Integer.parseInt(text.replace("#", ""), 16);
        });
        addDrawableChild(hex);
        button("Отменить", panel, 118, 69, () -> {
            if (history.isEmpty()) return;
            System.arraycopy(history.pop(), 0, Paint.pixels, 0, Paint.pixels.length);
            changed = true;
        });
        button("Сбросить", panel + 71, 118, 69, () -> {
            remember();
            System.arraycopy(Paint.original, 0, Paint.pixels, 0, Paint.pixels.length);
        });
        button(Paint.enabled ? "Раскраска: вкл" : "Раскраска: выкл", panel, 142, 140, () -> {
            Paint.enabled = !Paint.enabled;
            changed = true;
            clearAndInit();
        });
        button("Готово", panel, 166, 140, this::close);
    }

    private void button(String text, int x, int y, int w, Runnable action) {
        addDrawableChild(ButtonWidget.builder(Text.literal(text), b -> action.run()).dimensions(x, y, w, 20).build());
    }

    private void remember() {
        if (history.size() >= 50) history.removeLast();
        history.push(Paint.pixels.clone());
        changed = true;
    }

    private static boolean paintable(int x, int y) {
        return (y >= 2 && y < 22 && x >= 22 && x < 46) || (y >= 0 && y < 2 && x >= 24 && x < 44);
    }

    /** Индекс пикселя под мышью или -1. */
    private int pixel(Click click) {
        int x = 22 + (int) Math.floor((click.x() - 10) / cell);
        int y = (int) Math.floor((click.y() - 30) / cell);
        return paintable(x, y) ? y * 64 + x : -1;
    }

    private void paint(int i) {
        Paint.pixels[i] = tool == 1 ? Paint.original[i] : 0xFF000000 | color;
        Paint.enabled = true;
    }

    private void fill(int x, int y, int from, int to) {
        if (!paintable(x, y) || Paint.pixels[y * 64 + x] != from || from == to) return;
        Paint.pixels[y * 64 + x] = to;
        fill(x + 1, y, from, to);
        fill(x - 1, y, from, to);
        fill(x, y + 1, from, to);
        fill(x, y - 1, from, to);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (super.mouseClicked(click, doubled)) return true;
        int col = (int) Math.floor((click.x() - panel) / 17), row = (int) Math.floor((click.y() - 58) / 17);
        if (col >= 0 && col < 8 && row >= 0 && row < 2) {
            hex.setText(String.format("#%06X", COLORS[row * 8 + col]));
            return true;
        }
        int i = pixel(click);
        if (i < 0) return false;
        if (click.button() == 1) {
            hex.setText(String.format("#%06X", Paint.pixels[i] & 0xFFFFFF));
            return true;
        }
        remember();
        if (tool == 2) {
            Paint.enabled = true;
            fill(i % 64, i / 64, Paint.pixels[i], 0xFF000000 | color);
        } else {
            paint(i);
        }
        return true;
    }

    @Override
    public boolean mouseDragged(Click click, double dx, double dy) {
        int i = pixel(click);
        if (click.button() == 0 && tool != 2 && i >= 0) {
            paint(i);
            return true;
        }
        return super.mouseDragged(click, dx, dy);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(textRenderer, "Раскраска элитр", width / 2, 10, 0xFFFFFFFF);
        for (int y = 0; y < 22; y++) {
            for (int x = 22; x < 46; x++) {
                if (!paintable(x, y)) continue;
                int sx = 10 + (x - 22) * cell, sy = 30 + y * cell;
                context.fill(sx, sy, sx + cell, sy + cell, (x + y) % 2 == 0 ? 0xFF808080 : 0xFF606060);
                context.fill(sx, sy, sx + cell, sy + cell, Paint.pixels[y * 64 + x]);
            }
        }
        // рамки: внутренняя и внешняя стороны крыла
        context.drawStrokedRectangle(10 + 2 * cell, 30 + 2 * cell, 10 * cell, 20 * cell, 0xFFAAAAAA);
        context.drawStrokedRectangle(10 + 14 * cell, 30 + 2 * cell, 10 * cell, 20 * cell, 0xFF55FF55);
        context.drawTextWithShadow(textRenderer, "зелёная рамка - вид сзади", 10, 33 + 22 * cell, 0xFF55FF55);
        for (int i = 0; i < TOOLS.length; i++) {
            context.drawItem(new ItemStack(TOOLS[i]), panel + i * 24 + 3, 33);
            if (i == tool) context.drawStrokedRectangle(panel + i * 24, 30, 22, 22, 0xFFFFFF55);
        }
        for (int i = 0; i < COLORS.length; i++) {
            int x = panel + i % 8 * 17, y = 58 + i / 8 * 17;
            context.fill(x, y, x + 15, y + 15, 0xFF000000 | COLORS[i]);
            if (COLORS[i] == color) context.drawStrokedRectangle(x, y, 15, 15, 0xFFFFFFFF);
        }
        context.fill(panel + 120, 94, panel + 140, 114, 0xFF000000 | color);
        // предпросмотр двух крыльев
        int s = Math.max(1, Math.min(4, (width - panel - 152) / 21));
        for (int y = 0; y < 20; y++) {
            for (int x = 0; x < 10; x++) {
                int argb = Paint.pixels[(y + 2) * 64 + 36 + x];
                for (int wx : new int[]{x, 20 - x}) {
                    int sx = panel + 148 + wx * s, sy = 30 + y * s;
                    context.fill(sx, sy, sx + s, sy + s, argb);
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
