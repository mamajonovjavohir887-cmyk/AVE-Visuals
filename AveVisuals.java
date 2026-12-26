package ave.visuals;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import java.util.ArrayDeque;

public class AveVisuals implements ClientModInitializer {
    private static final int ACCENT = 0xFF9B4DFF, BG = 0x90000000, WHITE = 0xFFFFFFFF;
    private final ArrayDeque<Long> left = new ArrayDeque<>(), right = new ArrayDeque<>();
    private boolean wasLeft, wasRight;
    private LivingEntity target;
    private long seen;

    @Override
    public void onInitializeClient() {
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("avevisuals", "hud"), this::render);
    }

    private void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;
        long now = System.currentTimeMillis();
        var o = mc.options;

        boolean l = o.keyAttack.isDown(), r = o.keyUse.isDown();
        if (l && !wasLeft) left.add(now);
        if (r && !wasRight) right.add(now);
        wasLeft = l;
        wasRight = r;
        while (!left.isEmpty() && now - left.peek() > 1000) left.poll();
        while (!right.isEmpty() && now - right.peek() > 1000) right.poll();

        g.fill(5, 5, 90, 19, BG);
        g.fill(5, 5, 7, 19, ACCENT);
        g.drawString(mc.font, "AVE | " + mc.getFps() + " FPS", 11, 8, WHITE);

        key(g, mc, "W", 27, 24, 20, o.keyUp.isDown());
        key(g, mc, "A", 5, 46, 20, o.keyLeft.isDown());
        key(g, mc, "S", 27, 46, 20, o.keyDown.isDown());
        key(g, mc, "D", 49, 46, 20, o.keyRight.isDown());
        key(g, mc, "LMB " + left.size(), 5, 68, 31, l);
        key(g, mc, "RMB " + right.size(), 38, 68, 31, r);
        key(g, mc, "SPACE", 5, 90, 64, o.keyJump.isDown());

        int cx = g.guiWidth() / 2, cy = g.guiHeight() / 2;
        g.fill(cx - 7, cy, cx - 3, cy + 1, ACCENT);
        g.fill(cx + 4, cy, cx + 8, cy + 1, ACCENT);
        g.fill(cx, cy - 7, cx + 1, cy - 3, ACCENT);
        g.fill(cx, cy + 4, cx + 1, cy + 8, ACCENT);

        if (mc.crosshairPickEntity instanceof LivingEntity e && !e.isInvisible()) {
            target = e;
            seen = now;
        }
        if (target == null || now - seen > 2000 || target.isRemoved() || target.isInvisible()) return;
        int x = cx + 20, y = cy + 20;
        float hp = target.getHealth();
        float part = Math.max(0, Math.min(1, hp / target.getMaxHealth()));
        g.fill(x, y, x + 120, y + 36, BG);
        g.fill(x, y, x + 2, y + 36, ACCENT);
        g.drawString(mc.font, target.getName().getString(), x + 7, y + 5, WHITE);
        g.drawString(mc.font, String.format("%.1f HP", hp), x + 7, y + 17, WHITE);
        g.fill(x + 7, y + 29, x + 113, y + 32, 0xFF333333);
        g.fill(x + 7, y + 29, x + 7 + (int) (106 * part), y + 32, ACCENT);
    }

    private void key(GuiGraphics g, Minecraft mc, String text, int x, int y, int w, boolean down) {
        g.fill(x, y, x + w, y + 20, down ? ACCENT : BG);
        g.pose().pushMatrix();
        float s = Math.min(1f, (w - 2f) / mc.font.width(text));
        g.pose().translate(x + (w - mc.font.width(text) * s) / 2f, y + 6);
        g.pose().scale(s, s);
        g.drawString(mc.font, text, 0, 0, WHITE);
        g.pose().popMatrix();
    }
}
