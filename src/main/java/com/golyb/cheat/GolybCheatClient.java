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

import java.lang.reflect.Method;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Random;

public class GolybCheatClient implements ClientModInitializer {
    private static final String MOD_TITLE = "GolybCheat";
    private static final String MOD_VERSION = "1.2";
    private static final String MC_LABEL = "1.21.11";
    private static final String OWNER_NICK = "Golyb";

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

    private static final String[] PIGEON_JOKES = {
        "Які чити? Це просто крила виросли!",
        "Голуб не краде алмази, голуб шукає батон.",
        "Секрет успіху: курли-курли і втікай від кота.",
        "Мій X-Ray бачить лише крихти та вугілля!",
        "Адмін, не бань — я тестую кнопку F3!",
        "Поки інші б'ються, я дивлюся на хмари."
    };
    private static final String[] SPAM_LINES = {
        "§d[GolybCheat] §fКурли-курли, хто має хліб?",
        "§b[GolybCheat] §fЛокальний спам працює на 1000%!",
        "§a[GolybCheat] §fЦе бачиш тільки ти, сервер спить.",
        "§e[GolybCheat] §fНатисни Tab і спробуй $admin!"
    };
    private static final String[] PREFIX_TIPS = {
        "Current prefix is: \"$\" ($help)",
        "Спробуй: $admin або $cheater",
        "Напиши: $pigeon або $boom",
        "Сліпота 1000%: $fullbright"
    };
    private static final String[] MEME_PINGS = {
        "999999", "-1", "1 (NASA)", "777", "404", "1337"
    };
    private static final String[] MATRIX_CHARS = {
        "0", "1", "7", "9", "G", "L", "B", "C", "X", "R", "$", "#"
    };

    private static final int SCAN_RADIUS_XZ = 18;
    private static final int SCAN_RADIUS_Y = 12;
    private static final int MAX_STORED_ORES = 80;
    private static final int MAX_DRAWN_BOXES = 28;
    private static final DateTimeFormatter CLOCK_FMT = DateTimeFormatter.ofPattern("HH:mm:ss");

    private static final List<ModEntry> MODS = new ArrayList<>();
    private static final boolean[] COLLAPSED = new boolean[CATEGORIES.length];
    private static final float[] COL_EXPAND = new float[CATEGORIES.length];
    private static final List<OrePoint> SCANNED_ORES = new ArrayList<>();
    private static final List<TrackedPlayer> TRACKED_PLAYERS = new ArrayList<>();

    private static final List<ConfettiPiece> CONFETTI = new ArrayList<>();
    private static final List<MatrixDrop> MATRIX_DROPS = new ArrayList<>();
    private static final List<FlyingSprite> HUD_SPRITES = new ArrayList<>();
    private static final List<FloatingPopup> POPUPS = new ArrayList<>();
    private static final List<String> ADMIN_LOG = new ArrayList<>();
    private static final Random RANDOM = new Random();

    private static KeyBinding openGuiKey;
    private static boolean customTitleEnabled = true;
    private static boolean adminTabActive = false;
    private static String selectedPlayer = "GLOBAL";

    private static int tickCounter = 0;
    private static int scanCooldown = 0;
    private static int xrayMode = 0;
    private static int coalCount = 0;
    private static int redstoneCount = 0;
    private static int wingJumpCount = 0;
    private static int hotbarWaveSlot = 0;
    private static int hotbarWaveDir = 1;
    private static int buildPercent = 0;
    private static float fakeSpeedVal = 12.0f;
    private static int fakeCpsVal = 12;
    private static String safeBelowText = "Невідомо";
    private static int safeBelowDist = 0;

    // Стан для кнопки "Я ЧИТЕР!!!!"
    private static int cheaterSpamTicks = 0;
    private static boolean cheaterSpamGlobal = false;
    private static String cheaterSpamTarget = "";
    private static float cheaterBannerTimer = 0f;
    private static float globalShakeTimer = 0f;

    private static long lastHudFrameNs = System.nanoTime();
    private static String toastText = "";
    private static int toastColor = 0xFF55FFC8;
    private static float toastTimer = 0f;
    private static final float TOAST_MAX_TIME = 2.4f;

    private static String consoleOutput = "Введи $help або $admin для троль-панелі!";
    private static int consoleOutputColor = 0xFF7BE8FF;

