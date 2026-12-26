package mymod;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayDeque;

public class MyModClient implements ClientModInitializer {
    private boolean hud = true, bright, sprint, streamer;
    private boolean wasAttack, wasUse, wasDead;
    private String death = "";
    private final ArrayDeque<Long> left = new ArrayDeque<>(), right = new ArrayDeque<>();

    @Override
    public void onInitializeClient() {
        KeyBinding.Category cat = KeyBinding.Category.create(Identifier.of("mymod", "main"));
        KeyBinding hudKey = key("hud", GLFW.GLFW_KEY_H, cat);
        KeyBinding brightKey = key("bright", GLFW.GLFW_KEY_B, cat);
        KeyBinding sprintKey = key("sprint", GLFW.GLFW_KEY_N, cat);
        KeyBinding streamerKey = key("streamer", GLFW.GLFW_KEY_J, cat);

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (hudKey.wasPressed()) hud = !hud;
            while (sprintKey.wasPressed()) {
                sprint = !sprint;
                if (!sprint) mc.options.sprintKey.setPressed(false);
            }
            while (streamerKey.wasPressed()) streamer = !streamer;
            while (brightKey.wasPressed()) {
                bright = !bright;
                if (!bright && mc.player != null) mc.player.removeStatusEffect(StatusEffects.NIGHT_VISION);
            }
            if (mc.player == null) return;

            if (bright) mc.player.addStatusEffect(
                    new StatusEffectInstance(StatusEffects.NIGHT_VISION, 400, 0, false, false, false));
            if (sprint) mc.options.sprintKey.setPressed(true);

            long now = System.currentTimeMillis();
            boolean attack = mc.options.attackKey.isPressed();
            boolean use = mc.options.useKey.isPressed();
            if (attack && !wasAttack) left.add(now);
            if (use && !wasUse) right.add(now);
            wasAttack = attack;
            wasUse = use;
            left.removeIf(t -> now - t > 1000);
            right.removeIf(t -> now - t > 1000);

            boolean dead = mc.player.isDead();
            if (dead && !wasDead) death = mc.player.getBlockPos().toShortString();
            wasDead = dead;
        });

        HudElementRegistry.addLast(Identifier.of("mymod", "hud"), (ctx, tick) -> draw(ctx));
    }

    private static KeyBinding key(String name, int code, KeyBinding.Category cat) {
        return KeyBindingHelper.registerKeyBinding(
                new KeyBinding("key.mymod." + name, InputUtil.Type.KEYSYM, code, cat));
    }

    private void draw(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!hud || mc.player == null || mc.options.hudHidden) return;

        int y = 4;
        PlayerListEntry me = mc.getNetworkHandler() == null ? null
                : mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
        y = line(ctx, "FPS: " + mc.getCurrentFps() + "  Ping: " + (me == null ? 0 : me.getLatency()), y);
        y = line(ctx, "CPS: " + left.size() + " | " + right.size(), y);
        if (!streamer) {
            y = line(ctx, "XYZ: " + mc.player.getBlockPos().toShortString(), y);
            if (!death.isEmpty()) y = line(ctx, "Смерть: " + death, y);
        }

        ItemStack held = mc.player.getMainHandStack();
        if (held.isDamageable())
            y = line(ctx, "Прочность: " + (held.getMaxDamage() - held.getDamage()), y);

        for (StatusEffectInstance e : mc.player.getStatusEffects()) {
            if (bright && e.getEffectType().equals(StatusEffects.NIGHT_VISION)) continue;
            String time = e.isInfinite() ? "∞" : (e.getDuration() / 20) + "s";
            y = line(ctx, e.getEffectType().value().getName().getString() + " " + (e.getAmplifier() + 1) + " : " + time, y);
        }

        box(ctx, "W", 26, y + 4, mc.options.forwardKey);
        box(ctx, "A", 4, y + 26, mc.options.leftKey);
        box(ctx, "S", 26, y + 26, mc.options.backKey);
        box(ctx, "D", 48, y + 26, mc.options.rightKey);
        box(ctx, "_", 26, y + 48, mc.options.jumpKey);
    }

    private int line(DrawContext ctx, String s, int y) {
        ctx.drawTextWithShadow(MinecraftClient.getInstance().textRenderer, s, 4, y, 0xFFFFFFFF);
        return y + 10;
    }

    private void box(DrawContext ctx, String s, int x, int y, KeyBinding k) {
        ctx.fill(x, y, x + 20, y + 20, k.isPressed() ? 0xC0FFFFFF : 0x80000000);
        ctx.drawTextWithShadow(MinecraftClient.getInstance().textRenderer, s, x + 7, y + 6,
                k.isPressed() ? 0xFF000000 : 0xFFFFFFFF);
    }
}
