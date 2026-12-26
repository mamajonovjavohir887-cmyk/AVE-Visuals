package ave.visuals;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionResult;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import java.util.ArrayDeque;

public class AveVisuals implements ClientModInitializer {
    private static final int[] COLORS = {0xFF9B4DFF, 0xFFFF4D4D, 0xFF3D8BFF, 0xFF2FBF71, 0xFFFF9F1C};
    private static final String[] COLOR_NAMES = {"Binafsha", "Qizil", "Ko'k", "Yashil", "To'q sariq"};
    private final Properties cfg = new Properties();
    private final Path file = FabricLoader.getInstance().getConfigDir().resolve("avevisuals.properties");
    private static final int BG = 0x90000000, WHITE = 0xFFFFFFFF;
    private final ArrayDeque<Long> left = new ArrayDeque<>(), right = new ArrayDeque<>();
    private boolean wasLeft, wasRight;
    private LivingEntity target;
    private long seen, lastHit;
    private int combo;
    private boolean wasGround = true;
    private Integer oldFov;

    @Override
    public void onInitializeClient() {
        try (var in = Files.newInputStream(file)) {
            cfg.load(in);
        } catch (IOException ignored) {
        }
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (level.isClientSide() && entity instanceof LivingEntity) {
                if (on("hitsound")) playHit();
                combo++;
                lastHit = System.currentTimeMillis();
                if (on("particles")) for (int i = 0; i < 12; i++)
                    level.addParticle(ParticleTypes.CRIT, entity.getX(), entity.getY() + entity.getBbHeight() * 0.7, entity.getZ(),
                            Math.random() - 0.5, Math.random() * 0.5, Math.random() - 0.5);
            }
            return InteractionResult.PASS;
        });
        KeyMapping menu = KeyBindingHelper.registerKeyBinding(new KeyMapping("AVE Visuals menu",
                InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT,
                KeyMapping.Category.register(Identifier.fromNamespaceAndPath("avevisuals", "main"))));
        KeyMapping zoom = KeyBindingHelper.registerKeyBinding(new KeyMapping("AVE Zoom",
                InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_C, menu.getCategory()));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            boolean zooming = on("zoom") && zoom.isDown() && mc.screen == null;
            if (zooming && oldFov == null) {
                oldFov = mc.options.fov().get();
                mc.options.fov().set(30);
            } else if (!zooming && oldFov != null) {
                mc.options.fov().set(oldFov);
                oldFov = null;
            }
            if (mc.player != null && mc.level != null) effects(mc);
            while (menu.consumeClick()) {
                if (mc.screen == null) mc.setScreen(new Menu());
            }
        });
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

        int color = color();
        int kx = on("keysRight") ? g.guiWidth() - 74 : 0;

        if (on("info")) {
        g.fill(5, 5, 106, 19, BG);
        g.fill(5, 5, 7, 19, color);
        icon(g, Items.FIREWORK_ROCKET, 10, 6);
        g.drawString(mc.font, "AVE | " + mc.getFps() + " FPS", 25, 8, WHITE);
        }

        if (on("coords")) {
            String pos = String.format("XYZ %.0f %.0f %.0f", mc.player.getX(), mc.player.getY(), mc.player.getZ());
            g.fill(5, 114, mc.font.width(pos) + 29, 128, BG);
            icon(g, Items.COMPASS, 8, 115);
            g.drawString(mc.font, pos, 23, 117, WHITE);
        }

        if (mc.player.hurtTime > 0 || now - lastHit > 3000) combo = 0;
        if (on("combo") && combo > 1) {
            icon(g, Items.BLAZE_POWDER, g.guiWidth() / 2 + 12, g.guiHeight() / 2 - 16);
            g.drawString(mc.font, combo + " COMBO", g.guiWidth() / 2 + 27, g.guiHeight() / 2 - 14, color);
        }

        if (on("armor")) {
            int ax = g.guiWidth() / 2 + 96;
            for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
                var stack = mc.player.getItemBySlot(slot);
                if (stack.isEmpty()) continue;
                g.renderItem(stack, ax, g.guiHeight() - 30);
                if (stack.getMaxDamage() > 0)
                    g.drawString(mc.font, String.valueOf(stack.getMaxDamage() - stack.getDamageValue()), ax, g.guiHeight() - 12, WHITE);
                ax += 22;
            }
        }

        if (on("potion")) {
            int py = 134;
            if (!mc.player.getActiveEffects().isEmpty()) {
                icon(g, Items.POTION, 6, py);
                py += 14;
            }
            for (MobEffectInstance e : mc.player.getActiveEffects()) {
                String t = e.getEffect().value().getDisplayName().getString() + " " + (e.isInfiniteDuration() ? "" : e.getDuration() / 20 + "s");
                g.drawString(mc.font, t, 6, py, color);
                py += 11;
            }
        }

        if (on("keys")) {
        g.pose().pushMatrix();
        g.pose().translate(kx, 0);

        key(g, mc, "W", 27, 24, 20, o.keyUp.isDown());
        key(g, mc, "A", 5, 46, 20, o.keyLeft.isDown());
        key(g, mc, "S", 27, 46, 20, o.keyDown.isDown());
        key(g, mc, "D", 49, 46, 20, o.keyRight.isDown());
        key(g, mc, "LMB " + left.size(), 5, 68, 31, l);
        key(g, mc, "RMB " + right.size(), 38, 68, 31, r);
        key(g, mc, "SPACE", 5, 90, 64, o.keyJump.isDown());
        g.pose().popMatrix();
        }

        int cx = g.guiWidth() / 2, cy = g.guiHeight() / 2;
        if (on("cross")) {
        g.fill(cx - 7, cy, cx - 3, cy + 1, color);
        g.fill(cx + 4, cy, cx + 8, cy + 1, color);
        g.fill(cx, cy - 7, cx + 1, cy - 3, color);
        g.fill(cx, cy + 4, cx + 1, cy + 8, color);
        }
        if (!on("target")) return;

        if (mc.crosshairPickEntity instanceof LivingEntity e && !e.isInvisible()) {
            target = e;
            seen = now;
        }
        if (target == null || now - seen > 2000 || target.isRemoved() || target.isInvisible()) return;
        int x = cx + 20, y = cy + 20;
        float hp = target.getHealth();
        float part = Math.max(0, Math.min(1, hp / target.getMaxHealth()));
        g.fill(x, y, x + 120, y + 36, BG);
        g.fill(x, y, x + 2, y + 36, color);
        g.drawString(mc.font, target.getName().getString(), x + 7, y + 5, WHITE);
        icon(g, Items.DIAMOND_SWORD, x + 104, y + 14);
        g.drawString(mc.font, String.format("%.1f HP", hp), x + 7, y + 17, WHITE);
        g.fill(x + 7, y + 29, x + 113, y + 32, 0xFF333333);
        g.fill(x + 7, y + 29, x + 7 + (int) (106 * part), y + 32, color);
    }

    private void key(GuiGraphics g, Minecraft mc, String text, int x, int y, int w, boolean down) {
        g.fill(x, y, x + w, y + 20, down ? color() : BG);
        g.pose().pushMatrix();
        float s = Math.min(1f, (w - 2f) / mc.font.width(text));
        g.pose().translate(x + (w - mc.font.width(text) * s) / 2f, y + 6);
        g.pose().scale(s, s);
        g.drawString(mc.font, text, 0, 0, WHITE);
        g.pose().popMatrix();
    }

    private boolean on(String k) {
        return Boolean.parseBoolean(cfg.getProperty(k, k.equals("keysRight") || k.equals("trail") || k.equals("jump") ? "false" : "true"));
    }

    private int color() {
        try {
            return COLORS[Math.floorMod(Integer.parseInt(cfg.getProperty("color", "0")), COLORS.length)];
        } catch (NumberFormatException e) {
            return COLORS[0];
        }
    }

    private int colorIndex() {
        for (int i = 0; i < COLORS.length; i++) if (COLORS[i] == color()) return i;
        return 0;
    }

    private void save() {
        try (var out = Files.newOutputStream(file)) {
            cfg.store(out, "AVE Visuals");
        } catch (IOException e) {
            System.err.println("AVE Visuals: " + e);
        }
    }

    private static final String[] SOUNDS = {"XP", "Pling", "Ding"};

    private int sound() {
        try {
            return Math.floorMod(Integer.parseInt(cfg.getProperty("sound", "0")), SOUNDS.length);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private void playHit() {
        var sounds = Minecraft.getInstance().getSoundManager();
        switch (sound()) {
            case 1 -> sounds.play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_PLING, 1.6f));
            case 2 -> sounds.play(SimpleSoundInstance.forUI(SoundEvents.ARROW_HIT_PLAYER, 1f));
            default -> sounds.play(SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, 1f));
        }
    }

    private void cycle(String key, int now, int size) {
        cfg.setProperty(key, String.valueOf((now + 1) % size));
        save();
    }

    private void effects(Minecraft mc) {
        var p = mc.player;
        boolean moving = Math.abs(p.getX() - p.xOld) + Math.abs(p.getZ() - p.zOld) > 0.05;
        if (on("trail") && moving)
            mc.level.addParticle(ParticleTypes.END_ROD, p.getX(), p.getY() + 0.15, p.getZ(), 0, 0, 0);
        if (on("jump") && wasGround && !p.onGround() && p.getDeltaMovement().y > 0) {
            for (int i = 0; i < 24; i++) {
                double a = Math.PI * 2 * i / 24;
                mc.level.addParticle(ParticleTypes.END_ROD, p.xOld + Math.cos(a) * 0.8, p.yOld + 0.05, p.zOld + Math.sin(a) * 0.8,
                        Math.cos(a) * 0.04, 0, Math.sin(a) * 0.04);
            }
        }
        wasGround = p.onGround();
    }

    private static void icon(GuiGraphics g, Item item, int x, int y) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(0.75f, 0.75f);
        g.renderItem(item.getDefaultInstance(), 0, 0);
        g.pose().popMatrix();
    }

    private static Item sticker(String name) {
        return switch (name) {
            case "FPS" -> Items.FIREWORK_ROCKET;
            case "Keystrokes" -> Items.STONE_BUTTON;
            case "O'ng tomonda" -> Items.ARROW;
            case "Target HUD" -> Items.TARGET;
            case "Koordinata" -> Items.COMPASS;
            case "Armor HUD" -> Items.DIAMOND_CHESTPLATE;
            case "Potion HUD" -> Items.POTION;
            case "Combo" -> Items.BLAZE_POWDER;
            case "Trail" -> Items.END_ROD;
            case "Jump Circle" -> Items.SLIME_BALL;
            case "Zoom" -> Items.SPYGLASS;
            case "Hit Sound" -> Items.BELL;
            case "Ovoz turi" -> Items.NOTE_BLOCK;
            case "Hit Particles" -> Items.NETHER_STAR;
            case "Crosshair" -> Items.CROSSBOW;
            default -> Items.PINK_DYE;
        };
    }

    private static void round(GuiGraphics g, int x, int y, int w, int h, int c) {
        g.fill(x + 2, y, x + w - 2, y + h, c);
        g.fill(x, y + 2, x + 2, y + h - 2, c);
        g.fill(x + w - 2, y + 2, x + w, y + h - 2, c);
    }

    private record Card(String name, String state, boolean active, Runnable click) {}

    private class Menu extends Screen {
        private final String[] tabs = {"HUD", "Cosmetics", "Camera", "Hit effektlar", "Ranglar"};
        private int tab;

        Menu() {
            super(Component.literal("AVE Visuals"));
        }

        private Card toggle(String key, String name, String info) {
            return new Card(name, info, on(key), () -> {
                cfg.setProperty(key, String.valueOf(!on(key)));
                save();
            });
        }

        private Card[] cards() {
            return switch (tab) {
                case 0 -> new Card[]{toggle("info", "FPS", "Kadrlar soni"), toggle("keys", "Keystrokes", "Tugmalar va CPS"),
                        toggle("keysRight", "O'ng tomonda", "Keystrokes joyi"), toggle("target", "Target HUD", "Raqib HP'si"),
                        toggle("coords", "Koordinata", "XYZ joylashuv"), toggle("armor", "Armor HUD", "Zirh holati"),
                        toggle("potion", "Potion HUD", "Effekt vaqti"), toggle("combo", "Combo", "Ketma-ket zarba")};
                case 1 -> new Card[]{toggle("trail", "Trail", "Ortingda iz"), toggle("jump", "Jump Circle", "Sakraganda halqa")};
                case 2 -> new Card[]{toggle("zoom", "Zoom", "C ni bosib tur")};
                case 3 -> new Card[]{toggle("hitsound", "Hit Sound", "Zarba ovozi"),
                        new Card("Ovoz turi", SOUNDS[sound()], true, () -> {
                            cycle("sound", sound(), SOUNDS.length);
                            playHit();
                        }),
                        toggle("particles", "Hit Particles", "Zarbada uchqun"), toggle("cross", "Crosshair", "Rangli chiziqlar")};
                default -> new Card[]{new Card("Asosiy rang", COLOR_NAMES[colorIndex()], true,
                        () -> cycle("color", colorIndex(), COLORS.length))};
            };
        }

        @Override
        public void render(GuiGraphics g, int mx, int my, float delta) {
            int x = width / 2 - 200, y = height / 2 - 120, color = color();
            round(g, x - 1, y - 1, 402, 242, 0xFF3C2D5F);
            round(g, x, y, 400, 240, 0xFF12101B);
            round(g, x, y, 84, 240, 0xFF18152A);
            for (int i = 0; i < 14; i++) {
                g.fill(x + 15 - i / 2, y + 8 + i, x + 18 - i / 2, y + 9 + i, color);
                g.fill(x + 16 + i / 2, y + 8 + i, x + 19 + i / 2, y + 9 + i, color);
            }
            g.drawString(font, "AVE", x + 28, y + 8, WHITE);
            g.drawString(font, "VISUALS", x + 28, y + 17, color);
            for (int i = 0; i < tabs.length; i++) {
                int ty = y + 36 + i * 26;
                if (i == tab) {
                    round(g, x + 4, ty, 76, 20, 0xFF3A2464);
                    g.fill(x + 4, ty + 3, x + 6, ty + 17, color);
                }
                g.drawString(font, tabs[i], x + 10, ty + 6, i == tab ? WHITE : 0xFF9691AA);
            }
            g.drawString(font, tabs[tab], x + 92, y + 12, WHITE);
            Card[] list = cards();
            for (int i = 0; i < list.length; i++) {
                Card c = list[i];
                int cx = x + 92 + i % 2 * 154, cy = y + 30 + i / 2 * 52;
                round(g, cx, cy, 150, 48, c.active() ? color : 0xFF302C42);
                round(g, cx + 1, cy + 1, 148, 46, 0xFF1B1828);
                icon(g, sticker(c.name()), cx + 7, cy + 7);
                g.drawString(font, c.name(), cx + 24, cy + 9, WHITE);
                g.drawString(font, c.state(), cx + 8, cy + 30, 0xFF9691AA);
                round(g, cx + 122, cy + 8, 22, 11, c.active() ? color : 0xFF3E3A50);
                round(g, cx + (c.active() ? 134 : 123), cy + 9, 9, 9, WHITE);
            }
        }

        @Override
        public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
            int x = width / 2 - 200, y = height / 2 - 120;
            double mx = event.x(), my = event.y();
            for (int i = 0; i < tabs.length; i++) {
                int ty = y + 36 + i * 26;
                if (mx >= x + 4 && mx < x + 80 && my >= ty && my < ty + 20) {
                    tab = i;
                    return true;
                }
            }
            Card[] list = cards();
            for (int i = 0; i < list.length; i++) {
                int cx = x + 92 + i % 2 * 154, cy = y + 30 + i / 2 * 52;
                if (mx >= cx && mx < cx + 150 && my >= cy && my < cy + 48) {
                    list[i].click().run();
                    return true;
                }
            }
            return super.mouseClicked(event, doubleClick);
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }
    }
}
