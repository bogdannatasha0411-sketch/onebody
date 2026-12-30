package dev.onebody.mixin;

import net.minecraft.client.gui.screen.ingame.HandledScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(HandledScreen.class)
public interface HandledScreenAccessor {
    @Accessor("x")
    int onebody$x();

    @Accessor("y")
    int onebody$y();

    @Accessor("backgroundWidth")
    int onebody$width();

    @Accessor("backgroundHeight")
    int onebody$height();
}
