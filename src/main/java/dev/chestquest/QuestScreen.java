package dev.chestquest;

import java.util.List;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

final class QuestScreen extends Screen {
    static final int INK = 0xff302b22;
    static final int PAPER = 0xffe8dcc2;
    static final int MOSS = 0xff496b48;
    static final int GOLD = 0xffe7b65b;
    private TextFieldWidget field;
    private String query = "";
    private Search.Results results = new Search.Results(0, 0, List.of());
    private Storage.Sort sort = ChestQuest.options.sort();
    private boolean all = ChestQuest.options.allDimensions();
    private boolean favorites = true;
    private int scroll;
    private int left, panel, top, bottom, visible;
    private long refreshAt, revision = -1, refreshPeriod;
    private ButtonWidget favoriteButton;

    QuestScreen() { super(Text.literal("ChestQuest")); }

    @Override
    protected void init() {
        panel = Math.min(440, width - 16);
        left = (width - panel) / 2;
        top = 8;
        bottom = height - 8;
        visible = Math.max(1, (bottom - top - 104) / 27);
        field = new TextFieldWidget(textRenderer, left + 8, top + 25, panel - 121, 20, Text.literal("Item search"));
        field.setMaxLength(96);
        field.setText(query);
        field.setPlaceholder(Text.literal("Item name or ID"));
        field.setChangedListener(value -> {
            query = ChestQuest.clean(value, 96);
            scroll = 0;
            refreshAt = System.nanoTime() + 110_000_000L;
        });
        addDrawableChild(field);
        setInitialFocus(field);
        button(left + panel - 108, top + 25, 100, scope(), b -> {
            all = !all;
            b.setMessage(Text.literal(scope()));
            scroll = 0;
            refresh();
        });
        int w = (panel - 20) / 3;
        button(left + 8, bottom - 25, w, sortLabel(), b -> {
            sort = Storage.Sort.values()[(sort.ordinal() + 1) % Storage.Sort.values().length];
            b.setMessage(Text.literal(sortLabel()));
            scroll = 0;
            refresh();
        });
        favoriteButton = button(left + 10 + w, bottom - 25, w, "Favorite", b -> {
            ChestQuest.favorite(query);
            refresh();
        });
        button(left + 12 + 2 * w, bottom - 25, w, "Settings", b -> client.setScreen(new QuestSettings(this)));
        refresh();
    }

    private ButtonWidget button(int x, int y, int w, String label, ButtonWidget.PressAction action) {
        return addDrawableChild(new QuestButton(x, y, w, label, action));
    }

    private String scope() { return all ? "All dimensions" : "This dimension"; }
    private String sortLabel() { return switch (sort) {
        case NEAREST -> "Nearest";
        case QUANTITY -> "Quantity";
        case NEWEST -> "Newest";
    }; }

    private void refresh() {
        revision = ChestQuest.revision;
        refreshAt = 0;
        refreshPeriod = System.nanoTime() + 1_000_000_000L;
        if (client == null || client.world == null || client.player == null || !ChestQuest.enabled()) {
            results = new Search.Results(0, 0, List.of());
        } else {
            results = Search.find(ChestQuest.entries.values(), query, Capture.dimension(client.world), all,
                sort, ChestQuest.options.staleDays(), System.currentTimeMillis(), ChestQuest::localizedItem,
                key -> client.player.getPos().distanceTo(ChestQuest.center(key)));
        }
        if (favoriteButton != null) {
            favoriteButton.active = ChestQuest.enabled() && !query.isBlank();
            favoriteButton.setMessage(Text.literal(ChestQuest.favorites.stream().anyMatch(query::equalsIgnoreCase)
                ? "Unfavorite" : "Favorite"));
        }
        scroll = Math.clamp(scroll, 0, Math.max(0, rowCount() - visible));
    }

    private List<String> shortcuts() { return favorites ? ChestQuest.favorites : ChestQuest.recent; }
    private int rowCount() { return query.isBlank() ? shortcuts().size() : results.rows().size(); }

