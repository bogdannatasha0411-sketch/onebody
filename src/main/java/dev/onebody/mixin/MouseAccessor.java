package dev.onebody.mixin;

import net.minecraft.client.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Mouse.class)
public interface MouseAccessor {
    @Accessor("x")
    void onebody$setX(double value);

    @Accessor("y")
    void onebody$setY(double value);
}
