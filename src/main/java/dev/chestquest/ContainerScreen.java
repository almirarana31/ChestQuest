package dev.chestquest;

import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ConfirmScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

final class ContainerScreen extends Screen {
    private final Screen parent;
    private final Storage.Key key;
    private int left, panel, bottom, visible, scroll;
    private String status = "Open the container again to refresh.";
    private List<Map.Entry<String, Integer>> contents = List.of();

    ContainerScreen(Screen parent, Storage.Key key) {
        super(Text.literal("Container details"));
        this.parent = parent;
        this.key = key;
    }

    @Override
    protected void init() {
        panel = Math.min(width - 16, 438);
        left = (width - panel) / 2;
        bottom = height - 8;
        visible = Math.max(1, (bottom - 127) / 19);
        Storage.Entry entry = ChestQuest.entries.get(key);
        if (entry == null) return;
        contents = entry.items().entrySet().stream().sorted(Map.Entry.comparingByKey()).toList();
        var label = new TextFieldWidget(textRenderer, left + 8, 67, panel - 77, 20, Text.literal("Custom label"));
        label.setMaxLength(64);
        label.setText(entry.label());
        label.setPlaceholder(Text.literal("Custom label"));
        addDrawableChild(label);
        button(left + panel - 65, 67, 57, "Rename", b -> {
            Storage.Entry current = ChestQuest.entries.get(key);
            if (current == null) return;
            ChestQuest.entries.put(key, current.rename(ChestQuest.clean(label.getText(), 64)));
            ChestQuest.dirty();
            status = "Label saved.";
        });
        int w = (panel - 22) / 4;
        button(left + 8, bottom - 25, w, "Highlight", b -> {
            Storage.Entry current = ChestQuest.entries.get(key);
            if (current == null || !current.valid() || !ChestQuest.enabled()) {
                status = "Reopen this container to refresh its record.";
                return;
            }
            ChestQuest.waypoint = key;
            if (ChestQuest.options.closeOnSelect()) client.setScreen(null);
            else status = "Waypoint selected.";
        });
        button(left + 10 + w, bottom - 25, w, "Copy XYZ", b -> {
            client.keyboard.setClipboard(ChestQuest.xyz(key));
            status = "Coordinates copied.";
        });
        button(left + 12 + 2 * w, bottom - 25, w, "Forget", b -> client.setScreen(new ConfirmScreen(confirmed -> {
            if (confirmed) ChestQuest.forget(key);
            client.setScreen(confirmed ? parent : this);
        }, Text.literal("Forget this container?"), Text.literal("Open it again to create a new cached record."))));
        button(left + 14 + 3 * w, bottom - 25, w, "Back", b -> close());
    }

    private void button(int x, int y, int w, String label, ButtonWidget.PressAction action) {
        addDrawableChild(new QuestButton(x, y, w, label, action));
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        ctx.fill(0, 0, width, height, 0xa0222b24);
        QuestScreen.frame(ctx, left, 8, panel, bottom - 8);
        Storage.Entry entry = ChestQuest.entries.get(key);
        if (entry == null) {
            line(ctx, "Record unavailable. Press Esc to go back.", 18);
            return;
        }
        line(ctx, entry.name(), 17);
        line(ctx, entry.type().replace('_', ' ').toLowerCase(java.util.Locale.ROOT) + " · " + key.dimension(), 29);
        line(ctx, ChestQuest.xyz(key) + " · " + (entry.valid() ? "Cached " : "Invalid · Last seen ") +
            ChestQuest.age(entry.seen()), 41);
        line(ctx, entry.confidence().startsWith("client_observed") ? "Last view includes local changes" : "Last view from server sync", 53);
        line(ctx, status, bottom - 39);
        if (contents.isEmpty()) line(ctx, "No items in the last observation.", 95);
        for (int i = scroll; i < Math.min(scroll + visible, contents.size()); i++) {
            var item = contents.get(i);
            int y = 91 + (i - scroll) * 19;
            QuestScreen.drawItem(ctx, item.getKey(), left + 9, y);
            String amount = Integer.toString(item.getValue());
            String name = ChestQuest.localizedItem(item.getKey());
            ctx.drawText(textRenderer, textRenderer.trimToWidth(name, panel - 55 - textRenderer.getWidth(amount)),
                left + 30, y + 4, QuestScreen.INK, false);
            ctx.drawText(textRenderer, amount, left + panel - 10 - textRenderer.getWidth(amount),
                y + 4, QuestScreen.INK, false);
            if (mouseX > left + 8 && mouseX < left + panel - 8 && mouseY >= y && mouseY < y + 18) {
                ctx.drawTooltip(textRenderer, List.of(Text.literal(name), Text.literal(item.getKey())), mouseX, mouseY);
            }
        }
        super.render(ctx, mouseX, mouseY, delta);
    }

    private void line(DrawContext ctx, String value, int y) {
        ctx.drawText(textRenderer, textRenderer.trimToWidth(value, panel - 16), left + 8, y, QuestScreen.INK, false);
    }

    @Override public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (vertical == 0) return false;
        scroll = Math.clamp(scroll + (vertical < 0 ? 1 : -1), 0, Math.max(0, contents.size() - visible));
        return true;
    }

    @Override public void close() { client.setScreen(parent); }
    @Override public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {}
    @Override public boolean shouldPause() { return false; }
}
