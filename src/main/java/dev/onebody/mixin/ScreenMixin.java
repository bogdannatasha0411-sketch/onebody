package dev.onebody.mixin;

import dev.onebody.OneBodyClient;
import net.minecraft.client.gui.screen.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Screen.class)
public class ScreenMixin {
    @Inject(method = "hasShiftDown", at = @At("HEAD"), cancellable = true)
    private static void onebody$shift(CallbackInfoReturnable<Boolean> cir) {
        if (OneBodyClient.remoteShift()) cir.setReturnValue(true);
    }
}
