package dev.chestquest;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.util.math.*;

final class Waypoint {
    static boolean local(Storage.Key key, String dimension) { return key.dimension().equals(dimension); }

    static void world(WorldRenderContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        Storage.Entry entry = ChestQuest.entries.get(ChestQuest.waypoint);
        if (!ChestQuest.enabled() || entry == null || !entry.valid() || client.world == null ||
            !local(entry.key(), Capture.dimension(client.world)) || context.matrixStack() == null ||
            context.consumers() == null) return;
        Storage.Key key = entry.key();
        BlockPos first = BlockPos.fromLong(key.first());
        if (!Capture.loaded(client.world, first)) return;
        Capture.Target target = Capture.identify(client.world, first);
        if (target == null || !target.key().equals(key) || !target.kind().name().equals(entry.type()) || !entry.confidence().endsWith("/" + target.block())) return;
        Box box = bounds(client, first);
        if (key.second() != null) box = box.union(bounds(client, BlockPos.fromLong(key.second())));
        if (context.frustum() != null && !context.frustum().isVisible(box)) return;
        Vec3d camera = context.camera().getPos();
        box = box.expand(0.004).offset(-camera.x, -camera.y, -camera.z);
        int rgb = ChestQuest.options.color();
        WorldRenderer.drawBox(context.matrixStack(), context.consumers().getBuffer(RenderLayer.getLines()),
            box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ,
            ((rgb >> 16) & 255) / 255f, ((rgb >> 8) & 255) / 255f, (rgb & 255) / 255f, 1);
    }

    private static Box bounds(MinecraftClient client, BlockPos pos) {
        var shape = client.world.getBlockState(pos).getOutlineShape(client.world, pos);
        return shape.isEmpty() ? new Box(pos) : shape.getBoundingBox().offset(pos);
    }

    static void hud(DrawContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        Storage.Entry entry = ChestQuest.entries.get(ChestQuest.waypoint);
        if (!ChestQuest.enabled() || !ChestQuest.options.hud() || entry == null || !entry.valid() ||
            client.player == null || client.world == null || client.options.hudHidden ||
            client.currentScreen != null) return;
        Storage.Key key = entry.key();
        String suffix;
        if (local(key, Capture.dimension(client.world))) {
            Vec3d delta = ChestQuest.center(key).subtract(client.player.getPos());
            long distance = Math.round(delta.length());
            double targetYaw = Math.toDegrees(Math.atan2(-delta.x, delta.z));
            double relative = MathHelper.wrapDegrees(targetYaw - client.player.getYaw());
            String direction = Math.abs(relative) <= 22.5 ? "Ahead" : Math.abs(relative) >= 157.5 ? "Behind" :
                relative > 0 ? "Right" : "Left";
            suffix = distance <= ChestQuest.options.arrival() ? "Arrived" : direction + " · " + distance + " blocks";
        } else {
            suffix = key.dimension();
        }
        var font = client.textRenderer;
        int limit = context.getScaledWindowWidth() - 20;
        String top = font.trimToWidth(entry.name() + " · " + suffix, limit);
        String bottom = font.trimToWidth(ChestQuest.xyz(key) + " · Cached " + ChestQuest.age(entry.seen()), limit);
        int x = context.getScaledWindowWidth() / 2;
        int half = Math.max(font.getWidth(top), font.getWidth(bottom)) / 2 + 6;
        context.fill(x - half, 6, x + half, 30, 0xe0222b24);
        context.drawCenteredTextWithShadow(font, top, x, 9, 0xff000000 | ChestQuest.options.color());
        context.drawCenteredTextWithShadow(font, bottom, x, 20, 0xffe8dcc2);
    }
}
