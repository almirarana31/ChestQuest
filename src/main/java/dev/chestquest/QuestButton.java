package dev.chestquest;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

final class QuestButton extends ButtonWidget {
    QuestButton(int x, int y, int width, String label, PressAction action) {
        super(x, y, width, 20, Text.literal(label), action, DEFAULT_NARRATION_SUPPLIER);
    }

    @Override
    protected void renderWidget(DrawContext context, int mouseX, int mouseY, float delta) {
        int x = getX(), y = getY();
        int edge = isFocused() ? QuestScreen.GOLD : 0xff30472f;
        int surface = !active ? 0xff666a59 : isSelected() ? 0xff597d52 : QuestScreen.MOSS;
        context.fill(x, y, x + width, y + height, edge);
        context.fill(x + 1, y + 1, x + width - 1, y + height - 1, surface);
        drawScrollableText(context, MinecraftClient.getInstance().textRenderer, 3, QuestScreen.PAPER);
    }
}
