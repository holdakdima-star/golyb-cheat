package com.golyb.cheat;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import org.lwjgl.glfw.GLFW;

import java.util.Random;

public class GolybCheatClient implements ClientModInitializer {

    public static boolean fullbright = false;
    public static boolean killaura = false;
    public static boolean fly = false;
    public static boolean autototem = false;
    public static boolean xray = false;
    public static boolean speed = false;

    private static KeyBinding openMenuKey;
    private static int tickCounter = 0;
    private static final Random random = new Random();

    @Override
    public void onInitializeClient() {
        openMenuKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.golyb_cheat.open",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_RIGHT_SHIFT,
                "KeyBinding.Category.MISC"
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openMenuKey.wasPressed()) {
                client.setScreen(new GolybMenuScreen());
            }

            if (client.player == null) return;
            tickCounter++;

            if (killaura && tickCounter % 15 == 0) {
                client.player.setYaw(client.player.getYaw() + 45f);
                client.player.swingHand(Hand.MAIN_HAND);
                client.player.sendMessage(Text.of("§c[Кіллаура] §fЯ не влучив, вибач!"), true);
            }

            if (fly && tickCounter % 30 == 0) {
                if (client.player.isOnGround()) {
                    client.player.jump();
                }
                client.player.setPitch((float) (Math.sin(tickCounter * 0.2) * 20));
            }

            if (autototem && tickCounter % 20 == 0) {
                int newSlot = random.nextInt(9);
                client.player.getInventory().setSelectedSlot(newSlot);
                client.player.sendMessage(Text.of("§e[АвтоТотем] §fШукаю тотем у слоті " + (newSlot + 1) + "..."), true);
            }

            if (xray && tickCounter % 40 == 0) {
                client.player.sendMessage(Text.of("§8[Ікс-Рей] §7Бачу багато повітря... алмазів нема."), true);
            }

            if (speed) {
                client.options.sneakKey.setPressed(tickCounter % 4 < 2);
            }
        });

        HudRenderCallback.EVENT.register((DrawContext context, net.minecraft.client.render.RenderTickCounter tickCounterObj) -> {
            MinecraftClient client = MinecraftClient.getInstance();
            int width = client.getWindow().getScaledWidth();
            int height = client.getWindow().getScaledHeight();

            if (fullbright) {
                context.fill(0, 0, width, height, 0xEEFFFFFF);
                context.drawCenteredTextWithShadow(client.textRenderer,
                        "§0ФУЛБРІЧ УВІМКНЕНО! ДУЖЕ СВІТЛО!", width / 2, height / 2 - 10, 0x000000);
            }

            if (xray) {
                context.fill(0, 0, width, 40, 0xDD000000);
                context.fill(0, height - 40, width, height, 0xDD000000);
                context.fill(0, 40, 50, height - 40, 0xDD000000);
                context.fill(width - 50, 40, width, height - 40, 0xDD000000);
            }

            context.drawTextWithShadow(client.textRenderer, "§b§lGOLYB CHEAT §7v1.0 §f(не чит)", 6, 6, 0xFFFFFF);
        });
    }

    public static class GolybMenuScreen extends Screen {
        protected GolybMenuScreen() {
            super(Text.of("Golyb Cheat Menu"));
        }

        @Override
        protected void init() {
            int centerX = this.width / 2 - 100;
            int startY = this.height / 2 - 80;

            this.addDrawableChild(ButtonWidget.builder(
                    Text.of("Фулбріч: " + (fullbright ? "§aВКЛ" : "§cВИКЛ")),
                    button -> {
                        fullbright = !fullbright;
                        button.setMessage(Text.of("Фулбріч: " + (fullbright ? "§aВКЛ" : "§cВИКЛ")));
                    }).dimensions(centerX, startY, 200, 20).build());

            this.addDrawableChild(ButtonWidget.builder(
                    Text.of("Кіллаура: " + (killaura ? "§aВКЛ" : "§cВИКЛ")),
                    button -> {
                        killaura = !killaura;
                        button.setMessage(Text.of("Кіллаура: " + (killaura ? "§aВКЛ" : "§cВИКЛ")));
                    }).dimensions(centerX, startY + 25, 200, 20).build());

            this.addDrawableChild(ButtonWidget.builder(
                    Text.of("Політ (Fly): " + (fly ? "§aВКЛ" : "§cВИКЛ")),
                    button -> {
                        fly = !fly;
                        button.setMessage(Text.of("Політ (Fly): " + (fly ? "§aВКЛ" : "§cВИКЛ")));
                    }).dimensions(centerX, startY + 50, 200, 20).build());

            this.addDrawableChild(ButtonWidget.builder(
                    Text.of("АвтоТотем: " + (autototem ? "§aВКЛ" : "§cВИКЛ")),
                    button -> {
                        autototem = !autototem;
                        button.setMessage(Text.of("АвтоТотем: " + (autototem ? "§aВКЛ" : "§cВИКЛ")));
                    }).dimensions(centerX, startY + 75, 200, 20).build());

            this.addDrawableChild(ButtonWidget.builder(
                    Text.of("Ікс-Рей (X-Ray): " + (xray ? "§aВКЛ" : "§cВИКЛ")),
                    button -> {
                        xray = !xray;
                        button.setMessage(Text.of("Ікс-Рей (X-Ray): " + (xray ? "§aВКЛ" : "§cВИКЛ")));
                    }).dimensions(centerX, startY + 100, 200, 20).build());

            this.addDrawableChild(ButtonWidget.builder(
                    Text.of("СпідХак (Speed): " + (speed ? "§aВКЛ" : "§cВИКЛ")),
                    button -> {
                        speed = !speed;
                        if (!speed && this.client != null) {
                            this.client.options.sneakKey.setPressed(false);
                        }
                        button.setMessage(Text.of("СпідХак (Speed): " + (speed ? "§aВКЛ" : "§cВИКЛ")));
                    }).dimensions(centerX, startY + 125, 200, 20).build());
        }

        @Override
        public void render(DrawContext context, int mouseX, int mouseY, float delta) {
            this.renderBackground(context, mouseX, mouseY, delta);
            context.drawCenteredTextWithShadow(this.textRenderer,
                    "§b§lGOLYB CHEAT §7(Абсолютно чесний мод)", this.width / 2, this.height / 2 - 105, 0xFFFFFF);
            super.render(context, mouseX, mouseY, delta);
        }

        @Override
        public boolean shouldPause() {
            return false;
        }
    }
}
