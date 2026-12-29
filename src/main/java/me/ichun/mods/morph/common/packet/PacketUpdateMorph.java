package me.ichun.mods.morph.common.packet;

import me.ichun.mods.ichunutil.common.network.AbstractPacket;
import me.ichun.mods.morph.api.morph.MorphVariant;
import me.ichun.mods.morph.common.Morph;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;

import java.util.Optional;
public class PacketUpdateMorph extends AbstractPacket //Only used for the full list of variants. Singular morphs should not use this!
{
    public CompoundTag nbt;

    public PacketUpdateMorph(){}

    public PacketUpdateMorph(CompoundTag nbt)
    {
        this.nbt = nbt;
    }

    @Override
    public void writeTo(FriendlyByteBuf buf)
    {
        buf.writeNbt(nbt);
    }

    @Override
    public void readFrom(FriendlyByteBuf buf)
    {
        nbt = buf.readNbt();
    }

    @Override
    public Optional<Runnable> process(net.minecraft.world.entity.player.Player player)
    {
        MorphVariant variant = MorphVariant.createFromNBT(nbt);

        return Optional.of(() -> Morph.eventHandlerClient.updateMorph(variant));
    }
}
