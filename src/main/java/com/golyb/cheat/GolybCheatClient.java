package com.golyb.cheat;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.realms.gui.screen.RealmsMainScreen;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import org.lwjgl.glfw.GLFW;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

public class GolybCheatClient implements ClientModInitializer {
    private static final String MOD_TITLE = "GolybCheat";
    private static final String MOD_VERSION = "1.0";
    private static final String MC_LABEL = "1.21.11";
    private static final String[] CATEGORIES = {
        "Misc", "Movement", "Render", "Player", "Combat", "World"
    };
    private static final String[] XRAY_MODES = {
        "Вугілля + Редстоун",
        "Тільки Вугілля",
        "Тільки Редстоун",
        "Тільки Повітря (рофл)"
    };
    private static final String[] XRAY_BADGES = { "C+R", "COAL", "RED", "AIR" };
    private static final int[] XRAY_BADGE_COLORS = { 0xFF55FFC8, 0xFFD2E2F5, 0xFFFF4D6D, 0xFFB8A2E8 };

    private static final int SCAN_RADIUS_XZ = 18;
    private static final int SCAN_RADIUS_Y = 12;
    private static final int MAX_STORED_ORES = 80;
    private static final int MAX_DRAWN_BOXES = 28;
    private static final DateTimeFormatter CLOCK_FMT = DateTimeFormatter.ofPattern("HH:mm:ss");

    private static final List<ModEntry> MODS = new ArrayList<>();
    private static final boolean[] COLLAPSED = new boolean[CATEGORIES.length];
    private static final float[] COL_EXPAND = new float[CATEGORIES.length];
    private static final List<OrePoint> SCANNED_ORES = new ArrayList<>();
    private static final Random RANDOM = new Random();

    private static KeyBinding openGuiKey;
    private static boolean customTitleEnabled = true;
    private static int tickCounter = 0;
    private static int scanCooldown = 0;
    private static int xrayMode = 0; // 0 = C+R, 1 = Coal, 2 = Redstone, 3 = Air joke
    private static int coalCount = 0;
    private static int redstoneCount = 0;

    private static long lastHudFrameNs = System.nanoTime();
    private static String toastText = "";
    private static int toastColor = 0xFF55FFC8;
    private static float toastTimer = 0f;
    private static float toastMaxTime = 2.2f;

    @Override
    public void onInitializeClient() {
        for (int i = 0; i < COL_EXPAND.length; i++) {
            COL_EXPAND[i] = 1f;
        }
        initModules();

        openGuiKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key.golyb_cheat.menu",
            InputUtil.Type.KEYSYM,
            GLFW.GLFW_KEY_RIGHT_SHIFT,
            KeyBinding.Category.MISC
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client == null) {
                return;
            }

            if (customTitleEnabled && client.currentScreen != null
                    && client.currentScreen.getClass() == TitleScreen.class) {
                client.setScreen(new GolybTitleScreen());
                return;
            }

            while (openGuiKey.wasPressed()) {
                if (client.currentScreen == null && client.player != null) {
                    client.setScreen(new GolybClickGuiScreen(null));
                }
            }

            if (client.player == null || client.world == null) {
                SCANNED_ORES.clear();
                coalCount = 0;
                redstoneCount = 0;
                return;
            }

            if (isEnabled("Xray") || isEnabled("OreRadar")) {
                scanCooldown--;
                if (scanCooldown <= 0) {
                    scanOres(client);
                    scanCooldown = 10;
                }
            } else if (!SCANNED_ORES.isEmpty() || coalCount != 0 || redstoneCount != 0) {
                SCANNED_ORES.clear();
                coalCount = 0;
                redstoneCount = 0;
            }

            if (client.currentScreen != null) {
                return;
            }

