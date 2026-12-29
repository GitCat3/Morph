package me.ichun.mods.morph.common.packet;

import me.ichun.mods.ichunutil.common.network.AbstractPacket;
import me.ichun.mods.morph.common.Morph;
import me.ichun.mods.morph.common.morph.MorphHandler;
import net.minecraft.world.entity.player.Player;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;

import java.util.Optional;
import java.util.UUID;

public class PacketRequestMorphInfo extends AbstractPacket
{
    public UUID playerId;

    public PacketRequestMorphInfo(){}

    public PacketRequestMorphInfo(UUID id)
    {
        playerId = id;
    }

    @Override
    public void writeTo(FriendlyByteBuf buf)
    {
        buf.writeUUID(playerId);
    }

    @Override
    public void readFrom(FriendlyByteBuf buf)
    {
        playerId = buf.readUUID();
    }

    @Override
    public Optional<Runnable> process(Player sender)
    {
        if(!(sender instanceof net.minecraft.server.level.ServerPlayer serverPlayer))
        {
            return Optional.empty();
        }
        return Optional.of(() -> {
            Player player = serverPlayer.serverLevel().getPlayerByUUID(playerId);
            if(player != null && !player.isRemoved())
            {
                Morph.channel.sendTo(new PacketMorphInfo(player.getId(), MorphHandler.INSTANCE.getMorphInfo(player).write(new CompoundTag())), serverPlayer);
            }
        });
    }
}
