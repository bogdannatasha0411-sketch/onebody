package dev.onebody;

import dev.onebody.mixin.KeyBindingAccessor;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

public class OneBodyClient implements ClientModInitializer {
    public static int state, groups;
    public static double scroll;
    private static int remote, tapped, previous, lastSent, timer;
    private static float yaw, pitch, remoteScroll;
    private static boolean primed;

    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(Payloads.Role.ID, (payload, context) -> {
            state = payload.state();
            groups = payload.groups();
            reset();
            StringBuilder text = new StringBuilder(state == 0 ? "Тело распущено" : "Ты управляешь:");
            for (Control c : Control.values()) if ((groups & c.bit()) != 0) text.append(" [").append(c.title).append(']');
            if (context.client().player != null) context.client().player.sendMessage(Text.literal(text.toString()), false);
        });
        ClientPlayNetworking.registerGlobalReceiver(Payloads.Input.ID, (payload, context) -> {
            tapped |= payload.mask() & ~remote;   // чтобы не терять короткие нажатия
            remote = payload.mask();
            yaw += payload.yaw();
            pitch += payload.pitch();
            remoteScroll += payload.scroll();
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> { state = groups = 0; reset(); });
        ClientTickEvents.START_CLIENT_TICK.register(this::tick);
    }

    private static void reset() {
        remote = tapped = previous = timer = 0;
        yaw = pitch = remoteScroll = 0;
        scroll = 0;
        primed = false;
        lastSent = -1;
        KeyBinding.unpressAll();
    }

    // Порядок = номера битов
    private static List<KeyBinding> bindings(GameOptions o) {
        List<KeyBinding> list = new ArrayList<>(List.of(
                o.forwardKey, o.backKey, o.leftKey, o.rightKey, o.jumpKey, o.sneakKey, o.sprintKey,
                o.inventoryKey, o.dropKey, o.swapHandsKey));
        list.addAll(List.of(o.hotbarKeys));
        list.addAll(List.of(o.attackKey, o.useKey, o.pickItemKey, o.playerListKey));
        return list;
    }

    private void tick(MinecraftClient client) {
        if (state == 0 || client.player == null) return;
        List<KeyBinding> keys = bindings(client.options);
        int mine = Control.maskOf(groups);

        if (state == 1) {
            // Свои группы оставляем как есть, чужие берём от напарников
            for (int i = 0; i < keys.size(); i++) {
                if ((mine & 1 << i) != 0) continue;
                KeyBinding key = keys.get(i);
                boolean down = ((remote | tapped) & 1 << i) != 0;
                boolean fresh = down && (previous & 1 << i) == 0;
                if (key == client.options.inventoryKey && fresh && client.currentScreen instanceof HandledScreen<?> screen) {
                    screen.close();
                    fresh = false;
                }
                key.setPressed(down);
                ((KeyBindingAccessor) key).onebody$setTimesPressed(fresh ? 1 : 0);
            }
            previous = remote | tapped;
            tapped = 0;
            client.player.setYaw(client.player.getYaw() + yaw);
            client.player.setPitch(Math.max(-90, Math.min(90, client.player.getPitch() + pitch)));
            if (remoteScroll != 0 && client.currentScreen == null) client.player.getInventory().scrollInHotbar(remoteScroll);
            yaw = pitch = remoteScroll = 0;
            return;
        }

        int mask = 0;
        for (int i = 0; i < keys.size(); i++) {
            if (client.currentScreen == null && isDown(client, keys.get(i))) mask |= 1 << i;
            silence(keys.get(i));
        }
        mask &= mine;

        // Помощник смотрит чужими глазами, поэтому поворот его персонажа = движение его мыши
        float dyaw = 0, dpitch = 0;
        if (primed && client.currentScreen == null) {
            dyaw = client.player.getYaw();
            dpitch = client.player.getPitch();
        }
        client.player.setYaw(0);
        client.player.setPitch(0);
        primed = true;

        float wheel = (float) scroll;
        scroll = 0;
        if (mask != lastSent || dyaw != 0 || dpitch != 0 || wheel != 0 || ++timer >= 10) {
            ClientPlayNetworking.send(new Payloads.Keys(mask, dyaw, dpitch, wheel));
            lastSent = mask;
            timer = 0;
        }
    }

    private static void silence(KeyBinding key) {
        key.setPressed(false);
        ((KeyBindingAccessor) key).onebody$setTimesPressed(0);
    }

    private static boolean isDown(MinecraftClient client, KeyBinding binding) {
        InputUtil.Key key = KeyBindingHelper.getBoundKeyOf(binding);
        long window = client.getWindow().getHandle();
        if (key.getCode() < 0) return false;
        if (key.getCategory() == InputUtil.Type.MOUSE) {
            return GLFW.glfwGetMouseButton(window, key.getCode()) == GLFW.GLFW_PRESS;
        }
        return InputUtil.isKeyPressed(window, key.getCode());
    }
}
