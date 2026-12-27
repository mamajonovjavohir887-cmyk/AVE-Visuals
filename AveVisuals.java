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
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.client.CloudStatus;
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
    private String dragging;
    private boolean rightHeld;
    private double grabX, grabY;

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
                victim = (LivingEntity) entity;
                hitAt = System.currentTimeMillis();
                lastHit = System.currentTimeMillis();
                for (int k = 0; k < PARTS.length; k++)
                    if (on("fxhit" + k)) for (int i = 0; i < 6; i++)
                        level.addParticle(PARTS[k], entity.getX() + Math.random() - 0.5, entity.getY() + Math.random() * 1.8, entity.getZ() + Math.random() - 0.5, 0, 0.05, 0);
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
            if (on("space") && mc.screen instanceof TitleScreen) mc.setScreen(new SpaceMenu());
            if (mc.player != null && mc.level != null) {
                kills(mc);
                effects(mc);
                cosmetics(mc);
            }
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
        move(g, "info", 5, 5, 130, 14);
        round(g, 5, 5, 130, 14, BG);
        g.fill(5, 5, 7, 19, color);
        icon(g, Items.FIREWORK_ROCKET, 10, 6);
        g.drawString(mc.font, "AVE VISUALS | " + mc.getFps() + " FPS", 25, 8, WHITE);
        g.pose().popMatrix();
        }

        if (on("coords")) {
            String pos = String.format("XYZ %.0f %.0f %.0f", mc.player.getX(), mc.player.getY(), mc.player.getZ());
            move(g, "coords", 5, 114, mc.font.width(pos) + 24, 14);
            round(g, 5, 114, mc.font.width(pos) + 24, 14, BG);
            icon(g, Items.COMPASS, 8, 115);
            g.drawString(mc.font, pos, 23, 117, WHITE);
            g.pose().popMatrix();
        }

        if (mc.player.hurtTime > 0 || now - lastHit > 3000) combo = 0;
        if (on("combo") && combo > 1) {
            icon(g, Items.BLAZE_POWDER, g.guiWidth() / 2 + 12, g.guiHeight() / 2 - 16);
            g.drawString(mc.font, combo + " COMBO", g.guiWidth() / 2 + 27, g.guiHeight() / 2 - 14, color);
        }

        info(g, mc, color);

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
            var list = mc.player.getActiveEffects();
            boolean edit = mc.screen instanceof ChatScreen;
            if (!list.isEmpty() || edit) {
                int h = 16 + Math.max(1, list.size()) * 12;
                move(g, "potion", 5, 134, 130, h);
                round(g, 5, 134, 130, h, BG);
                icon(g, Items.POTION, 9, 136);
                g.drawString(mc.font, "Effektlar", 24, 138, color);
                int py = 150;
                for (MobEffectInstance e : list) {
                    int sec = e.getDuration() / 20;
                    String time = e.isInfiniteDuration() ? "**:**" : String.format("%d:%02d", sec / 60, sec % 60);
                    String name = e.getEffect().value().getDisplayName().getString();
                    if (e.getAmplifier() > 0) name += " " + (e.getAmplifier() + 1);
                    g.drawString(mc.font, mc.font.plainSubstrByWidth(name, 88), 10, py, WHITE);
                    g.drawString(mc.font, time, 130 - mc.font.width(time), py, color);
                    py += 12;
                }
                g.pose().popMatrix();
            }
        }

        if (on("keys")) {
        move(g, "keys", 5 + kx, 24, 64, 86);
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
        int len = num("len", 4), gap = num("gap", 3), th = num("th", 1);
        g.fill(cx - gap - len, cy, cx - gap, cy + th, color);
        g.fill(cx + gap + 1, cy, cx + gap + 1 + len, cy + th, color);
        g.fill(cx, cy - gap - len, cx + th, cy - gap, color);
        g.fill(cx, cy + gap + 1, cx + th, cy + gap + 1 + len, color);
        }
        if (!on("target")) return;

        if (mc.crosshairPickEntity instanceof LivingEntity e && !e.isInvisible()) {
            target = e;
            seen = now;
        }
        LivingEntity t = target;
        if (mc.screen instanceof ChatScreen) t = mc.player;
        else if (t == null || now - seen > 2000 || t.isRemoved() || t.isInvisible()) return;
        int x = cx + 20, y = cy + 20;
        float hp = t.getHealth();
        float part = Math.max(0, Math.min(1, hp / t.getMaxHealth()));
        move(g, "target", x, y, 140, 58);
        round(g, x, y, 140, 58, t.hurtTime > 0 ? 0xC0701818 : BG);
        if (t instanceof AbstractClientPlayer pl) PlayerFaceRenderer.draw(g, pl.getSkin(), x + 5, y + 5, 28);
        else icon(g, Items.ZOMBIE_HEAD, x + 13, y + 13);
        g.drawString(mc.font, mc.font.plainSubstrByWidth(t.getName().getString(), 98), x + 38, y + 7, WHITE);
        g.drawString(mc.font, String.format("%.1f HP", hp), x + 38, y + 19, color);
        int ax = x + 38;
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            var stack = t.getItemBySlot(slot);
            if (stack.isEmpty()) continue;
            g.renderItem(stack, ax, y + 31);
            if (stack.getMaxDamage() > 0) {
                int left = 100 * (stack.getMaxDamage() - stack.getDamageValue()) / stack.getMaxDamage();
                g.fill(ax + 1, y + 47, ax + 1 + 14 * left / 100, y + 49, left > 30 ? 0xFF4CD964 : 0xFFFF4D4D);
            }
            ax += 20;
        }
        round(g, x + 5, y + 51, 130, 4, 0xFF333333);
        round(g, x + 5, y + 51, (int) (130 * part), 4, color);
        g.pose().popMatrix();
    }

    private void move(GuiGraphics g, String id, int x, int y, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        int dx = num("x_" + id, 0), dy = num("y_" + id, 0);
        if (mc.screen instanceof ChatScreen) {
            double mx = mc.mouseHandler.xpos() * g.guiWidth() / mc.getWindow().getScreenWidth();
            double my = mc.mouseHandler.ypos() * g.guiHeight() / mc.getWindow().getScreenHeight();
            long win = mc.getWindow().handle();
            boolean down = GLFW.glfwGetMouseButton(win, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
            boolean right = GLFW.glfwGetMouseButton(win, GLFW.GLFW_MOUSE_BUTTON_RIGHT) == GLFW.GLFW_PRESS;
            float sc = num("s_" + id, 100) / 100f;
            boolean over = mx >= x + dx && mx < x + dx + w * sc && my >= y + dy && my < y + dy + h * sc;
            if (!right) rightHeld = false;
            else if (!rightHeld && over) {
                rightHeld = true;
                int next = num("s_" + id, 100) + 25;
                cfg.setProperty("s_" + id, String.valueOf(next > 175 ? 75 : next));
                save();
            }
            if (down && dragging == null && over) {
                dragging = id;
                grabX = mx - dx;
                grabY = my - dy;
            }
            if (id.equals(dragging)) {
                if (down) {
                    dx = (int) (mx - grabX);
                    dy = (int) (my - grabY);
                    cfg.setProperty("x_" + id, String.valueOf(dx));
                    cfg.setProperty("y_" + id, String.valueOf(dy));
                } else {
                    dragging = null;
                    save();
                }
            }
        }
        float scale = num("s_" + id, 100) / 100f;
        g.pose().pushMatrix();
        g.pose().translate(x + dx, y + dy);
        g.pose().scale(scale, scale);
        g.pose().translate(-x, -y);
    }

    private int num(String key, int def) {
        try {
            return Integer.parseInt(cfg.getProperty(key, String.valueOf(def)));
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private Card size(String name, String key, int def, int max) {
        return new Card(name, num(key, def) + " px", true, () -> {
            cfg.setProperty(key, String.valueOf(num(key, def) % max + 1));
            save();
        });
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
        return Boolean.parseBoolean(cfg.getProperty(k, java.util.Set.of("keysRight", "trail", "jump", "hat", "halo", "wings", "aura", "hearts").contains(k) || k.startsWith("fx") ? "false" : "true"));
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

    private static final ParticleOptions[] PARTS = {ParticleTypes.FLAME,ParticleTypes.SOUL_FIRE_FLAME,ParticleTypes.HEART,ParticleTypes.NOTE,ParticleTypes.HAPPY_VILLAGER,ParticleTypes.ANGRY_VILLAGER,ParticleTypes.ENCHANT,ParticleTypes.PORTAL,ParticleTypes.END_ROD,ParticleTypes.CRIT,ParticleTypes.ENCHANTED_HIT,ParticleTypes.CLOUD,ParticleTypes.SMOKE,ParticleTypes.LAVA,ParticleTypes.SNOWFLAKE,ParticleTypes.CHERRY_LEAVES,ParticleTypes.WITCH,ParticleTypes.TOTEM_OF_UNDYING,ParticleTypes.ELECTRIC_SPARK,ParticleTypes.WAX_ON,ParticleTypes.GLOW,ParticleTypes.SCULK_SOUL,ParticleTypes.FIREWORK,ParticleTypes.BUBBLE_POP};
    private static final String[] PART_NAMES = {"Olov","Ruh olovi","Yurak","Nota","Yashil uchqun","Jahl","Sehr","Portal","Nur","Zarba","Sehrli zarba","Bulut","Tutun","Lava","Qor","Sakura","Jodugar","Totem","Elektr","Oltin","Yorug'","Skulk","Feyerverk","Pufak"};
    private static final String[] INFO_NAMES = {"X","Y","Z","Chunk","Nether XZ","Yorug'lik","Kun","O'yin vaqti","Ob-havo","Jon","Ochlik","To'yinish","Daraja","Bron bali","Havo","Qo'lda","Qo'l soni","Asbob joni","Chap qo'l","Yaw","Pitch","Balandlik tezligi","Yiqilish","Sana","Sessiya","Onlayn","Pearl","XP shisha","O'rgimchak to'ri","Obsidian","Kristall","Go'sht"};
    private final long started = System.currentTimeMillis();

    private String infoLine(Minecraft mc, int i) {
        var p = mc.player;
        return switch (i) {
            case 0 -> "X: " + p.getBlockX();
            case 1 -> "Y: " + p.getBlockY();
            case 2 -> "Z: " + p.getBlockZ();
            case 3 -> "Chunk: " + (p.getBlockX() >> 4) + " " + (p.getBlockZ() >> 4);
            case 4 -> "Nether: " + p.getBlockX() / 8 + " " + p.getBlockZ() / 8;
            case 5 -> "Yorug'lik: " + mc.level.getMaxLocalRawBrightness(p.blockPosition());
            case 6 -> "Kun: " + mc.level.getDayTime() / 24000;
            case 7 -> String.format("O'yinda: %02d:%02d", mc.level.getDayTime() % 24000 / 1000, mc.level.getDayTime() % 1000 * 60 / 1000);
            case 8 -> mc.level.isRaining() ? "Yomg'ir" : "Ochiq havo";
            case 9 -> String.format("Jon: %.1f", p.getHealth());
            case 10 -> "Ochlik: " + p.getFoodData().getFoodLevel();
            case 11 -> String.format("To'yinish: %.1f", p.getFoodData().getSaturationLevel());
            case 12 -> "XP daraja: " + p.experienceLevel;
            case 13 -> "Bron: " + p.getArmorValue();
            case 14 -> "Havo: " + p.getAirSupply() / 20;
            case 15 -> "Qo'lda: " + p.getMainHandItem().getHoverName().getString();
            case 16 -> "Soni: " + p.getMainHandItem().getCount();
            case 17 -> "Asbob: " + (p.getMainHandItem().getMaxDamage() - p.getMainHandItem().getDamageValue());
            case 18 -> "Chap: " + p.getOffhandItem().getHoverName().getString();
            case 19 -> String.format("Yaw: %.0f", p.getYRot() % 360);
            case 20 -> String.format("Pitch: %.0f", p.getXRot());
            case 21 -> String.format("Vertikal: %.1f", (p.getY() - p.yOld) * 20);
            case 22 -> String.format("Yiqilish: %.0f", (double) p.fallDistance);
            case 23 -> "Sana: " + java.time.LocalDate.now();
            case 24 -> "Sessiya: " + (System.currentTimeMillis() - started) / 60000 + " daqiqa";
            case 25 -> "Onlayn: " + (mc.getConnection() == null ? 1 : mc.getConnection().getOnlinePlayers().size());
            case 26 -> "Pearl: " + count(Items.ENDER_PEARL);
            case 27 -> "XP shisha: " + count(Items.EXPERIENCE_BOTTLE);
            case 28 -> "To'r: " + count(Items.COBWEB);
            case 29 -> "Obsidian: " + count(Items.OBSIDIAN);
            case 30 -> "Kristall: " + count(Items.END_CRYSTAL);
            case 31 -> "Go'sht: " + count(Items.COOKED_BEEF);
            default -> "";
        };
    }

    private void info(GuiGraphics g, Minecraft mc, int color) {
        var p = mc.player;
        var lines = new java.util.ArrayList<String>();
        if (on("ping") && mc.getConnection() != null) {
            var pi = mc.getConnection().getPlayerInfo(p.getUUID());
            if (pi != null) lines.add("Ping: " + pi.getLatency() + " ms");
        }
        if (on("bps")) lines.add(String.format("Tezlik: %.1f blok/s", Math.hypot(p.getX() - p.xOld, p.getZ() - p.zOld) * 20));
        if (on("clock")) lines.add("Soat: " + java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm")));
        if (on("dir")) lines.add("Yo'nalish: " + p.getDirection().getName().toUpperCase());
        if (on("ram")) {
            var r = Runtime.getRuntime();
            lines.add("RAM: " + (r.totalMemory() - r.freeMemory()) / 1048576 + " / " + r.maxMemory() / 1048576 + " MB");
        }
        if (on("totem")) lines.add("Totem: " + count(Items.TOTEM_OF_UNDYING));
        if (on("arrows")) lines.add("O'q: " + count(Items.ARROW));
        if (on("gapple")) lines.add("Oltin olma: " + count(Items.GOLDEN_APPLE));
        for (int i = 0; i < INFO_NAMES.length; i++)
            if (on("fxinfo" + i)) lines.add(infoLine(mc, i));
        if (lines.isEmpty()) return;
        int x = g.guiWidth() - 125, y = 5, h = 6 + lines.size() * 11;
        move(g, "panel", x, y, 120, h);
        round(g, x, y, 120, h, BG);
        for (int i = 0; i < lines.size(); i++) g.drawString(mc.font, lines.get(i), x + 6, y + 4 + i * 11, i == 0 ? color : WHITE);
        g.pose().popMatrix();
    }

    private int count(Item item) {
        var inv = Minecraft.getInstance().player.getInventory();
        int n = 0;
        for (int i = 0; i < inv.getContainerSize(); i++)
            if (inv.getItem(i).is(item)) n += inv.getItem(i).getCount();
        return n;
    }

    private LivingEntity victim;
    private RemotePlayer corpse;
    private long hitAt, corpseAt;
    private boolean dead;

    private void kills(Minecraft mc) {
        long now = System.currentTimeMillis();
        if (corpse != null && (now - corpseAt > 5000 || corpse.level() != mc.level)) {
            if (corpse.level() == mc.level) mc.level.removeEntity(corpse.getId(), Entity.RemovalReason.DISCARDED);
            corpse = null;
        }
        if (victim == null) return;
        if (victim.level() != mc.level || (!dead && now - hitAt > 3000)) {
            victim = null;
            dead = false;
            return;
        }
        if (!dead && victim.getHealth() <= 0) {
            dead = true;
            if (on("kill")) {
                mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.PLAYER_DEATH, 0.8f));
                for (int i = 0; i < 30; i++)
                    mc.level.addParticle(ParticleTypes.SOUL, victim.getX(), victim.getY() + Math.random(), victim.getZ(),
                            (Math.random() - 0.5) * 0.15, 0.08, (Math.random() - 0.5) * 0.15);
            }
        }
        if (dead && victim.isRemoved()) {
            if (on("kill") && corpse == null && victim instanceof AbstractClientPlayer pl) {
                corpse = new RemotePlayer(mc.level, pl.getGameProfile());
                corpse.setId(-777777);
                corpse.setPos(pl.getX(), pl.getY(), pl.getZ());
                corpse.setYRot(pl.getYRot());
                corpse.yBodyRot = corpse.yBodyRotO = pl.yBodyRot;
                corpse.setHealth(0);
                mc.level.addEntity(corpse);
                corpseAt = now;
            }
            victim = null;
            dead = false;
        }
    }

    private void dust(Minecraft mc, double x, double y, double z) {
        mc.level.addParticle(new DustParticleOptions(color() & 0xFFFFFF, 0.5f), x, y, z, 0, 0, 0);
    }

    private void cosmetics(Minecraft mc) {
        var p = mc.player;
        if (p.isInvisible() || p.tickCount % 3 != 0) return;
        double x = p.getX(), y = p.getY(), z = p.getZ(), top = y + p.getBbHeight();
        if (on("hearts") && p.tickCount % 12 == 0) mc.level.addParticle(ParticleTypes.HEART, x, top + 0.3, z, 0, 0, 0);
        if (mc.options.getCameraType().isFirstPerson()) return;
        for (int i = 0; i < 20; i++) {
            double a = Math.PI * 2 * i / 20, c = Math.cos(a), n = Math.sin(a);
            if (on("hat")) for (int r = 1; r <= 3; r++) dust(mc, x + c * r * 0.18, top + 0.3 - r * 0.08, z + n * r * 0.18);
            if (on("halo")) dust(mc, x + c * 0.35, top + 0.45, z + n * 0.35);
        }
        if (on("aura")) for (int i = 0; i < 3; i++) {
            double a = p.tickCount * 0.25 + i * Math.PI * 2 / 3;
            dust(mc, x + Math.cos(a) * 0.8, y + 0.4 + i * 0.5, z + Math.sin(a) * 0.8);
        }
        if (on("wings")) {
            double yaw = Math.toRadians(p.yBodyRot), bx = Math.sin(yaw) * 0.3, bz = -Math.cos(yaw) * 0.3;
            for (int side = -1; side <= 1; side += 2)
                for (int i = 1; i <= 7; i++) {
                    double wx = x + bx + Math.cos(yaw) * side * i * 0.13, wz = z + bz + Math.sin(yaw) * side * i * 0.13;
                    dust(mc, wx, y + 1.2 + Math.sin(i * 0.45) * 0.45, wz);
                    dust(mc, wx, y + 1.1 - i * 0.07, wz);
                }
        }
    }

    private void logo(GuiGraphics g, int x, int y, int n) {
        round(g, x, y, n, n, 0xFF141020);
        for (int i = 0; i < n * 7 / 10; i++) {
            int yy = y + n * 15 / 100 + i, off = i * n / 2 / n, leg = Math.max(2, n / 7);
            int mid = x + n / 2, spread = i * (n * 36 / 100) / (n * 7 / 10);
            g.fill(mid - spread - leg / 2, yy, mid - spread + (leg + 1) / 2, yy + 1, color());
            g.fill(mid + spread - leg / 2, yy, mid + spread + (leg + 1) / 2, yy + 1, color());
        }
        ball(g, x + n / 2, y + n * 70 / 100, Math.max(1, n / 10), 0xFFD6B4FF);
    }

    private static int shade(int c, float f) {
        int r = Math.min(255, (int) ((c >> 16 & 255) * f)), gr = Math.min(255, (int) ((c >> 8 & 255) * f)), b = Math.min(255, (int) ((c & 255) * f));
        return 0xFF000000 | r << 16 | gr << 8 | b;
    }

    private static void planet(GuiGraphics g, int x, int y, int r, int c, boolean bands) {
        ball(g, x, y, r + 2, 0x25000000 | (c & 0xFFFFFF));
        for (int i = 0; i < 8; i++)
            ball(g, x - r * i / 20, y - r * i / 20, r - r * i / 10, shade(c, 0.35f + i * 0.13f));
        if (bands) for (int dy = -r / 2; dy <= r / 2; dy += 4) {
            int dx = (int) Math.sqrt(r * r - dy * dy) - 1;
            g.fill(x - dx, y + dy, x + dx, y + dy + 1, 0x40603018);
        }
    }

    private static void ball(GuiGraphics g, int cx, int cy, int r, int c) {
        for (int dy = -r; dy <= r; dy++) {
            int dx = (int) Math.sqrt(r * r - dy * dy);
            g.fill(cx - dx, cy + dy, cx + dx + 1, cy + dy + 1, c);
        }
    }

    private class SpaceMenu extends Screen {
        SpaceMenu() {
            super(Component.literal("AVE Visuals"));
        }

        @Override
        protected void init() {
            add(0, "Singleplayer", () -> minecraft.setScreen(new SelectWorldScreen(this)));
            add(1, "Multiplayer", () -> minecraft.setScreen(new JoinMultiplayerScreen(this)));
            add(2, "Sozlamalar", () -> minecraft.setScreen(new OptionsScreen(this, minecraft.options)));
            add(3, "AVE menyu", () -> minecraft.setScreen(new Menu()));
            add(4, "Chiqish", () -> minecraft.stop());
        }

        private void add(int row, String text, Runnable action) {
            addRenderableWidget(Button.builder(Component.literal(text), b -> action.run())
                    .bounds(width / 2 - 90, height / 2 - 34 + row * 24, 180, 20).build());
        }

        @Override
        public void render(GuiGraphics g, int mx, int my, float delta) {
            super.render(g, mx, my, delta);
            int x = width / 2 - 77, y = height / 2 - 24;
            planet(g, x, y, 7, 0xFF2F7BE0, false);
            g.fill(x - 4, y - 3, x, y + 1, 0xFF3FAE55);
            g.fill(x + 1, y + 1, x + 4, y + 4, 0xFF3FAE55);
            ball(g, x, y + 24, 7, 0x60FF8A30);
            g.fill(x - 10, y + 23, x + 11, y + 25, 0xFFFFB050);
            ball(g, x, y + 24, 5, 0xFF000000);
            icon(g, Items.COMPARATOR, x - 6, y + 42);
            icon(g, Items.NETHER_STAR, x - 6, y + 66);
            icon(g, Items.OAK_DOOR, x - 6, y + 90);
        }

        @Override
        public void renderBackground(GuiGraphics g, int mx, int my, float delta) {
            g.fill(0, 0, width, height, 0xFF07060F);
            float px = (mx - width / 2f) / width, py = (my - height / 2f) / height;
            for (int i = 0; i < 180; i++) {
                int depth = 4 + i % 3 * 6;
                int sx = Math.floorMod(i * 7919 - (int) (px * depth), width);
                int sy = Math.floorMod(i * 104729 / 7 - (int) (py * depth), height);
                g.fill(sx, sy, sx + 1, sy + 1, i % 3 == 2 ? 0xFFFFFFFF : 0xFF8885A8);
            }
            for (int i = 12; i > 0; i--) {
                ball(g, width / 4 - (int) (px * 8), height / 3 - (int) (py * 8), i * 11, 0x05603090);
                ball(g, width * 3 / 4 - (int) (px * 8), height * 2 / 3 - (int) (py * 8), i * 13, 0x05204080);
            }
            int[][] planets = {{8, 18, 22, 0xFFFFC53D, 14}, {20, 70, 6, 0xFFB0A89A, 30}, {29, 30, 10, 0xFFE8B36A, 22},
                    {14, 88, 12, 0xFF3D8BFF, 40}, {74, 14, 8, 0xFFD9552F, 26}, {85, 66, 24, 0xFFC9986B, 18},
                    {70, 84, 14, 0xFFE3D29A, 34}, {93, 30, 11, 0xFF7FDBE0, 46}, {62, 6, 9, 0xFF4B62E0, 12}};
            for (int[] p : planets) {
                int x = width * p[0] / 100 - (int) (px * p[4]), y = height * p[1] / 100 - (int) (py * p[4]);
                planet(g, x, y, p[2], p[3], p[3] == 0xFFC9986B || p[3] == 0xFFE3D29A);
                if (p[3] == 0xFFE3D29A) g.fill(x - p[2] - 9, y - 1, x + p[2] + 10, y + 1, 0xC0F5E9C0);
            }
            logo(g, width / 2 - 16, height / 2 - 92, 32);
            g.drawCenteredString(font, "AVE VISUALS", width / 2, height / 2 - 52, color());
        }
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
        boolean jumped = wasGround && !p.onGround() && p.getDeltaMovement().y > 0;
        for (int i = 0; i < PARTS.length; i++) {
            if (on("fxtrail" + i) && moving && p.tickCount % 2 == 0)
                mc.level.addParticle(PARTS[i], p.getX(), p.getY() + 0.2, p.getZ(), 0, 0, 0);
            if (on("fxaura" + i) && p.tickCount % 4 == 0 && !mc.options.getCameraType().isFirstPerson()) {
                double a = p.tickCount * 0.2 + i;
                mc.level.addParticle(PARTS[i], p.getX() + Math.cos(a), p.getY() + 1, p.getZ() + Math.sin(a), 0, 0, 0);
            }
            if (on("fxjump" + i) && jumped) for (int j = 0; j < 16; j++) {
                double a = Math.PI * 2 * j / 16;
                mc.level.addParticle(PARTS[i], p.getX() + Math.cos(a), p.yOld + 0.1, p.getZ() + Math.sin(a), 0, 0, 0);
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
            case "Kill Effect" -> Items.SKELETON_SKULL;
            case "Ping" -> Items.REPEATER;
            case "Tezlik" -> Items.FEATHER;
            case "Soat" -> Items.CLOCK;
            case "Yo'nalish" -> Items.COMPASS;
            case "RAM" -> Items.REDSTONE;
            case "Totem" -> Items.TOTEM_OF_UNDYING;
            case "O'q soni" -> Items.ARROW;
            case "Oltin olma" -> Items.GOLDEN_APPLE;
            default -> Items.PINK_DYE;
        };
    }

    private static void round(GuiGraphics g, int x, int y, int w, int h, int c) {
        int r = Math.min(6, Math.min(w, h) / 2);
        for (int i = 0; i < r; i++) {
            double d = r - i - 0.5;
            int in = r - (int) Math.round(Math.sqrt(r * r - d * d));
            g.fill(x + in, y + i, x + w - in, y + i + 1, c);
            g.fill(x + in, y + h - 1 - i, x + w - in, y + h - i, c);
        }
        g.fill(x, y + r, x + w, y + h - r, c);
    }

    private record Card(String name, String state, boolean active, Runnable click) {}

    private class Menu extends Screen {
        private final String[] tabs = {"HUD", "Cosmetics", "Camera", "Hit effektlar", "Ranglar", "FPS", "Info", "Trail+", "Aura+", "Jump+", "Hit+", "Info+"};
        private int tab, page;
        private boolean crossPage;

        Menu() {
            super(Component.literal("AVE Visuals"));
        }

        private Card toggle(String key, String name, String info) {
            return new Card(name, info, on(key), () -> {
                cfg.setProperty(key, String.valueOf(!on(key)));
                save();
            });
        }

        private Card option(String name, boolean active, Runnable click) {
            return new Card(name, active ? "ON" : "OFF", active, () -> {
                click.run();
                minecraft.options.save();
            });
        }

        private Card[] pack(String key, String[] names, String note) {
            Card[] out = new Card[names.length];
            for (int i = 0; i < names.length; i++) out[i] = toggle(key + i, names[i], note);
            return out;
        }

        private Card[] cards() {
            Card[] list = all();
            page = Math.floorMod(page, pages());
            return java.util.Arrays.copyOfRange(list, page * 8, Math.min(list.length, page * 8 + 8));
        }

        private int pages() {
            return (all().length + 7) / 8;
        }

        private Card[] all() {
            if (crossPage) return new Card[]{size("Uzunlik", "len", 4, 10), size("Oraliq", "gap", 3, 8),
                    size("Qalinlik", "th", 1, 3), new Card("Orqaga", "Qaytish", true, () -> crossPage = false)};
            return switch (tab) {
                case 0 -> new Card[]{toggle("info", "FPS", "Kadrlar soni"), toggle("keys", "Keystrokes", "Tugmalar va CPS"),
                        toggle("keysRight", "O'ng tomonda", "Keystrokes joyi"), toggle("target", "Target HUD", "Raqib HP'si"),
                        toggle("coords", "Koordinata", "XYZ joylashuv"), toggle("armor", "Armor HUD", "Zirh holati"),
                        toggle("potion", "Potion HUD", "Effekt vaqti"), toggle("combo", "Combo", "Ketma-ket zarba")};
                case 1 -> new Card[]{toggle("trail", "Trail", "Ortingda iz"), toggle("jump", "Jump Circle", "Sakraganda halqa"),
                        toggle("hat", "China Hat", "F5 da ko'rinadi"), toggle("halo", "Halo", "Bosh ustida halqa"),
                        toggle("wings", "Wings", "Qanotlar (F5)"), toggle("aura", "Aura", "Aylanma nur"),
                        toggle("hearts", "Hearts", "Yurakchalar")};
                case 2 -> {
                    var o = minecraft.options;
                    yield new Card[]{toggle("zoom", "Zoom", "C ni bosib tur"),
                            option("Sinematik", o.smoothCamera, () -> o.smoothCamera = !o.smoothCamera),
                            option("No Bobbing", !o.bobView().get(), () -> o.bobView().set(!o.bobView().get())),
                            option("FOV effekt", o.fovEffectScale().get() > 0, () -> o.fovEffectScale().set(o.fovEffectScale().get() > 0 ? 0.0 : 1.0)),
                            option("Zarba qiyshayishi", o.damageTiltStrength().get() > 0, () -> o.damageTiltStrength().set(o.damageTiltStrength().get() > 0 ? 0.0 : 1.0))};
                }
                case 3 -> new Card[]{toggle("hitsound", "Hit Sound", "Zarba ovozi"),
                        new Card("Ovoz turi", SOUNDS[sound()], true, () -> {
                            cycle("sound", sound(), SOUNDS.length);
                            playHit();
                        }),
                        toggle("particles", "Hit Particles", "Zarbada uchqun"), toggle("kill", "Kill Effect", "Raqib yiqiladi"), toggle("cross", "Crosshair", "O'ng tugma: sozlash")};
                case 5 -> {
                    var o = minecraft.options;
                    yield new Card[]{
                            option("Soyalar o'chiq", !o.entityShadows().get(), () -> o.entityShadows().set(!o.entityShadows().get())),
                            option("Bulutlar o'chiq", o.cloudStatus().get() == CloudStatus.OFF, () -> o.cloudStatus().set(o.cloudStatus().get() == CloudStatus.OFF ? CloudStatus.FANCY : CloudStatus.OFF)),
                            option("VSync o'chiq", !o.enableVsync().get(), () -> o.enableVsync().set(!o.enableVsync().get())),
                            option("Biome blend 0", o.biomeBlendRadius().get() == 0, () -> o.biomeBlendRadius().set(o.biomeBlendRadius().get() == 0 ? 2 : 0)),
                            option("Masofa 8", o.renderDistance().get() == 8, () -> o.renderDistance().set(o.renderDistance().get() == 8 ? 12 : 8)),
                            option("Simulyatsiya 5", o.simulationDistance().get() == 5, () -> o.simulationDistance().set(o.simulationDistance().get() == 5 ? 12 : 5)),
                            option("Uzoq mob o'chiq", o.entityDistanceScaling().get() < 0.8, () -> o.entityDistanceScaling().set(o.entityDistanceScaling().get() < 0.8 ? 1.0 : 0.5)),
                            option("FPS cheksiz", o.framerateLimit().get() == 260, () -> o.framerateLimit().set(o.framerateLimit().get() == 260 ? 120 : 260))};
                }
                case 6 -> {
                    yield new Card[]{toggle("ping", "Ping", "Server kechikishi"), toggle("bps", "Tezlik", "Blok/soniya"),
                            toggle("clock", "Soat", "Haqiqiy vaqt"), toggle("dir", "Yo'nalish", "Qayoqqa qarab"),
                            toggle("ram", "RAM", "Xotira sarfi"), toggle("totem", "Totem", "Nechta qoldi"),
                            toggle("arrows", "O'q soni", "Inventarda"), toggle("gapple", "Oltin olma", "Inventarda")};
                }
                case 7 -> pack("fxtrail", PART_NAMES, "Ortingda iz");
                case 8 -> pack("fxaura", PART_NAMES, "Atrofingda (F5)");
                case 9 -> pack("fxjump", PART_NAMES, "Sakraganda");
                case 10 -> pack("fxhit", PART_NAMES, "Zarbada");
                case 11 -> pack("fxinfo", INFO_NAMES, "Info panelda");
                default -> new Card[]{new Card("Asosiy rang", COLOR_NAMES[colorIndex()], true,
                        () -> cycle("color", colorIndex(), COLORS.length)), toggle("space", "Koinot menyu", "Bosh menyu")};
            };
        }

        @Override
        public void render(GuiGraphics g, int mx, int my, float delta) {
            int x = width / 2 - 200, y = height / 2 - 120, color = color();
            round(g, x - 1, y - 1, 402, 242, 0xFF3C2D5F);
            round(g, x, y, 400, 240, 0xFF12101B);
            round(g, x, y, 84, 240, 0xFF18152A);
            logo(g, x + 6, y + 6, 20);
            g.drawString(font, "AVE", x + 28, y + 8, WHITE);
            g.drawString(font, "VISUALS", x + 28, y + 17, color);
            for (int i = 0; i < tabs.length; i++) {
                int ty = y + 34 + i * 17;
                if (i == tab) {
                    round(g, x + 4, ty, 76, 16, 0xFF3A2464);
                    g.fill(x + 4, ty + 3, x + 6, ty + 13, color);
                }
                g.drawString(font, tabs[i], x + 10, ty + 4, i == tab ? WHITE : 0xFF9691AA);
            }
            g.drawString(font, tabs[tab], x + 92, y + 12, WHITE);
            Card[] list = cards();
            g.drawString(font, "<   " + (page + 1) + " / " + pages() + "   >", x + 310, y + 12, color);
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
                int ty = y + 34 + i * 17;
                if (mx >= x + 4 && mx < x + 80 && my >= ty && my < ty + 16) {
                    tab = i;
                    page = 0;
                    crossPage = false;
                    return true;
                }
            }
            if (my >= y + 6 && my < y + 26 && mx >= x + 300) {
                page += mx < x + 345 ? -1 : 1;
                return true;
            }
            Card[] list = cards();
            for (int i = 0; i < list.length; i++) {
                int cx = x + 92 + i % 2 * 154, cy = y + 30 + i / 2 * 52;
                if (mx >= cx && mx < cx + 150 && my >= cy && my < cy + 48) {
                    if (event.button() == 1 && list[i].name().equals("Crosshair")) crossPage = true;
                    else list[i].click().run();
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
