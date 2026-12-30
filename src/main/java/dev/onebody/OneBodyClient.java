package dev.onebody;

import dev.onebody.mixin.HandledScreenAccessor;
import dev.onebody.mixin.KeyBindingAccessor;
import dev.onebody.mixin.MouseAccessor;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.Slot;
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
    private static int remote, tapped, previous, lastSent, timer, heldButton = -1;
    public static float lookX, lookY;
    public static View view;

    @Override
    public void onInitializeClient() {
        SkinMix.init();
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
        });
        ClientPlayNetworking.registerGlobalReceiver(Payloads.Look.ID, (payload, context) -> {
            var player = context.client().player;
            if (state != 1 || player == null || context.client().currentScreen != null) return;
            float dy = payload.dx() * 0.15f, dp = payload.dy() * 0.15f;
            player.setYaw(player.getYaw() + dy);
            player.prevYaw += dy;
            player.setPitch(Math.max(-90, Math.min(90, player.getPitch() + dp)));
            player.prevPitch = Math.max(-90, Math.min(90, player.prevPitch + dp));
        });
        ClientPlayNetworking.registerGlobalReceiver(Payloads.Cursor.ID, (payload, context) -> cursor(context.client(), payload));
        ClientPlayNetworking.registerGlobalReceiver(View.ID, (payload, context) -> {
            if (state != 2) return;
            view = payload;
            MinecraftClient client = context.client();
            if (view.open() && client.currentScreen == null) client.setScreen(new MirrorScreen());
            else if (!view.open() && client.currentScreen instanceof MirrorScreen) client.setScreen(null);
        });
        // Каждый кадр, а не раз в тик: меньше задержка
        HudRenderCallback.EVENT.register((ctx, counter) -> {
            MinecraftClient client = MinecraftClient.getInstance();
            if (state != 2 || client.player == null) return;
            sendInput(client, false);
            drawHud(client, ctx);
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> { state = groups = 0; reset(); });
        ClientTickEvents.START_CLIENT_TICK.register(this::tick);
    }

    private static void reset() {
        remote = tapped = previous = timer = 0;
        lookX = lookY = 0;
        scroll = 0;
        heldButton = -1;
        view = null;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.currentScreen instanceof MirrorScreen) client.setScreen(null);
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
                key.setPressed(down);
                ((KeyBindingAccessor) key).onebody$setTimesPressed(fresh ? 1 : 0);
                // В открытом меню клавиши надо нажимать прямо на экране
                if (fresh && client.currentScreen != null && (Control.KEYS.mask & 1 << i) != 0
                        && key != client.options.playerListKey) {
                    client.currentScreen.keyPressed(KeyBindingHelper.getBoundKeyOf(key).getCode(), 0, 0);
                }
            }
            previous = remote | tapped;
            tapped = 0;
            ClientPlayNetworking.send(capture(client));
            return;
        }

        sendInput(client, ++timer >= 10);
    }

    private static void sendInput(MinecraftClient client, boolean force) {
        List<KeyBinding> keys = bindings(client.options);
        int mine = Control.maskOf(groups);
        int mask = 0;
        if (client.currentScreen == null || client.currentScreen instanceof MirrorScreen) {
            for (int i = 0; i < keys.size(); i++) if (isDown(client, keys.get(i))) mask |= 1 << i;
        }
        mask &= mine;
        float wheel = (float) scroll;
        scroll = 0;
        if (mask != lastSent || wheel != 0 || force) {
            ClientPlayNetworking.send(new Payloads.Keys(mask, 0, 0, wheel));
            lastSent = mask;
            timer = 0;
        }
        if (lookX != 0 || lookY != 0) {
            ClientPlayNetworking.send(new Payloads.Look(lookX, lookY));
            lookX = lookY = 0;
        }
    }

    /** Блокируем все игровые клавиши помощника */
    public static boolean blocked(KeyBinding key) {
        MinecraftClient client = MinecraftClient.getInstance();
        return state == 2 && client.options != null && bindings(client.options).contains(key);
    }

    /** Шифт помощника работает в меню тела (шифт-клик) */
    public static boolean remoteShift() {
        return state == 1 && (groups & Control.JUMP.bit()) == 0 && (remote & 1 << 5) != 0;
    }

    public static boolean foreignMouse() {
        return state == 1 && (groups & Control.CLICK.bit()) == 0
                && MinecraftClient.getInstance().currentScreen instanceof HandledScreen<?>;
    }

    private static void cursor(MinecraftClient client, Payloads.Cursor c) {
        if (state != 1) return;
        Screen screen = client.currentScreen;
        if (!(screen instanceof HandledScreen<?>)) {
            if (c.action() == 3 && client.player != null) client.player.getInventory().scrollInHotbar(c.wheel());
            return;
        }
        HandledScreenAccessor box = (HandledScreenAccessor) screen;
        double x = box.onebody$x() + c.x(), y = box.onebody$y() + c.y();
        var window = client.getWindow();
        MouseAccessor mouse = (MouseAccessor) client.mouse;
        double oldX = client.mouse.getX(), oldY = client.mouse.getY();
        double realX = x * window.getWidth() / window.getScaledWidth();
        double realY = y * window.getHeight() / window.getScaledHeight();
        mouse.onebody$setX(realX);
        mouse.onebody$setY(realY);
        if (c.action() == 1) {
            heldButton = c.button();
            screen.mouseClicked(x, y, c.button());
        } else if (c.action() == 2) {
            heldButton = -1;
            screen.mouseReleased(x, y, c.button());
        } else if (c.action() == 3) {
            screen.mouseScrolled(x, y, 0, c.wheel());
        } else if (heldButton >= 0) {
            screen.mouseDragged(x, y, heldButton,
                    (realX - oldX) * window.getScaledWidth() / window.getWidth(),
                    (realY - oldY) * window.getScaledHeight() / window.getHeight());
        }
    }

    private static View capture(MinecraftClient client) {
        var player = client.player;
        List<View.Item> slots = new ArrayList<>();
        ItemStack held = ItemStack.EMPTY;
        boolean open = false;
        int w = 0, h = 0;
        float x = 0, y = 0;
        if (client.currentScreen instanceof HandledScreen<?> screen) {
            open = true;
            HandledScreenAccessor box = (HandledScreenAccessor) screen;
            w = box.onebody$width();
            h = box.onebody$height();
            var window = client.getWindow();
            x = (float) (client.mouse.getX() * window.getScaledWidth() / window.getWidth()) - box.onebody$x();
            y = (float) (client.mouse.getY() * window.getScaledHeight() / window.getHeight()) - box.onebody$y();
            for (Slot slot : screen.getScreenHandler().slots) {
                if (slot.isEnabled()) slots.add(new View.Item(slot.x, slot.y, slot.getStack().copy()));
            }
            held = screen.getScreenHandler().getCursorStack().copy();
        }
        List<ItemStack> bar = new ArrayList<>();
        for (int i = 0; i < 9; i++) bar.add(player.getInventory().main.get(i).copy());
        bar.add(player.getInventory().offHand.get(0).copy());
        return new View(open, w, h, slots, held, x, y, bar, player.getInventory().selectedSlot,
                player.getHealth(), player.getHungerManager().getFoodLevel(), player.getArmor(), player.experienceLevel);
    }

    private static void drawHud(MinecraftClient client, DrawContext ctx) {
        View v = view;
        if (v == null) return;
        int width = ctx.getScaledWindowWidth(), height = ctx.getScaledWindowHeight();
        int left = width / 2 - 90, top = height - 22;
        for (int i = 0; i < v.hotbar().size(); i++) {
            int x = i < 9 ? left + i * 20 : left - 26;
            ctx.fill(x, top, x + 20, top + 20, i == v.selected() ? 0xD0FFFFFF : 0x90000000);
            ItemStack stack = v.hotbar().get(i);
            if (stack.isEmpty()) continue;
            ctx.drawItem(stack, x + 2, top + 2);
            ctx.drawItemInSlot(client.textRenderer, stack, x + 2, top + 2);
        }
        ctx.drawTextWithShadow(client.textRenderer, "❤ " + (int) Math.ceil(v.health()), left, top - 12, 0xFF5555);
        ctx.drawTextWithShadow(client.textRenderer, "Еда " + v.food(), left + 135, top - 12, 0xFFAA33);
        ctx.drawTextWithShadow(client.textRenderer, "Броня " + v.armor(), left, top - 23, 0xCCCCCC);
        ctx.drawTextWithShadow(client.textRenderer, "Ур. " + v.level(), left + 80, top - 12, 0x80FF20);
        if (client.currentScreen == null) {
            ctx.fill(width / 2 - 4, height / 2, width / 2 + 5, height / 2 + 1, 0xFFFFFFFF);
            ctx.fill(width / 2, height / 2 - 4, width / 2 + 1, height / 2 + 5, 0xFFFFFFFF);
        }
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