    @Override
    public void onInitializeClient() {
        for (int i = 0; i < COL_EXPAND.length; i++) {
            COL_EXPAND[i] = 1f;
        }
        initModules();
        initMatrixDrops();
        pushAdminLog("Панель Golyb готова. Натисни [!] Я ЧИТЕР!!!!");

        openGuiKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key.golyb_cheat.menu",
            InputUtil.Type.KEYSYM,
            GLFW.GLFW_KEY_TAB,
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
                    refreshTrackedPlayers(client);
                    client.setScreen(new GolybClickGuiScreen(null));
                }
            }

            if (client.player == null || client.world == null) {
                SCANNED_ORES.clear();
                coalCount = 0;
                redstoneCount = 0;
                return;
            }

            tickCounter++;
            if (tickCounter % 20 == 0 || TRACKED_PLAYERS.isEmpty()) {
                refreshTrackedPlayers(client);
            }

            // Спам-буря "Я ЧИТЕР!!!!" працює навіть коли меню відкрите
            tickCheaterSpam(client);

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

            runActiveEffects(client);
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

            if (toastTimer > 0f) toastTimer = Math.max(0f, toastTimer - dt);
            if (globalShakeTimer > 0f) globalShakeTimer = Math.max(0f, globalShakeTimer - dt);
            if (cheaterBannerTimer > 0f) cheaterBannerTimer = Math.max(0f, cheaterBannerTimer - dt);

            for (ModEntry mod : MODS) {
                float target = mod.enabled ? 1f : 0f;
                mod.anim += (target - mod.anim) * Math.min(1f, dt * 11f);
                if (Math.abs(target - mod.anim) < 0.004f) mod.anim = target;
            }

            if (client.currentScreen instanceof GolybTitleScreen
                    || client.currentScreen instanceof GolybClickGuiScreen) {
                return;
            }

            int sw = context.getScaledWindowWidth();
            int sh = context.getScaledWindowHeight();
            TextRenderer tr = client.textRenderer;
            boolean disco = isEnabled("DiscoHud");

            if (isEnabled("RainbowFog")) {
                int r1 = hsbToArgb((timeSec * 0.18f) % 1f, 0.75f, 1f, 52);
                int r2 = hsbToArgb((timeSec * 0.18f + 0.42f) % 1f, 0.75f, 1f, 60);
                context.fillGradient(0, 0, sw, sh, r1, r2);
            }
            if (isEnabled("NightVision")) {
                renderNightVision(context, tr, sw, sh, timeSec);
            }
            if (isEnabled("MatrixRain")) {
                renderMatrixRain(context, tr, sw, sh, dt);
            }
            if (isEnabled("DrunkWalk")) {
                renderDrunkVignette(context, sw, sh, timeSec);
            }
            if (isEnabled("FakeSpeed")) {
                renderSpeedEffect(context, tr, sw, sh, timeSec);
            }
            if (isEnabled("BowPrank")) {
                renderSniperScope(context, client, tr, sw, sh, timeSec);
            }
            if (isEnabled("ZoomLabel")) {
                renderCameraFrame(context, client, tr, sw, sh, timeSec);
            }
            if (isEnabled("TrailGlow") || disco) {
                drawCornerGlow(context, sw, sh, disco ? timeSec * 3.5f : timeSec);
            }
            if (isEnabled("PanicShake") || globalShakeTimer > 0f) {
                int pulse = (int) (90 + 80 * Math.abs(Math.sin(timeSec * 18.0)));
                drawThickBorder(context, 0, 0, sw, sh, 4, withAlpha(0xFF2B4E, pulse));
            }

            if (isEnabled("Xray") && xrayMode != 3 && client.world != null) {
                renderOreEsp(context, client, tr, sw, sh, timeSec);
            }

            if (isEnabled("LaserEyes")) {
                renderLaserEyes(context, sw, sh, timeSec);
            }
            if (isEnabled("Fly")) {
                renderPigeonWings(context, sw, sh, timeSec);
            }
            if (isEnabled("Crosshair") || isEnabled("KillAura")) {
                renderCustomCrosshair(context, sw, sh, timeSec, isEnabled("KillAura"));
            }
            if (isEnabled("PigeonGuard")) {
                renderPigeonGuard(context, sw, sh, timeSec);
            }
            if (isEnabled("FakeCPS")) {
                renderFakeCps(context, tr, sw, sh, timeSec);
            }

            updateAndRenderConfetti(context, sw, sh, dt);
            updateAndRenderHudSprites(context, sw, sh, dt, timeSec);
            updateAndRenderPopups(context, tr, dt);

            renderWatermark(context, client, tr, timeSec, disco);
            renderArrayList(context, tr, sw, sh, timeSec, disco);

            int leftY = 26;
            if (isEnabled("SkinFlex")) leftY = renderSkinFlexCard(context, client, tr, 6, leftY, timeSec);
            if (isEnabled("CloudWatch")) leftY = renderCloudWatch(context, client, tr, 6, leftY, timeSec);
            if (isEnabled("SunCheck")) renderSunCheck(context, client, tr, 6, leftY, timeSec);

            int centerTopY = 6;
            if (isEnabled("AntiSleep")) centerTopY = renderAntiSleepBanner(context, tr, sw, centerTopY, timeSec);
            if (isEnabled("SafePigeon")) centerTopY = renderSafePigeonBar(context, tr, sw, centerTopY, timeSec);
            if (isEnabled("FakeBuild")) renderFakeBuildBar(context, tr, sw, centerTopY, timeSec);

            if (isEnabled("HeadBang")) renderHeadBangVisualizer(context, tr, sw, sh, timeSec);
            if (isEnabled("FakeGodMode")) renderFakeGodBar(context, tr, sw, sh, timeSec);
            if (isEnabled("SpinBot")) renderSpinCompass(context, client, tr, sw, sh, timeSec);
            if (isEnabled("FakePrefix")) renderFakePrefix(context, tr, sh, timeSec);
            if (isEnabled("CoordsHud")) renderCoordsHud(context, client, tr, sh, timeSec);

            if ((isEnabled("Xray") || isEnabled("OreRadar")) && client.world != null) {
                renderOreRadar(context, client, tr, sw, sh, timeSec);
            }

            if (isEnabled("Fullbright")) {
                context.fill(0, 0, sw, sh, 0xFFFFFFFF);
                String hint = "Fullbright: БІЛИЙ ЕКРАН  •  Натисни Tab, щоб вимкнути";
                context.drawCenteredTextWithShadow(tr, hint, sw / 2, sh - 12, 0xFFB0B0B0);
            }

            if (cheaterBannerTimer > 0f) {
                renderCheaterBanner(context, tr, sw, timeSec);
            }

            if (toastTimer > 0f && !toastText.isEmpty()) {
                renderToast(context, tr, sw, sh, timeSec);
            }
        });
    }

    private static boolean isOwner(MinecraftClient client) {
        if (client == null || client.getSession() == null) return false;
        String nick = client.getSession().getUsername();
        return nick != null && nick.equalsIgnoreCase(OWNER_NICK);
    }

    private static String safePlayerName(PlayerListEntry entry) {
        if (entry == null) return "Player";
        try {
            Text disp = entry.getDisplayName();
            if (disp != null) {
                String s = disp.getString();
                if (s != null && !s.isBlank()) {
                    return s.replaceAll("§.", "").trim();
                }
            }
        } catch (Throwable ignored) {}
        try {
            Method gpMethod = entry.getClass().getMethod("getProfile");
            Object profile = gpMethod.invoke(entry);
            if (profile != null) {
                for (String mName : new String[]{"name", "getName"}) {
                    try {
                        Method nm = profile.getClass().getMethod(mName);
                        Object val = nm.invoke(profile);
                        if (val instanceof String s && !s.isBlank()) {
                            return s.trim();
                        }
                    } catch (Throwable ignored) {}
                }
            }
        } catch (Throwable ignored) {}
        return "Player";
    }

    private static void refreshTrackedPlayers(MinecraftClient client) {
        TRACKED_PLAYERS.clear();
        if (client == null) return;

        String myNick = (client.getSession() != null && client.getSession().getUsername() != null)
                ? client.getSession().getUsername() : OWNER_NICK;

        if (client.getNetworkHandler() != null) {
            Collection<PlayerListEntry> entries = client.getNetworkHandler().getPlayerList();
            if (entries != null) {
                for (PlayerListEntry e : entries) {
                    String name = safePlayerName(e);
                    if (name.isEmpty()) continue;
                    boolean dup = false;
                    for (TrackedPlayer tp : TRACKED_PLAYERS) {
                        if (tp.name.equalsIgnoreCase(name)) { dup = true; break; }
                    }
                    if (!dup) {
                        boolean selfOwner = name.equalsIgnoreCase(OWNER_NICK) || name.equalsIgnoreCase(myNick);
                        TRACKED_PLAYERS.add(new TrackedPlayer(name, name.equalsIgnoreCase(OWNER_NICK), false, selfOwner));
                    }
                }
            }
        }

        if (TRACKED_PLAYERS.isEmpty()) {
            TRACKED_PLAYERS.add(new TrackedPlayer(myNick, myNick.equalsIgnoreCase(OWNER_NICK), false, true));
        }

        // Якщо ти тестуєш сам (в одиночці або один на сервері), додаємо демо-ботів для перевірки панелі
        if (TRACKED_PLAYERS.size() == 1) {
            TRACKED_PLAYERS.add(new TrackedPlayer("Steve_Test", false, true, true));
            TRACKED_PLAYERS.add(new TrackedPlayer("Alex_Cheat", false, true, true));
            TRACKED_PLAYERS.add(new TrackedPlayer("Noob_Pigeon", false, true, true));
        }

        if (!selectedPlayer.equals("GLOBAL")) {
            boolean found = false;
            for (TrackedPlayer tp : TRACKED_PLAYERS) {
                if (tp.name.equalsIgnoreCase(selectedPlayer)) { found = true; break; }
            }
            if (!found) selectedPlayer = "GLOBAL";
        }
    }

    private static void pushAdminLog(String msg) {
        ADMIN_LOG.add(0, msg);
        while (ADMIN_LOG.size() > 5) {
            ADMIN_LOG.remove(ADMIN_LOG.size() - 1);
        }
    }

    private static void triggerCheaterStorm(MinecraftClient client, boolean global, String targetName) {
        cheaterSpamGlobal = global;
        cheaterSpamTarget = global ? "УСІ ГРАВЦІ" : targetName;
        cheaterSpamTicks = global ? 140 : 90;
        cheaterBannerTimer = global ? 7.5f : 5.0f;
        globalShakeTimer = 0.8f;

        if (global) {
            pushAdminLog("GLOBAL -> УСІ пишуть: Я ЧИТЕР!!!!");
            showToast("[!] УСІ: Я ЧИТЕР!!!!", 0xFFFF3358);
        } else {
            pushAdminLog(targetName + " -> пише: Я ЧИТЕР!!!!");
            showToast("[!] " + targetName + ": Я ЧИТЕР!!!!", 0xFFFF3358);
        }
        emitCheaterWave(client);
    }

    private static void stopCheaterStorm() {
        cheaterSpamTicks = 0;
        cheaterBannerTimer = 0f;
        POPUPS.clear();
        pushAdminLog("Спам Я ЧИТЕР!!!! зупинено.");
        showToast("Спам зупинено!", 0xFF55FFC8);
    }

    private static void tickCheaterSpam(MinecraftClient client) {
        if (cheaterSpamTicks <= 0) return;
        cheaterSpamTicks--;
        if (cheaterSpamTicks % 10 == 0) {
            emitCheaterWave(client);
        }
    }

    private static void emitCheaterWave(MinecraftClient client) {
        if (client == null || client.player == null) return;

        if (cheaterSpamGlobal) {
            int sent = 0;
            for (TrackedPlayer tp : TRACKED_PLAYERS) {
                if (sent >= 4) break;
                client.player.sendMessage(Text.of("§c§l<" + tp.name + "> §e§lЯ ЧИТЕР!!!!"), false);
                sent++;
            }
            if (POPUPS.size() < 26) {
                POPUPS.add(new FloatingPopup("Я ЧИТЕР!!!!",
                        0.18f + RANDOM.nextFloat() * 0.64f,
                        0.28f + RANDOM.nextFloat() * 0.45f,
                        RANDOM.nextBoolean() ? 0xFFFF3358 : 0xFFFFD166));
            }
        } else {
            client.player.sendMessage(Text.of("§c§l<" + cheaterSpamTarget + "> §e§lЯ ЧИТЕР!!!!"), false);
            if (POPUPS.size() < 26) {
                POPUPS.add(new FloatingPopup(cheaterSpamTarget + ": Я ЧИТЕР!!!!",
                        0.25f + RANDOM.nextFloat() * 0.5f,
                        0.32f + RANDOM.nextFloat() * 0.35f,
                        0xFFFF4D6D));
            }
        }
    }

    private static void runAdminTargetAction(MinecraftClient client, int actionIdx) {
        String tgt = selectedPlayer.equals("GLOBAL") ? OWNER_NICK : selectedPlayer;
        switch (actionIdx) {
            case 0 -> triggerCheaterStorm(client, false, tgt);
            case 1 -> {
                toggleNamed("SpinBot");
                pushAdminLog(tgt + " -> SpinBot: " + (isEnabled("SpinBot") ? "ON" : "OFF"));
            }
            case 2 -> {
                spawnFlock(6);
                pushAdminLog(tgt + " -> атакований зграєю голубів!");
                if (client.player != null) {
                    client.player.sendMessage(Text.of("§b[Golyb Admin] §fНа §e" + tgt + " §fвипущено зграю голубів!"), false);
                }
                showToast(tgt + ": Зграя голубів!", 0xFF55FFC8);
            }
            case 3 -> {
                globalShakeTimer = 1.4f;
                pushAdminLog(tgt + " -> ФЕЙК БУМ!");
                if (client.player != null) {
                    client.player.sendMessage(Text.of("§c[Golyb Admin] §fБАБАХ біля §e" + tgt + " §f(жарт, усе ціле)!"), false);
                }
                showToast(tgt + ": БАБАХ!", 0xFFFF4D6D);
            }
            case 4 -> {
                for (int i = 0; i < 6; i++) {
                    if (HUD_SPRITES.size() > 26) HUD_SPRITES.remove(0);
                    HUD_SPRITES.add(new FlyingSprite(1, -0.05f - i * 0.06f, 0.2f + RANDOM.nextFloat() * 0.55f, 0.28f, RANDOM.nextFloat() * 6f));
                }
                pushAdminLog(tgt + " -> Дощ батонів!");
                showToast(tgt + ": Дощ батонів!", 0xFFFFC93C);
            }
            case 5 -> {
                toggleNamed("Fullbright");
                pushAdminLog(tgt + " -> Білий екран: " + (isEnabled("Fullbright") ? "ON" : "OFF"));
            }
            case 6 -> {
                toggleNamed("Confetti");
                pushAdminLog(tgt + " -> Конфетті: " + (isEnabled("Confetti") ? "ON" : "OFF"));
            }
        }
    }

    private static void runAdminGlobalAction(MinecraftClient client, int actionIdx) {
        switch (actionIdx) {
            case 0 -> triggerCheaterStorm(client, true, "УСІ");
            case 1 -> stopCheaterStorm();
            case 2 -> {
                ModEntry f = findMod("Fly");
                if (f != null) f.enabled = true;
                ModEntry w = findMod("WingJump");
                if (w != null) w.enabled = true;
                pushAdminLog("GLOBAL -> УСІ стрибають як голуби!");
                if (client.player != null) {
                    client.player.sendMessage(Text.of("§b[GLOBAL] §fУСІ гравці з модом махають крилами!"), false);
                }
                showToast("GLOBAL: Стрибок голуба!", 0xFF7BE8FF);
            }
            case 3 -> {
                globalShakeTimer = 2.0f;
                pushAdminLog("GLOBAL -> БАБАХ НА ВСІХ!");
                if (client.player != null) {
                    client.player.sendMessage(Text.of("§c§l[GLOBAL] §fМАСОВИЙ БУМ! (жарт, сервер цілий)"), false);
                }
                showToast("GLOBAL: БАБАХ!!", 0xFFFF3358);
            }
            case 4 -> {
                ModEntry d = findMod("DiscoHud");
                ModEntry c = findMod("Confetti");
                if (d != null) d.enabled = true;
                if (c != null) c.enabled = true;
                pushAdminLog("GLOBAL -> Диско + Конфетті!");
                showToast("GLOBAL: Диско-вечірка!", 0xFFFF77E9);
            }
            case 5 -> {
                spawnFlock(12);
                pushAdminLog("GLOBAL -> Випущено 12 голубів!");
                if (client.player != null) {
                    client.player.sendMessage(Text.of("§f[GLOBAL] §bКУРЛИ-КУРЛИ! 12 голубів на небі!"), false);
                }
                showToast("GLOBAL: 12 голубів!", 0xFF55FFC8);
            }
            case 6 -> {
                stopCheaterStorm();
                for (ModEntry m : MODS) m.enabled = false;
                globalShakeTimer = 0f;
                pushAdminLog("GLOBAL -> Усі модулі й тролі вимкнено.");
                showToast("УСІ ЕФЕКТИ ВИМКНЕНО", 0xFFFF8FAB);
            }
        }
    }

    private static void initModules() {
        MODS.clear();

        // Misc (7)
        addMod("Misc", "PigeonSound", "Запускає літаючих голубів і курликання в рядок");
        addMod("Misc", "FakePrefix", "Показує ретро-підказки команд із префіксом $");
        addMod("Misc", "MemePing", "Замінює пінг у шапці на мемні числа");
        addMod("Misc", "AutoJoke", "Пише тобі в чат свіжі жарти про голубів");
        addMod("Misc", "DiscoHud", "Вмикає швидку диско-підсвітку всього HUD");
        addMod("Misc", "Spammer", "Локально спамить мемними повідомленнями в чат");
        addMod("Misc", "Confetti", "Запускає райдужний дощ конфетті на екран");

        // Movement (7)
        addMod("Movement", "Fly", "Підстрибує, киває й малює крила голуба по боках");
        addMod("Movement", "FakeSpeed", "Додає лінії швидкості й шалений спідометр");
        addMod("Movement", "SafePigeon", "Показує, який блок і як глибоко під ногами");
        addMod("Movement", "WingJump", "Сам підстрибує на землі й рахує стрибки");
        addMod("Movement", "HeadBang", "Киває головою під фонк + еквалайзер BPM");
        addMod("Movement", "SpinBot", "Крутить камеру по колу + малює компас");
        addMod("Movement", "DrunkWalk", "Хитає камеру хвилями + фіолетова димка");

        // Render (7)
        addMod("Render", "Fullbright", "Заливає ВЕСЬ екран чисто білим фоном");
        addMod("Render", "Xray", "Підсвічує крізь стіни вугілля/редстоун + радар");
        addMod("Render", "XrayMode", "Клік — змінити: C+R / COAL / RED / AIR");
        addMod("Render", "OreRadar", "Окремий анімований радар руди у кутку");
        addMod("Render", "TrailGlow", "Неонові райдужні кутки по периметру екрана");
        addMod("Render", "NightVision", "Зелений візор приладу нічного бачення");
        addMod("Render", "Crosshair", "Обертовий RGB-приціл у центрі екрана");

        // Player (7)
        addMod("Player", "AutoTotem", "Випадково шукає тотем по всіх слотах хотбара");
        addMod("Player", "AutoBread", "Запускає літаючі батони й нагадує перекусити");
        addMod("Player", "AntiSleep", "Неоновий банер із часом: «Ще 5 хвилин!»");
        addMod("Player", "SkinFlex", "Стильна картка твого ніку з живим голубом");
        addMod("Player", "FakeGodMode", "Малює фейковий бар HP: 999999 / 999999");
        addMod("Player", "PanicShake", "Трясе камеру й блимає червоною рамкою");
        addMod("Player", "HotbarWave", "Робить плавну хвилю вибору слотів хотбара");

        // Combat (7)
        addMod("Combat", "KillAura", "Крутить yaw, махає рукою, малює приціл і вибачається");
        addMod("Combat", "NoCrit", "Махає руками й кидає на екран «ПРОМАХ! 0.0»");
        addMod("Combat", "PigeonGuard", "4 піксельні голуби охороняють центр екрана");
        addMod("Combat", "BowPrank", "Накладає фейковий снайперський приціл");
        addMod("Combat", "FakeCrits", "Стріляє зірочками «✦ КРИТ!» навколо прицілу");
        addMod("Combat", "LaserEyes", "Два неонові лазерні промені у центр екрана");
        addMod("Combat", "FakeCPS", "Показує космічний лічильник кліків CPS");

        // World (7)
        addMod("World", "CloudWatch", "Панель неба, висоти Y і плаваючих хмаринок");
        addMod("World", "FakeBuild", "Прогрес-бар побудови голубиного гнізда");
        addMod("World", "SunCheck", "Картка сонця або місяця за твоїм часом");
        addMod("World", "ZoomLabel", "Рамка кінокамери [REC ●] і ZOOM: 4.0x");
        addMod("World", "CoordsHud", "Неонові координати X/Y/Z і напрямок світу");
        addMod("World", "RainbowFog", "Плавна райдужна димка на весь екран");
        addMod("World", "MatrixRain", "Зелений цифровий дощ у стилі Матриці");
    }

    private static void initMatrixDrops() {
        MATRIX_DROPS.clear();
        for (int i = 0; i < 42; i++) {
            MATRIX_DROPS.add(new MatrixDrop(RANDOM.nextFloat(), RANDOM.nextFloat(),
                    0.18f + RANDOM.nextFloat() * 0.35f, RANDOM.nextInt(MATRIX_CHARS.length)));
        }
    }

    private static void addMod(String category, String name, String description) {
        MODS.add(new ModEntry(category, name, description));
    }

    private static ModEntry findMod(String name) {
        for (ModEntry mod : MODS) {
            if (mod.name.equalsIgnoreCase(name)) return mod;
        }
        return null;
    }

    private static boolean isEnabled(String name) {
        for (ModEntry mod : MODS) {
            if (mod.name.equals(name)) return mod.enabled;
        }
        return false;
    }

    private static void showToast(String text, int accentColor) {
        toastText = text;
        toastColor = accentColor;
        toastTimer = TOAST_MAX_TIME;
    }

    private static void spawnFlock(int count) {
        for (int i = 0; i < count; i++) {
            if (HUD_SPRITES.size() > 28) HUD_SPRITES.remove(0);
            HUD_SPRITES.add(new FlyingSprite(
                RANDOM.nextBoolean() ? 0 : 2,
                -0.05f - i * 0.04f,
                0.15f + RANDOM.nextFloat() * 0.6f,
                0.22f + RANDOM.nextFloat() * 0.25f,
                RANDOM.nextFloat() * 6.28f
            ));
        }
    }

    private static void executeConsoleCommand(String raw, MinecraftClient client) {
        String clean = raw == null ? "" : raw.trim();
        if (clean.startsWith("$")) clean = clean.substring(1).trim();
        if (clean.isEmpty()) return;

        String lower = clean.toLowerCase(Locale.ROOT);
        String[] parts = lower.split("\\s+");
        String cmd = parts[0];

        switch (cmd) {
            case "help" -> {
                consoleOutput = "Команди: $admin $cheater $stop $players $mega $off $fb $xray [coal|red|both|air] $pigeon $boom";
                consoleOutputColor = 0xFF7BE8FF;
            }
            case "admin" -> {
                adminTabActive = !adminTabActive;
                if (client != null) refreshTrackedPlayers(client);
                consoleOutput = adminTabActive ? "Відкрито панель ADMIN: " + OWNER_NICK : "Повернуто вкладку МОДУЛІ";
                consoleOutputColor = 0xFFFFD166;
            }
            case "cheater", "iamcheater" -> {
                if (client != null && !isOwner(client)) {
                    consoleOutput = "Доступ лише для ніку " + OWNER_NICK + "!";
                    consoleOutputColor = 0xFFFF4D6D;
                } else {
                    boolean global = selectedPlayer.equals("GLOBAL") || (parts.length >= 2 && parts[1].equals("all"));
                    triggerCheaterStorm(client, global, global ? "УСІ" : selectedPlayer);
                    consoleOutput = "Запущено бурю: Я ЧИТЕР!!!! (" + (global ? "GLOBAL" : selectedPlayer) + ")";
                    consoleOutputColor = 0xFFFF3358;
                }
            }
            case "stop" -> {
                stopCheaterStorm();
                consoleOutput = "Спам зупинено!";
                consoleOutputColor = 0xFF55FFC8;
            }
            case "players" -> {
                if (client != null) refreshTrackedPlayers(client);
                StringBuilder sb = new StringBuilder("Гравці: ");
                for (int i = 0; i < Math.min(5, TRACKED_PLAYERS.size()); i++) {
                    if (i > 0) sb.append(", ");
                    sb.append(TRACKED_PLAYERS.get(i).name);
                }
                consoleOutput = sb.toString();
                consoleOutputColor = 0xFF55FFC8;
            }
            case "list" -> {
                int on = 0;
                for (ModEntry m : MODS) if (m.enabled) on++;
                consoleOutput = "Увімкнено: " + on + " із " + (MODS.size() - 1) + " модулів";
                consoleOutputColor = 0xFF55FFC8;
            }
            case "off", "clear" -> {
                stopCheaterStorm();
                for (ModEntry m : MODS) m.enabled = false;
                consoleOutput = "Усі модулі та спам вимкнено!";
                consoleOutputColor = 0xFFFF8FAB;
                showToast("Вимкнено все", 0xFFFF8FAB);
            }
            case "reset" -> {
                stopCheaterStorm();
                for (ModEntry m : MODS) m.enabled = false;
                for (int i = 0; i < COLLAPSED.length; i++) COLLAPSED[i] = false;
                xrayMode = 0;
                selectedPlayer = "GLOBAL";
                consoleOutput = "Меню, категорії та X-Ray скинуто!";
                consoleOutputColor = 0xFF55FFC8;
            }
            case "mega" -> {
                String[] pack = {
                    "Confetti", "MatrixRain", "DiscoHud", "Crosshair",
                    "LaserEyes", "PigeonGuard", "TrailGlow", "FakeCPS",
                    "CoordsHud", "SkinFlex", "Xray"
                };
                for (String n : pack) {
                    ModEntry m = findMod(n);
                    if (m != null) m.enabled = true;
                }
                scanCooldown = 0;
                spawnFlock(5);
                consoleOutput = "МЕГА-КОМБО АКТИВОВАНО!";
                consoleOutputColor = 0xFF55FFC8;
                showToast("МЕГА-КОМБО УВІМКНЕНО!", 0xFF55FFC8);
            }
            case "fb", "fullbright", "white" -> {
                toggleNamed("Fullbright");
                consoleOutput = "Fullbright (білий екран): " + (isEnabled("Fullbright") ? "ON" : "OFF");
                consoleOutputColor = 0xFFFFFFFF;
            }
            case "fly" -> {
                toggleNamed("Fly");
                consoleOutput = "Fly: " + (isEnabled("Fly") ? "ON" : "OFF");
                consoleOutputColor = 0xFF7BE8FF;
            }
            case "matrix" -> {
                toggleNamed("MatrixRain");
                consoleOutput = "MatrixRain: " + (isEnabled("MatrixRain") ? "ON" : "OFF");
                consoleOutputColor = 0xFF55FF88;
            }
            case "confetti" -> {
                toggleNamed("Confetti");
                consoleOutput = "Confetti: " + (isEnabled("Confetti") ? "ON" : "OFF");
                consoleOutputColor = 0xFFFFC93C;
            }
            case "xray" -> {
                ModEntry xray = findMod("Xray");
                if (parts.length >= 2) {
                    String modeArg = parts[1];
                    if (modeArg.startsWith("c")) xrayMode = 1;
                    else if (modeArg.startsWith("r")) xrayMode = 2;
                    else if (modeArg.startsWith("a")) xrayMode = 3;
                    else xrayMode = 0;
                    if (xray != null) xray.enabled = true;
                    scanCooldown = 0;
                    consoleOutput = "X-Ray -> " + XRAY_MODES[xrayMode];
                    consoleOutputColor = XRAY_BADGE_COLORS[xrayMode];
                    showToast("X-Ray: " + XRAY_MODES[xrayMode], XRAY_BADGE_COLORS[xrayMode]);
                } else {
                    toggleNamed("Xray");
                    scanCooldown = 0;
                    consoleOutput = "X-Ray: " + (isEnabled("Xray") ? "ON (" + XRAY_BADGES[xrayMode] + ")" : "OFF");
                    consoleOutputColor = XRAY_BADGE_COLORS[xrayMode];
                }
            }
            case "pigeon" -> {
                spawnFlock(8);
                if (client != null && client.player != null) {
                    client.player.sendMessage(Text.of("§f[Голуб] §bКУРЛИ-КУРЛИ! Зграя вилетіла!"), false);
                }
                consoleOutput = "Випущено 8 бойових голубів!";
                consoleOutputColor = 0xFF55FFC8;
            }
            case "joke" -> {
                String joke = PIGEON_JOKES[RANDOM.nextInt(PIGEON_JOKES.length)];
                if (client != null && client.player != null) {
                    client.player.sendMessage(Text.of("§d[Жарт] §f" + joke), false);
                }
                consoleOutput = joke;
                consoleOutputColor = 0xFFFFC93C;
            }
            case "boom" -> {
                globalShakeTimer = 1.6f;
                consoleOutput = "БАБАХ!! (Жарт, усе ціле!)";
                consoleOutputColor = 0xFFFF4D6D;
                showToast("БАБАХ! (жарт)", 0xFFFF4D6D);
            }
            default -> {
                ModEntry direct = findMod(cmd);
                if (direct != null && !direct.name.equals("XrayMode")) {
                    direct.enabled = !direct.enabled;
                    consoleOutput = direct.name + " -> " + (direct.enabled ? "ON" : "OFF");
                    consoleOutputColor = direct.enabled ? 0xFF55FFC8 : 0xFFFF8FAB;
                    showToast(direct.name + (direct.enabled ? " — ON" : " — OFF"), consoleOutputColor);
                } else {
                    consoleOutput = "Невідома команда '$" + cmd + "'. Спробуй $help";
                    consoleOutputColor = 0xFFFF4D6D;
                }
            }
        }
    }

    private static void toggleNamed(String name) {
        ModEntry m = findMod(name);
        if (m != null) {
            m.enabled = !m.enabled;
            showToast(m.name + (m.enabled ? " — увімкнено!" : " — вимкнено"),
                    m.enabled ? 0xFF55FFC8 : 0xFFFF758F);
        }
    }

    // ===== Сканер руди та блоків під ногами =====

    private static void scanOres(MinecraftClient client) {
        if (client.player == null || client.world == null) return;
        if (xrayMode == 3) {
            SCANNED_ORES.clear();
            coalCount = 0;
            redstoneCount = 0;
            return;
        }

        double px = client.player.getX(), py = client.player.getY(), pz = client.player.getZ();
        int bx = (int) Math.floor(px), by = (int) Math.floor(py), bz = (int) Math.floor(pz);
        int minY = Math.max(-64, by - SCAN_RADIUS_Y), maxY = Math.min(319, by + SCAN_RADIUS_Y);

        boolean wantCoal = (xrayMode == 0 || xrayMode == 1);
        boolean wantRedstone = (xrayMode == 0 || xrayMode == 2);

        List<OrePoint> found = new ArrayList<>();
        int cCount = 0, rCount = 0;
        BlockPos.Mutable pos = new BlockPos.Mutable();

        for (int x = bx - SCAN_RADIUS_XZ; x <= bx + SCAN_RADIUS_XZ; x++) {
            for (int z = bz - SCAN_RADIUS_XZ; z <= bz + SCAN_RADIUS_XZ; z++) {
                for (int y = minY; y <= maxY; y++) {
                    pos.set(x, y, z);
                    Block block = client.world.getBlockState(pos).getBlock();
                    boolean isCoal = wantCoal && (block == Blocks.COAL_ORE || block == Blocks.DEEPSLATE_COAL_ORE);
                    boolean isRed = wantRedstone && (block == Blocks.REDSTONE_ORE || block == Blocks.DEEPSLATE_REDSTONE_ORE);
                    if (isCoal || isRed) {
                        double dx = (x + 0.5) - px, dy = (y + 0.5) - (py + 1.0), dz = (z + 0.5) - pz;
                        if (isCoal) cCount++; else rCount++;
                        found.add(new OrePoint(x, y, z, isRed, dx * dx + dy * dy + dz * dz));
                    }
                }
            }
        }

        found.sort(Comparator.comparingDouble(o -> o.distSq));
        SCANNED_ORES.clear();
        for (int i = 0; i < Math.min(MAX_STORED_ORES, found.size()); i++) {
            SCANNED_ORES.add(found.get(i));
        }
        coalCount = cCount;
        redstoneCount = rCount;
    }

    private static void updateSafeBelow(MinecraftClient client) {
        if (client.player == null || client.world == null) return;
        int bx = (int) Math.floor(client.player.getX());
        int by = (int) Math.floor(client.player.getY());
        int bz = (int) Math.floor(client.player.getZ());
        BlockPos.Mutable pos = new BlockPos.Mutable();

        for (int d = 1; d <= 12; d++) {
            int y = by - d;
            if (y < -64) break;
            pos.set(bx, y, bz);
            Block b = client.world.getBlockState(pos).getBlock();
            if (b != Blocks.AIR && b != Blocks.CAVE_AIR && b != Blocks.VOID_AIR) {
                safeBelowDist = d - 1;
                if (b == Blocks.WATER) safeBelowText = "ВОДА";
                else if (b == Blocks.LAVA) safeBelowText = "ЛАВА!!";
                else if (b == Blocks.GRASS_BLOCK) safeBelowText = "Трава";
                else if (b == Blocks.DIRT) safeBelowText = "Земля";
                else if (b == Blocks.STONE || b == Blocks.DEEPSLATE) safeBelowText = "Камінь";
                else if (b == Blocks.SAND) safeBelowText = "Пісок";
                else if (b == Blocks.BEDROCK) safeBelowText = "Бедрок";
                else if (b == Blocks.COAL_ORE || b == Blocks.DEEPSLATE_COAL_ORE) safeBelowText = "Вугільна руда!";
                else if (b == Blocks.REDSTONE_ORE || b == Blocks.DEEPSLATE_REDSTONE_ORE) safeBelowText = "Редстоун!";
                else safeBelowText = "Твердий блок";
                return;
            }
        }
        safeBelowDist = 12;
        safeBelowText = "БЕЗОДНЯ!!";
    }

    private static void runActiveEffects(MinecraftClient client) {
        if (client.player == null) return;

        if (isEnabled("Fly") && tickCounter % 24 == 0) {
            if (client.player.isOnGround()) client.player.jump();
            client.player.setPitch((float) (Math.sin(tickCounter * 0.25) * 18));
            client.player.sendMessage(Text.of("§b[Fly] §fМахаю крилами як голуб!"), true);
        }
        if (isEnabled("WingJump") && tickCounter % 12 == 0 && client.player.isOnGround()) {
            client.player.jump();
            wingJumpCount++;
            if (HUD_SPRITES.size() < 24) {
                HUD_SPRITES.add(new FlyingSprite(2, 0.1f + RANDOM.nextFloat() * 0.8f, 0.85f, 0.08f, RANDOM.nextFloat() * 6f));
            }
        }
        if (isEnabled("FakeSpeed")) {
            fakeSpeedVal = 240f + (float) Math.sin(tickCounter * 0.2) * 180f;
            if (tickCounter % 60 == 0) {
                client.player.sendMessage(Text.of("§a[FakeSpeed] §fШвидкість " + Math.round(fakeSpeedVal) + " км/год (у голові)!"), true);
            }
        }
        if (isEnabled("HeadBang")) {
            client.player.setPitch(clamp((float) Math.sin(tickCounter * 0.65) * 24f, -75f, 75f));
        }
        if (isEnabled("SpinBot")) {
            client.player.setYaw(client.player.getYaw() + 26f);
        }
        if (isEnabled("DrunkWalk")) {
            client.player.setYaw(client.player.getYaw() + (float) Math.sin(tickCounter * 0.14) * 3.8f);
            client.player.setPitch(clamp(client.player.getPitch() + (float) Math.cos(tickCounter * 0.11) * 1.6f, -80f, 80f));
        }
        if (isEnabled("SafePigeon") && tickCounter % 5 == 0) updateSafeBelow(client);

        if (isEnabled("AutoTotem") && tickCounter % 22 == 0) {
            int newSlot = RANDOM.nextInt(9);
            client.player.getInventory().setSelectedSlot(newSlot);
            client.player.sendMessage(Text.of("§e[АвтоТотем] §fШукаю тотем у слоті " + (newSlot + 1) + "..."), true);
        }
        if (isEnabled("HotbarWave") && tickCounter % 5 == 0) {
            client.player.getInventory().setSelectedSlot(hotbarWaveSlot);
            hotbarWaveSlot += hotbarWaveDir;
            if (hotbarWaveSlot >= 8) { hotbarWaveSlot = 8; hotbarWaveDir = -1; }
            if (hotbarWaveSlot <= 0) { hotbarWaveSlot = 0; hotbarWaveDir = 1; }
        }
        if (isEnabled("AutoBread") && tickCounter % 65 == 0) {
            if (HUD_SPRITES.size() < 24) {
                HUD_SPRITES.add(new FlyingSprite(1, -0.05f, 0.25f + RANDOM.nextFloat() * 0.45f, 0.26f, RANDOM.nextFloat() * 6f));
            }
            client.player.sendMessage(Text.of("§6[Хліб] §fЗнайди батон, голубе!"), true);
        }
        if (isEnabled("PanicShake") || globalShakeTimer > 0f) {
            client.player.setYaw(client.player.getYaw() + (RANDOM.nextFloat() - 0.5f) * 14f);
            client.player.setPitch(clamp(client.player.getPitch() + (RANDOM.nextFloat() - 0.5f) * 9f, -85f, 85f));
        }

        if (isEnabled("KillAura") && tickCounter % 14 == 0) {
            client.player.setYaw(client.player.getYaw() + 45f);
            client.player.swingHand(Hand.MAIN_HAND);
            client.player.sendMessage(Text.of("§c[Кіллаура] §fЯ не влучив, вибач!"), true);
        }
        if (isEnabled("NoCrit") && tickCounter % 12 == 0) {
            client.player.swingHand(RANDOM.nextBoolean() ? Hand.MAIN_HAND : Hand.OFF_HAND);
            if (POPUPS.size() < 22) {
                POPUPS.add(new FloatingPopup(RANDOM.nextBoolean() ? "ПРОМАХ!" : "0.0 ❤",
                        0.42f + RANDOM.nextFloat() * 0.16f, 0.40f + RANDOM.nextFloat() * 0.15f, 0xFFFF6B81));
            }
        }
        if (isEnabled("FakeCrits") && tickCounter % 9 == 0) {
            if (POPUPS.size() < 22) {
                POPUPS.add(new FloatingPopup(RANDOM.nextBoolean() ? "✦ КРИТ 0.00!" : "★ КРИТИЧНИЙ ПРОМАХ!",
                        0.35f + RANDOM.nextFloat() * 0.3f, 0.38f + RANDOM.nextFloat() * 0.18f, 0xFFFFD166));
            }
        }
        if (isEnabled("FakeCPS") && tickCounter % 4 == 0) fakeCpsVal = 40 + RANDOM.nextInt(960);

        if (isEnabled("PigeonSound") && tickCounter % 50 == 0) {
            if (HUD_SPRITES.size() < 24) {
                HUD_SPRITES.add(new FlyingSprite(0, -0.05f, 0.2f + RANDOM.nextFloat() * 0.55f, 0.3f, RANDOM.nextFloat() * 6f));
            }
            client.player.sendMessage(Text.of("§f[Голуб] §bКурли-курли! Гур-гур!"), true);
        }
        if (isEnabled("AutoJoke") && tickCounter % 110 == 0) {
            client.player.sendMessage(Text.of("§d[GolybCheat] §f" + PIGEON_JOKES[RANDOM.nextInt(PIGEON_JOKES.length)]), false);
        }
        if (isEnabled("Spammer") && tickCounter % 45 == 0) {
            client.player.sendMessage(Text.of(SPAM_LINES[RANDOM.nextInt(SPAM_LINES.length)]), false);
        }
        if (isEnabled("Xray") && tickCounter % 45 == 0) {
            if (xrayMode == 3) {
                client.player.sendMessage(Text.of("§8[Ікс-Рей] §7Бачу багато повітря... руди втекли!"), true);
            } else {
                client.player.sendMessage(
                    Text.of("§b[Ікс-Рей: " + XRAY_BADGES[xrayMode] + "] §fВугілля: §e" + coalCount + " §f| Редстоун: §c" + redstoneCount),
                    true
                );
            }
        }
        if (isEnabled("FakeBuild") && tickCounter % 3 == 0) {
            buildPercent++;
            if (buildPercent > 100) {
                buildPercent = 0;
                client.player.sendMessage(Text.of("§6[Гніздо] §fГотово на 100%! Кіт зламав — будую заново!"), true);
            }
        }
    }

    // ===== Рендер ефектів HUD =====

    private static void renderCheaterBanner(DrawContext ctx, TextRenderer tr, int sw, float timeSec) {
        boolean flash = Math.sin(timeSec * 18.0) > 0;
        String text = "[!] " + (cheaterSpamGlobal ? "УСІ" : cheaterSpamTarget) + ": Я ЧИТЕР!!!! [!]";
        int w = tr.getWidth(text) + 22;
        int x = (sw - w) / 2;
        int y = 26;
        ctx.fill(x, y, x + w, y + 18, flash ? 0xE6C8102E : 0xE61F0714);
        drawRectBorder(ctx, x, y, w, 18, flash ? 0xFFFFD166 : 0xFFFF3358);
        ctx.drawCenteredTextWithShadow(tr, text, sw / 2, y + 5, 0xFFFFFFFF);
    }

    private static void renderNightVision(DrawContext ctx, TextRenderer tr, int sw, int sh, float timeSec) {
        ctx.fill(0, 0, sw, sh, 0x3820FF65);
        for (int y = 0; y < sh; y += 6) ctx.fill(0, y, sw, y + 1, 0x1A003311);
        drawCornerBrackets(ctx, 10, 10, sw - 20, sh - 20, 26, 0xCC44FF88);
        String badge = "NVG: ACTIVE  [BAT " + (88 + (int) (Math.sin(timeSec) * 11)) + "%]";
        ctx.drawTextWithShadow(tr, badge, sw / 2 - tr.getWidth(badge) / 2, sh - 36, 0xFF77FF99);
    }

    private static void renderMatrixRain(DrawContext ctx, TextRenderer tr, int sw, int sh, float dt) {
        for (MatrixDrop d : MATRIX_DROPS) {
            d.y += d.speed * dt;
            if (d.y > 1.15f) { d.y = -0.15f; d.x = RANDOM.nextFloat(); }
            int px = Math.round(d.x * sw);
            int headY = Math.round(d.y * sh);
            for (int t = 0; t < 6; t++) {
                int cy = headY - t * 9;
                if (cy < -10 || cy > sh + 10) continue;
                int alpha = Math.max(25, 220 - t * 34);
                ctx.drawTextWithShadow(tr, MATRIX_CHARS[(d.charIdx + t) % MATRIX_CHARS.length], px, cy,
                        t == 0 ? withAlpha(0xD8FFE0, alpha) : withAlpha(0x28FF6B, alpha));
            }
        }
    }

    private static void renderDrunkVignette(DrawContext ctx, int sw, int sh, float timeSec) {
        int a = (int) (45 + 30 * Math.abs(Math.sin(timeSec * 2.5)));
        ctx.fill(0, 0, sw, sh, hsbToArgb((timeSec * 0.1f + 0.78f) % 1f, 0.8f, 0.9f, a));
        drawThickBorder(ctx, 0, 0, sw, sh, 8, withAlpha(0xB84DFF, a + 40));
    }

    private static void renderSpeedEffect(DrawContext ctx, TextRenderer tr, int sw, int sh, float timeSec) {
        int cx = sw / 2, cy = sh / 2;
        for (int i = 0; i < 16; i++) {
            double ang = (i * Math.PI * 2.0 / 16.0) + timeSec * 1.4;
            float r1 = 80f + ((timeSec * 180f + i * 25f) % 120f);
            drawLine(ctx,
                cx + (int) Math.round(Math.cos(ang) * r1), cy + (int) Math.round(Math.sin(ang) * r1),
                cx + (int) Math.round(Math.cos(ang) * (r1 + 38f)), cy + (int) Math.round(Math.sin(ang) * (r1 + 38f)),
                1, 0x8855FFC8);
        }
        String spd = "SPEED: " + Math.round(fakeSpeedVal) + " km/h";
        int bw = tr.getWidth(spd) + 14;
        ctx.fill(cx - bw / 2, sh - 96, cx + bw / 2, sh - 82, 0xCC130A26);
        drawRectBorder(ctx, cx - bw / 2, sh - 96, bw, 14, 0xFF55FFC8);
        ctx.drawTextWithShadow(tr, spd, cx - bw / 2 + 7, sh - 93, 0xFF55FFC8);
    }

    private static void renderSniperScope(DrawContext ctx, MinecraftClient client, TextRenderer tr,
                                          int sw, int sh, float timeSec) {
        int pad = Math.min(sw, sh) / 6;
        ctx.fill(0, 0, pad, sh, 0xCC06030C);
        ctx.fill(sw - pad, 0, sw, sh, 0xCC06030C);
        ctx.fill(pad, 0, sw - pad, pad / 2, 0xCC06030C);
        ctx.fill(pad, sh - pad / 2, sw - pad, sh, 0xCC06030C);
        ctx.fill(pad, sh / 2, sw - pad, sh / 2 + 1, 0xCC55FFC8);
        ctx.fill(sw / 2, pad / 2, sw / 2 + 1, sh - pad / 2, 0xCC55FFC8);
        drawRectBorder(ctx, pad, pad / 2, sw - pad * 2, sh - pad, 0xAAFF4D6D);
        ctx.drawTextWithShadow(tr, "TARGET: ПОВІТРЯ (999м)", pad + 8, pad / 2 + 6, 0xFFFF758F);
        ctx.drawTextWithShadow(tr, "LOCK: " + (Math.sin(timeSec * 8) > 0 ? "● READY" : "○ SCAN"),
                sw - pad - 76, pad / 2 + 6, 0xFF55FFC8);
    }

    private static void renderCameraFrame(DrawContext ctx, MinecraftClient client, TextRenderer tr,
                                          int sw, int sh, float timeSec) {
        drawCornerBrackets(ctx, 18, 18, sw - 36, sh - 36, 22, 0xFFFFFFFF);
        String rec = (Math.sin(timeSec * 5.0) > 0 ? "§c● " : "§8● ") + "§fREC  [ZOOM 4.0x]";
        ctx.drawTextWithShadow(tr, rec, 26, 26, 0xFFFFFFFF);
        String res = client.getCurrentFps() + " FPS  •  1080p GOLYB-CAM";
        ctx.drawTextWithShadow(tr, res, sw - tr.getWidth(res) - 26, sh - 28, 0xFFD9C9FF);
    }

    private static void renderLaserEyes(DrawContext ctx, int sw, int sh, float timeSec) {
        int col1 = hsbToArgb((timeSec * 0.8f) % 1f, 0.85f, 1f, 210);
        drawLine(ctx, 0, sh, sw / 2, sh / 2, 3, col1);
        drawLine(ctx, sw, sh, sw / 2, sh / 2, 3, col1);
        drawLine(ctx, 0, sh, sw / 2, sh / 2, 1, 0xCCFFFFFF);
        drawLine(ctx, sw, sh, sw / 2, sh / 2, 1, 0xCCFFFFFF);
    }

    private static void renderPigeonWings(DrawContext ctx, int sw, int sh, float timeSec) {
        int ly = sh / 2 - 20 + (int) Math.round(Math.sin(timeSec * 12.0) * 14.0);
        ctx.fill(10, ly, 42, ly + 8, 0xCCDCE9FF);
        ctx.fill(16, ly + 8, 36, ly + 15, 0xB89DB7F0);
        ctx.fill(22, ly + 15, 32, ly + 20, 0xAA7B96D9);
        ctx.fill(sw - 42, ly, sw - 10, ly + 8, 0xCCDCE9FF);
        ctx.fill(sw - 36, ly + 8, sw - 16, ly + 15, 0xB89DB7F0);
        ctx.fill(sw - 32, ly + 15, sw - 22, ly + 20, 0xAA7B96D9);
    }

    private static void renderCustomCrosshair(DrawContext ctx, int sw, int sh, float timeSec, boolean combat) {
        int cx = sw / 2, cy = sh / 2;
        int gap = 5 + Math.max(0, (int) (Math.sin(timeSec * 8.0) * 3.0));
        int len = 8;
        int col = combat ? 0xFFFF3358 : hsbToArgb((timeSec * 0.45f) % 1f, 0.8f, 1f, 255);
        ctx.fill(cx - gap - len, cy, cx - gap, cy + 1, col);
        ctx.fill(cx + gap + 1, cy, cx + gap + 1 + len, cy + 1, col);
        ctx.fill(cx, cy - gap - len, cx + 1, cy - gap, col);
        ctx.fill(cx, cy + gap + 1, cx + 1, cy + gap + 1 + len, col);
        if (combat) drawCornerBrackets(ctx, cx - 16, cy - 16, 32, 32, 6, 0xFFFF3358);
    }

    private static void renderPigeonGuard(DrawContext ctx, int sw, int sh, float timeSec) {
        int frame = (int) (timeSec * 6f) % 2;
        for (int i = 0; i < 4; i++) {
            double ang = timeSec * 2.2 + i * (Math.PI * 0.5);
            drawPixelPigeon(ctx, sw / 2 + (int) Math.round(Math.cos(ang) * 42) - 4,
                    sh / 2 + (int) Math.round(Math.sin(ang) * 28) - 4, 1, frame);
        }
    }

    private static void renderFakeCps(DrawContext ctx, TextRenderer tr, int sw, int sh, float timeSec) {
        ctx.drawCenteredTextWithShadow(tr, "CPS: " + fakeCpsVal, sw / 2, sh / 2 + 22,
                hsbToArgb((timeSec * 0.6f) % 1f, 0.7f, 1f, 255));
    }

    private static int renderSkinFlexCard(DrawContext ctx, MinecraftClient client, TextRenderer tr, int x, int y, float timeSec) {
        String nick = (client.getSession() != null && client.getSession().getUsername() != null)
                ? client.getSession().getUsername() : OWNER_NICK;
        String line1 = isOwner(client) ? "★ ADMIN GOLYB ★" : "★ PRO GOLYB ★";
        String line2 = "Нік: " + nick;
        int w = Math.max(tr.getWidth(line1), tr.getWidth(line2)) + 28;
        ctx.fill(x, y, x + w, y + 24, 0xC8180B30);
        drawAnimatedNeonBorder(ctx, x, y, w, 24, timeSec * 0.5f, 240);
        drawPixelPigeon(ctx, x + 4, y + 5, 2, (int) (timeSec * 6f) % 2);
        ctx.drawTextWithShadow(tr, line1, x + 22, y + 3, 0xFFFFC93C);
        ctx.drawTextWithShadow(tr, line2, x + 22, y + 13, 0xFF55FFC8);
        return y + 28;
    }

    private static int renderCloudWatch(DrawContext ctx, MinecraftClient client, TextRenderer tr, int x, int y, float timeSec) {
        int alt = client.player != null ? (int) Math.floor(client.player.getY()) : 0;
        String status = alt >= 190 ? "ВИЩЕ ХМАР!" : (alt >= 64 ? "Небо ясне" : "Під землею");
        String text = "Y=" + alt + " • " + status;
        int w = tr.getWidth(text) + 12;
        ctx.fill(x, y, x + w, y + 14, 0xBA1A2347);
        drawRectBorder(ctx, x, y, w, 14, 0xFF8EC5FF);
        ctx.drawTextWithShadow(tr, text, x + 6, y + 3, 0xFFD9EEFF);
        return y + 18;
    }

    private static void renderSunCheck(DrawContext ctx, MinecraftClient client, TextRenderer tr, int x, int y, float timeSec) {
        int hr = LocalTime.now().getHour();
        boolean day = hr >= 6 && hr < 20;
        String txt = (day ? "☀ ДЕНЬ" : "☾ НІЧ") + " • " + LocalTime.now().format(CLOCK_FMT);
        int w = tr.getWidth(txt) + 12;
        ctx.fill(x, y, x + w, y + 14, 0xBA24133D);
        drawRectBorder(ctx, x, y, w, 14, day ? 0xFFFFD166 : 0xFFA282E3);
        ctx.drawTextWithShadow(tr, txt, x + 6, y + 3, day ? 0xFFFFE599 : 0xFFD9CCFF);
    }

    private static int renderAntiSleepBanner(DrawContext ctx, TextRenderer tr, int sw, int y, float timeSec) {
        String txt = LocalTime.now().format(CLOCK_FMT) + " — ЧАС СПАТИ? НІ, ЩЕ 5 ХВИЛИН!";
        int w = tr.getWidth(txt) + 14;
        ctx.fill((sw - w) / 2, y, (sw + w) / 2, y + 14, 0xCC1E0938);
        drawRectBorder(ctx, (sw - w) / 2, y, w, 14, hsbToArgb((timeSec * 0.7f) % 1f, 0.75f, 1f, 255));
        ctx.drawCenteredTextWithShadow(tr, txt, sw / 2, y + 3, 0xFFFFFFFF);
        return y + 18;
    }

    private static int renderSafePigeonBar(DrawContext ctx, TextRenderer tr, int sw, int y, float timeSec) {
        boolean danger = safeBelowText.contains("ЛАВА") || safeBelowText.contains("БЕЗОДНЯ");
        String txt = "⚠ Під тобою (" + safeBelowDist + "м): " + safeBelowText;
        int w = tr.getWidth(txt) + 14;
        int accent = danger ? 0xFFFF3358 : 0xFF55FFC8;
        ctx.fill((sw - w) / 2, y, (sw + w) / 2, y + 14, 0xCC130A26);
        drawRectBorder(ctx, (sw - w) / 2, y, w, 14, accent);
        ctx.drawCenteredTextWithShadow(tr, txt, sw / 2, y + 3, accent);
        return y + 18;
    }

    private static void renderFakeBuildBar(DrawContext ctx, TextRenderer tr, int sw, int y, float timeSec) {
        int w = 156, x = (sw - w) / 2;
        ctx.fill(x, y, x + w, y + 14, 0xCC130A26);
        ctx.fill(x + 1, y + 1, x + 1 + Math.round((w - 2) * (buildPercent / 100f)), y + 13, 0xAA28D6A5);
        drawRectBorder(ctx, x, y, w, 14, 0xFF55FFC8);
        ctx.drawCenteredTextWithShadow(tr, "Гніздо голуба: " + buildPercent + "%", sw / 2, y + 3, 0xFFFFFFFF);
    }

    private static void renderHeadBangVisualizer(DrawContext ctx, TextRenderer tr, int sw, int sh, float timeSec) {
        int cx = sw / 2, by = sh - 114, bars = 12, sx = cx - (bars * 6) / 2;
        for (int i = 0; i < bars; i++) {
            int bh = 4 + (int) (Math.abs(Math.sin(timeSec * 12.0 + i * 0.6)) * 14.0);
            ctx.fill(sx + i * 6, by + 16 - bh, sx + i * 6 + 4, by + 16,
                    hsbToArgb((timeSec * 0.4f + i * 0.05f) % 1f, 0.8f, 1f, 220));
        }
        ctx.drawCenteredTextWithShadow(tr, "♪ PHONK 140 BPM ♪", cx, by - 9, 0xFFFF77E9);
    }

    private static void renderFakeGodBar(DrawContext ctx, TextRenderer tr, int sw, int sh, float timeSec) {
        int w = 166, x = (sw - w) / 2, y = sh - 78;
        ctx.fill(x, y, x + w, y + 14, 0xCC240B1A);
        ctx.fill(x + 1, y + 1, x + w - 1, y + 13, 0xCCF5335E);
        drawRectBorder(ctx, x, y, w, 14, 0xFFFFD166);
        ctx.drawCenteredTextWithShadow(tr, "❤ HP: 999999 / 999999 (ГОЛУБ-БОГ)", sw / 2, y + 3, 0xFFFFFFFF);
    }

    private static void renderSpinCompass(DrawContext ctx, MinecraftClient client, TextRenderer tr, int sw, int sh, float timeSec) {
        int deg = (int) (((client.player != null ? client.player.getYaw() : 0f) % 360f + 360f) % 360f);
        String txt = "↻ SPIN: " + deg + "°";
        ctx.drawTextWithShadow(tr, txt, sw - tr.getWidth(txt) - 10,
                (isEnabled("Xray") || isEnabled("OreRadar")) ? sh - 110 : sh - 22,
                hsbToArgb((timeSec * 0.9f) % 1f, 0.7f, 1f, 255));
    }

    private static void renderFakePrefix(DrawContext ctx, TextRenderer tr, int sh, float timeSec) {
        int idx = ((int) (timeSec / 3.5f)) % PREFIX_TIPS.length;
        int y = isEnabled("CoordsHud") ? sh - 46 : sh - 26;
        ctx.drawTextWithShadow(tr, "TPS: 20.0  •  " + PREFIX_TIPS[idx], 6, y, 0xFF55FFC8);
        ctx.drawTextWithShadow(tr, "Tab -> $admin / $cheater", 6, y + 10, 0xFFB89BF5);
    }

    private static void renderCoordsHud(DrawContext ctx, MinecraftClient client, TextRenderer tr, int sh, float timeSec) {
        if (client.player == null) return;
        String txt = String.format(Locale.ROOT, "X:%.0f  Y:%.0f  Z:%.0f  [%s]",
                client.player.getX(), client.player.getY(), client.player.getZ(), getFacing(client.player.getYaw()));
        int w = tr.getWidth(txt) + 12, y = sh - 22;
        ctx.fill(6, y, 6 + w, y + 14, 0xC8140928);
        drawRectBorder(ctx, 6, y, w, 14, 0xFF7BE8FF);
        ctx.drawTextWithShadow(tr, txt, 12, y + 3, 0xFFFFFFFF);
    }

    private static String getFacing(float yaw) {
        float norm = ((yaw % 360f) + 360f) % 360f;
        if (norm >= 337.5 || norm < 22.5) return "S";
        if (norm < 67.5) return "SW";
        if (norm < 112.5) return "W";
        if (norm < 157.5) return "NW";
        if (norm < 202.5) return "N";
        if (norm < 247.5) return "NE";
        if (norm < 292.5) return "E";
        return "SE";
    }

    private static void updateAndRenderConfetti(DrawContext ctx, int sw, int sh, float dt) {
        if (isEnabled("Confetti") && CONFETTI.size() < 70 && RANDOM.nextInt(2) == 0) {
            CONFETTI.add(new ConfettiPiece(RANDOM.nextFloat(), -0.05f,
                    (RANDOM.nextFloat() - 0.5f) * 0.08f, 0.18f + RANDOM.nextFloat() * 0.25f,
                    hsbToArgb(RANDOM.nextFloat(), 0.9f, 1f, 255)));
        }
        for (int i = CONFETTI.size() - 1; i >= 0; i--) {
            ConfettiPiece p = CONFETTI.get(i);
            p.x += p.vx * dt; p.y += p.vy * dt;
            if (p.y > 1.05f) { CONFETTI.remove(i); continue; }
            int px = Math.round(p.x * sw), py = Math.round(p.y * sh);
            ctx.fill(px, py, px + 3, py + 3, p.color);
        }
    }

    private static void updateAndRenderHudSprites(DrawContext ctx, int sw, int sh, float dt, float timeSec) {
        for (int i = HUD_SPRITES.size() - 1; i >= 0; i--) {
            FlyingSprite s = HUD_SPRITES.get(i);
            if (s.type == 2) {
                s.y += s.speed * dt;
                s.x += (float) Math.sin(timeSec * 3.0 + s.phase) * 0.04f * dt;
                if (s.y > 1.08f) { HUD_SPRITES.remove(i); continue; }
                int px = Math.round(s.x * sw), py = Math.round(s.y * sh);
                ctx.fill(px, py, px + 2, py + 5, 0xFFE6F0FF);
            } else {
                s.x += s.speed * dt;
                float bob = (float) Math.sin(timeSec * 5.0 + s.phase) * 0.02f;
                if (s.x > 1.1f) { HUD_SPRITES.remove(i); continue; }
                int px = Math.round(s.x * sw), py = Math.round((s.y + bob) * sh);
                if (s.type == 0) {
                    drawPixelPigeon(ctx, px, py, 3, (int) (timeSec * 7f) % 2);
                } else {
                    ctx.fill(px, py + 2, px + 16, py + 8, 0xFFD98A36);
                    ctx.fill(px + 2, py, px + 14, py + 2, 0xFFEFA84E);
                    ctx.fill(px + 4, py + 2, px + 6, py + 5, 0xFF9C5B1A);
                    ctx.fill(px + 10, py + 2, px + 12, py + 5, 0xFF9C5B1A);
                }
            }
        }
    }

    private static void updateAndRenderPopups(DrawContext ctx, TextRenderer tr, float dt) {
        for (int i = POPUPS.size() - 1; i >= 0; i--) {
            FloatingPopup p = POPUPS.get(i);
            p.life -= dt;
            if (p.life <= 0f) { POPUPS.remove(i); continue; }
            p.y -= 0.07f * dt;
            int alpha = clampInt(Math.round((p.life / p.maxLife) * 255f), 0, 255);
            if (alpha < 18) continue;
            ctx.drawCenteredTextWithShadow(tr, p.text,
                    Math.round(p.x * ctx.getScaledWindowWidth()),
                    Math.round(p.y * ctx.getScaledWindowHeight()),
                    withAlpha(p.color & 0xFFFFFF, alpha));
        }
    }

    private static void renderOreEsp(DrawContext ctx, MinecraftClient client, TextRenderer tr,
                                     int sw, int sh, float timeSec) {
        if (SCANNED_ORES.isEmpty() || client.player == null) return;
        double ex = client.player.getX(), ey = client.player.getEyeY(), ez = client.player.getZ();
        double yr = Math.toRadians(client.player.getYaw()), pr = Math.toRadians(client.player.getPitch());
        double sinY = Math.sin(yr), cosY = Math.cos(yr), sinP = Math.sin(pr), cosP = Math.cos(pr);
        double fx = -sinY * cosP, fy = -sinP, fz = cosY * cosP;
        double rx = -cosY, rz = -sinY, ux = -sinY * sinP, uy = cosP, uz = cosY * sinP;
        double fov = 70.0;
        if (client.options != null && client.options.getFov() != null && client.options.getFov().getValue() != null) {
            fov = clamp(client.options.getFov().getValue(), 30f, 110f);
        }
        double focal = (sh * 0.5) / Math.tan(Math.toRadians(fov) * 0.5);

        int drawn = 0;
        for (OrePoint ore : SCANNED_ORES) {
            if (drawn >= MAX_DRAWN_BOXES) break;
            double dx = (ore.x + 0.5) - ex, dy = (ore.y + 0.5) - ey, dz = (ore.z + 0.5) - ez;
            double fwd = dx * fx + dy * fy + dz * fz;
            if (fwd <= 0.35) continue;
            int sx = (int) Math.round(sw * 0.5 + ((dx * rx + dz * rz) / fwd) * focal);
            int sy = (int) Math.round(sh * 0.5 - ((dx * ux + dy * uy + dz * uz) / fwd) * focal);
            if (sx < -40 || sx > sw + 40 || sy < -40 || sy > sh + 40) continue;

            float pulse = 0.5f + 0.5f * (float) Math.sin(timeSec * 5.0 + ore.x * 0.4 + ore.z * 0.3);
            int half = Math.round(clamp((float) (0.55 * focal / fwd), 5f, 28f));
            ctx.fill(sx - half, sy - half, sx + half, sy + half,
                    withAlpha(ore.isRedstone ? 0xFF3358 : 0xD6E8FF, (int) (32 + pulse * 40)));
            drawCornerBrackets(ctx, sx - half, sy - half, half * 2, half * 2, Math.max(3, half / 2),
                    withAlpha(ore.isRedstone ? 0xFF5C7C : 0x7BE8FF, (int) (175 + pulse * 75)));
            ctx.fill(sx - 1, sy - 1, sx + 1, sy + 1, 0xFFFFFFFF);
            if (drawn < 12) {
                String tag = (ore.isRedstone ? "§cR" : "§bC") + " §f" + Math.round(Math.sqrt(ore.distSq)) + "m";
                int tw = tr.getWidth(tag);
                ctx.fill(sx - tw / 2 - 2, sy - half - 11, sx + tw / 2 + 2, sy - half - 1, 0xAA0D0718);
                ctx.drawTextWithShadow(tr, tag, sx - tw / 2, sy - half - 10, 0xFFFFFFFF);
            }
            drawn++;
        }
    }

    private static void renderOreRadar(DrawContext ctx, MinecraftClient client, TextRenderer tr,
                                       int sw, int sh, float timeSec) {
        if (client.player == null) return;
        int size = 86, x = sw - size - 8, y = sh - size - 8, cx = x + size / 2, cy = y + size / 2;
        ctx.fill(x, y, x + size, y + size, 0xC8140928);
        drawAnimatedNeonBorder(ctx, x, y, size, size, timeSec * 0.45f, 220);
        ctx.fill(cx, y + 14, cx + 1, y + size - 13, 0x448E6FE3);
        ctx.fill(x + 3, cy, x + size - 3, cy + 1, 0x448E6FE3);
        drawRectBorder(ctx, cx - 16, cy - 16, 32, 32, 0x336D4CAD);
        drawRectBorder(ctx, cx - 30, cy - 30, 60, 60, 0x336D4CAD);

        double sweepAngle = (timeSec * 2.2) % (Math.PI * 2.0);
        for (int trail = 0; trail < 5; trail++) {
            double ang = sweepAngle - trail * 0.14;
            int col = withAlpha(xrayMode == 2 ? 0xFF4D6D : (xrayMode == 3 ? 0xB8A2E8 : 0x55FFC8), 150 - trail * 28);
            for (int r = 2; r < 31; r += 3) {
                ctx.fill(cx + (int) Math.round(Math.sin(ang) * r), cy - (int) Math.round(Math.cos(ang) * r),
                        cx + (int) Math.round(Math.sin(ang) * r) + 2, cy - (int) Math.round(Math.cos(ang) * r) + 2, col);
            }
        }
        double px = client.player.getX(), pz = client.player.getZ(), yr = Math.toRadians(client.player.getYaw());
        double fhx = -Math.sin(yr), fhz = Math.cos(yr), rvx = -Math.cos(yr), rvz = -Math.sin(yr), sc = 30.0 / SCAN_RADIUS_XZ;
        if (xrayMode != 3) {
            for (OrePoint ore : SCANNED_ORES) {
                double dx = (ore.x + 0.5) - px, dz = (ore.z + 0.5) - pz;
                int dotX = clampInt(cx + (int) Math.round((dx * rvx + dz * rvz) * sc), x + 4, x + size - 6);
                int dotY = clampInt(cy - (int) Math.round((dx * fhx + dz * fhz) * sc), y + 16, y + size - 15);
                ctx.fill(dotX, dotY, dotX + 2, dotY + 2, ore.isRedstone ? 0xEEFF3358 : 0xEEB8E6FF);
            }
        }
        ctx.fill(cx - 1, cy - 2, cx + 2, cy + 1, 0xFF55FFC8);
        ctx.fill(cx, cy - 4, cx + 1, cy - 2, 0xFFFFFFFF);
        ctx.fill(x + 1, y + 1, x + size - 1, y + 12, 0xCC3C236E);
        ctx.drawCenteredTextWithShadow(tr, "RADAR • " + XRAY_BADGES[xrayMode], cx, y + 3, XRAY_BADGE_COLORS[xrayMode]);
        ctx.fill(x + 1, y + size - 12, x + size - 1, y + size - 1, 0xCC241145);
        ctx.drawCenteredTextWithShadow(tr, xrayMode == 3 ? "Повітря: 999+" : "C:" + coalCount + "  R:" + redstoneCount,
                cx, y + size - 10, 0xFFEFEAFF);
    }

    private static void renderWatermark(DrawContext ctx, MinecraftClient client, TextRenderer tr, float timeSec, boolean disco) {
        String pingStr = isEnabled("MemePing")
                ? MEME_PINGS[((int) (timeSec * 1.6f)) % MEME_PINGS.length]
                : String.valueOf(getPlayerPing(client));
        String main = MOD_TITLE.toUpperCase() + " " + MOD_VERSION;
        String meta = "  |  " + client.getCurrentFps() + " FPS  |  " + pingStr + "ms";
        if (isEnabled("Xray")) meta += "  |  " + XRAY_BADGES[xrayMode];
        int totalW = 20 + tr.getWidth(main) + tr.getWidth(meta) + 8;
        ctx.fill(6, 6, 6 + totalW, 22, disco ? hsbToArgb((timeSec * 0.9f) % 1f, 0.7f, 0.28f, 220) : 0xCC180B30);
        drawHorizontalNeonStrip(ctx, 6, 6, totalW, 2, disco ? timeSec * 2.5f : timeSec * 0.6f);
        drawRectBorder(ctx, 6, 8, totalW, 14, 0x669E7BFF);
        drawPixelPigeon(ctx, 10, 10, 1, (int) (timeSec * 5f) % 2);
        ctx.fill(20, 13, 22, 15, withAlpha(0x55FFC8, (int) (140 + 115 * (0.5f + 0.5f * Math.sin(timeSec * 4.5)))));
        ctx.drawTextWithShadow(tr, main, 26, 11, hsbToArgb((disco ? timeSec * 0.9f : timeSec * 0.14f) % 1f, 0.65f, 1f, 255));
        ctx.drawTextWithShadow(tr, meta, 26 + tr.getWidth(main), 11, 0xFFD9CCFF);
    }

    private static void renderArrayList(DrawContext ctx, TextRenderer tr, int sw, int sh, float timeSec, boolean disco) {
        List<ModEntry> visible = new ArrayList<>();
        for (ModEntry mod : MODS) if (mod.anim > 0.02f && !mod.name.equals("XrayMode")) visible.add(mod);
        visible.sort((a, b) -> Integer.compare(tr.getWidth(b.name), tr.getWidth(a.name)));
        int maxY = (isEnabled("Xray") || isEnabled("OreRadar")) ? sh - 106 : sh - 20;
        int y = 6, hidden = 0;
        for (int i = 0; i < visible.size(); i++) {
            if (y > maxY) { hidden++; continue; }
            ModEntry mod = visible.get(i);
            String label = mod.name.equals("Xray") ? "Xray [" + XRAY_BADGES[xrayMode] + "]" : mod.name;
            int boxW = tr.getWidth(label) + 10;
            float eased = easeOutCubic(mod.anim);
            int drawX = sw - 4 - Math.round(boxW * eased);
            int alpha = clampInt(Math.round(eased * 255f), 0, 255);
            if (alpha < 18) continue;
            int accent = hsbToArgb(((disco ? timeSec * 1.1f : timeSec * 0.22f) + i * 0.06f) % 1f, 0.7f, 1f, alpha);
            ctx.fill(drawX, y, drawX + boxW, y + 12, withAlpha(0x160A2B, Math.round(alpha * 0.72f)));
            ctx.fill(drawX + boxW - 2, y, drawX + boxW, y + 12, accent);
            ctx.drawTextWithShadow(tr, label, drawX + 4, y + 2, withAlpha(lerpColor(0xFFFFFFFF, accent, 0.45f) & 0xFFFFFF, alpha));
            y += Math.round(12 * eased);
        }
        if (hidden > 0) {
            String more = "+" + hidden + " ще...";
            ctx.drawTextWithShadow(tr, more, sw - tr.getWidth(more) - 8, y + 1, 0xFF55FFC8);
        }
    }

    private static void renderToast(DrawContext ctx, TextRenderer tr, int sw, int sh, float timeSec) {
        float p = toastTimer > TOAST_MAX_TIME - 0.22f ? (TOAST_MAX_TIME - toastTimer) / 0.22f
                : (toastTimer < 0.35f ? toastTimer / 0.35f : 1f);
        float eased = easeOutCubic(clamp(p, 0f, 1f));
        int alpha = clampInt(Math.round(eased * 255f), 0, 255);
        if (alpha < 18) return;
        int w = tr.getWidth(toastText) + 22, x = (sw - w) / 2, y = sh - 56 + Math.round((1f - eased) * 14f);
        ctx.fill(x, y, x + w, y + 18, withAlpha(0x170A2E, Math.round(alpha * 0.9f)));
        drawRectBorder(ctx, x, y, w, 18, withAlpha(toastColor & 0xFFFFFF, alpha));
        ctx.fill(x, y, x + 3, y + 18, withAlpha(toastColor & 0xFFFFFF, alpha));
        ctx.drawTextWithShadow(tr, toastText, x + 10, y + 5, withAlpha(0xFFFFFF, alpha));
        int barW = Math.round((w - 4) * (toastTimer / TOAST_MAX_TIME));
        if (barW > 0) ctx.fill(x + 2, y + 16, x + 2 + barW, y + 17, hsbToArgb((timeSec * 0.4f) % 1f, 0.7f, 1f, alpha));
    }

    private static void drawCornerGlow(DrawContext ctx, int sw, int sh, float timeSec) {
        int len = 34;
        int c1 = hsbToArgb((timeSec * 0.25f) % 1f, 0.8f, 1f, 190);
        int c2 = hsbToArgb((timeSec * 0.25f + 0.35f) % 1f, 0.8f, 1f, 190);
        ctx.fill(2, 2, 2 + len, 4, c1); ctx.fill(2, 2, 4, 2 + len, c1);
        ctx.fill(sw - 2 - len, 2, sw - 2, 4, c2); ctx.fill(sw - 4, 2, sw - 2, 2 + len, c2);
        ctx.fill(2, sh - 4, 2 + len, sh - 2, c2); ctx.fill(2, sh - 2 - len, 4, sh - 2, c2);
        ctx.fill(sw - 2 - len, sh - 4, sw - 2, sh - 2, c1); ctx.fill(sw - 4, sh - 2 - len, sw - 2, sh - 2, c1);
    }

    private static int getPlayerPing(MinecraftClient client) {
        if (client.getNetworkHandler() != null && client.player != null) {
            PlayerListEntry e = client.getNetworkHandler().getPlayerListEntry(client.player.getUuid());
            if (e != null) return e.getLatency();
        }
        return 0;
    }

    // ===== Утиліти графіки та анімацій =====

    private static float clamp(float val, float min, float max) { return Math.max(min, Math.min(max, val)); }
    private static int clampInt(int val, int min, int max) { return Math.max(min, Math.min(max, val)); }
    private static float lerp(float a, float b, float t) { return a + (b - a) * clamp(t, 0f, 1f); }
    private static float easeOutCubic(float t) { float i = 1f - clamp(t, 0f, 1f); return 1f - i * i * i; }
    private static float easeOutBack(float t) { float c1 = 1.70158f, x = clamp(t, 0f, 1f) - 1f; return 1f + (c1 + 1f) * x * x * x + c1 * x * x; }
    private static int withAlpha(int rgb, int alpha) { return (clampInt(alpha, 0, 255) << 24) | (rgb & 0x00FFFFFF); }

    private static int lerpColor(int c1, int c2, float t) {
        float k = clamp(t, 0f, 1f);
        int a = Math.round(((c1 >>> 24) & 0xFF) + (((c2 >>> 24) & 0xFF) - ((c1 >>> 24) & 0xFF)) * k);
        int r = Math.round(((c1 >>> 16) & 0xFF) + (((c2 >>> 16) & 0xFF) - ((c1 >>> 16) & 0xFF)) * k);
        int g = Math.round(((c1 >>> 8) & 0xFF) + (((c2 >>> 8) & 0xFF) - ((c1 >>> 8) & 0xFF)) * k);
        int b = Math.round((c1 & 0xFF) + ((c2 & 0xFF) - (c1 & 0xFF)) * k);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private static int hsbToArgb(float hue, float sat, float bri, int alpha) {
        float h = (hue - (float) Math.floor(hue)) * 6f, f = h - (float) Math.floor(h);
        float p = bri * (1f - sat), q = bri * (1f - sat * f), t = bri * (1f - sat * (1f - f));
        float r, g, b;
        switch ((int) h) {
            case 0 -> { r = bri; g = t; b = p; }
            case 1 -> { r = q; g = bri; b = p; }
            case 2 -> { r = p; g = bri; b = t; }
            case 3 -> { r = p; g = q; b = bri; }
            case 4 -> { r = t; g = p; b = bri; }
            default -> { r = bri; g = p; b = q; }
        }
        return (clampInt(alpha, 0, 255) << 24) | (clampInt(Math.round(r * 255f), 0, 255) << 16)
                | (clampInt(Math.round(g * 255f), 0, 255) << 8) | clampInt(Math.round(b * 255f), 0, 255);
    }

    private static void drawLine(DrawContext ctx, int x1, int y1, int x2, int y2, int thick, int color) {
        int steps = Math.max(1, Math.min(36, Math.max(Math.abs(x2 - x1), Math.abs(y2 - y1)) / 6));
        int half = thick / 2;
        for (int i = 0; i <= steps; i++) {
            float t = (float) i / steps;
            int px = Math.round(x1 + (x2 - x1) * t), py = Math.round(y1 + (y2 - y1) * t);
            ctx.fill(px - half, py - half, px - half + thick, py - half + thick, color);
        }
    }

    private static void drawRectBorder(DrawContext ctx, int x, int y, int w, int h, int color) {
        if (w <= 1 || h <= 1) return;
        ctx.fill(x, y, x + w, y + 1, color); ctx.fill(x, y + h - 1, x + w, y + h, color);
        ctx.fill(x, y, x + 1, y + h, color); ctx.fill(x + w - 1, y, x + w, y + h, color);
    }

    private static void drawThickBorder(DrawContext ctx, int x, int y, int w, int h, int t, int color) {
        ctx.fill(x, y, x + w, y + t, color); ctx.fill(x, y + h - t, x + w, y + h, color);
        ctx.fill(x, y, x + t, y + h, color); ctx.fill(x + w - t, y, x + w, y + h, color);
    }

    private static void drawCornerBrackets(DrawContext ctx, int x, int y, int w, int h, int len, int color) {
        int l = Math.max(2, Math.min(len, Math.min(w, h) / 2));
        ctx.fill(x, y, x + l, y + 1, color); ctx.fill(x, y, x + 1, y + l, color);
        ctx.fill(x + w - l, y, x + w, y + 1, color); ctx.fill(x + w - 1, y, x + w, y + l, color);
        ctx.fill(x, y + h - 1, x + l, y + h, color); ctx.fill(x, y + h - l, x + 1, y + h, color);
        ctx.fill(x + w - l, y + h - 1, x + w, y + h, color); ctx.fill(x + w - 1, y + h - l, x + w, y + h, color);
    }

    private static void drawHorizontalNeonStrip(DrawContext ctx, int x, int y, int w, int h, float phase) {
        for (int i = 0; i < w; i += 6) {
            ctx.fill(x + i, y, x + Math.min(w, i + 6), y + h, hsbToArgb((phase + (float) i / Math.max(1, w) * 0.65f) % 1f, 0.72f, 1f, 255));
        }
    }

    private static void drawAnimatedNeonBorder(DrawContext ctx, int x, int y, int w, int h, float phase, int alpha) {
        if (w <= 2 || h <= 2) return;
        for (int i = 0; i < w; i += 10) {
            int end = Math.min(w, i + 10);
            ctx.fill(x + i, y, x + end, y + 1, hsbToArgb((phase + i * 0.004f) % 1f, 0.7f, 1f, alpha));
            ctx.fill(x + i, y + h - 1, x + end, y + h, hsbToArgb((phase + 0.5f - i * 0.004f) % 1f, 0.7f, 1f, alpha));
        }
        for (int j = 0; j < h; j += 10) {
            int end = Math.min(h, j + 10);
            ctx.fill(x, y + j, x + 1, y + end, hsbToArgb((phase + 0.25f + j * 0.004f) % 1f, 0.7f, 1f, alpha));
            ctx.fill(x + w - 1, y + j, x + w, y + end, hsbToArgb((phase + 0.75f - j * 0.004f) % 1f, 0.7f, 1f, alpha));
        }
    }

    private static boolean inside(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }

    private static void drawRetroButton(DrawContext ctx, TextRenderer tr, int x, int y, int w, int h,
                                        String label, boolean hover, float hoverMix, float timeSec) {
        int slide = Math.round(hoverMix * 2f);
        ctx.fill(x - slide, y, x + w + slide, y + h, lerpColor(0xAA4A2F7A, 0xDD7B4AD1, hoverMix));
        drawRectBorder(ctx, x - slide, y, w + slide * 2, h, lerpColor(0xFF9C7CE3, 0xFF55FFC8, hoverMix));
        if (hoverMix > 0.05f) {
            int acc = hsbToArgb((timeSec * 0.5f) % 1f, 0.65f, 1f, Math.round(hoverMix * 255f));
            ctx.fill(x - slide, y + 1, x - slide + 3, y + h - 1, acc);
            ctx.fill(x + w + slide - 3, y + 1, x + w + slide, y + h - 1, acc);
        }
        ctx.drawCenteredTextWithShadow(tr, label, x + w / 2, y + (h - 8) / 2, hover ? 0xFFFFFFFF : 0xFFEFEAFF);
    }

    private static void drawPixelPigeon(DrawContext ctx, int x, int y, int px, int frame) {
        String[] sprite = (frame == 0)
                ? new String[]{ "...##...", "..####..", "..#####.", ".####...", "######..", ".#####..", "..#.#..." }
                : new String[]{ "...##...", "..####..", "..#####.", "#####...", ".#####..", ".####...", "...#.#.." };
        for (int r = 0; r < sprite.length; r++) {
            for (int c = 0; c < sprite[r].length(); c++) {
                if (sprite[r].charAt(c) == '#') {
                    int col = (r == 2 && c == 6) ? 0xFFFFB703
                            : (r == 1 && c == 4) ? 0xFF140826
                            : (r == 6) ? 0xFFFF8FAB
                            : ((r == 4 && c <= 2) || (r == 3 && c <= 1)) ? 0xFFAEC2F5 : 0xFFF2F7FF;
                    ctx.fill(x + c * px, y + r * px, x + (c + 1) * px, y + (r + 1) * px, col);
                }
            }
        }
    }

    private static void drawAnimatedWordmark(DrawContext ctx, int centerX, int topY, int pixelSize, float timeSec) {
        String word = "GOLYBCHEAT";
        int step = 6 * pixelSize, startX = centerX - (word.length() * step - pixelSize) / 2;
        float glintPos = ((timeSec * 3.8f) % (word.length() + 4)) - 2f;
        for (int i = 0; i < word.length(); i++) {
            String[] glyph = getGlyph(word.charAt(i));
            int gx = startX + i * step;
            int bob = (int) Math.round(Math.sin(timeSec * 4.2 + i * 0.55) * (pixelSize >= 3 ? 2.5 : 1.5));
            float glint = clamp(1f - Math.abs(i - glintPos) * 0.65f, 0f, 1f);
            int fillCol = lerpColor(hsbToArgb((0.46f + (float) Math.sin(timeSec * 0.9 + i * 0.25) * 0.14f) % 1f, 0.72f, 1f, 255),
                    0xFFFFFFFF, glint * 0.78f);
            for (int r = 0; r < 5; r++) {
                for (int c = 0; c < 5; c++) {
                    if (glyph[r].charAt(c) == '#') {
                        int px = gx + c * pixelSize, py = topY + r * pixelSize + bob;
                        ctx.fill(px + 1, py + 1, px + pixelSize + 1, py + pixelSize + 1, 0xFF140729);
                        ctx.fill(px, py, px + pixelSize, py + pixelSize, fillCol);
                    }
                }
            }
        }
    }

    private static String[] getGlyph(char ch) {
        return switch (ch) {
            case 'G' -> new String[]{ ".###.", "#....", "#..##", "#...#", ".###." };
            case 'O' -> new String[]{ ".###.", "#...#", "#...#", "#...#", ".###." };
            case 'L' -> new String[]{ "#....", "#....", "#....", "#....", "#####" };
            case 'Y' -> new String[]{ "#...#", ".#.#.", "..#..", "..#..", "..#.." };
            case 'B' -> new String[]{ "####.", "#...#", "####.", "#...#", "####." };
            case 'C' -> new String[]{ ".####", "#....", "#....", "#....", ".####" };
            case 'H' -> new String[]{ "#...#", "#...#", "#####", "#...#", "#...#" };
            case 'E' -> new String[]{ "#####", "#....", "####.", "#....", "#####" };
            case 'A' -> new String[]{ ".###.", "#...#", "#####", "#...#", "#...#" };
            case 'T' -> new String[]{ "#####", "..#..", "..#..", "..#..", "..#.." };
            default -> new String[]{ ".....", ".....", ".....", ".....", "....." };
        };
    }

    // ===== Класи даних =====

    private static class TrackedPlayer {
        final String name;
        final boolean isOwner;
        final boolean isDemo;
        final boolean hasModBadge;

        TrackedPlayer(String name, boolean isOwner, boolean isDemo, boolean hasModBadge) {
            this.name = name; this.isOwner = isOwner; this.isDemo = isDemo; this.hasModBadge = hasModBadge;
        }
    }

    private static class ModEntry {
        final String category, name, description;
        boolean enabled;
        float anim, hoverAnim;

        ModEntry(String category, String name, String description) {
            this.category = category; this.name = name; this.description = description;
        }
    }

    private static class OrePoint {
        final int x, y, z; final boolean isRedstone; final double distSq;
        OrePoint(int x, int y, int z, boolean isRedstone, double distSq) {
            this.x = x; this.y = y; this.z = z; this.isRedstone = isRedstone; this.distSq = distSq;
        }
    }

    private static class ConfettiPiece {
        float x, y, vx, vy; int color;
        ConfettiPiece(float x, float y, float vx, float vy, int color) {
            this.x = x; this.y = y; this.vx = vx; this.vy = vy; this.color = color;
        }
    }

    private static class MatrixDrop {
        float x, y, speed; int charIdx;
        MatrixDrop(float x, float y, float speed, int charIdx) {
            this.x = x; this.y = y; this.speed = speed; this.charIdx = charIdx;
        }
    }

    private static class FlyingSprite {
        final int type; float x, y, speed, phase;
        FlyingSprite(int type, float x, float y, float speed, float phase) {
            this.type = type; this.x = x; this.y = y; this.speed = speed; this.phase = phase;
        }
    }

    private static class FloatingPopup {
        final String text; float x, y, life, maxLife; final int color;
        FloatingPopup(String text, float x, float y, int color) {
            this.text = text; this.x = x; this.y = y; this.color = color; this.life = 1.0f; this.maxLife = 1.0f;
        }
    }

    private static class BgParticle {
        float nx, ny, vx, vy, phase; int size; boolean isCyan;
        BgParticle(Random rng) {
            this.nx = rng.nextFloat(); this.ny = rng.nextFloat();
            this.vx = (rng.nextFloat() - 0.5f) * 0.032f; this.vy = -0.01f - rng.nextFloat() * 0.032f;
            this.size = rng.nextInt(3) == 0 ? 2 : 1; this.phase = rng.nextFloat() * 6.28f; this.isCyan = rng.nextBoolean();
        }
    }

    private static class Spark {
        float x, y, vx, vy, life, maxLife; int color;
        Spark(float x, float y, float vx, float vy, float maxLife, int color) {
            this.x = x; this.y = y; this.vx = vx; this.vy = vy; this.life = maxLife; this.maxLife = maxLife; this.color = color;
        }
    }

    private static class Ripple {
        float x, y, maxRadius, life, maxLife; int color;
        Ripple(float x, float y, float maxRadius, int color) {
            this.x = x; this.y = y; this.maxRadius = maxRadius; this.life = 0.45f; this.maxLife = 0.45f; this.color = color;
        }
    }

    // ===== Анімоване Головне Меню =====

    public static class GolybTitleScreen extends Screen {
        private final List<BgParticle> particles = new ArrayList<>();
        private final List<Ripple> ripples = new ArrayList<>();
        private final float[] btnHover = new float[9];
        private boolean mouseWasDown = true, showCredits = false;
        private float creditsAnim = 0f, openAnim = 0f;
        private long openedAt = 0L, lastFrameNs = System.nanoTime();

        public GolybTitleScreen() { super(Text.of(MOD_TITLE)); }

        @Override
        protected void init() {
            this.openedAt = System.currentTimeMillis();
            this.mouseWasDown = true;
            this.openAnim = 0f;
            this.lastFrameNs = System.nanoTime();
            if (this.particles.isEmpty()) {
                Random rng = new Random();
                for (int i = 0; i < 45; i++) this.particles.add(new BgParticle(rng));
            }
        }

        @Override public boolean shouldCloseOnEsc() { return false; }
        @Override public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {}

        @Override
        public void render(DrawContext context, int mouseX, int mouseY, float delta) {
            if (this.client == null || this.textRenderer == null) return;
            long nowNs = System.nanoTime();
            float dt = clamp((float) ((nowNs - this.lastFrameNs) / 1_000_000_000.0), 0.001f, 0.05f);
            this.lastFrameNs = nowNs;
            float timeSec = (float) ((nowNs / 1_000_000_000.0) % 10000.0);
            this.openAnim = Math.min(1f, this.openAnim + dt * 2.4f);
            float pop = easeOutBack(this.openAnim);
            this.creditsAnim += ((this.showCredits ? 1f : 0f) - this.creditsAnim) * Math.min(1f, dt * 10f);

            boolean clicked = false;
            if (this.client.getWindow() != null) {
                long handle = this.client.getWindow().getHandle();
                boolean isDown = handle != 0L && GLFW.glfwGetMouseButton(handle, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
                if (isDown && !this.mouseWasDown && System.currentTimeMillis() - this.openedAt > 180L) {
                    clicked = true;
                    this.ripples.add(new Ripple(mouseX, mouseY, 44f, hsbToArgb((timeSec * 0.4f) % 1f, 0.7f, 1f, 220)));
                }
                this.mouseWasDown = isDown;
            }

            context.fillGradient(0, 0, this.width, this.height,
                    lerpColor(0xFF4F0596, 0xFF7B0C9E, 0.5f + 0.5f * (float) Math.sin(timeSec * 0.7)),
                    lerpColor(0xFF1A0242, 0xFF0E1348, 0.5f + 0.5f * (float) Math.cos(timeSec * 0.55)));

            for (BgParticle p : this.particles) {
                p.nx += p.vx * dt; p.ny += p.vy * dt;
                if (p.ny < -0.02f) { p.ny = 1.02f; p.nx = RANDOM.nextFloat(); }
                if (p.nx < -0.02f) p.nx = 1.02f;
                if (p.nx > 1.02f) p.nx = -0.02f;
                int px = Math.round(p.nx * this.width), py = Math.round(p.ny * this.height);
                boolean near = ((mouseX - px) * (mouseX - px) + (mouseY - py) * (mouseY - py)) < 3800;
                int a = clampInt(Math.round((near ? 240 : 120) * (0.4f + 0.6f * (float) Math.sin(timeSec * 3.0 + p.phase))), 20, 255);
                context.fill(px, py, px + (near ? p.size + 1 : p.size), py + (near ? p.size + 1 : p.size),
                        withAlpha(near ? 0x55FFC8 : (p.isCyan ? 0x9BE8FF : 0xE6B3FF), a));
            }

            int barH = 20, winW = Math.min(360, Math.max(244, this.width - 52));
            int winH = Math.min(216, Math.max(182, this.height - barH - 22));
            int winX = (this.width - winW) / 2, winY = Math.max(10, (this.height - barH - winH) / 2) + Math.round((1f - pop) * 32f);

            context.fill(winX + 5, winY + 5, winX + winW + 5, winY + winH + 5, 0x66090218);
            context.fillGradient(winX, winY, winX + winW, winY + winH, 0xD0452C7A, 0xCC2A174F);
            drawAnimatedNeonBorder(context, winX, winY, winW, winH, timeSec * 0.35f, 240);
            context.fill(winX + 1, winY + 1, winX + winW - 1, winY + 17, 0xE65C399E);
            drawHorizontalNeonStrip(context, winX + 1, winY + 17, winW - 2, 1, timeSec * 0.55f);
            drawPixelPigeon(context, winX + 6, winY + 5, 1, (int) (timeSec * 5f) % 2);
            context.drawTextWithShadow(this.textRenderer, MOD_TITLE + " • ADMIN " + MOD_VERSION, winX + 18, winY + 5, 0xFFE6FFFA);
            context.drawTextWithShadow(this.textRenderer, "_", winX + winW - 25, winY + 4, 0xFFFFFFFF);
            context.drawTextWithShadow(this.textRenderer, "X", winX + winW - 12, winY + 5, 0xFFFF8FAB);

            int pixelSize = winH <= 198 ? Math.min(3, clampInt((winW - 36) / 60, 2, 4)) : clampInt((winW - 36) / 60, 2, 4);
            int logoY = winY + (winH > 200 ? 28 : 25);
            drawAnimatedWordmark(context, winX + winW / 2, logoY, pixelSize, timeSec);
            context.drawCenteredTextWithShadow(this.textRenderer, MOD_VERSION + " • Tab + Панель Golyb",
                    winX + winW / 2, logoY + 5 * pixelSize + 4,
                    lerpColor(0xFFFFC93C, 0xFF55FFC8, 0.5f + 0.5f * (float) Math.sin(timeSec * 3.0)));
            drawPixelPigeon(context, winX + winW - 28, logoY + 2, 2, (int) (timeSec * 6f) % 2);

            int btnW = Math.min(220, winW - 44), btnX = winX + (winW - btnW) / 2;
            int b1Y = winY + (winH > 200 ? 66 : 58), stepY = winH > 200 ? 26 : 24;
            int b2Y = b1Y + stepY, b3Y = b1Y + stepY * 2, b4Y = b1Y + stepY * 3 + 2, halfW = (btnW - 6) / 2;

            boolean[] hovers = {
                inside(mouseX, mouseY, btnX, b1Y, btnW, 20), inside(mouseX, mouseY, btnX, b2Y, btnW, 20),
                inside(mouseX, mouseY, btnX, b3Y, 24, 20), inside(mouseX, mouseY, btnX + 28, b3Y, btnW - 28, 20),
                inside(mouseX, mouseY, btnX, b4Y, halfW, 20), inside(mouseX, mouseY, btnX + halfW + 6, b4Y, halfW, 20),
                inside(mouseX, mouseY, 2, this.height - barH + 2, 20, barH - 4),
                inside(mouseX, mouseY, 108, this.height - barH + 2, 74, barH - 4),
                inside(mouseX, mouseY, 186, this.height - barH + 2, 68, barH - 4)
            };
            for (int i = 0; i < this.btnHover.length; i++) {
                this.btnHover[i] += ((hovers[i] ? 1f : 0f) - this.btnHover[i]) * Math.min(1f, dt * 14f);
            }

            drawRetroButton(context, this.textRenderer, btnX, b1Y, btnW, 20, "Одиночна гра", hovers[0], this.btnHover[0], timeSec);
            drawRetroButton(context, this.textRenderer, btnX, b2Y, btnW, 20, "Мережева гра", hovers[1], this.btnHover[1], timeSec);
            drawRetroButton(context, this.textRenderer, btnX, b3Y, 24, 20, "MC", hovers[2], this.btnHover[2], timeSec);
            drawRetroButton(context, this.textRenderer, btnX + 28, b3Y, btnW - 28, 20, "Minecraft Realms", hovers[3], this.btnHover[3], timeSec);
            drawRetroButton(context, this.textRenderer, btnX, b4Y, halfW, 20, "Налаштування...", hovers[4], this.btnHover[4], timeSec);
            drawRetroButton(context, this.textRenderer, btnX + halfW + 6, b4Y, halfW, 20, "Вийти з гри", hovers[5], this.btnHover[5], timeSec);
            context.drawCenteredTextWithShadow(this.textRenderer, "У грі натисни Tab — ClickGUI та ADMIN Golyb",
                    winX + winW / 2, winY + winH - 13, 0xFFBFA8F5);

            String playerName = (this.client.getSession() != null && this.client.getSession().getUsername() != null)
                    ? this.client.getSession().getUsername() : OWNER_NICK;
            context.drawTextWithShadow(this.textRenderer, "Fabric Loader", 6, this.height - barH - 32, 0xFFFFFFFF);
            context.drawTextWithShadow(this.textRenderer, "Minecraft: " + MC_LABEL, 6, this.height - barH - 22, 0xFFE6DCFF);
            context.drawTextWithShadow(this.textRenderer, "Нік: " + playerName, 6, this.height - barH - 12, 0xFF55FFC8);

            int barY = this.height - barH;
            context.fill(0, barY, this.width, this.height, 0xEE2B1654);
            drawHorizontalNeonStrip(context, 0, barY, this.width, 2, timeSec * 0.45f);
            drawRetroButton(context, this.textRenderer, 2, barY + 2, 20, barH - 4, "X", hovers[6], this.btnHover[6], timeSec);
            drawRetroButton(context, this.textRenderer, 26, barY + 2, 78, barH - 4, MOD_TITLE, false, 0.25f, timeSec);
            drawRetroButton(context, this.textRenderer, 108, barY + 2, 74, barH - 4, "ClickGui", hovers[7], this.btnHover[7], timeSec);
            drawRetroButton(context, this.textRenderer, 186, barY + 2, 68, barH - 4, "Автори", hovers[8], this.btnHover[8], timeSec);

            String clock = LocalTime.now().format(CLOCK_FMT);
            if (this.width > 330) {
                context.drawTextWithShadow(this.textRenderer, clock, this.width - this.textRenderer.getWidth(clock) - 6, barY + 6, 0xFFE6FFFA);
            }

            for (int i = this.ripples.size() - 1; i >= 0; i--) {
                Ripple r = this.ripples.get(i);
                r.life -= dt;
                if (r.life <= 0f) { this.ripples.remove(i); continue; }
                float p = 1f - r.life / r.maxLife;
                int rad = Math.round(lerp(4f, r.maxRadius, easeOutCubic(p)));
                drawRectBorder(context, Math.round(r.x) - rad, Math.round(r.y) - rad, rad * 2, rad * 2,
                        withAlpha(r.color & 0xFFFFFF, clampInt(Math.round((1f - p) * 200f), 0, 255)));
            }

            if (this.creditsAnim > 0.02f) {
                int cw = Math.min(290, this.width - 36), ch = 78;
                int cx = (this.width - cw) / 2, cy = (this.height - ch) / 2 + Math.round((1f - easeOutBack(this.creditsAnim)) * 20f);
                int ca = clampInt(Math.round(this.creditsAnim * 255f), 0, 255);
                context.fill(0, 0, this.width, this.height, withAlpha(0x0B0418, Math.round(ca * 0.55f)));
                context.fill(cx, cy, cx + cw, cy + ch, withAlpha(0x180B30, Math.round(ca * 0.94f)));
                drawAnimatedNeonBorder(context, cx, cy, cw, ch, timeSec * 0.7f, ca);
                if (ca >= 24) {
                    context.drawCenteredTextWithShadow(this.textRenderer, MOD_TITLE + " " + MOD_VERSION + " • ADMIN", cx + cw / 2, cy + 12, withAlpha(0x55FFC8, ca));
                    context.drawCenteredTextWithShadow(this.textRenderer, "42 модулі + Троль-панель " + OWNER_NICK, cx + cw / 2, cy + 28, withAlpha(0xFFFFFF, ca));
                    context.drawCenteredTextWithShadow(this.textRenderer, "Для Minecraft " + MC_LABEL + " (відкриття: Tab)", cx + cw / 2, cy + 43, withAlpha(0xD5C2FF, ca));
                    context.drawCenteredTextWithShadow(this.textRenderer, "Клікни будь-де, щоб закрити", cx + cw / 2, cy + 59, withAlpha(0xFFC93C, ca));
                }
                if (this.showCredits && clicked) this.showCredits = false;
                return;
            }

            if (!clicked) return;
            if (inside(mouseX, mouseY, winX + winW - 18, winY, 18, 17) || inside(mouseX, mouseY, 2, barY + 2, 20, barH - 4) || inside(mouseX, mouseY, btnX, b3Y, 24, 20)) {
                customTitleEnabled = false;
                this.client.setScreen(new TitleScreen());
            } else if (inside(mouseX, mouseY, 108, barY + 2, 74, barH - 4)) {
                refreshTrackedPlayers(this.client);
                this.client.setScreen(new GolybClickGuiScreen(this));
            } else if (inside(mouseX, mouseY, 186, barY + 2, 68, barH - 4)) {
                this.showCredits = true;
            } else if (inside(mouseX, mouseY, btnX, b1Y, btnW, 20)) {
                this.client.setScreen(new SelectWorldScreen(this));
            } else if (inside(mouseX, mouseY, btnX, b2Y, btnW, 20)) {
                this.client.setScreen(new MultiplayerScreen(this));
            } else if (inside(mouseX, mouseY, btnX + 28, b3Y, btnW - 28, 20)) {
                try { this.client.setScreen(new RealmsMainScreen(this)); } catch (Throwable ignored) {}
            } else if (inside(mouseX, mouseY, btnX, b4Y, halfW, 20)) {
                this.client.setScreen(new OptionsScreen(this, this.client.options));
            } else if (inside(mouseX, mouseY, btnX + halfW + 6, b4Y, halfW, 20)) {
                this.client.scheduleStop();
            }
        }
    }

    // ===== Анімований ClickGUI + ADMIN Панель Golyb + $-Консоль =====

    public static class GolybClickGuiScreen extends Screen {
        private static final String[] QUICK_CMDS = {
            "$help", "$admin", "$cheater", "$stop", "$mega", "$off", "$fb", "$xray coal", "$xray red", "$pigeon"
        };
        private static final String[] TARGET_ACTIONS = {
            "[!] Я ЧИТЕР!!!!", "Крутілка (Spin)", "Зграя голубів",
            "Фейк БУМ!", "Дощ батонів", "Білий екран", "Конфетті"
        };
        private static final String[] GLOBAL_ACTIONS = {
            "[!] Я ЧИТЕР!!!!", "[■] СТОП СПАМ", "УСІ: Стрибок",
            "УСІ: БАБАХ!", "УСІ: Диско+Феті", "УСІ: Курли-зграя", "УСІ: ВИМКН. УСЕ"
        };

        private final Screen parent;
        private final List<BgParticle> bgStars = new ArrayList<>();
        private final List<Spark> sparks = new ArrayList<>();
        private final boolean[] keyWasDown = new boolean[400];
        private String cmdInput = "";

        private boolean mouseWasDown = true, tabWasDown = true, escWasDown = true, closing = false;
        private float openAnim = 0f;
        private long openedAt = 0L, lastFrameNs = System.nanoTime();

        public GolybClickGuiScreen(Screen parent) {
            super(Text.of(MOD_TITLE + " ClickGUI"));
            this.parent = parent;
        }

        @Override
        protected void init() {
            this.openedAt = System.currentTimeMillis();
            this.mouseWasDown = true;
            this.tabWasDown = true;
            this.escWasDown = true;
            this.closing = false;
            this.openAnim = 0f;
            this.lastFrameNs = System.nanoTime();
            for (int i = 0; i < this.keyWasDown.length; i++) this.keyWasDown[i] = true;
            if (this.client != null) refreshTrackedPlayers(this.client);
            if (this.bgStars.isEmpty()) {
                Random rng = new Random();
                for (int i = 0; i < 32; i++) this.bgStars.add(new BgParticle(rng));
            }
        }

        @Override public boolean shouldPause() { return false; }
        @Override public boolean shouldCloseOnEsc() { return false; }
        @Override public void close() { this.closing = true; }
        @Override public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {}

        private void spawnBurst(int x, int y, int baseColor) {
            for (int i = 0; i < 12; i++) {
                double ang = RANDOM.nextDouble() * Math.PI * 2.0;
                float spd = 35f + RANDOM.nextFloat() * 65f;
                this.sparks.add(new Spark(x, y, (float) Math.cos(ang) * spd, (float) Math.sin(ang) * spd,
                        0.35f + RANDOM.nextFloat() * 0.25f, RANDOM.nextBoolean() ? baseColor : 0xFFFFFFFF));
            }
        }

        private void pollConsoleKeys(long handle) {
            if (System.currentTimeMillis() - this.openedAt < 180L) return;
            for (int k = GLFW.GLFW_KEY_A; k <= GLFW.GLFW_KEY_Z; k++) {
                boolean down = GLFW.glfwGetKey(handle, k) == GLFW.GLFW_PRESS;
                if (down && !this.keyWasDown[k] && this.cmdInput.length() < 34) {
                    this.cmdInput += (char) ('a' + (k - GLFW.GLFW_KEY_A));
                }
                this.keyWasDown[k] = down;
            }
            for (int k = GLFW.GLFW_KEY_0; k <= GLFW.GLFW_KEY_9; k++) {
                boolean down = GLFW.glfwGetKey(handle, k) == GLFW.GLFW_PRESS;
                if (down && !this.keyWasDown[k] && this.cmdInput.length() < 34) {
                    this.cmdInput += (char) ('0' + (k - GLFW.GLFW_KEY_0));
                }
                this.keyWasDown[k] = down;
            }
            boolean sp = GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_SPACE) == GLFW.GLFW_PRESS;
            if (sp && !this.keyWasDown[GLFW.GLFW_KEY_SPACE] && this.cmdInput.length() < 34) this.cmdInput += ' ';
            this.keyWasDown[GLFW.GLFW_KEY_SPACE] = sp;

            boolean bs = GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_BACKSPACE) == GLFW.GLFW_PRESS;
            if (bs && !this.keyWasDown[GLFW.GLFW_KEY_BACKSPACE] && !this.cmdInput.isEmpty()) {
                this.cmdInput = this.cmdInput.substring(0, this.cmdInput.length() - 1);
            }
            this.keyWasDown[GLFW.GLFW_KEY_BACKSPACE] = bs;

            boolean ent = GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_ENTER) == GLFW.GLFW_PRESS
                    || GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_KP_ENTER) == GLFW.GLFW_PRESS;
            if (ent && !this.keyWasDown[GLFW.GLFW_KEY_ENTER] && !this.cmdInput.trim().isEmpty()) {
                executeConsoleCommand(this.cmdInput, this.client);
                spawnBurst(this.width / 2, this.height - 30, 0xFF55FFC8);
                this.cmdInput = "";
            }
            this.keyWasDown[GLFW.GLFW_KEY_ENTER] = ent;
        }

        @Override
        public void render(DrawContext context, int mouseX, int mouseY, float delta) {
            if (this.client == null || this.textRenderer == null) return;
            long nowNs = System.nanoTime();
            float dt = clamp((float) ((nowNs - this.lastFrameNs) / 1_000_000_000.0), 0.001f, 0.05f);
            this.lastFrameNs = nowNs;
            float timeSec = (float) ((nowNs / 1_000_000_000.0) % 10000.0);

            if (this.closing) {
                this.openAnim -= dt * 5.2f;
                if (this.openAnim <= 0f) { this.client.setScreen(this.parent); return; }
            } else {
                this.openAnim = Math.min(1f, this.openAnim + dt * 3.8f);
            }

            boolean clicked = false;
            if (this.client.getWindow() != null) {
                long handle = this.client.getWindow().getHandle();
                if (handle != 0L) {
                    boolean isDown = GLFW.glfwGetMouseButton(handle, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
                    if (!this.closing && isDown && !this.mouseWasDown && System.currentTimeMillis() - this.openedAt > 180L) {
                        clicked = true;
                    }
                    this.mouseWasDown = isDown;

                    boolean tabDown = GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_TAB) == GLFW.GLFW_PRESS;
                    boolean escDown = GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_ESCAPE) == GLFW.GLFW_PRESS;
                    if (!this.closing && System.currentTimeMillis() - this.openedAt > 240L) {
                        if ((tabDown && !this.tabWasDown) || (escDown && !this.escWasDown)) {
                            this.closing = true;
                        } else {
                            pollConsoleKeys(handle);
                        }
                    }
                    this.tabWasDown = tabDown;
                    this.escWasDown = escDown;
                }
            }

            float globalEase = easeOutCubic(this.openAnim);
            int headerAlpha = clampInt(Math.round(globalEase * 255f), 0, 255);
            context.fillGradient(0, 0, this.width, this.height,
                    withAlpha(0x160730, Math.round(globalEase * 176f)),
                    withAlpha(0x0B0419, Math.min(228, Math.round(globalEase * 204f))));

            for (BgParticle p : this.bgStars) {
                p.ny -= Math.abs(p.vy) * dt;
                if (p.ny < -0.02f) { p.ny = 1.02f; p.nx = RANDOM.nextFloat(); }
                context.fill(Math.round(p.nx * this.width), Math.round(p.ny * this.height),
                        Math.round(p.nx * this.width) + p.size, Math.round(p.ny * this.height) + p.size,
                        withAlpha(p.isCyan ? 0x55FFC8 : 0xC5ADFA, Math.round(globalEase * 105f)));
            }

            TextRenderer tr = this.textRenderer;
            boolean switchedTab = false;

            // Верхня панель + перемикач [МОДУЛІ] / [ADMIN: Golyb]
            if (headerAlpha >= 20) {
                drawPixelPigeon(context, 8, 5, 1, (int) (timeSec * 6f) % 2);
                context.drawTextWithShadow(tr, MOD_TITLE + " " + MOD_VERSION, 20, 6,
                        hsbToArgb((timeSec * 0.22f) % 1f, 0.55f, 1f, headerAlpha));

                int tab1W = 54, tab2W = 92;
                int tabsX = Math.max(106, this.width / 2 - (tab1W + tab2W + 6) / 2);
                boolean t1Hover = inside(mouseX, mouseY, tabsX, 3, tab1W, 14);
                boolean t2Hover = inside(mouseX, mouseY, tabsX + tab1W + 4, 3, tab2W, 14);

                context.fill(tabsX, 3, tabsX + tab1W, 17, withAlpha(!adminTabActive ? 0x7A4FD4 : 0x2B1650, headerAlpha));
                drawRectBorder(context, tabsX, 3, tab1W, 14, withAlpha(!adminTabActive ? 0x55FFC8 : 0x8D6BE0, headerAlpha));
                context.drawCenteredTextWithShadow(tr, "МОДУЛІ", tabsX + tab1W / 2, 6, withAlpha(!adminTabActive ? 0x55FFC8 : 0xD9CCFF, headerAlpha));

                context.fill(tabsX + tab1W + 4, 3, tabsX + tab1W + 4 + tab2W, 17,
                        withAlpha(adminTabActive ? 0xA32345 : 0x2B1650, headerAlpha));
                drawRectBorder(context, tabsX + tab1W + 4, 3, tab2W, 14,
                        withAlpha(adminTabActive ? 0xFFFFD166 : 0xFF5C7C, headerAlpha));
                context.drawCenteredTextWithShadow(tr, "ADMIN: " + OWNER_NICK, tabsX + tab1W + 4 + tab2W / 2, 6,
                        withAlpha(adminTabActive ? 0xFFFFD166 : 0xFFFFB3C6, headerAlpha));

                if (clicked && t1Hover && adminTabActive) {
                    adminTabActive = false; switchedTab = true; spawnBurst(mouseX, mouseY, 0xFF55FFC8);
                } else if (clicked && t2Hover && !adminTabActive) {
                    adminTabActive = true; switchedTab = true; refreshTrackedPlayers(this.client);
                    spawnBurst(mouseX, mouseY, 0xFFFFD166);
                }

                if (this.width >= 380) {
                    String stats = adminTabActive
                            ? "Гравців: " + TRACKED_PLAYERS.size()
                            : "X-Ray: " + XRAY_BADGES[xrayMode];
                    context.drawTextWithShadow(tr, stats, this.width - tr.getWidth(stats) - 8, 6, withAlpha(0x55FFC8, headerAlpha));
                }
            }

            boolean contentClick = clicked && !switchedTab;
            if (adminTabActive) {
                renderAdminPanel(context, tr, mouseX, mouseY, timeSec, headerAlpha, contentClick);
            } else {
                renderModulesView(context, tr, mouseX, mouseY, dt, timeSec, headerAlpha, contentClick);
            }

            // Нижня $-консоль
            if (headerAlpha >= 24) {
                int barY = this.height - 20;
                int inputY = barY - 17;
                int chipsY = inputY - 15;
                int outY = chipsY - 12;

                context.drawTextWithShadow(tr, tr.trimToWidth(consoleOutput, this.width - 14), 8, outY,
                        withAlpha(consoleOutputColor & 0xFFFFFF, headerAlpha));

                int chipX = 8;
                for (String qc : QUICK_CMDS) {
                    int cw = tr.getWidth(qc) + 8;
                    if (chipX + cw > this.width - 6) break;
                    boolean ch = inside(mouseX, mouseY, chipX, chipsY, cw, 12);
                    context.fill(chipX, chipsY, chipX + cw, chipsY + 12, withAlpha(ch ? 0x7A4FD4 : 0x2F1A58, Math.round(headerAlpha * 0.9f)));
                    drawRectBorder(context, chipX, chipsY, cw, 12, withAlpha(ch ? 0x55FFC8 : 0x9F7CE8, headerAlpha));
                    context.drawTextWithShadow(tr, qc, chipX + 4, chipsY + 2, withAlpha(ch ? 0x55FFC8 : 0xFFEFEAFF, headerAlpha));
                    if (contentClick && ch) {
                        executeConsoleCommand(qc, this.client);
                        spawnBurst(mouseX, mouseY, 0xFF55FFC8);
                    }
                    chipX += cw + 3;
                }

                int inputW = this.width - 68;
                context.fill(8, inputY, 8 + inputW, inputY + 14, withAlpha(0x130824, Math.round(headerAlpha * 0.94f)));
                drawRectBorder(context, 8, inputY, inputW, 14, withAlpha(0x55FFC8, headerAlpha));
                context.drawTextWithShadow(tr, "$ " + this.cmdInput + (Math.sin(timeSec * 6.0) > 0 ? "_" : ""), 12, inputY + 3,
                        withAlpha(0xFFFFFF, headerAlpha));

                int runX = 12 + inputW;
                boolean runHover = inside(mouseX, mouseY, runX, inputY, 48, 14);
                context.fill(runX, inputY, runX + 48, inputY + 14, withAlpha(runHover ? 0x28D6A5 : 0x5A35A1, headerAlpha));
                drawRectBorder(context, runX, inputY, 48, 14, withAlpha(0x55FFC8, headerAlpha));
                context.drawCenteredTextWithShadow(tr, "RUN", runX + 24, inputY + 3, withAlpha(0xFFFFFF, headerAlpha));
                if (contentClick && runHover && !this.cmdInput.trim().isEmpty()) {
                    executeConsoleCommand(this.cmdInput, this.client);
                    spawnBurst(mouseX, mouseY, 0xFF55FFC8);
                    this.cmdInput = "";
                }

                context.fill(0, barY, this.width, this.height, withAlpha(0x16092B, Math.round(headerAlpha * 0.9f)));
                drawHorizontalNeonStrip(context, 0, barY, this.width, 1, timeSec * 0.45f);
                String status = "Ping: " + getPlayerPing(this.client) + "ms | FPS: " + this.client.getCurrentFps()
                        + " | Вугілля: " + coalCount + " | Редстоун: " + redstoneCount + " | Tab / ESC — закрити";
                context.drawTextWithShadow(tr, tr.trimToWidth(status, this.width - 14), 8, barY + 6, withAlpha(0x55FFC8, headerAlpha));
            }

            // Іскри від кліків
            for (int i = this.sparks.size() - 1; i >= 0; i--) {
                Spark s = this.sparks.get(i);
                s.life -= dt;
                if (s.life <= 0f) { this.sparks.remove(i); continue; }
                s.x += s.vx * dt; s.y += s.vy * dt; s.vy += 120f * dt;
                context.fill(Math.round(s.x), Math.round(s.y), Math.round(s.x) + 2, Math.round(s.y) + 2,
                        withAlpha(s.color & 0xFFFFFF, clampInt(Math.round((s.life / s.maxLife) * 255f), 0, 255)));
            }
        }

        private void renderAdminPanel(DrawContext ctx, TextRenderer tr, int mouseX, int mouseY,
                                      float timeSec, int alpha, boolean clicked) {
            if (alpha < 20) return;
            String curNick = (this.client != null && this.client.getSession() != null && this.client.getSession().getUsername() != null)
                    ? this.client.getSession().getUsername() : "???";

            if (!isOwner(this.client)) {
                int bw = Math.min(340, this.width - 28), bh = 68;
                int bx = (this.width - bw) / 2, by = Math.max(36, (this.height - 68 - bh) / 2);
                ctx.fill(bx, by, bx + bw, by + bh, withAlpha(0x280A18, alpha));
                drawRectBorder(ctx, bx, by, bw, bh, withAlpha(0xFFFF3358, alpha));
                ctx.drawCenteredTextWithShadow(tr, "[!] ТРОЛЬ-ПАНЕЛЬ ЛИШЕ ДЛЯ " + OWNER_NICK, bx + bw / 2, by + 12, withAlpha(0xFFFF4D6D, alpha));
                ctx.drawCenteredTextWithShadow(tr, "Твій поточний нік: " + curNick, bx + bw / 2, by + 29, withAlpha(0xFFFFFF, alpha));
                ctx.drawCenteredTextWithShadow(tr, "Зміни OWNER_NICK у коді або зайди під " + OWNER_NICK, bx + bw / 2, by + 46, withAlpha(0xFFC93C, alpha));
                return;
            }

            int gap = 6, startX = 8, topY = 23;
            int colW = Math.max(92, (this.width - startX * 2 - gap * 2) / 3);
            int rowH = 15, headerH = 16;

            // Колонка 1: Гравці (хто з модом)
            int c1X = startX;
            int maxPlayerRows = 6;
            int visiblePlayers = Math.min(maxPlayerRows, TRACKED_PLAYERS.size());
            int c1BodyH = (1 + visiblePlayers) * rowH + 4;
            ctx.fill(c1X, topY, c1X + colW, topY + headerH, withAlpha(0x4F2E8E, alpha));
            drawHorizontalNeonStrip(ctx, c1X, topY, colW, 2, timeSec * 0.5f);
            drawRectBorder(ctx, c1X, topY, colW, headerH, withAlpha(0x55FFC8, alpha));
            ctx.drawTextWithShadow(tr, tr.trimToWidth("Гравці [GolybCheat]", colW - 8), c1X + 4, topY + 4, withAlpha(0xFFFFFF, alpha));
            ctx.fill(c1X, topY + headerH, c1X + colW, topY + headerH + c1BodyH, withAlpha(0x231342, Math.round(alpha * 0.9f)));
            drawRectBorder(ctx, c1X, topY + headerH, colW, c1BodyH, withAlpha(0x8D6BE0, alpha));

            // Рядок 0: УСІ (GLOBAL)
            int gy = topY + headerH + 2;
            boolean gSel = selectedPlayer.equals("GLOBAL");
            boolean gHov = inside(mouseX, mouseY, c1X + 2, gy, colW - 4, rowH);
            ctx.fill(c1X + 2, gy, c1X + colW - 2, gy + rowH - 1,
                    withAlpha(gSel ? 0x26A67D : (gHov ? 0x623DB0 : 0x341D61), alpha));
            ctx.drawTextWithShadow(tr, tr.trimToWidth("★ УСІ (GLOBAL)", colW - 8), c1X + 5, gy + 3,
                    withAlpha(gSel ? 0xFFFFFF : 0xFFFFD166, alpha));
            if (clicked && gHov) { selectedPlayer = "GLOBAL"; spawnBurst(mouseX, mouseY, 0xFFFFD166); }

            for (int i = 0; i < visiblePlayers; i++) {
                TrackedPlayer tp = TRACKED_PLAYERS.get(i);
                int ry = gy + (i + 1) * rowH;
                boolean sel = selectedPlayer.equalsIgnoreCase(tp.name);
                boolean hov = inside(mouseX, mouseY, c1X + 2, ry, colW - 4, rowH);
                ctx.fill(c1X + 2, ry, c1X + colW - 2, ry + rowH - 1,
                        withAlpha(sel ? 0x26A67D : (hov ? 0x623DB0 : 0x2A174F), alpha));
                String badge = tp.isOwner ? " [ADM]" : (tp.isDemo ? " [DEMO]" : "");
                int badgeColor = tp.isOwner ? 0xFFFFD166 : (tp.isDemo ? 0xFFB8A2E8 : 0xFF55FFC8);
                ctx.drawTextWithShadow(tr, tr.trimToWidth(tp.name + badge, colW - 8), c1X + 5, ry + 3,
                        withAlpha(sel ? 0xFFFFFF : badgeColor, alpha));
                if (clicked && hov) { selectedPlayer = tp.name; spawnBurst(mouseX, mouseY, 0xFF55FFC8); }
            }

            // Колонка 2: Для вибраного гравця
            int c2X = startX + colW + gap;
            int c2BodyH = TARGET_ACTIONS.length * rowH + 4;
            ctx.fill(c2X, topY, c2X + colW, topY + headerH, withAlpha(0x63338F, alpha));
            drawHorizontalNeonStrip(ctx, c2X, topY, colW, 2, timeSec * 0.5f + 0.3f);
            drawRectBorder(ctx, c2X, topY, colW, headerH, withAlpha(0xC9B3FF, alpha));
            String tTitle = "Ціль: " + (selectedPlayer.equals("GLOBAL") ? OWNER_NICK : selectedPlayer);
            ctx.drawTextWithShadow(tr, tr.trimToWidth(tTitle, colW - 8), c2X + 4, topY + 4, withAlpha(0xFFFFD166, alpha));
            ctx.fill(c2X, topY + headerH, c2X + colW, topY + headerH + c2BodyH, withAlpha(0x231342, Math.round(alpha * 0.9f)));
            drawRectBorder(ctx, c2X, topY + headerH, colW, c2BodyH, withAlpha(0x9C7CE3, alpha));

            for (int i = 0; i < TARGET_ACTIONS.length; i++) {
                int ry = topY + headerH + 2 + i * rowH;
                boolean hov = inside(mouseX, mouseY, c2X + 2, ry, colW - 4, rowH);
                boolean isCheaterBtn = (i == 0);
                int bg = isCheaterBtn ? (hov ? 0xE62244 : 0xB31632) : (hov ? 0x7A4FD4 : 0x351E63);
                ctx.fill(c2X + 2, ry, c2X + colW - 2, ry + rowH - 1, withAlpha(bg, alpha));
                if (isCheaterBtn) drawRectBorder(ctx, c2X + 2, ry, colW - 4, rowH - 1, withAlpha(0xFFFFD166, alpha));
                ctx.drawCenteredTextWithShadow(tr, tr.trimToWidth(TARGET_ACTIONS[i], colW - 8),
                        c2X + colW / 2, ry + 3, withAlpha(isCheaterBtn ? 0xFFFFFFFF : 0xFFEFEAFF, alpha));
                if (clicked && hov) {
                    runAdminTargetAction(this.client, i);
                    spawnBurst(mouseX, mouseY, isCheaterBtn ? 0xFFFF3358 : 0xFF55FFC8);
                }
            }

            // Колонка 3: Глобальна троль-панель (для всіх!)
            int c3X = startX + (colW + gap) * 2;
            int c3BodyH = GLOBAL_ACTIONS.length * rowH + 4;
            ctx.fill(c3X, topY, c3X + colW, topY + headerH, withAlpha(0x961D3E, alpha));
            drawHorizontalNeonStrip(ctx, c3X, topY, colW, 2, timeSec * 1.1f);
            drawRectBorder(ctx, c3X, topY, colW, headerH, withAlpha(0xFFFFD166, alpha));
            ctx.drawTextWithShadow(tr, tr.trimToWidth("GLOBAL • УСІ", colW - 8), c3X + 4, topY + 4, withAlpha(0xFFFFFFFF, alpha));
            ctx.fill(c3X, topY + headerH, c3X + colW, topY + headerH + c3BodyH, withAlpha(0x280E2E, Math.round(alpha * 0.9f)));
            drawRectBorder(ctx, c3X, topY + headerH, colW, c3BodyH, withAlpha(0xFFFF4D6D, alpha));

            for (int i = 0; i < GLOBAL_ACTIONS.length; i++) {
                int ry = topY + headerH + 2 + i * rowH;
                boolean hov = inside(mouseX, mouseY, c3X + 2, ry, colW - 4, rowH);
                boolean isCheaterBtn = (i == 0);
                boolean pulse = isCheaterBtn && Math.sin(timeSec * 10.0) > 0;
                int bg = isCheaterBtn ? (pulse || hov ? 0xFF1F40 : 0xC91431)
                        : (i == 1 ? (hov ? 0x1FB88A : 0x16785B) : (hov ? 0x8C3D99 : 0x3D1C59));
                ctx.fill(c3X + 2, ry, c3X + colW - 2, ry + rowH - 1, withAlpha(bg, alpha));
                if (isCheaterBtn) drawRectBorder(ctx, c3X + 2, ry, colW - 4, rowH - 1, withAlpha(0xFFFFD166, alpha));
                ctx.drawCenteredTextWithShadow(tr, tr.trimToWidth(GLOBAL_ACTIONS[i], colW - 8),
                        c3X + colW / 2, ry + 3, withAlpha(0xFFFFFFFF, alpha));
                if (clicked && hov) {
                    runAdminGlobalAction(this.client, i);
                    spawnBurst(mouseX, mouseY, isCheaterBtn ? 0xFFFFD166 : 0xFF55FFC8);
                }
            }

            // Коротка нотатка знизу під панелями (якщо є місце)
            int logY = topY + headerH + Math.max(c1BodyH, c2BodyH) + 5;
            if (logY + 12 < this.height - 68 && !ADMIN_LOG.isEmpty()) {
                String lastLog = "Лог: " + ADMIN_LOG.get(0);
                if (cheaterSpamTicks > 0) lastLog += "  [АКТИВНИЙ СПАМ!]";
                ctx.drawTextWithShadow(tr, tr.trimToWidth(lastLog, this.width - 16), 8, logY,
                        withAlpha(cheaterSpamTicks > 0 ? 0xFFFF4D6D : 0xFFFFD166, alpha));
            }
        }

        private void renderModulesView(DrawContext ctx, TextRenderer tr, int mouseX, int mouseY,
                                       float dt, float timeSec, int headerAlpha, boolean clicked) {
            int count = CATEGORIES.length, gap = 4, startX = 6;
            int colW = Math.max(60, Math.min(108, (this.width - startX * 2 - gap * (count - 1)) / count));
            int headerYBase = 21, headerH = 15, rowH = 13;
            ModEntry hovered = null;

            for (int c = 0; c < count; c++) {
                float stagger = clamp((this.openAnim - c * 0.055f) / 0.65f, 0f, 1f);
                int colAlpha = clampInt(Math.round(clamp(stagger, 0f, 1f) * 255f), 0, 255);
                if (colAlpha < 16) continue;
                COL_EXPAND[c] += ((COLLAPSED[c] ? 0f : 1f) - COL_EXPAND[c]) * Math.min(1f, dt * 13f);

                String cat = CATEGORIES[c];
                int cx = startX + c * (colW + gap);
                int headerY = headerYBase - Math.round((1f - easeOutBack(stagger)) * 28f);

                List<ModEntry> items = new ArrayList<>();
                for (ModEntry mod : MODS) if (mod.category.equals(cat)) items.add(mod);
                int visibleBodyH = Math.round((items.size() * rowH + 3) * COL_EXPAND[c]);

                ctx.fill(cx + 2, headerY + 2, cx + colW + 2, headerY + headerH + visibleBodyH + 2,
                        withAlpha(0x06020E, Math.round(colAlpha * 0.45f)));
                ctx.fill(cx, headerY, cx + colW, headerY + headerH, withAlpha(0x5F3CA1, Math.round(colAlpha * 0.94f)));
                drawHorizontalNeonStrip(ctx, cx, headerY, colW, 2, timeSec * 0.5f + c * 0.14f);
                drawRectBorder(ctx, cx, headerY, colW, headerH, withAlpha(0xC9B3FF, colAlpha));
                ctx.drawTextWithShadow(tr, tr.trimToWidth(cat, colW - 14), cx + 4, headerY + 4, withAlpha(0xFFFFFF, colAlpha));
                ctx.drawTextWithShadow(tr, COLLAPSED[c] ? "+" : "-", cx + colW - 9, headerY + 4, withAlpha(0x55FFC8, colAlpha));

                if (clicked && inside(mouseX, mouseY, cx, headerY, colW, headerH)) {
                    COLLAPSED[c] = !COLLAPSED[c]; spawnBurst(mouseX, mouseY, 0xFFC5ADFA);
                }
                if (visibleBodyH <= 2) continue;

                int bodyY = headerY + headerH;
                ctx.fillGradient(cx, bodyY, cx + colW, bodyY + visibleBodyH,
                        withAlpha(0x2F1B57, Math.round(colAlpha * 0.85f)), withAlpha(0x1E113A, Math.round(colAlpha * 0.88f)));
                drawRectBorder(ctx, cx, bodyY, colW, visibleBodyH, withAlpha(0x8D6BE0, colAlpha));

                for (int r = 0; r < items.size(); r++) {
                    ModEntry mod = items.get(r);
                    int ry = bodyY + 1 + r * rowH;
                    if (ry + rowH - 2 > bodyY + visibleBodyH) break;
                    boolean rowHover = inside(mouseX, mouseY, cx + 1, ry, colW - 2, rowH);
                    mod.hoverAnim += ((rowHover ? 1f : 0f) - mod.hoverAnim) * Math.min(1f, dt * 15f);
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
                                if (mod.name.equals("Xray") && mod.enabled) scanCooldown = 0;
                                if (mod.name.equals("PigeonSound") && mod.enabled) spawnFlock(4);
                                spawnBurst(mouseX, mouseY, mod.enabled ? 0xFF55FFC8 : 0xFFFF758F);
                                showToast(mod.name + (mod.enabled ? " — увімкнено!" : " — вимкнено"),
                                        mod.enabled ? 0xFF55FFC8 : 0xFFFF758F);
                            }
                        }
                    }

                    if (mod.anim > 0.02f) {
                        ctx.fill(cx + 1, ry, cx + colW - 1, ry + rowH,
                                hsbToArgb((timeSec * 0.25f + r * 0.05f + c * 0.1f) % 1f, 0.55f, 0.72f, Math.round(colAlpha * 0.30f * mod.anim)));
                    }
                    if (mod.hoverAnim > 0.02f) {
                        ctx.fill(cx + 1, ry, cx + colW - 1, ry + rowH, withAlpha(0xA482FF, Math.round(colAlpha * 0.34f * mod.hoverAnim)));
                    }
                    int tx = cx + 4 + Math.round(mod.hoverAnim * 2f);
                    if (mod.name.equals("XrayMode")) {
                        String badge = XRAY_BADGES[xrayMode];
                        int bw = Math.max(18, tr.getWidth(badge) + 4), bx = cx + colW - bw - 3;
                        ctx.fill(bx, ry + 2, bx + bw, ry + rowH - 2, withAlpha(XRAY_BADGE_COLORS[xrayMode] & 0xFFFFFF, Math.round(colAlpha * 0.25f)));
                        drawRectBorder(ctx, bx, ry + 2, bw, rowH - 4, withAlpha(XRAY_BADGE_COLORS[xrayMode] & 0xFFFFFF, colAlpha));
                        ctx.drawCenteredTextWithShadow(tr, badge, bx + bw / 2, ry + 3, withAlpha(XRAY_BADGE_COLORS[xrayMode] & 0xFFFFFF, colAlpha));
                        ctx.drawTextWithShadow(tr, tr.trimToWidth("Mode", colW - bw - 10), tx, ry + 3, withAlpha(0xFFFFFF, colAlpha));
                    } else {
                        ctx.drawTextWithShadow(tr, tr.trimToWidth(mod.name, colW - 21), tx, ry + 3,
                                withAlpha(lerpColor(0xFFEFEAFF, 0xFF55FFC8, mod.anim) & 0xFFFFFF, colAlpha));
                        int swX = cx + colW - 16, swY = ry + 4;
                        ctx.fill(swX, swY, swX + 13, swY + 6, withAlpha(lerpColor(0xFF3E2866, 0xFF28D6A5, mod.anim) & 0xFFFFFF, colAlpha));
                        ctx.fill(swX + 1 + Math.round(mod.anim * 7), swY + 1, swX + 5 + Math.round(mod.anim * 7), swY + 5, withAlpha(0xFFFFFF, colAlpha));
                    }
                }
            }

            if (hovered != null && headerAlpha >= 30) {
                String tip = hovered.name.equals("XrayMode") ? "Зараз: " + XRAY_MODES[xrayMode] + " (клік — далі)" : hovered.description;
                int tipW = tr.getWidth(tip) + 12, tx = clampInt(mouseX + 10, 4, this.width - tipW - 4);
                int ty = mouseY - 20 < 4 ? mouseY + 12 : mouseY - 20;
                ctx.fill(tx, ty, tx + tipW, ty + 16, withAlpha(0x0D061A, Math.round(headerAlpha * 0.94f)));
                drawAnimatedNeonBorder(ctx, tx, ty, tipW, 16, timeSec * 0.8f, headerAlpha);
                ctx.drawTextWithShadow(tr, tip, tx + 6, ty + 4, withAlpha(0xFFFFFF, headerAlpha));
            }
        }
    }
}
