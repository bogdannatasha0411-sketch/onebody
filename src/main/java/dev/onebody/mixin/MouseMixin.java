package dev.onebody.mixin;

import dev.onebody.Control;
import dev.onebody.OneBodyClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Mouse.class)
public class MouseMixin {
    @Inject(method = "onMouseScroll", at = @At("HEAD"), cancellable = true)
    private void onebody$scroll(long window, double horizontal, double vertical, CallbackInfo ci) {
        if (OneBodyClient.state == 0 || MinecraftClient.getInstance().currentScreen != null) return;
        boolean owns = (OneBodyClient.groups & Control.CLICK.bit()) != 0;
        if (OneBodyClient.state == 1 && owns) return;
        if (OneBodyClient.state == 2 && owns) OneBodyClient.scroll += vertical;
        ci.cancel();
    }

    // Пока мышка у друга, своя мышь тела в меню не двигается и не кликает
    @Inject(method = "onCursorPos", at = @At("HEAD"), cancellable = true)
    private void onebody$move(long window, double x, double y, CallbackInfo ci) {
        if (OneBodyClient.foreignMouse()) ci.cancel();
    }

    @Inject(method = "onMouseButton", at = @At("HEAD"), cancellable = true)
    private void onebody$button(long window, int button, int action, int mods, CallbackInfo ci) {
        if (OneBodyClient.foreignMouse()) ci.cancel();
    }
}
