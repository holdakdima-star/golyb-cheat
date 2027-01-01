package com.golyb.cheat;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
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
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class GolybCheatClient implements ClientModInitializer {
    private static final String MOD_TITLE = "GolybCheat";
    private static final String MOD_VERSION = "1.0";
    private static final String MC_LABEL = "1.21.11";
    private static final String[] CATEGORIES = {
        "Misc", "Movement", "Render", "Player", "Combat", "World"
    };

    private static final List<ModEntry> MODS = new ArrayList<>();
    private static final boolean[] COLLAPSED = new boolean[CATEGORIES.length];
    private static final Random RANDOM = new Random();

    private static KeyBinding openGuiKey;
    private static boolean customTitleEnabled = true;
    private static int tickCounter = 0;

    @Override
    public void onInitializeClient() {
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
                } else if (client.currentScreen instanceof GolybClickGuiScreen) {
                    client.currentScreen.close();
                }
            }

            if (client.player == null || client.world == null || client.currentScreen != null) {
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
            if (client.currentScreen instanceof GolybTitleScreen
                    || client.currentScreen instanceof GolybClickGuiScreen) {
                return;
            }

            TextRenderer tr = client.textRenderer;
            context.drawTextWithShadow(tr, MOD_TITLE + "-" + MOD_VERSION + "-" + MC_LABEL, 6, 6, 0xFF7BE8FF);

            int y = 18;
            for (ModEntry mod : MODS) {
                if (mod.enabled) {
                    context.drawTextWithShadow(tr, mod.name, 6, y, 0xFF55FFC8);
                    y += 10;
                }
            }
        });
    }

    private static void initModules() {
        MODS.clear();

        // Misc
        addMod("Misc", "PigeonSound", "Видає локальний жарт про голуба в нижньому рядку");
        addMod("Misc", "FakePrefix", "Показує локальну підказку команди меню");
        addMod("Misc", "MemePing", "Додає жартівливий індикатор зв'язку в меню");
        addMod("Misc", "AutoJoke", "Локально пише смішні повідомлення лише тобі");

        // Movement
        addMod("Movement", "Fly", "Жартівливо підстрибує й киває головою замість польоту");
        addMod("Movement", "FakeSpeed", "Лише робить вигляд, що ти швидкий голуб");
        addMod("Movement", "SafePigeon", "Показує напис про обережну ходу по краю");
        addMod("Movement", "WingJump", "Імітує змахи крил під час стрибків");

        // Render
        addMod("Render", "Fullbright", "Декоративний пункт для яскравого настрою");
        addMod("Render", "Xray", "Перевіряє повітря та чесно пише, що алмазів нема");
        addMod("Render", "SeedRadar", "Уявляє, що шукає хлібні крихти поблизу");
        addMod("Render", "TrailGlow", "Виводить активний статус у списку зверху");

        // Player
        addMod("Player", "AutoTotem", "Випадково перемикає слот хотбара у пошуках тотема");
        addMod("Player", "AutoBread", "Нагадує не забувати про перекус");
        addMod("Player", "AntiSleep", "Локально нагадує, що вже час спати");
        addMod("Player", "SkinFlex", "Чисто косметичний статус для скріншота");

        // Combat
        addMod("Combat", "KillAura", "Крутить камеру, махає рукою і чесно вибачається");
        addMod("Combat", "NoCrit", "Урочисто промахується по повітрю");
        addMod("Combat", "PigeonGuard", "Морально підтримує тебе в бою");
        addMod("Combat", "BowPrank", "Жартівливий пункт без впливу на сервер");

        // World
        addMod("World", "CloudWatch", "Стежить за хмарами замість тебе");
        addMod("World", "FakeBuild", "Демонструє статус у списку модулів");
        addMod("World", "SunCheck", "Локально перевіряє, чи світить сонце");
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

        if (isEnabled("AutoTotem") && tickCounter % 25 == 0) {
            int newSlot = RANDOM.nextInt(9);
            client.player.getInventory().setSelectedSlot(newSlot);
            client.player.sendMessage(Text.of("§e[АвтоТотем] §fШукаю тотем у слоті " + (newSlot + 1) + "..."), true);
        }

        if (isEnabled("Xray") && tickCounter % 45 == 0) {
            client.player.sendMessage(Text.of("§8[Ікс-Рей] §7Бачу багато повітря... алмазів нема."), true);
        }

        if (isEnabled("PigeonSound") && tickCounter % 60 == 0) {
            client.player.sendMessage(Text.of("§f[Голуб] §7Курли-курли!"), true);
        }

        if (isEnabled("AutoJoke") && tickCounter % 100 == 0) {
            client.player.sendMessage(Text.of("§d[GolybCheat] §fДемка працює, сервер у безпеці."), true);
        }

        if (isEnabled("FakeSpeed") && tickCounter % 70 == 0) {
            client.player.sendMessage(Text.of("§a[Швидкість] §fТи майже обігнав черепаху!"), true);
        }

        if (isEnabled("AutoBread") && tickCounter % 120 == 0) {
            client.player.sendMessage(Text.of("§6[Хліб] §fЗнайди батон, голубе."), true);
        }
    }

    private static void drawRectBorder(DrawContext ctx, int x, int y, int w, int h, int color) {
        ctx.fill(x, y, x + w, y + 1, color);
        ctx.fill(x, y + h - 1, x + w, y + h, color);
        ctx.fill(x, y, x + 1, y + h, color);
        ctx.fill(x + w - 1, y, x + w, y + h, color);
    }

    private static boolean inside(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }

    private static void drawRetroButton(DrawContext ctx, TextRenderer tr, int x, int y, int w, int h,
                                        String label, int mx, int my) {
        boolean hover = inside(mx, my, x, y, w, h);
        int bg = hover ? 0xCC7B59BD : 0xAA5A3E91;
        int border = hover ? 0xFFE3D5FF : 0xFFA282E3;
        ctx.fill(x, y, x + w, y + h, bg);
        drawRectBorder(ctx, x, y, w, h, border);
        int textY = y + (h - 8) / 2;
        ctx.drawCenteredTextWithShadow(tr, label, x + w / 2, textY, 0xFFFFFFFF);
    }

    private static void drawPixelWordmark(DrawContext ctx, int centerX, int topY, int pixelSize) {
        String word = "GOLYBCHEAT";
        int charStep = 6 * pixelSize;
        int totalW = word.length() * charStep - pixelSize;
        int startX = centerX - totalW / 2;

        for (int i = 0; i < word.length(); i++) {
            String[] glyph = getGlyph(word.charAt(i));
            int gx = startX + i * charStep;
            for (int r = 0; r < 5; r++) {
                for (int c = 0; c < 5; c++) {
                    if (glyph[r].charAt(c) == '#') {
                        int px = gx + c * pixelSize;
                        int py = topY + r * pixelSize;
                        ctx.fill(px + 1, py + 1, px + pixelSize + 1, py + pixelSize + 1, 0xFF194B45);
                        ctx.fill(px, py, px + pixelSize, py + pixelSize, 0xFF55FFC8);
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

    private static class ModEntry {
        final String category;
        final String name;
        final String description;
        boolean enabled;

        ModEntry(String category, String name, String description) {
            this.category = category;
            this.name = name;
            this.description = description;
            this.enabled = false;
        }
    }

    public static class GolybTitleScreen extends Screen {
        private boolean mouseWasDown = true;
        private boolean showCredits = false;
        private long openedAt = 0L;

        public GolybTitleScreen() {
            super(Text.of(MOD_TITLE));
        }

        @Override
        protected void init() {
            this.openedAt = System.currentTimeMillis();
            this.mouseWasDown = true;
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

            boolean clicked = false;
            if (this.client.getWindow() != null) {
                long handle = this.client.getWindow().getHandle();
                boolean isDown = handle != 0L
                        && GLFW.glfwGetMouseButton(handle, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
                if (isDown && !this.mouseWasDown && System.currentTimeMillis() - this.openedAt > 180L) {
                    clicked = true;
                }
                this.mouseWasDown = isDown;
            }

            // Фіолетовий градієнтний фон
            context.fillGradient(0, 0, this.width, this.height, 0xFF5604A1, 0xFF230254);

            int barH = 20;
            int winW = Math.min(360, Math.max(240, this.width - 56));
            int winH = Math.min(230, Math.max(185, this.height - 64));
            int winX = (this.width - winW) / 2;
            int winY = Math.max(12, (this.height - barH - winH) / 2);

            // Ретро-вікно
            context.fill(winX, winY, winX + winW, winY + winH, 0xB84A327C);
            drawRectBorder(context, winX, winY, winW, winH, 0xFFB89BF5);

            // Шапка вікна
            context.fill(winX, winY, winX + winW, winY + 16, 0xDD6D4CAD);
            drawRectBorder(context, winX, winY, winW, 16, 0xFFB89BF5);
            context.drawTextWithShadow(this.textRenderer, MOD_TITLE, winX + 8, winY + 4, 0xFFE6FFFA);
            context.drawTextWithShadow(this.textRenderer, "_", winX + winW - 24, winY + 3, 0xFFFFFFFF);
            context.drawTextWithShadow(this.textRenderer, "X", winX + winW - 12, winY + 4, 0xFFFFB3C6);

            // Піксельний заголовок
            int pixelSize = Math.max(2, Math.min(4, (winW - 36) / 60));
            drawPixelWordmark(context, winX + winW / 2, winY + 28, pixelSize);
            context.drawCenteredTextWithShadow(
                this.textRenderer, MOD_VERSION, winX + winW / 2, winY + 32 + 5 * pixelSize, 0xFFFFC93C
            );

            // Кнопки всередині вікна
            int btnW = Math.min(210, winW - 44);
            int btnX = winX + (winW - btnW) / 2;
            int b1Y = winY + 72;
            int b2Y = b1Y + 26;
            int b3Y = b2Y + 26;
            int b4Y = b3Y + 30;
            int halfW = (btnW - 6) / 2;

            drawRetroButton(context, this.textRenderer, btnX, b1Y, btnW, 20, "Одиночна гра", mouseX, mouseY);
            drawRetroButton(context, this.textRenderer, btnX, b2Y, btnW, 20, "Мережева гра", mouseX, mouseY);
            drawRetroButton(context, this.textRenderer, btnX, b3Y, 24, 20, "MC", mouseX, mouseY);
            drawRetroButton(context, this.textRenderer, btnX + 28, b3Y, btnW - 28, 20, "Minecraft Realms", mouseX, mouseY);
            drawRetroButton(context, this.textRenderer, btnX, b4Y, halfW, 20, "Налаштування...", mouseX, mouseY);
            drawRetroButton(context, this.textRenderer, btnX + halfW + 6, b4Y, halfW, 20, "Вийти з гри", mouseX, mouseY);

            // Інформація внизу ліворуч
            String playerName = (this.client.getSession() != null && this.client.getSession().getUsername() != null)
                    ? this.client.getSession().getUsername() : "Golyb";
            context.drawTextWithShadow(this.textRenderer, "Fabric Loader", 6, this.height - barH - 32, 0xFFFFFFFF);
            context.drawTextWithShadow(this.textRenderer, "Minecraft: " + MC_LABEL, 6, this.height - barH - 22, 0xFFFFFFFF);
            context.drawTextWithShadow(this.textRenderer, "Нік: " + playerName, 6, this.height - barH - 12, 0xFF55FFC8);

            // Нижня панель задач
            int barY = this.height - barH;
            context.fill(0, barY, this.width, this.height, 0xE63D226E);
            drawRectBorder(context, 0, barY, this.width, barH, 0xFF9F7CE8);

            drawRetroButton(context, this.textRenderer, 2, barY + 2, 20, barH - 4, "X", mouseX, mouseY);
            drawRetroButton(context, this.textRenderer, 26, barY + 2, 78, barH - 4, MOD_TITLE, mouseX, mouseY);
            drawRetroButton(context, this.textRenderer, 108, barY + 2, 74, barH - 4, "ClickGui", mouseX, mouseY);
            drawRetroButton(context, this.textRenderer, 186, barY + 2, 68, barH - 4, "Автори", mouseX, mouseY);

            if (this.showCredits) {
                int cw = Math.min(260, this.width - 40);
                int ch = 66;
                int cx = (this.width - cw) / 2;
                int cy = (this.height - ch) / 2;
                context.fill(cx, cy, cx + cw, cy + ch, 0xEE1A0D33);
                drawRectBorder(context, cx, cy, cw, ch, 0xFF55FFC8);
                context.drawCenteredTextWithShadow(this.textRenderer, MOD_TITLE + " " + MOD_VERSION, cx + cw / 2, cy + 12, 0xFF55FFC8);
                context.drawCenteredTextWithShadow(this.textRenderer, "Сатиричний меню-мод для Minecraft " + MC_LABEL, cx + cw / 2, cy + 28, 0xFFFFFFFF);
                context.drawCenteredTextWithShadow(this.textRenderer, "Клікни будь-де, щоб закрити", cx + cw / 2, cy + 44, 0xFFC5B3F0);
                if (clicked) {
                    this.showCredits = false;
                }
                return;
            }

            if (!clicked) {
                return;
            }

            // Закриття кастомного меню (повертає стандартний екран Minecraft)
            if (inside(mouseX, mouseY, winX + winW - 18, winY, 18, 16)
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
    }

    public static class GolybClickGuiScreen extends Screen {
        private final Screen parent;
        private boolean mouseWasDown = true;
        private boolean shiftWasDown = true;
        private long openedAt = 0L;

        public GolybClickGuiScreen(Screen parent) {
            super(Text.of(MOD_TITLE + " ClickGUI"));
            this.parent = parent;
        }

        @Override
        protected void init() {
            this.openedAt = System.currentTimeMillis();
            this.mouseWasDown = true;
            this.shiftWasDown = true;
        }

        @Override
        public boolean shouldPause() {
            return false;
        }

        @Override
        public boolean shouldCloseOnEsc() {
            return true;
        }

        @Override
        public void close() {
            if (this.client != null) {
                this.client.setScreen(this.parent);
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

            boolean clicked = false;
            if (this.client.getWindow() != null) {
                long handle = this.client.getWindow().getHandle();
                if (handle != 0L) {
                    boolean isDown = GLFW.glfwGetMouseButton(handle, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
                    if (isDown && !this.mouseWasDown && System.currentTimeMillis() - this.openedAt > 180L) {
                        clicked = true;
                    }
                    this.mouseWasDown = isDown;

                    boolean shiftDown = GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_RIGHT_SHIFT) == GLFW.GLFW_PRESS;
                    if (shiftDown && !this.shiftWasDown && System.currentTimeMillis() - this.openedAt > 250L) {
                        this.shiftWasDown = true;
                        this.close();
                        return;
                    }
                    this.shiftWasDown = shiftDown;
                }
            }

            // Напівпрозоре затемнення фону без крашу blur
            context.fill(0, 0, this.width, this.height, 0x88140928);

            TextRenderer tr = this.textRenderer;
            context.drawTextWithShadow(tr, MOD_TITLE + "-" + MOD_VERSION + "-" + MC_LABEL, 8, 8, 0xFF7BE8FF);

            int count = CATEGORIES.length;
            int gap = 4;
            int startX = 8;
            int colW = Math.max(66, Math.min(104, (this.width - startX * 2 - gap * (count - 1)) / count));
            int headerY = 24;
            int headerH = 16;
            int rowH = 14;

            ModEntry hovered = null;

            for (int c = 0; c < count; c++) {
                String cat = CATEGORIES[c];
                int cx = startX + c * (colW + gap);

                // Заголовок колонки
                context.fill(cx, headerY, cx + colW, headerY + headerH, 0xE67454B8);
                drawRectBorder(context, cx, headerY, colW, headerH, 0xFFC5ADFA);

                String sign = COLLAPSED[c] ? "+" : "-";
                context.drawTextWithShadow(tr, tr.trimToWidth(cat, colW - 14), cx + 4, headerY + 4, 0xFFFFFFFF);
                context.drawTextWithShadow(tr, sign, cx + colW - 9, headerY + 4, 0xFFE6DCFF);

                if (clicked && inside(mouseX, mouseY, cx, headerY, colW, headerH)) {
                    COLLAPSED[c] = !COLLAPSED[c];
                }

                if (COLLAPSED[c]) {
                    continue;
                }

                List<ModEntry> items = new ArrayList<>();
                for (ModEntry mod : MODS) {
                    if (mod.category.equals(cat)) {
                        items.add(mod);
                    }
                }

                int bodyY = headerY + headerH;
                int bodyH = items.size() * rowH + 2;
                context.fill(cx, bodyY, cx + colW, bodyY + bodyH, 0xC449317A);
                drawRectBorder(context, cx, bodyY, colW, bodyH, 0xFF9675DC);

                for (int r = 0; r < items.size(); r++) {
                    ModEntry mod = items.get(r);
                    int ry = bodyY + 1 + r * rowH;
                    boolean rowHover = inside(mouseX, mouseY, cx + 1, ry, colW - 2, rowH);

                    if (rowHover) {
                        context.fill(cx + 1, ry, cx + colW - 1, ry + rowH, 0x889977E8);
                        hovered = mod;
                        if (clicked) {
                            mod.enabled = !mod.enabled;
                        }
                    }

                    int textColor = mod.enabled ? 0xFF55FFC8 : 0xFFEFEAFF;
                    context.drawTextWithShadow(tr, tr.trimToWidth(mod.name, colW - 8), cx + 4, ry + 3, textColor);
                }
            }

            // Індикатор активних модулів справа зверху
            int activeCount = 0;
            for (ModEntry mod : MODS) {
                if (mod.enabled) {
                    activeCount++;
                }
            }
            String activeLabel = "Активно: " + activeCount;
            context.drawTextWithShadow(tr, activeLabel, this.width - tr.getWidth(activeLabel) - 8, 8, 0xFF55FFC8);

            // Підпис знизу ліворуч
            int ping = 0;
            if (this.client.getNetworkHandler() != null && this.client.player != null) {
                PlayerListEntry entry = this.client.getNetworkHandler().getPlayerListEntry(this.client.player.getUuid());
                if (entry != null) {
                    ping = entry.getLatency();
                }
            }
            int fps = this.client.getCurrentFps();
            context.drawTextWithShadow(tr, "Ping: " + ping + " ms  |  FPS: " + fps, 8, this.height - 22, 0xFF55FFC8);
            context.drawTextWithShadow(tr, "Right Shift або ESC — закрити меню  |  Клік по назві — увімкнути", 8, this.height - 11, 0xFFD9C9FF);

            // Підказка при наведенні на модуль
            if (hovered != null) {
                String tip = hovered.description;
                int tipW = tr.getWidth(tip) + 10;
                int tipH = 16;
                int tx = Math.min(mouseX + 10, this.width - tipW - 4);
                int ty = Math.min(mouseY - 18, this.height - tipH - 4);
                if (ty < 4) {
                    ty = mouseY + 12;
                }
                context.fill(tx, ty, tx + tipW, ty + tipH, 0xEE0D0718);
                drawRectBorder(context, tx, ty, tipW, tipH, 0xFFFFFFFF);
                context.drawTextWithShadow(tr, tip, tx + 5, ty + 4, 0xFFFFFFFF);
            }
        }
    }
}
