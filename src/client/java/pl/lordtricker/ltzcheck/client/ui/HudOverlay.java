package pl.lordtricker.ltzcheck.client.ui;

import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import pl.lordtricker.ltzcheck.client.tracking.PlayerTracker;

public class HudOverlay {
    public static void register() {
        HudRenderCallback.EVENT.register(HudOverlay::render);
    }

    private static void render(DrawContext ctx, RenderTickCounter tickCounter) {
        if (!PlayerTracker.isTracking()) return;

        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.player == null) return;

        TextRenderer tr = mc.textRenderer;
        if (tr == null) return;

        String l1 = "Graczy widzianych: " + PlayerTracker.getEyeCount();
        String l2 = "Gracze z chatu: " + PlayerTracker.getChatOnlyCount();
        String l3 = "Lacznie: " + PlayerTracker.getTotalCount();
        String l4 = "Czas: " + PlayerTracker.getElapsedFormatted();

        int padding = 6;
        int lineHeight = tr.fontHeight + 2;
        int color = 0xFFFFFFFF; // white

        int w = mc.getWindow().getScaledWidth();
        int x = w - Math.max(Math.max(Math.max(tr.getWidth(l1), tr.getWidth(l2)), tr.getWidth(l3)), tr.getWidth(l4)) - padding;
        int y = padding;

        ctx.drawTextWithShadow(tr, l1, x, y, color);
        ctx.drawTextWithShadow(tr, l2, x, y + lineHeight, color);
        ctx.drawTextWithShadow(tr, l3, x, y + 2 * lineHeight, color);
        ctx.drawTextWithShadow(tr, l4, x, y + 3 * lineHeight, color);
    }
}