    @Override
    public void tick() {
        long now = System.nanoTime();
        if (refreshAt != 0 ? now >= refreshAt : revision != ChestQuest.revision || now >= refreshPeriod) refresh();
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        ctx.fill(0, 0, width, height, 0xa0222b24);
        frame(ctx, left, top, panel, bottom - top);
        ctx.drawText(textRenderer, title, left + 9, top + 10, INK, false);
        String header;
        if (!ChestQuest.ready) header = ChestQuest.profile == null ? "No supported profile" : "Loading storage profile…";
        else if (!ChestQuest.enabled()) header = ChestQuest.readOnly ? "Storage recovery required" : "ChestQuest is disabled here";
        else if (query.isBlank()) header = (favorites ? "Favorites" : "Recent searches") + "  •  Click to switch";
        else header = results.total() + (results.total() == 1 ? " known item in " : " known items in ") +
            results.containers() + (results.containers() == 1 ? " container" : " containers") +
            (results.containers() > Search.ROW_LIMIT ? " (first " + Search.ROW_LIMIT + ")" : "");
        ctx.drawText(textRenderer, textRenderer.trimToWidth(header, panel - 16), left + 8, top + 51, INK, false);
        String status = ChestQuest.notice.isEmpty() ? "Cached inventory • Open storage to refresh" : ChestQuest.notice;
        ctx.drawText(textRenderer, textRenderer.trimToWidth(status, panel - 16), left + 8, top + 63, INK, false);
        if (!ChestQuest.notice.isEmpty() && mouseY >= top + 62 && mouseY < top + 74 && inside(mouseX)) {
            ctx.drawTooltip(textRenderer, Text.literal(status), mouseX, mouseY);
        }
        super.render(ctx, mouseX, mouseY, delta);
        if (!ChestQuest.enabled()) return;
        if (rowCount() == 0) {
            String empty = query.isBlank() ? "Open a chest, barrel or shulker box, then search." : "No matching cached items.";
            ctx.drawText(textRenderer, textRenderer.trimToWidth(empty, panel - 16), left + 8, top + 82, INK, false);
        }
        for (int i = scroll; i < Math.min(scroll + visible, rowCount()); i++) {
            int y = top + 76 + (i - scroll) * 27;
            boolean hover = inside(mouseX) && mouseY >= y && mouseY < y + 25;
            ctx.fill(left + 8, y, left + panel - 8, y + 25, hover ? 0xffd0dbb8 : 0xfffff6e3);
            if (query.isBlank()) {
                ctx.drawText(textRenderer, textRenderer.trimToWidth(shortcuts().get(i), panel - 28),
                    left + 14, y + 8, INK, false);
                continue;
            }
            Search.Row row = results.rows().get(i);
            Storage.Entry entry = row.entry();
            drawItem(ctx, row.icon(), left + 12, y + 4);
            String count = Long.toString(row.quantity());
            int detailWidth = panel - 53 - textRenderer.getWidth(count);
            ctx.drawText(textRenderer, textRenderer.trimToWidth(entry.name(), detailWidth),
                left + 32, y + 3, INK, false);
            ctx.drawText(textRenderer, count, left + panel - 14 - textRenderer.getWidth(count), y + 3, INK, false);
            String seen = "Cached " + ChestQuest.age(entry.seen());
            String where = ChestQuest.xyz(entry.key()) + (Double.isFinite(row.distance()) ? " · " + Math.round(row.distance()) + " blocks" : "");
            String metadata = seen + " · " + where + " · " + entry.key().dimension();
            ctx.drawText(textRenderer, textRenderer.trimToWidth(metadata, panel - 49), left + 32, y + 14, INK, false);
            if (hover) ctx.drawTooltip(textRenderer, List.of(Text.literal(entry.name()),
                Text.literal(where + " · " + entry.key().dimension()), Text.literal(seen),
                Text.literal("Click for details · Enter highlights first result")), mouseX, mouseY);
        }
    }

    static void frame(DrawContext ctx, int x, int y, int w, int h) {
        ctx.fill(x, y, x + w, y + h, 0xff543a25);
        ctx.fill(x + 2, y + 2, x + w - 2, y + h - 2, 0xff92704c);
        ctx.fill(x + 4, y + 4, x + w - 4, y + h - 4, PAPER);
    }

    static void drawItem(DrawContext ctx, String id, int x, int y) {
        Registries.ITEM.getOrEmpty(Identifier.of(id)).ifPresent(item -> ctx.drawItem(new ItemStack(item), x, y));
    }

    private boolean inside(double x) { return x >= left + 8 && x < left + panel - 8; }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (!inside(x) || y < top + 76 || y >= bottom - 26 || vertical == 0) return false;
        scroll = Math.clamp(scroll + (vertical < 0 ? 1 : -1), 0, Math.max(0, rowCount() - visible));
        return true;
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (button == 0 && ChestQuest.enabled() && inside(x)) {
            if (query.isBlank() && y >= top + 49 && y < top + 63) {
                favorites = !favorites;
                scroll = 0;
                return true;
            }
            if (y >= top + 76 && y < top + 76 + visible * 27 && (y - top - 76) % 27 < 25) {
                if (refreshAt != 0 || revision != ChestQuest.revision) refresh();
                int index = scroll + (int) ((y - top - 76) / 27);
                if (index < rowCount()) {
                    if (query.isBlank()) {
                        field.setText(shortcuts().get(index));
                        setFocused(field);
                        field.setFocused(true);
                        refresh();
                    } else {
                        ChestQuest.remember(query);
                        client.setScreen(new ContainerScreen(this, results.rows().get(index).entry().key()));
                    }
                    return true;
                }
            }
        }
        return super.mouseClicked(x, y, button);
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if ((key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) && field.isFocused() && !query.isBlank()) {
            refresh();
            ChestQuest.remember(query);
            if (!results.rows().isEmpty()) {
                ChestQuest.waypoint = results.rows().getFirst().entry().key();
                if (ChestQuest.options.closeOnSelect()) close();
            }
            return true;
        }
        if (field.isFocused() && (key == GLFW.GLFW_KEY_PAGE_UP || key == GLFW.GLFW_KEY_PAGE_DOWN)) {
            scroll = Math.clamp(scroll + (key == GLFW.GLFW_KEY_PAGE_DOWN ? visible : -visible), 0,
                Math.max(0, rowCount() - visible));
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public void close() {
        ChestQuest.remember(query);
        super.close();
    }

    @Override public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {}
    @Override public boolean shouldPause() { return false; }
}
