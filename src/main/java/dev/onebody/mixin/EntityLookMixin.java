package dev.onebody.mixin;

import dev.onebody.Control;
import dev.onebody.OneBodyClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public class EntityLookMixin {
    // Хозяин тела не крутит головой, если обзор отдан другому
    @Inject(method = "changeLookDirection", at = @At("HEAD"), cancellable = true)
    private void onebody$block(double x, double y, CallbackInfo ci) {
        if (OneBodyClient.state == 0 || (Object) this != MinecraftClient.getInstance().player) return;
        boolean owns = (OneBodyClient.groups & Control.LOOK.bit()) != 0;
        if (OneBodyClient.state == 2) {
            if (owns) {
                OneBodyClient.lookX += (float) x;
                OneBodyClient.lookY += (float) y;
            }
            ci.cancel();
        } else if (!owns) {
            ci.cancel();
        }
    }
}
