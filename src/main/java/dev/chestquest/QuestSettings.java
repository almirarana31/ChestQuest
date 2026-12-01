package dev.chestquest;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ConfirmScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.option.ControlsOptionsScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

final class QuestSettings extends Screen {
    private final Screen parent;
    private int left, top, panel, column;

    QuestSettings(Screen parent) {
        super(Text.literal("ChestQuest Settings"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        panel = Math.min(width - 16, 394);
        left = (width - panel) / 2;
        top = Math.max(3, (height - 163) / 2);
        column = (panel - 20) / 2;
        var o = ChestQuest.options;
        option(0, 0, "Index here: " + on(o.enabled()), () -> save(!o.enabled(), o.allDimensions(), o.sort(),
            o.hud(), o.color(), o.staleDays(), o.recentLimit(), o.arrival(), o.closeOnSelect()));
        option(1, 0, o.allDimensions() ? "Scope: All dimensions" : "Scope: This dimension",
            () -> save(o.enabled(), !o.allDimensions(), o.sort(), o.hud(), o.color(), o.staleDays(),
                o.recentLimit(), o.arrival(), o.closeOnSelect()));
        option(0, 1, "Sort: " + o.sort().name().toLowerCase(java.util.Locale.ROOT),
            () -> save(o.enabled(), o.allDimensions(), Storage.Sort.values()[(o.sort().ordinal() + 1) % 3],
                o.hud(), o.color(), o.staleDays(), o.recentLimit(), o.arrival(), o.closeOnSelect()));
        option(1, 1, "Age limit: " + (o.staleDays() == 0 ? "Any" : o.staleDays() + "d"),
            () -> save(o.enabled(), o.allDimensions(), o.sort(), o.hud(), o.color(),
                next(o.staleDays(), 0, 1, 7, 30, 90), o.recentLimit(), o.arrival(), o.closeOnSelect()));
        option(0, 2, "Waypoint HUD: " + on(o.hud()), () -> save(o.enabled(), o.allDimensions(), o.sort(),
            !o.hud(), o.color(), o.staleDays(), o.recentLimit(), o.arrival(), o.closeOnSelect()));
        String color = switch (o.color()) { case 0x8ac784 -> "Moss"; case 0x75c5e5 -> "Blue"; default -> "Gold"; };
        option(1, 2, "Outline color: " + color, () -> save(o.enabled(), o.allDimensions(), o.sort(), o.hud(),
            next(o.color(), 0xe7b65b, 0x8ac784, 0x75c5e5), o.staleDays(), o.recentLimit(), o.arrival(), o.closeOnSelect()));
        option(0, 3, "Arrival: " + o.arrival() + " blocks", () -> save(o.enabled(), o.allDimensions(), o.sort(),
            o.hud(), o.color(), o.staleDays(), o.recentLimit(), next(o.arrival(), 1, 3, 5, 10), o.closeOnSelect()));
        option(1, 3, "History size: " + o.recentLimit(), () -> save(o.enabled(), o.allDimensions(), o.sort(),
            o.hud(), o.color(), o.staleDays(), next(o.recentLimit(), 5, 10, 20, 30), o.arrival(), o.closeOnSelect()));
        option(0, 4, "Close on highlight: " + on(o.closeOnSelect()), () -> save(o.enabled(), o.allDimensions(),
            o.sort(), o.hud(), o.color(), o.staleDays(), o.recentLimit(), o.arrival(), !o.closeOnSelect()));
        button(1, 4, "Keybindings…", () -> client.setScreen(new ControlsOptionsScreen(this, client.options)));
        button(0, 5, "Clear profile…", () -> client.setScreen(new ConfirmScreen(confirmed -> {
            if (confirmed) ChestQuest.resetProfile();
            client.setScreen(this);
        }, Text.literal("Clear this profile?"), Text.literal("Clears cached containers, recent searches and favorites."))))
            .active = ChestQuest.ready;
        button(1, 5, "Done", this::close);
    }

    private static String on(boolean value) { return value ? "On" : "Off"; }
    private static int next(int current, int... choices) {
        for (int i = 0; i < choices.length; i++) if (choices[i] == current) return choices[(i + 1) % choices.length];
        return choices[0];
    }

    private void option(int x, int y, String label, Runnable action) {
        button(x, y, label, action).active = ChestQuest.ready && !ChestQuest.readOnly;
    }

    private ButtonWidget button(int x, int y, String label, Runnable action) {
        return addDrawableChild(new QuestButton(left + 8 + x * (column + 4), top + 22 + 22 * y, column, label, b -> action.run()));
    }

    private void save(boolean enabled, boolean all, Storage.Sort sort, boolean hud, int color, int stale,
                      int recent, int arrival, boolean close) {
        ChestQuest.apply(new Storage.Options(enabled, all, sort, hud, color, stale, recent, arrival, close, true));
        clearAndInit();
    }

    @Override public void render(DrawContext ctx, int mx, int my, float delta) {
        ctx.fill(0, 0, width, height, 0xa0222b24);
        QuestScreen.frame(ctx, left, top, panel, 160);
        ctx.drawText(textRenderer, title, left + 8, top + 9, QuestScreen.INK, false);
        super.render(ctx, mx, my, delta);
    }

    @Override public void close() { client.setScreen(parent); }
    @Override public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {}
    @Override public boolean shouldPause() { return false; }
}
