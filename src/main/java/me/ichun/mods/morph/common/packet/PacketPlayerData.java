package me.ichun.mods.morph.common.packet;

import me.ichun.mods.ichunutil.common.network.AbstractPacket;
import me.ichun.mods.morph.common.Morph;
import me.ichun.mods.morph.common.morph.save.PlayerMorphData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Player;

import java.util.Optional;
public class PacketPlayerData extends AbstractPacket
{
    public CompoundTag nbt;

    public PacketPlayerData(){}

    public PacketPlayerData(CompoundTag nbt)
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
    public Optional<Runnable> process(Player player)
    {
        PlayerMorphData playerMorphData = new PlayerMorphData();
        playerMorphData.read(nbt);

        return Optional.of(() -> {
            Morph.eventHandlerClient.setPlayerMorphData(playerMorphData);
        });
    }
}
