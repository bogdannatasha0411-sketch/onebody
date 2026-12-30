package dev.onebody.mixin;

import dev.onebody.SkinMix;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.util.SkinTextures;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractClientPlayerEntity.class)
public class SkinMixin {
    @Inject(method = "getSkinTextures", at = @At("HEAD"), cancellable = true)
    private void onebody$mixedSkin(CallbackInfoReturnable<SkinTextures> cir) {
        SkinTextures mixed = SkinMix.get(((AbstractClientPlayerEntity) (Object) this).getUuid());
        if (mixed != null) cir.setReturnValue(mixed);
    }
}