            tickCounter++;
            runTrollEffects(client);
        });

        HudRenderCallback.EVENT.register((context, tickCounterArg) -> {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client == null || client.player == null || client.textRenderer == null) {
                return;
            }

            long nowNs = System.nanoTime();
            float dt = clamp((float) ((nowNs - lastHudFrameNs) / 1_000_000_000.0), 0.001f, 0.05f);
            lastHudFrameNs = nowNs;
            float timeSec = (float) ((nowNs / 1_000_000_000.0) % 10000.0);

            if (toastTimer > 0f) {
                toastTimer = Math.max(0f, toastTimer - dt);
            }

            for (ModEntry mod : MODS) {
                float target = mod.enabled ? 1f : 0f;
                mod.anim += (target - mod.anim) * Math.min(1f, dt * 11f);
                if (Math.abs(target - mod.anim) < 0.004f) {
                    mod.anim = target;
                }
            }

            if (client.currentScreen instanceof GolybTitleScreen
                    || client.currentScreen instanceof GolybClickGuiScreen) {
                return;
            }

            int sw = context.getScaledWindowWidth();
            int sh = context.getScaledWindowHeight();
            TextRenderer tr = client.textRenderer;

            // Декоративна неонова рамка по кутках екрана при TrailGlow
            if (isEnabled("TrailGlow")) {
                drawCornerGlow(context, sw, sh, timeSec);
            }

            // 3D -> 2D підсвітка руди крізь стіни (тільки вугілля/редстоун)
            if (isEnabled("Xray") && xrayMode != 3 && client.world != null) {
                renderOreEsp(context, client, tr, sw, sh, timeSec);
            }

            // Анімований радар руди
            if ((isEnabled("Xray") || isEnabled("OreRadar")) && client.world != null) {
                renderOreRadar(context, client, tr, sw, sh, timeSec);
            }

            // Анімована верхня ліва плашка (Watermark)
            renderWatermark(context, client, tr, timeSec);

            // Анімований список активних модулів справа (ArrayList)
            renderArrayList(context, tr, sw, timeSec);

            // Анімоване спливаюче сповіщення (Toast)
            if (toastTimer > 0f && !toastText.isEmpty()) {
                renderToast(context, tr, sw, sh, timeSec);
            }
        });
    }

    private static void initModules() {
        MODS.clear();

        // Misc
        addMod("Misc", "PigeonSound", "Видає локальний жарт про голуба в нижньому рядку");
        addMod("Misc", "FakePrefix", "Показує стильну підказку команд меню");
        addMod("Misc", "MemePing", "Додає живий індикатор пінгу та FPS у шапці");
        addMod("Misc", "AutoJoke", "Локально підкидає смішні повідомлення лише тобі");

        // Movement
        addMod("Movement", "Fly", "Жартівливо підстрибує й киває головою як голуб");
        addMod("Movement", "FakeSpeed", "Лише робить вигляд, що ти швидкий голуб");
        addMod("Movement", "SafePigeon", "Нагадує обережно ходити по краю блоків");
        addMod("Movement", "WingJump", "Імітує змахи крил під час стрибків");

        // Render
        addMod("Render", "Xray", "Підсвічує крізь стіни вугілля/редстоун + вмикає радар");
        addMod("Render", "XrayMode", "Клік — перемкнути: C+R / Coal / Red / Air");
        addMod("Render", "OreRadar", "Показує окремий анімований радар руди в кутку");
        addMod("Render", "TrailGlow", "Додає неонову райдужну рамку по кутах екрана");
        addMod("Render", "Fullbright", "Декоративний статус для яскравого настрою");

        // Player
        addMod("Player", "AutoTotem", "Випадково перемикає слот хотбара у пошуках тотема");
        addMod("Player", "AutoBread", "Нагадує не забувати про перекус батоном");
        addMod("Player", "AntiSleep", "Локально нагадує, що вже час відпочити");
        addMod("Player", "SkinFlex", "Чисто косметичний статус для скріншота");

        // Combat
        addMod("Combat", "KillAura", "Крутить камеру, махає рукою і чесно вибачається");
        addMod("Combat", "NoCrit", "Урочисто промахується по повітрю");
        addMod("Combat", "PigeonGuard", "Морально підтримує тебе в бою");
        addMod("Combat", "BowPrank", "Жартівливий пункт без впливу на сервер");

        // World
        addMod("World", "CloudWatch", "Стежить за хмарами замість тебе");
        addMod("World", "FakeBuild", "Демонструє статус у списку модулів");
        addMod("World", "SunCheck", "Локально перевіряє висоту й час надворі");
        addMod("World", "ZoomLabel", "Стильна позначка в панелі клієнта");
    }

    private static void addMod(String category, String name, String description) {
        MODS.add(new ModEntry(category, name, description));
    }

    private static boolean isEnabled(String name) {
        for (ModEntry mod : MODS) {
            if (mod.name.equals(name)) {
                return mod.enabled;
            }
        }
        return false;
    }

    private static void showToast(String text, int accentColor) {
        toastText = text;
        toastColor = accentColor;
        toastTimer = toastMaxTime;
    }

    private static void scanOres(MinecraftClient client) {
        if (client.player == null || client.world == null) {
            return;
        }
        if (xrayMode == 3) {
            SCANNED_ORES.clear();
            coalCount = 0;
            redstoneCount = 0;
            return;
        }

        double px = client.player.getX();
        double py = client.player.getY();
        double pz = client.player.getZ();
        int bx = (int) Math.floor(px);
        int by = (int) Math.floor(py);
        int bz = (int) Math.floor(pz);

        int minY = Math.max(-64, by - SCAN_RADIUS_Y);
        int maxY = Math.min(319, by + SCAN_RADIUS_Y);

        boolean wantCoal = (xrayMode == 0 || xrayMode == 1);
        boolean wantRedstone = (xrayMode == 0 || xrayMode == 2);

        List<OrePoint> found = new ArrayList<>();
        int cCount = 0;
        int rCount = 0;
        BlockPos.Mutable pos = new BlockPos.Mutable();

        for (int x = bx - SCAN_RADIUS_XZ; x <= bx + SCAN_RADIUS_XZ; x++) {
            for (int z = bz - SCAN_RADIUS_XZ; z <= bz + SCAN_RADIUS_XZ; z++) {
                for (int y = minY; y <= maxY; y++) {
                    pos.set(x, y, z);
                    Block block = client.world.getBlockState(pos).getBlock();

                    boolean isCoal = wantCoal && (block == Blocks.COAL_ORE || block == Blocks.DEEPSLATE_COAL_ORE);
                    boolean isRed = wantRedstone && (block == Blocks.REDSTONE_ORE || block == Blocks.DEEPSLATE_REDSTONE_ORE);

                    if (isCoal || isRed) {
                        double dx = (x + 0.5) - px;
                        double dy = (y + 0.5) - (py + 1.0);
                        double dz = (z + 0.5) - pz;
                        double dSq = dx * dx + dy * dy + dz * dz;
                        if (isCoal) {
                            cCount++;
                        } else {
                            rCount++;
                        }
                        found.add(new OrePoint(x, y, z, isRed, dSq));
                    }
                }
            }
        }

        found.sort(Comparator.comparingDouble(o -> o.distSq));
        SCANNED_ORES.clear();
        int limit = Math.min(MAX_STORED_ORES, found.size());
        for (int i = 0; i < limit; i++) {
            SCANNED_ORES.add(found.get(i));
        }
        coalCount = cCount;
        redstoneCount = rCount;
    }

    private static void renderOreEsp(DrawContext ctx, MinecraftClient client, TextRenderer tr,
                                     int sw, int sh, float timeSec) {
        if (SCANNED_ORES.isEmpty() || client.player == null) {
            return;
        }

        double ex = client.player.getX();
        double ey = client.player.getEyeY();
        double ez = client.player.getZ();

        double yawRad = Math.toRadians(client.player.getYaw());
        double pitchRad = Math.toRadians(client.player.getPitch());

        double sinY = Math.sin(yawRad);
        double cosY = Math.cos(yawRad);
        double sinP = Math.sin(pitchRad);
        double cosP = Math.cos(pitchRad);

        double fx = -sinY * cosP;
        double fy = -sinP;
        double fz = cosY * cosP;

        double rx = -cosY;
        double rz = -sinY;

        double ux = -sinY * sinP;
        double uy = cosP;
        double uz = cosY * sinP;

        double fovDeg = 70.0;
        if (client.options != null && client.options.getFov() != null && client.options.getFov().getValue() != null) {
            fovDeg = clamp(client.options.getFov().getValue(), 30f, 110f);
        }
        double focal = (sh * 0.5) / Math.tan(Math.toRadians(fovDeg) * 0.5);

        int drawn = 0;
        for (OrePoint ore : SCANNED_ORES) {
            if (drawn >= MAX_DRAWN_BOXES) {
                break;
            }

            double dx = (ore.x + 0.5) - ex;
            double dy = (ore.y + 0.5) - ey;
            double dz = (ore.z + 0.5) - ez;

            double forward = dx * fx + dy * fy + dz * fz;
            if (forward <= 0.35) {
                continue;
            }

            double right = dx * rx + dz * rz;
            double up = dx * ux + dy * uy + dz * uz;

            int sx = (int) Math.round(sw * 0.5 + (right / forward) * focal);
            int sy = (int) Math.round(sh * 0.5 - (up / forward) * focal);

            if (sx < -40 || sx > sw + 40 || sy < -40 || sy > sh + 40) {
                continue;
            }

            float pulse = 0.5f + 0.5f * (float) Math.sin(timeSec * 5.0 + ore.x * 0.4 + ore.z * 0.3);
            int half = Math.round(clamp((float) (0.55 * focal / forward), 5f, 28f));

            int baseRgb = ore.isRedstone ? 0xFF3358 : 0xD6E8FF;
            int fillColor = withAlpha(baseRgb, (int) (32 + pulse * 40));
            int borderColor = withAlpha(ore.isRedstone ? 0xFF5C7C : 0x7BE8FF, (int) (175 + pulse * 75));

            int x1 = sx - half;
            int y1 = sy - half;
            int size = half * 2;

            // Заповнення + кутові дужки
            ctx.fill(x1, y1, x1 + size, y1 + size, fillColor);
            drawCornerBrackets(ctx, x1, y1, size, size, Math.max(3, half / 2), borderColor);

            // Центральна крапка-іскра
            ctx.fill(sx - 1, sy - 1, sx + 1, sy + 1, 0xFFFFFFFF);

            // Компактний підпис типу й відстані
            if (drawn < 12) {
                int dist = (int) Math.round(Math.sqrt(ore.distSq));
                String tag = (ore.isRedstone ? "§cR" : "§bC") + " §f" + dist + "m";
                int tw = tr.getWidth(tag);
                ctx.fill(sx - tw / 2 - 2, y1 - 11, sx + tw / 2 + 2, y1 - 1, 0xAA0D0718);
                ctx.drawTextWithShadow(tr, tag, sx - tw / 2, y1 - 10, 0xFFFFFFFF);
            }

            drawn++;
        }
    }

    private static void renderOreRadar(DrawContext ctx, MinecraftClient client, TextRenderer tr,
                                       int sw, int sh, float timeSec) {
        if (client.player == null) {
            return;
        }

        int size = 86;
        int x = sw - size - 8;
        int y = sh - size - 8;
        int cx = x + size / 2;
        int cy = y + size / 2;

        // Темна скляна панель
        ctx.fill(x, y, x + size, y + size, 0xC8140928);
        drawAnimatedNeonBorder(ctx, x, y, size, size, timeSec * 0.45f, 220);

        // Внутрішня сітка
        ctx.fill(cx, y + 14, cx + 1, y + size - 13, 0x448E6FE3);
        ctx.fill(x + 3, cy, x + size - 3, cy + 1, 0x448E6FE3);
        drawRectBorder(ctx, cx - 16, cy - 16, 32, 32, 0x336D4CAD);
        drawRectBorder(ctx, cx - 30, cy - 30, 60, 60, 0x336D4CAD);

        // Анімований промінь сканера
        double sweepAngle = (timeSec * 2.2) % (Math.PI * 2.0);
        int maxR = 31;
        for (int trail = 0; trail < 5; trail++) {
            double ang = sweepAngle - trail * 0.14;
            int alpha = 150 - trail * 28;
            int color = withAlpha(xrayMode == 2 ? 0xFF4D6D : (xrayMode == 3 ? 0xB8A2E8 : 0x55FFC8), alpha);
            for (int r = 2; r < maxR; r += 3) {
                int rx = cx + (int) Math.round(Math.sin(ang) * r);
                int ry = cy - (int) Math.round(Math.cos(ang) * r);
                ctx.fill(rx, ry, rx + 2, ry + 2, color);
            }
        }

        // Поворот відносно погляду гравця
        double px = client.player.getX();
        double pz = client.player.getZ();
        double yawRad = Math.toRadians(client.player.getYaw());
        double fhx = -Math.sin(yawRad);
        double fhz = Math.cos(yawRad);
        double rvx = -Math.cos(yawRad);
        double rvz = -Math.sin(yawRad);
        double scale = 30.0 / SCAN_RADIUS_XZ;

        if (xrayMode != 3) {
            for (OrePoint ore : SCANNED_ORES) {
                double dx = (ore.x + 0.5) - px;
                double dz = (ore.z + 0.5) - pz;
                double fwd = dx * fhx + dz * fhz;
                double rgt = dx * rvx + dz * rvz;
                int dotX = clampInt(cx + (int) Math.round(rgt * scale), x + 4, x + size - 6);
                int dotY = clampInt(cy - (int) Math.round(fwd * scale), y + 16, y + size - 15);
                float pulse = 0.5f + 0.5f * (float) Math.sin(timeSec * 6.0 + ore.x);
                int dotCol = ore.isRedstone
                        ? withAlpha(0xFF3358, (int) (185 + pulse * 70))
                        : withAlpha(0xB8E6FF, (int) (175 + pulse * 80));
                ctx.fill(dotX, dotY, dotX + 2, dotY + 2, dotCol);
            }
        }

        // Стрілка гравця в центрі
        ctx.fill(cx - 1, cy - 2, cx + 2, cy + 1, 0xFF55FFC8);
        ctx.fill(cx, cy - 4, cx + 1, cy - 2, 0xFFFFFFFF);

        // Заголовок радара
        ctx.fill(x + 1, y + 1, x + size - 1, y + 12, 0xCC3C236E);
        String header = "RADAR • " + XRAY_BADGES[xrayMode];
        ctx.drawCenteredTextWithShadow(tr, header, cx, y + 3, XRAY_BADGE_COLORS[xrayMode]);

        // Нижній лічильник
        ctx.fill(x + 1, y + size - 12, x + size - 1, y + size - 1, 0xCC241145);
        String footer = xrayMode == 3
                ? "Повітря: 999+"
                : "C:" + coalCount + "  R:" + redstoneCount;
        ctx.drawCenteredTextWithShadow(tr, footer, cx, y + size - 10, 0xFFEFEAFF);
    }

    private static void renderWatermark(DrawContext ctx, MinecraftClient client, TextRenderer tr, float timeSec) {
        int ping = getPlayerPing(client);
        int fps = client.getCurrentFps();
        String main = MOD_TITLE.toUpperCase() + " " + MOD_VERSION;
        String meta = "  |  " + fps + " FPS  |  " + ping + "ms";
        if (isEnabled("Xray")) {
            meta += "  |  " + XRAY_BADGES[xrayMode];
        }
        int totalW = 20 + tr.getWidth(main) + tr.getWidth(meta) + 8;
        int x = 6;
        int y = 6;
        int h = 16;

        ctx.fill(x, y, x + totalW, y + h, 0xCC180B30);
        drawHorizontalNeonStrip(ctx, x, y, totalW, 2, timeSec * 0.6f);
        drawRectBorder(ctx, x, y + 2, totalW, h - 2, 0x669E7BFF);

        // Міні-голуб з анімованим крилом
        drawPixelPigeon(ctx, x + 4, y + 4, 1, (int) (timeSec * 5f) % 2);

        // Пульсуюча крапка
        float pulse = 0.5f + 0.5f * (float) Math.sin(timeSec * 4.5);
        ctx.fill(x + 14, y + 7, x + 16, y + 9, withAlpha(0x55FFC8, (int) (140 + pulse * 115)));

        int mainCol = hsbToArgb((timeSec * 0.14f) % 1f, 0.55f, 1f, 255);
        ctx.drawTextWithShadow(tr, main, x + 20, y + 5, mainCol);
        ctx.drawTextWithShadow(tr, meta, x + 20 + tr.getWidth(main), y + 5, 0xFFD9CCFF);
    }

    private static void renderArrayList(DrawContext ctx, TextRenderer tr, int sw, float timeSec) {
        List<ModEntry> visible = new ArrayList<>();
        for (ModEntry mod : MODS) {
            if (mod.anim > 0.02f && !mod.name.equals("XrayMode")) {
                visible.add(mod);
            }
        }
        visible.sort((a, b) -> Integer.compare(tr.getWidth(b.name), tr.getWidth(a.name)));

        int y = 6;
        for (int i = 0; i < visible.size(); i++) {
            ModEntry mod = visible.get(i);
            String label = mod.name;
            if (mod.name.equals("Xray")) {
                label = "Xray [" + XRAY_BADGES[xrayMode] + "]";
            }
            int tw = tr.getWidth(label);
            int boxW = tw + 10;
            float eased = easeOutCubic(mod.anim);
            int drawX = sw - 4 - Math.round(boxW * eased);
            int alpha = clampInt(Math.round(eased * 255f), 0, 255);
            if (alpha < 18) {
                continue;
            }

            int bg = withAlpha(0x160A2B, Math.round(alpha * 0.72f));
            int accent = hsbToArgb((timeSec * 0.22f + i * 0.06f) % 1f, 0.65f, 1f, alpha);
            int textCol = lerpColor(0xFFFFFFFF, accent, 0.45f);
            textCol = withAlpha(textCol & 0xFFFFFF, alpha);

            ctx.fill(drawX, y, drawX + boxW, y + 12, bg);
            ctx.fill(drawX + boxW - 2, y, drawX + boxW, y + 12, accent);
            ctx.drawTextWithShadow(tr, label, drawX + 4, y + 2, textCol);

            y += Math.round(12 * eased);
        }
    }

    private static void renderToast(DrawContext ctx, TextRenderer tr, int sw, int sh, float timeSec) {
        float progress;
        if (toastTimer > toastMaxTime - 0.22f) {
            progress = (toastMaxTime - toastTimer) / 0.22f;
        } else if (toastTimer < 0.35f) {
            progress = toastTimer / 0.35f;
        } else {
            progress = 1f;
        }
        float eased = easeOutCubic(clamp(progress, 0f, 1f));
        int alpha = clampInt(Math.round(eased * 255f), 0, 255);
        if (alpha < 18) {
            return;
        }

        int tw = tr.getWidth(toastText);
        int w = tw + 22;
        int h = 18;
        int x = (sw - w) / 2;
        int y = sh - 54 + Math.round((1f - eased) * 14f);

        ctx.fill(x, y, x + w, y + h, withAlpha(0x170A2E, Math.round(alpha * 0.88f)));
        drawRectBorder(ctx, x, y, w, h, withAlpha(toastColor & 0xFFFFFF, alpha));
        ctx.fill(x, y, x + 3, y + h, withAlpha(toastColor & 0xFFFFFF, alpha));
        ctx.drawTextWithShadow(tr, toastText, x + 10, y + 5, withAlpha(0xFFFFFF, alpha));

        // Смужка залишку часу
        int barW = Math.round((w - 4) * (toastTimer / toastMaxTime));
        if (barW > 0) {
            ctx.fill(x + 2, y + h - 2, x + 2 + barW, y + h - 1,
                    hsbToArgb((timeSec * 0.4f) % 1f, 0.7f, 1f, alpha));
        }
    }

    private static void drawCornerGlow(DrawContext ctx, int sw, int sh, float timeSec) {
        int len = 34;
        int c1 = hsbToArgb((timeSec * 0.25f) % 1f, 0.8f, 1f, 170);
        int c2 = hsbToArgb((timeSec * 0.25f + 0.35f) % 1f, 0.8f, 1f, 170);
        // Лівий верхній
        ctx.fill(2, 2, 2 + len, 4, c1);
        ctx.fill(2, 2, 4, 2 + len, c1);
        // Правий верхній
        ctx.fill(sw - 2 - len, 2, sw - 2, 4, c2);
        ctx.fill(sw - 4, 2, sw - 2, 2 + len, c2);
        // Лівий нижній
        ctx.fill(2, sh - 4, 2 + len, sh - 2, c2);
        ctx.fill(2, sh - 2 - len, 4, sh - 2, c2);
        // Правий нижній
        ctx.fill(sw - 2 - len, sh - 4, sw - 2, sh - 2, c1);
        ctx.fill(sw - 4, sh - 2 - len, sw - 2, sh - 2, c1);
    }

    private static void runTrollEffects(MinecraftClient client) {
        if (isEnabled("KillAura") && tickCounter % 15 == 0) {
            client.player.setYaw(client.player.getYaw() + 45f);
            client.player.swingHand(Hand.MAIN_HAND);
            client.player.sendMessage(Text.of("§c[Кіллаура] §fЯ не влучив, вибач!"), true);
        }

        if (isEnabled("Fly") && tickCounter % 30 == 0) {
            if (client.player.isOnGround()) {
                client.player.jump();
            }
            client.player.setPitch((float) (Math.sin(tickCounter * 0.2) * 20));
            client.player.sendMessage(Text.of("§b[Fly] §fМахаю крилами як голуб!"), true);
        }

        if (isEnabled("WingJump") && tickCounter % 22 == 0) {
            if (client.player.isOnGround()) {
                client.player.jump();
            }
            client.player.sendMessage(Text.of("§d[Крила] §fКурли-стриб!"), true);
        }

        if (isEnabled("AutoTotem") && tickCounter % 25 == 0) {
            int newSlot = RANDOM.nextInt(9);
            client.player.getInventory().setSelectedSlot(newSlot);
            client.player.sendMessage(Text.of("§e[АвтоТотем] §fШукаю тотем у слоті " + (newSlot + 1) + "..."), true);
        }

        if (isEnabled("Xray") && tickCounter % 45 == 0) {
            if (xrayMode == 3) {
                client.player.sendMessage(Text.of("§8[Ікс-Рей] §7Бачу багато повітря... руди сховались!"), true);
            } else {
                client.player.sendMessage(
                    Text.of("§b[Ікс-Рей: " + XRAY_BADGES[xrayMode] + "] §fВугілля: §e" + coalCount + " §f| Редстоун: §c" + redstoneCount),
                    true
                );
            }
        }

        if (isEnabled("PigeonSound") && tickCounter % 60 == 0) {
            client.player.sendMessage(Text.of("§f[Голуб] §7Курли-курли!"), true);
        }

        if (isEnabled("AutoJoke") && tickCounter % 100 == 0) {
            client.player.sendMessage(Text.of("§d[GolybCheat] §fУсе крутиться-вертиться, сервер цілий!"), true);
        }

        if (isEnabled("FakeSpeed") && tickCounter % 70 == 0) {
            client.player.sendMessage(Text.of("§a[Швидкість] §fТи майже обігнав черепаху!"), true);
        }

        if (isEnabled("AutoBread") && tickCounter % 120 == 0) {
            client.player.sendMessage(Text.of("§6[Хліб] §fЗнайди батон, голубе."), true);
        }

        if (isEnabled("SunCheck") && tickCounter % 140 == 0) {
            client.player.sendMessage(Text.of("§e[Сонце] §fВисота Y=" + (int) Math.floor(client.player.getY()) + " — політ нормальний."), true);
        }
    }

    private static int getPlayerPing(MinecraftClient client) {
        if (client.getNetworkHandler() != null && client.player != null) {
            PlayerListEntry entry = client.getNetworkHandler().getPlayerListEntry(client.player.getUuid());
            if (entry != null) {
                return entry.getLatency();
            }
        }
        return 0;
    }

    // ===== Утиліти графіки й анімацій =====

    private static float clamp(float val, float min, float max) {
        return Math.max(min, Math.min(max, val));
    }

    private static int clampInt(int val, int min, int max) {
        return Math.max(min, Math.min(max, val));
    }

    private static float easeOutCubic(float t) {
        float inv = 1f - clamp(t, 0f, 1f);
        return 1f - inv * inv * inv;
    }

    private static float easeOutBack(float t) {
        float c1 = 1.70158f;
        float c3 = c1 + 1f;
        float x = clamp(t, 0f, 1f) - 1f;
        return 1f + c3 * x * x * x + c1 * x * x;
    }

    private static int withAlpha(int rgb, int alpha) {
        return (clampInt(alpha, 0, 255) << 24) | (rgb & 0x00FFFFFF);
    }

    private static int lerpColor(int c1, int c2, float t) {
        float k = clamp(t, 0f, 1f);
        int a1 = (c1 >>> 24) & 0xFF, r1 = (c1 >>> 16) & 0xFF, g1 = (c1 >>> 8) & 0xFF, b1 = c1 & 0xFF;
        int a2 = (c2 >>> 24) & 0xFF, r2 = (c2 >>> 16) & 0xFF, g2 = (c2 >>> 8) & 0xFF, b2 = c2 & 0xFF;
        int a = Math.round(a1 + (a2 - a1) * k);
        int r = Math.round(r1 + (r2 - r1) * k);
        int g = Math.round(g1 + (g2 - g1) * k);
        int b = Math.round(b1 + (b2 - b1) * k);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private static int hsbToArgb(float hue, float sat, float bri, int alpha) {
        float h = (hue - (float) Math.floor(hue)) * 6f;
        float f = h - (float) Math.floor(h);
        float p = bri * (1f - sat);
        float q = bri * (1f - sat * f);
        float t = bri * (1f - sat * (1f - f));
        float r, g, b;
        switch ((int) h) {
            case 0 -> { r = bri; g = t; b = p; }
            case 1 -> { r = q; g = bri; b = p; }
            case 2 -> { r = p; g = bri; b = t; }
            case 3 -> { r = p; g = q; b = bri; }
            case 4 -> { r = t; g = p; b = bri; }
            default -> { r = bri; g = p; b = q; }
        }
        return (clampInt(alpha, 0, 255) << 24)
                | (clampInt(Math.round(r * 255f), 0, 255) << 16)
                | (clampInt(Math.round(g * 255f), 0, 255) << 8)
                | clampInt(Math.round(b * 255f), 0, 255);
    }

    private static void drawRectBorder(DrawContext ctx, int x, int y, int w, int h, int color) {
        if (w <= 1 || h <= 1) {
            return;
        }
        ctx.fill(x, y, x + w, y + 1, color);
        ctx.fill(x, y + h - 1, x + w, y + h, color);
        ctx.fill(x, y, x + 1, y + h, color);
        ctx.fill(x + w - 1, y, x + w, y + h, color);
    }

    private static void drawCornerBrackets(DrawContext ctx, int x, int y, int w, int h, int len, int color) {
        int l = Math.max(2, Math.min(len, Math.min(w, h) / 2));
        // Верхній лівий
        ctx.fill(x, y, x + l, y + 1, color);
        ctx.fill(x, y, x + 1, y + l, color);
        // Верхній правий
        ctx.fill(x + w - l, y, x + w, y + 1, color);
        ctx.fill(x + w - 1, y, x + w, y + l, color);
        // Нижній лівий
        ctx.fill(x, y + h - 1, x + l, y + h, color);
        ctx.fill(x, y + h - l, x + 1, y + h, color);
        // Нижній правий
        ctx.fill(x + w - l, y + h - 1, x + w, y + h, color);
        ctx.fill(x + w - 1, y + h - l, x + w, y + h, color);
    }

    private static void drawHorizontalNeonStrip(DrawContext ctx, int x, int y, int w, int h, float phase) {
        int step = 6;
        for (int i = 0; i < w; i += step) {
            int segW = Math.min(step, w - i);
            float hue = (phase + (float) i / Math.max(1, w) * 0.65f) % 1f;
            ctx.fill(x + i, y, x + i + segW, y + h, hsbToArgb(hue, 0.72f, 1f, 255));
        }
    }

    private static void drawAnimatedNeonBorder(DrawContext ctx, int x, int y, int w, int h, float phase, int alpha) {
        if (w <= 2 || h <= 2) {
            return;
        }
        int step = 10;
        for (int i = 0; i < w; i += step) {
            int seg = Math.min(step, w - i);
            int cTop = hsbToArgb((phase + i * 0.004f) % 1f, 0.7f, 1f, alpha);
            int cBot = hsbToArgb((phase + 0.5f - i * 0.004f) % 1f, 0.7f, 1f, alpha);
            ctx.fill(x + i, y, x + i + seg, y + 1, cTop);
            ctx.fill(x + i, y + h - 1, x + i + seg, y + h, cBot);
        }
        for (int j = 0; j < h; j += step) {
            int seg = Math.min(step, h - j);
            int cLeft = hsbToArgb((phase + 0.25f + j * 0.004f) % 1f, 0.7f, 1f, alpha);
            int cRight = hsbToArgb((phase + 0.75f - j * 0.004f) % 1f, 0.7f, 1f, alpha);
            ctx.fill(x, y + j, x + 1, y + j + seg, cLeft);
            ctx.fill(x + w - 1, y + j, x + w, y + j + seg, cRight);
        }
    }

    private static boolean inside(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }

    private static void drawRetroButton(DrawContext ctx, TextRenderer tr, int x, int y, int w, int h,
                                        String label, boolean hover, float hoverMix, float timeSec) {
        int slide = Math.round(hoverMix * 2f);
        int bg = lerpColor(0xAA4A2F7A, 0xDD7B4AD1, hoverMix);
        int border = lerpColor(0xFF9C7CE3, 0xFF55FFC8, hoverMix);

        ctx.fill(x - slide, y, x + w + slide, y + h, bg);
        drawRectBorder(ctx, x - slide, y, w + slide * 2, h, border);

        if (hoverMix > 0.05f) {
            int accent = hsbToArgb((timeSec * 0.5f) % 1f, 0.65f, 1f, Math.round(hoverMix * 255f));
            ctx.fill(x - slide, y + 1, x - slide + 3, y + h - 1, accent);
            ctx.fill(x + w + slide - 3, y + 1, x + w + slide, y + h - 1, accent);
            // Пробігаючий відблиск
            float sweep = (timeSec * 1.4f) % 1.6f;
            if (sweep < 1f) {
                int gx = x + Math.round(sweep * (w - 18));
                ctx.fill(gx, y + 1, Math.min(x + w - 1, gx + 16), y + h - 1,
                        withAlpha(0xFFFFFF, Math.round(hoverMix * 55f)));
            }
        }

        int textY = y + (h - 8) / 2;
        int textColor = hover ? 0xFFFFFFFF : 0xFFEFEAFF;
        ctx.drawCenteredTextWithShadow(tr, label, x + w / 2, textY, textColor);
    }

    private static void drawPixelPigeon(DrawContext ctx, int x, int y, int px, int frame) {
        String[] sprite = (frame == 0)
                ? new String[]{
                    "...##...",
                    "..####..",
                    "..#####.",
                    ".####...",
                    "######..",
                    ".#####..",
                    "..#.#..."
                }
                : new String[]{
                    "...##...",
                    "..####..",
                    "..#####.",
                    "#####...",
                    ".#####..",
                    ".####...",
                    "...#.#.."
                };

        for (int r = 0; r < sprite.length; r++) {
            for (int c = 0; c < sprite[r].length(); c++) {
                if (sprite[r].charAt(c) == '#') {
                    int col;
                    if (r == 2 && c == 6) {
                        col = 0xFFFFB703; // дзьоб
                    } else if (r == 1 && c == 4) {
                        col = 0xFF140826; // око
                    } else if (r == 6) {
                        col = 0xFFFF8FAB; // лапки
                    } else if ((r == 4 && c <= 2) || (r == 3 && c <= 1)) {
                        col = 0xFFAEC2F5; // крило
                    } else {
                        col = 0xFFF2F7FF; // пір'я
                    }
                    ctx.fill(x + c * px, y + r * px, x + (c + 1) * px, y + (r + 1) * px, col);
                }
            }
        }
    }

    private static void drawAnimatedWordmark(DrawContext ctx, int centerX, int topY, int pixelSize, float timeSec) {
        String word = "GOLYBCHEAT";
        int charStep = 6 * pixelSize;
        int totalW = word.length() * charStep - pixelSize;
        int startX = centerX - totalW / 2;

        float glintPos = ((timeSec * 3.8f) % (word.length() + 4)) - 2f;

        for (int i = 0; i < word.length(); i++) {
            String[] glyph = getGlyph(word.charAt(i));
            int gx = startX + i * charStep;
            int bob = (int) Math.round(Math.sin(timeSec * 4.2 + i * 0.55) * (pixelSize >= 3 ? 2.5 : 1.5));

            float distToGlint = Math.abs(i - glintPos);
            float glint = clamp(1f - distToGlint * 0.65f, 0f, 1f);
            int baseCol = hsbToArgb((0.46f + (float) Math.sin(timeSec * 0.9 + i * 0.25) * 0.14f) % 1f, 0.72f, 1f, 255);
            int fillCol = lerpColor(baseCol, 0xFFFFFFFF, glint * 0.78f);

            for (int r = 0; r < 5; r++) {
                for (int c = 0; c < 5; c++) {
                    if (glyph[r].charAt(c) == '#') {
                        int px = gx + c * pixelSize;
                        int py = topY + r * pixelSize + bob;
                        ctx.fill(px + 1, py + 1, px + pixelSize + 1, py + pixelSize + 1, 0xFF140729);
                        ctx.fill(px, py, px + pixelSize, py + pixelSize, fillCol);
                    }
                }
            }
        }
    }

    private static String[] getGlyph(char ch) {
        return switch (ch) {
            case 'G' -> new String[]{".###.", "#....", "#..##", "#...#", ".###."};
            case 'O' -> new String[]{".###.", "#...#", "#...#", "#...#", ".###."};
            case 'L' -> new String[]{"#....", "#....", "#....", "#....", "#####"};
            case 'Y' -> new String[]{"#...#", ".#.#.", "..#..", "..#..", "..#.."};
            case 'B' -> new String[]{"####.", "#...#", "####.", "#...#", "####."};
            case 'C' -> new String[]{".####", "#....", "#....", "#....", ".####"};
            case 'H' -> new String[]{"#...#", "#...#", "#####", "#...#", "#...#"};
            case 'E' -> new String[]{"#####", "#....", "####.", "#....", "#####"};
            case 'A' -> new String[]{".###.", "#...#", "#####", "#...#", "#...#"};
            case 'T' -> new String[]{"#####", "..#..", "..#..", "..#..", "..#.."};
            default -> new String[]{".....", ".....", ".....", ".....", "....."};
        };
    }

    // ===== Класи даних =====

    private static class ModEntry {
        final String category;
        final String name;
        final String description;
        boolean enabled;
        float anim;
        float hoverAnim;

        ModEntry(String category, String name, String description) {
            this.category = category;
            this.name = name;
            this.description = description;
            this.enabled = false;
            this.anim = 0f;
            this.hoverAnim = 0f;
        }
    }

    private static class OrePoint {
        final int x;
        final int y;
        final int z;
        final boolean isRedstone;
        final double distSq;

        OrePoint(int x, int y, int z, boolean isRedstone, double distSq) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.isRedstone = isRedstone;
            this.distSq = distSq;
        }
    }

    private static class BgParticle {
        float nx;
        float ny;
        float vx;
        float vy;
        int size;
        float phase;
        boolean isCyan;

        BgParticle(Random rng) {
            this.nx = rng.nextFloat();
            this.ny = rng.nextFloat();
            this.vx = (rng.nextFloat() - 0.5f) * 0.032f;
            this.vy = -0.01f - rng.nextFloat() * 0.032f;
            this.size = rng.nextInt(3) == 0 ? 2 : 1;
            this.phase = rng.nextFloat() * 6.28f;
            this.isCyan = rng.nextBoolean();
        }
    }

    private static class Spark {
        float x;
        float y;
        float vx;
        float vy;
        float life;
        float maxLife;
        int color;

        Spark(float x, float y, float vx, float vy, float maxLife, int color) {
            this.x = x;
            this.y = y;
            this.vx = vx;
            this.vy = vy;
            this.life = maxLife;
            this.maxLife = maxLife;
            this.color = color;
        }
    }

    private static class Ripple {
        float x;
        float y;
        float radius;
        float maxRadius;
        float life;
        float maxLife;
        int color;

        Ripple(float x, float y, float maxRadius, int color) {
            this.x = x;
            this.y = y;
            this.radius = 2f;
            this.maxRadius = maxRadius;
            this.life = 0.45f;
            this.maxLife = 0.45f;
            this.color = color;
        }
    }

    // ===== Анімоване Головне Меню =====

    public static class GolybTitleScreen extends Screen {
        private final List<BgParticle> particles = new ArrayList<>();
        private final List<Ripple> ripples = new ArrayList<>();
        private final float[] btnHover = new float[9];

        private boolean mouseWasDown = true;
        private boolean showCredits = false;
        private float creditsAnim = 0f;
        private float openAnim = 0f;
        private long openedAt = 0L;
        private long lastFrameNs = System.nanoTime();

        public GolybTitleScreen() {
            super(Text.of(MOD_TITLE));
        }

        @Override
        protected void init() {
            this.openedAt = System.currentTimeMillis();
            this.mouseWasDown = true;
            this.openAnim = 0f;
            this.lastFrameNs = System.nanoTime();
            if (this.particles.isEmpty()) {
                Random rng = new Random();
                for (int i = 0; i < 45; i++) {
                    this.particles.add(new BgParticle(rng));
                }
            }
        }

        @Override
        public boolean shouldCloseOnEsc() {
            return false;
        }

        @Override
        public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
            // Порожньо, щоб уникнути конфлікту подвійного розмиття у 1.21.11
        }

        @Override
        public void render(DrawContext context, int mouseX, int mouseY, float delta) {
            if (this.client == null || this.textRenderer == null) {
                return;
            }

            long nowNs = System.nanoTime();
            float dt = clamp((float) ((nowNs - this.lastFrameNs) / 1_000_000_000.0), 0.001f, 0.05f);
            this.lastFrameNs = nowNs;
            float timeSec = (float) ((nowNs / 1_000_000_000.0) % 10000.0);

            this.openAnim = Math.min(1f, this.openAnim + dt * 2.4f);
            float pop = easeOutBack(this.openAnim);

            float targetCred = this.showCredits ? 1f : 0f;
            this.creditsAnim += (targetCred - this.creditsAnim) * Math.min(1f, dt * 10f);

            boolean clicked = false;
            if (this.client.getWindow() != null) {
                long handle = this.client.getWindow().getHandle();
                boolean isDown = handle != 0L
                        && GLFW.glfwGetMouseButton(handle, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
                if (isDown && !this.mouseWasDown && System.currentTimeMillis() - this.openedAt > 180L) {
                    clicked = true;
                    this.ripples.add(new Ripple(mouseX, mouseY, 44f,
                            hsbToArgb((timeSec * 0.4f) % 1f, 0.7f, 1f, 220)));
                }
                this.mouseWasDown = isDown;
            }

            // Дихаючий фіолетовий фон
            int topBg = lerpColor(0xFF4F0596, 0xFF7B0C9E, 0.5f + 0.5f * (float) Math.sin(timeSec * 0.7));
            int botBg = lerpColor(0xFF1A0242, 0xFF0E1348, 0.5f + 0.5f * (float) Math.cos(timeSec * 0.55));
            context.fillGradient(0, 0, this.width, this.height, topBg, botBg);

            // Живі фонові зірки та частинки
            for (BgParticle p : this.particles) {
                p.nx += p.vx * dt;
                p.ny += p.vy * dt;
                if (p.ny < -0.02f) {
                    p.ny = 1.02f;
                    p.nx = RANDOM.nextFloat();
                }
                if (p.nx < -0.02f) p.nx = 1.02f;
                if (p.nx > 1.02f) p.nx = -0.02f;

                int px = Math.round(p.nx * this.width);
                int py = Math.round(p.ny * this.height);
                // Легке притягання/підсвітка біля курсора
                int dx = mouseX - px;
                int dy = mouseY - py;
                boolean nearMouse = (dx * dx + dy * dy) < 3800;

                float twinkle = 0.4f + 0.6f * (float) Math.sin(timeSec * 3.0 + p.phase);
                int alpha = clampInt(Math.round((nearMouse ? 240 : 120) * twinkle), 20, 255);
                int rgb = nearMouse ? 0x55FFC8 : (p.isCyan ? 0x9BE8FF : 0xE6B3FF);
                int s = nearMouse ? p.size + 1 : p.size;
                context.fill(px, py, px + s, py + s, withAlpha(rgb, alpha));
            }

            int barH = 20;
            int winW = Math.min(360, Math.max(244, this.width - 52));
            int winH = Math.min(216, Math.max(182, this.height - barH - 22));
            int winX = (this.width - winW) / 2;
            int baseWinY = Math.max(10, (this.height - barH - winH) / 2);
            int winY = baseWinY + Math.round((1f - pop) * 32f);

            // Тінь під вікном
            context.fill(winX + 5, winY + 5, winX + winW + 5, winY + winH + 5, 0x66090218);

            // Напівпрозоре фіолетове вікно
            context.fillGradient(winX, winY, winX + winW, winY + winH, 0xD0452C7A, 0xCC2A174F);
            drawAnimatedNeonBorder(context, winX, winY, winW, winH, timeSec * 0.35f, 240);

            // Шапка вікна
            context.fill(winX + 1, winY + 1, winX + winW - 1, winY + 17, 0xE65C399E);
            drawHorizontalNeonStrip(context, winX + 1, winY + 17, winW - 2, 1, timeSec * 0.55f);
            drawPixelPigeon(context, winX + 6, winY + 5, 1, (int) (timeSec * 5f) % 2);
            context.drawTextWithShadow(this.textRenderer, MOD_TITLE + " • ULTRA", winX + 18, winY + 5, 0xFFE6FFFA);
            context.drawTextWithShadow(this.textRenderer, "_", winX + winW - 25, winY + 4, 0xFFFFFFFF);
            context.drawTextWithShadow(this.textRenderer, "X", winX + winW - 12, winY + 5, 0xFFFF8FAB);

            // Піксельний анімований логотип
            int pixelSize = clampInt((winW - 36) / 60, 2, 4);
            if (winH <= 198) {
                pixelSize = Math.min(pixelSize, 3);
            }
            int logoY = winY + (winH > 200 ? 28 : 25);
            drawAnimatedWordmark(context, winX + winW / 2, logoY, pixelSize, timeSec);

            String versionBadge = MOD_VERSION + " • " + MC_LABEL;
            context.drawCenteredTextWithShadow(
                this.textRenderer,
                versionBadge,
                winX + winW / 2,
                logoY + 5 * pixelSize + 4,
                lerpColor(0xFFFFC93C, 0xFF55FFC8, 0.5f + 0.5f * (float) Math.sin(timeSec * 3.0))
            );

            // Декоративний голуб праворуч від версії
            drawPixelPigeon(context, winX + winW - 28, logoY + 2, 2, (int) (timeSec * 6f) % 2);

            // Кнопки меню
            int btnW = Math.min(220, winW - 44);
            int btnX = winX + (winW - btnW) / 2;
            int bStartY = winY + (winH > 200 ? 66 : 58);
            int stepY = winH > 200 ? 26 : 24;
            int b1Y = bStartY;
            int b2Y = bStartY + stepY;
            int b3Y = bStartY + stepY * 2;
            int b4Y = bStartY + stepY * 3 + 2;
            int halfW = (btnW - 6) / 2;

            boolean[] hovers = {
                inside(mouseX, mouseY, btnX, b1Y, btnW, 20),
                inside(mouseX, mouseY, btnX, b2Y, btnW, 20),
                inside(mouseX, mouseY, btnX, b3Y, 24, 20),
                inside(mouseX, mouseY, btnX + 28, b3Y, btnW - 28, 20),
                inside(mouseX, mouseY, btnX, b4Y, halfW, 20),
                inside(mouseX, mouseY, btnX + halfW + 6, b4Y, halfW, 20),
                inside(mouseX, mouseY, 2, this.height - barH + 2, 20, barH - 4),
                inside(mouseX, mouseY, 108, this.height - barH + 2, 74, barH - 4),
                inside(mouseX, mouseY, 186, this.height - barH + 2, 68, barH - 4)
            };
            for (int i = 0; i < this.btnHover.length; i++) {
                float tgt = hovers[i] ? 1f : 0f;
                this.btnHover[i] += (tgt - this.btnHover[i]) * Math.min(1f, dt * 14f);
            }

            drawRetroButton(context, this.textRenderer, btnX, b1Y, btnW, 20, "Одиночна гра", hovers[0], this.btnHover[0], timeSec);
            drawRetroButton(context, this.textRenderer, btnX, b2Y, btnW, 20, "Мережева гра", hovers[1], this.btnHover[1], timeSec);
            drawRetroButton(context, this.textRenderer, btnX, b3Y, 24, 20, "MC", hovers[2], this.btnHover[2], timeSec);
            drawRetroButton(context, this.textRenderer, btnX + 28, b3Y, btnW - 28, 20, "Minecraft Realms", hovers[3], this.btnHover[3], timeSec);
            drawRetroButton(context, this.textRenderer, btnX, b4Y, halfW, 20, "Налаштування...", hovers[4], this.btnHover[4], timeSec);
            drawRetroButton(context, this.textRenderer, btnX + halfW + 6, b4Y, halfW, 20, "Вийти з гри", hovers[5], this.btnHover[5], timeSec);

            // Підпис знизу всередині вікна
            context.drawCenteredTextWithShadow(
                this.textRenderer,
                "Натисни Right Shift у грі для ClickGUI",
                winX + winW / 2,
                winY + winH - 13,
                0xFFBFA8F5
            );

            // Інформація внизу ліворуч
            String playerName = (this.client.getSession() != null && this.client.getSession().getUsername() != null)
                    ? this.client.getSession().getUsername() : "Golyb";
            context.drawTextWithShadow(this.textRenderer, "Fabric Loader", 6, this.height - barH - 32, 0xFFFFFFFF);
            context.drawTextWithShadow(this.textRenderer, "Minecraft: " + MC_LABEL, 6, this.height - barH - 22, 0xFFE6DCFF);
            context.drawTextWithShadow(this.textRenderer, "Нік: " + playerName, 6, this.height - barH - 12, 0xFF55FFC8);

            // Нижня панель задач
            int barY = this.height - barH;
            context.fill(0, barY, this.width, this.height, 0xEE2B1654);
            drawHorizontalNeonStrip(context, 0, barY, this.width, 2, timeSec * 0.45f);

            drawRetroButton(context, this.textRenderer, 2, barY + 2, 20, barH - 4, "X", hovers[6], this.btnHover[6], timeSec);
            drawRetroButton(context, this.textRenderer, 26, barY + 2, 78, barH - 4, MOD_TITLE, false, 0.25f, timeSec);
            drawRetroButton(context, this.textRenderer, 108, barY + 2, 74, barH - 4, "ClickGui", hovers[7], this.btnHover[7], timeSec);
            drawRetroButton(context, this.textRenderer, 186, barY + 2, 68, barH - 4, "Автори", hovers[8], this.btnHover[8], timeSec);

            // Живий годинник праворуч на панелі задач
            String clock = LocalTime.now().format(CLOCK_FMT);
            int clockW = this.textRenderer.getWidth(clock);
            if (this.width > 330) {
                float dotPulse = 0.5f + 0.5f * (float) Math.sin(timeSec * 4.0);
                context.fill(this.width - clockW - 14, barY + 8, this.width - clockW - 11, barY + 11,
                        withAlpha(0x55FFC8, (int) (130 + dotPulse * 125)));
                context.drawTextWithShadow(this.textRenderer, clock, this.width - clockW - 6, barY + 6, 0xFFE6FFFA);
            }

            // Хвилі від кліків
            updateAndRenderRipples(context, dt);

            // Модальне вікно «Автори»
            if (this.creditsAnim > 0.02f) {
                float cEased = easeOutBack(this.creditsAnim);
                int cw = Math.min(280, this.width - 36);
                int ch = 76;
                int cx = (this.width - cw) / 2;
                int cy = (this.height - ch) / 2 + Math.round((1f - cEased) * 20f);
                int ca = clampInt(Math.round(this.creditsAnim * 255f), 0, 255);
                context.fill(0, 0, this.width, this.height, withAlpha(0x0B0418, Math.round(ca * 0.55f)));
                context.fill(cx, cy, cx + cw, cy + ch, withAlpha(0x180B30, Math.round(ca * 0.94f)));
                drawAnimatedNeonBorder(context, cx, cy, cw, ch, timeSec * 0.7f, ca);
                if (ca >= 24) {
                    context.drawCenteredTextWithShadow(this.textRenderer, MOD_TITLE + " " + MOD_VERSION + " • ULTRA",
                            cx + cw / 2, cy + 12, withAlpha(0x55FFC8, ca));
                    context.drawCenteredTextWithShadow(this.textRenderer, "Сатиричний меню-мод + X-Ray Вугілля/Редстоун",
                            cx + cw / 2, cy + 28, withAlpha(0xFFFFFF, ca));
                    context.drawCenteredTextWithShadow(this.textRenderer, "Створено для Minecraft " + MC_LABEL + " (Fabric)",
                            cx + cw / 2, cy + 42, withAlpha(0xD5C2FF, ca));
                    context.drawCenteredTextWithShadow(this.textRenderer, "Клікни будь-де, щоб закрити",
                            cx + cw / 2, cy + 58, withAlpha(0xFFC93C, ca));
                }
                if (this.showCredits && clicked) {
                    this.showCredits = false;
                }
                return;
            }

            if (!clicked) {
                return;
            }

            if (inside(mouseX, mouseY, winX + winW - 18, winY, 18, 17)
                    || inside(mouseX, mouseY, 2, barY + 2, 20, barH - 4)
                    || inside(mouseX, mouseY, btnX, b3Y, 24, 20)) {
                customTitleEnabled = false;
                this.client.setScreen(new TitleScreen());
                return;
            }

            if (inside(mouseX, mouseY, 108, barY + 2, 74, barH - 4)) {
                this.client.setScreen(new GolybClickGuiScreen(this));
                return;
            }

            if (inside(mouseX, mouseY, 186, barY + 2, 68, barH - 4)) {
                this.showCredits = true;
                return;
            }

            if (inside(mouseX, mouseY, btnX, b1Y, btnW, 20)) {
                this.client.setScreen(new SelectWorldScreen(this));
            } else if (inside(mouseX, mouseY, btnX, b2Y, btnW, 20)) {
                this.client.setScreen(new MultiplayerScreen(this));
            } else if (inside(mouseX, mouseY, btnX + 28, b3Y, btnW - 28, 20)) {
                try {
                    this.client.setScreen(new RealmsMainScreen(this));
                } catch (Throwable ignored) {
                }
            } else if (inside(mouseX, mouseY, btnX, b4Y, halfW, 20)) {
                this.client.setScreen(new OptionsScreen(this, this.client.options));
            } else if (inside(mouseX, mouseY, btnX + halfW + 6, b4Y, halfW, 20)) {
                this.client.scheduleStop();
            }
        }

        private void updateAndRenderRipples(DrawContext ctx, float dt) {
            for (int i = this.ripples.size() - 1; i >= 0; i--) {
                Ripple r = this.ripples.get(i);
                r.life -= dt;
                if (r.life <= 0f) {
                    this.ripples.remove(i);
                    continue;
                }
                float p = 1f - r.life / r.maxLife;
                int rad = Math.round(lerp(4f, r.maxRadius, easeOutCubic(p)));
                int alpha = clampInt(Math.round((1f - p) * 200f), 0, 255);
                drawRectBorder(ctx, Math.round(r.x) - rad, Math.round(r.y) - rad, rad * 2, rad * 2,
                        withAlpha(r.color & 0xFFFFFF, alpha));
            }
        }
    }

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * clamp(t, 0f, 1f);
    }

    // ===== Анімований ClickGUI =====

    public static class GolybClickGuiScreen extends Screen {
        private final Screen parent;
        private final List<BgParticle> bgStars = new ArrayList<>();
        private final List<Spark> sparks = new ArrayList<>();

        private boolean mouseWasDown = true;
        private boolean shiftWasDown = true;
        private boolean escWasDown = true;
        private boolean closing = false;
        private float openAnim = 0f;
        private long openedAt = 0L;
        private long lastFrameNs = System.nanoTime();

        public GolybClickGuiScreen(Screen parent) {
            super(Text.of(MOD_TITLE + " ClickGUI"));
            this.parent = parent;
        }

        @Override
        protected void init() {
            this.openedAt = System.currentTimeMillis();
            this.mouseWasDown = true;
            this.shiftWasDown = true;
            this.escWasDown = true;
            this.closing = false;
            this.openAnim = 0f;
            this.lastFrameNs = System.nanoTime();
            if (this.bgStars.isEmpty()) {
                Random rng = new Random();
                for (int i = 0; i < 32; i++) {
                    this.bgStars.add(new BgParticle(rng));
                }
            }
        }

        @Override
        public boolean shouldPause() {
            return false;
        }

        @Override
        public boolean shouldCloseOnEsc() {
            return false;
        }

        @Override
        public void close() {
            this.closing = true;
        }

        private void finishClose() {
            if (this.client != null) {
                this.client.setScreen(this.parent);
            }
        }

        private void spawnBurst(int x, int y, int baseColor) {
            for (int i = 0; i < 12; i++) {
                double ang = RANDOM.nextDouble() * Math.PI * 2.0;
                float spd = 35f + RANDOM.nextFloat() * 65f;
                float vx = (float) Math.cos(ang) * spd;
                float vy = (float) Math.sin(ang) * spd;
                int col = RANDOM.nextBoolean() ? baseColor : 0xFFFFFFFF;
                this.sparks.add(new Spark(x, y, vx, vy, 0.35f + RANDOM.nextFloat() * 0.25f, col));
            }
        }

        @Override
        public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
            // Порожньо, щоб уникнути конфлікту подвійного розмиття у 1.21.11
        }

        @Override
        public void render(DrawContext context, int mouseX, int mouseY, float delta) {
            if (this.client == null || this.textRenderer == null) {
                return;
            }

            long nowNs = System.nanoTime();
            float dt = clamp((float) ((nowNs - this.lastFrameNs) / 1_000_000_000.0), 0.001f, 0.05f);
            this.lastFrameNs = nowNs;
            float timeSec = (float) ((nowNs / 1_000_000_000.0) % 10000.0);

            if (this.closing) {
                this.openAnim -= dt * 5.2f;
                if (this.openAnim <= 0f) {
                    this.finishClose();
                    return;
                }
            } else {
                this.openAnim = Math.min(1f, this.openAnim + dt * 3.8f);
            }

            boolean clicked = false;
            if (this.client.getWindow() != null) {
                long handle = this.client.getWindow().getHandle();
                if (handle != 0L) {
                    boolean isDown = GLFW.glfwGetMouseButton(handle, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
                    if (!this.closing && isDown && !this.mouseWasDown
                            && System.currentTimeMillis() - this.openedAt > 180L) {
                        clicked = true;
                    }
                    this.mouseWasDown = isDown;

                    boolean shiftDown = GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_RIGHT_SHIFT) == GLFW.GLFW_PRESS;
                    boolean escDown = GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_ESCAPE) == GLFW.GLFW_PRESS;
                    if (!this.closing && System.currentTimeMillis() - this.openedAt > 240L) {
                        if ((shiftDown && !this.shiftWasDown) || (escDown && !this.escWasDown)) {
                            this.closing = true;
                        }
                    }
                    this.shiftWasDown = shiftDown;
                    this.escWasDown = escDown;
                }
            }

            float globalEase = easeOutCubic(this.openAnim);
            int bgAlpha = Math.round(globalEase * 165f);
            context.fillGradient(0, 0, this.width, this.height,
                    withAlpha(0x160730, bgAlpha), withAlpha(0x0B0419, Math.min(220, bgAlpha + 30)));

            // Фонові літаючі частинки
            for (BgParticle p : this.bgStars) {
                p.ny -= Math.abs(p.vy) * dt;
                if (p.ny < -0.02f) {
                    p.ny = 1.02f;
                    p.nx = RANDOM.nextFloat();
                }
                int px = Math.round(p.nx * this.width);
                int py = Math.round(p.ny * this.height);
                int a = Math.round(globalEase * 115f * (0.5f + 0.5f * (float) Math.sin(timeSec * 3f + p.phase)));
                context.fill(px, py, px + p.size, py + p.size, withAlpha(p.isCyan ? 0x55FFC8 : 0xC5ADFA, a));
            }

            TextRenderer tr = this.textRenderer;
            int headerAlpha = clampInt(Math.round(globalEase * 255f), 0, 255);

            // Шапка меню з голубом
            if (headerAlpha >= 20) {
                drawPixelPigeon(context, 8, 6, 1, (int) (timeSec * 6f) % 2);
                int titleCol = hsbToArgb((timeSec * 0.22f) % 1f, 0.55f, 1f, headerAlpha);
                context.drawTextWithShadow(tr, MOD_TITLE + "-" + MOD_VERSION + "-" + MC_LABEL + " • ULTRA", 20, 7, titleCol);

                int activeCount = 0;
                for (ModEntry mod : MODS) {
                    if (mod.enabled) activeCount++;
                }
                String stats = "Активно: " + activeCount + "  |  X-Ray: " + XRAY_BADGES[xrayMode];
                context.drawTextWithShadow(tr, stats, this.width - tr.getWidth(stats) - 8, 7,
                        withAlpha(0x55FFC8, headerAlpha));
            }

            int count = CATEGORIES.length;
            int gap = 4;
            int startX = 8;
            int colW = Math.max(64, Math.min(106, (this.width - startX * 2 - gap * (count - 1)) / count));
            int headerYBase = 24;
            int headerH = 16;
            int rowH = 14;

            ModEntry hovered = null;

            for (int c = 0; c < count; c++) {
                // Каскадний виїзд кожної колонки
                float stagger = clamp((this.openAnim - c * 0.06f) / 0.65f, 0f, 1f);
                float colEase = easeOutBack(stagger);
                int colAlpha = clampInt(Math.round(clamp(stagger, 0f, 1f) * 255f), 0, 255);
                if (colAlpha < 16) {
                    continue;
                }

                float expandTarget = COLLAPSED[c] ? 0f : 1f;
                COL_EXPAND[c] += (expandTarget - COL_EXPAND[c]) * Math.min(1f, dt * 13f);

                String cat = CATEGORIES[c];
                int cx = startX + c * (colW + gap);
                int headerY = headerYBase - Math.round((1f - colEase) * 28f);

                // Тінь під колонкою
                List<ModEntry> items = new ArrayList<>();
                for (ModEntry mod : MODS) {
                    if (mod.category.equals(cat)) {
                        items.add(mod);
                    }
                }
                int fullBodyH = items.size() * rowH + 3;
                int visibleBodyH = Math.round(fullBodyH * COL_EXPAND[c]);

                context.fill(cx + 2, headerY + 2, cx + colW + 2, headerY + headerH + visibleBodyH + 2,
                        withAlpha(0x06020E, Math.round(colAlpha * 0.45f)));

                // Шапка колонки з неоновою смужкою
                context.fill(cx, headerY, cx + colW, headerY + headerH,
                        withAlpha(0x5F3CA1, Math.round(colAlpha * 0.94f)));
                drawHorizontalNeonStrip(context, cx, headerY, colW, 2, timeSec * 0.5f + c * 0.14f);
                drawRectBorder(context, cx, headerY, colW, headerH, withAlpha(0xC9B3FF, colAlpha));

                String sign = COLLAPSED[c] ? "+" : "-";
                context.drawTextWithShadow(tr, tr.trimToWidth(cat, colW - 14), cx + 4, headerY + 5,
                        withAlpha(0xFFFFFF, colAlpha));
                context.drawTextWithShadow(tr, sign, cx + colW - 9, headerY + 5,
                        withAlpha(0x55FFC8, colAlpha));

                if (clicked && inside(mouseX, mouseY, cx, headerY, colW, headerH)) {
                    COLLAPSED[c] = !COLLAPSED[c];
                    spawnBurst(mouseX, mouseY, 0xFFC5ADFA);
                }

                if (visibleBodyH <= 2) {
                    continue;
                }

                int bodyY = headerY + headerH;
                context.fillGradient(cx, bodyY, cx + colW, bodyY + visibleBodyH,
                        withAlpha(0x2F1B57, Math.round(colAlpha * 0.85f)),
                        withAlpha(0x1E113A, Math.round(colAlpha * 0.88f)));
                drawRectBorder(context, cx, bodyY, colW, visibleBodyH, withAlpha(0x8D6BE0, colAlpha));

                for (int r = 0; r < items.size(); r++) {
                    ModEntry mod = items.get(r);
                    int ry = bodyY + 1 + r * rowH;
                    if (ry + rowH - 2 > bodyY + visibleBodyH) {
                        break;
                    }

                    boolean rowHover = inside(mouseX, mouseY, cx + 1, ry, colW - 2, rowH);
                    float ht = rowHover ? 1f : 0f;
                    mod.hoverAnim += (ht - mod.hoverAnim) * Math.min(1f, dt * 15f);

                    if (rowHover) {
                        hovered = mod;
                        if (clicked) {
                            if (mod.name.equals("XrayMode")) {
                                xrayMode = (xrayMode + 1) % XRAY_MODES.length;
                                scanCooldown = 0;
                                spawnBurst(mouseX, mouseY, XRAY_BADGE_COLORS[xrayMode]);
                                showToast("Режим X-Ray: " + XRAY_MODES[xrayMode], XRAY_BADGE_COLORS[xrayMode]);
                            } else {
                                mod.enabled = !mod.enabled;
                                if (mod.name.equals("Xray") && mod.enabled) {
                                    scanCooldown = 0;
                                }
                                int burstCol = mod.enabled ? 0xFF55FFC8 : 0xFFFF758F;
                                spawnBurst(mouseX, mouseY, burstCol);
                                showToast(
                                    mod.name + (mod.enabled ? " — увімкнено!" : " — вимкнено"),
                                    burstCol
                                );
                            }
                        }
                    }

                    // Підсвітка активного рядка та hover
                    if (mod.anim > 0.02f) {
                        int activeBg = hsbToArgb((timeSec * 0.25f + r * 0.05f + c * 0.1f) % 1f, 0.55f, 0.72f,
                                Math.round(colAlpha * 0.30f * mod.anim));
                        context.fill(cx + 1, ry, cx + colW - 1, ry + rowH, activeBg);
                    }
                    if (mod.hoverAnim > 0.02f) {
                        context.fill(cx + 1, ry, cx + colW - 1, ry + rowH,
                                withAlpha(0xA482FF, Math.round(colAlpha * 0.34f * mod.hoverAnim)));
                    }

                    int textOffsetX = 4 + Math.round(mod.hoverAnim * 2f);
                    if (mod.name.equals("XrayMode")) {
                        String badge = XRAY_BADGES[xrayMode];
                        int bw = Math.max(18, tr.getWidth(badge) + 4);
                        int bx = cx + colW - bw - 3;
                        context.fill(bx, ry + 2, bx + bw, ry + rowH - 2,
                                withAlpha(XRAY_BADGE_COLORS[xrayMode] & 0xFFFFFF, Math.round(colAlpha * 0.25f)));
                        drawRectBorder(context, bx, ry + 2, bw, rowH - 4,
                                withAlpha(XRAY_BADGE_COLORS[xrayMode] & 0xFFFFFF, colAlpha));
                        context.drawCenteredTextWithShadow(tr, badge, bx + bw / 2, ry + 3,
                                withAlpha(XRAY_BADGE_COLORS[xrayMode] & 0xFFFFFF, colAlpha));
                        context.drawTextWithShadow(tr, tr.trimToWidth("Mode", colW - bw - 10),
                                cx + textOffsetX, ry + 3, withAlpha(0xFFFFFF, colAlpha));
                    } else {
                        int textColor = lerpColor(0xFFEFEAFF, 0xFF55FFC8, mod.anim);
                        context.drawTextWithShadow(tr, tr.trimToWidth(mod.name, colW - 22),
                                cx + textOffsetX, ry + 3, withAlpha(textColor & 0xFFFFFF, colAlpha));

                        // Анімований перемикач (слайдер)
                        int swW = 14;
                        int swH = 7;
                        int swX = cx + colW - swW - 3;
                        int swY = ry + 3;
                        int trackCol = lerpColor(0xFF3E2866, 0xFF28D6A5, mod.anim);
                        context.fill(swX, swY, swX + swW, swY + swH, withAlpha(trackCol & 0xFFFFFF, colAlpha));
                        int knobX = swX + 1 + Math.round(mod.anim * (swW - 7));
                        context.fill(knobX, swY + 1, knobX + 5, swY + swH - 1, withAlpha(0xFFFFFF, colAlpha));
                    }
                }
            }

            // Іскри від кліків
            for (int i = this.sparks.size() - 1; i >= 0; i--) {
                Spark s = this.sparks.get(i);
                s.life -= dt;
                if (s.life <= 0f) {
                    this.sparks.remove(i);
                    continue;
                }
                s.x += s.vx * dt;
                s.y += s.vy * dt;
                s.vy += 120f * dt;
                int a = clampInt(Math.round((s.life / s.maxLife) * 255f), 0, 255);
                context.fill(Math.round(s.x), Math.round(s.y), Math.round(s.x) + 2, Math.round(s.y) + 2,
                        withAlpha(s.color & 0xFFFFFF, a));
            }

            // Нижня анімована статусна смуга
            if (headerAlpha >= 24) {
                int ping = getPlayerPing(this.client);
                int fps = this.client.getCurrentFps();
                int barY = this.height - 22;
                context.fill(0, barY, this.width, this.height, withAlpha(0x16092B, Math.round(headerAlpha * 0.85f)));
                drawHorizontalNeonStrip(context, 0, barY, this.width, 1, timeSec * 0.45f);
                context.drawTextWithShadow(tr,
                        "Ping: " + ping + "ms  |  FPS: " + fps + "  |  Вугілля: " + coalCount + "  |  Редстоун: " + redstoneCount,
                        8, barY + 3, withAlpha(0x55FFC8, headerAlpha));
                context.drawTextWithShadow(tr,
                        "Right Shift / ESC — закрити  |  Клік по назві — перемкнути  |  Mode — змінити X-Ray",
                        8, barY + 12, withAlpha(0xD9C9FF, headerAlpha));
            }

            // Анімована підказка при наведенні
            if (hovered != null && headerAlpha >= 30) {
                String tip = hovered.description;
                if (hovered.name.equals("XrayMode")) {
                    tip = "Зараз: " + XRAY_MODES[xrayMode] + " (клік — далі)";
                }
                int tipW = tr.getWidth(tip) + 12;
                int tipH = 16;
                int tx = clampInt(mouseX + 10, 4, this.width - tipW - 4);
                int ty = mouseY - 20;
                if (ty < 4) ty = mouseY + 12;

                context.fill(tx, ty, tx + tipW, ty + tipH, withAlpha(0x0D061A, Math.round(headerAlpha * 0.94f)));
                drawAnimatedNeonBorder(context, tx, ty, tipW, tipH, timeSec * 0.8f, headerAlpha);
                context.drawTextWithShadow(tr, tip, tx + 6, ty + 4, withAlpha(0xFFFFFF, headerAlpha));
            }
        }
    }
}
