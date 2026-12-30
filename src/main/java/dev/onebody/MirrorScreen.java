package dev.onebody;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/** Копия меню тела на экране помощника. */
public class MirrorScreen extends Screen {
    public MirrorScreen() {
        super(Text.literal("One Body"));
    }

    private static boolean owns() {
        return (OneBodyClient.groups & Control.CLICK.bit()) != 0;
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        View v = OneBodyClient.view;
        if (v == null) return;
        GLFW.glfwSetInputMode(client.getWindow().getHandle(), GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_HIDDEN);
        int left = (width - v.width()) / 2, top = (height - v.height()) / 2;
        ctx.fill(0, 0, width, height, 0x90000000);
        ctx.fill(left, top, left + v.width(), top + v.height(), 0xFFC6C6C6);
        float cx = owns() ? mouseX - left : v.x(), cy = owns() ? mouseY - top : v.y();
        for (View.Item item : v.slots()) {
            int x = left + item.x(), y = top + item.y();
            boolean hover = cx >= item.x() - 1 && cx < item.x() + 17 && cy >= item.y() - 1 && cy < item.y() + 17;
            ctx.fill(x - 1, y - 1, x + 17, y + 17, hover ? 0xFFE0E0E0 : 0xFF8B8B8B);
            draw(ctx, item.stack(), x, y);
        }
        int x = left + (int) cx, y = top + (int) cy;
        ctx.getMatrices().push();
        ctx.getMatrices().translate(0, 0, 300);
        draw(ctx, v.held(), x - 8, y - 8);
        ctx.fill(x, y, x + 2, y + 9, 0xFFFFFFFF);
        ctx.fill(x, y, x + 7, y + 2, 0xFFFFFFFF);
        ctx.getMatrices().pop();
    }

    private void draw(DrawContext ctx, ItemStack stack, int x, int y) {
        if (stack.isEmpty()) return;
        ctx.drawItem(stack, x, y);
        ctx.drawItemInSlot(textRenderer, stack, x, y);
    }

    private void send(double mx, double my, int button, int action, double wheel) {
        View v = OneBodyClient.view;
        if (v == null || !owns()) return;
        ClientPlayNetworking.send(new Payloads.Cursor((float) (mx - (width - v.width()) / 2),
                (float) (my - (height - v.height()) / 2), button, action, (float) wheel));
    }

    @Override
    public void mouseMoved(double mx, double my) { send(mx, my, 0, 0, 0); }

    @Override
    public boolean mouseClicked(double mx, double my, int button) { send(mx, my, button, 1, 0); return true; }

    @Override
    public boolean mouseReleased(double mx, double my, int button) { send(mx, my, button, 2, 0); return true; }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) { send(mx, my, button, 0, 0); return true; }

    @Override
    public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) { send(mx, my, 0, 3, vertical); return true; }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) { return true; }

    @Override
    public boolean shouldPause() { return false; }

    @Override
    public void removed() {
        GLFW.glfwSetInputMode(client.getWindow().getHandle(), GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_NORMAL);
    }
}
