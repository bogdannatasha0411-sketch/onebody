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
}
