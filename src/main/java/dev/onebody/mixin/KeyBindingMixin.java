package dev.onebody.mixin;

import dev.onebody.OneBodyClient;
import net.minecraft.client.option.KeyBinding;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(KeyBinding.class)
public class KeyBindingMixin {
    @Inject(method = {"isPressed", "wasPressed"}, at = @At("HEAD"), cancellable = true)
    private void onebody$block(CallbackInfoReturnable<Boolean> cir) {
        if (OneBodyClient.blocked((KeyBinding) (Object) this)) cir.setReturnValue(false);
    }
}
