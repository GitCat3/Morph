package me.ichun.mods.morph.mixin;

import net.minecraft.world.entity.animal.horse.Llama;
import net.minecraft.world.item.DyeColor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Llama.class)
public interface LlamaInvokerMixin
{
    @Invoker("setSwag")
    void morph$setSwag(DyeColor color);
}
