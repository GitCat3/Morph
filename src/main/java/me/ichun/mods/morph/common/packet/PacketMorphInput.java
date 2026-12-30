package me.ichun.mods.morph.common.packet;

import me.ichun.mods.ichunutil.common.network.AbstractPacket;
import me.ichun.mods.morph.api.morph.MorphVariant;
import me.ichun.mods.morph.common.Morph;
import me.ichun.mods.morph.common.morph.MorphHandler;
import me.ichun.mods.morph.common.morph.save.PlayerMorphData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;

import java.util.Optional;
public class PacketMorphInput extends AbstractPacket
{
    public String identifier;
    public boolean inputFavourite;
    public boolean isFavourite;
    public boolean isDelete;

    public PacketMorphInput(){}

    public PacketMorphInput(String identifier, boolean inputFavourite, boolean isFavourite, boolean isDelete)
    {
        this.identifier = identifier;
        this.inputFavourite = inputFavourite;
        this.isFavourite = isFavourite;
        this.isDelete = isDelete;
    }

    @Override
    public void writeTo(FriendlyByteBuf buf)
    {
        buf.writeUtf(identifier);
        buf.writeBoolean(inputFavourite);
        buf.writeBoolean(isFavourite);
        buf.writeBoolean(isDelete);
    }

    @Override
    public void readFrom(FriendlyByteBuf buf)
    {
        identifier = buf.readUtf();
        inputFavourite = buf.readBoolean();
        isFavourite = buf.readBoolean();
        isDelete = buf.readBoolean();
    }

    @Override
    public Optional<Runnable> process(net.minecraft.world.entity.player.Player player)
    {
        if(!(player instanceof net.minecraft.server.level.ServerPlayer serverPlayer))
        {
            return Optional.empty();
        }
        return Optional.of(() -> {
            PlayerMorphData morphData = MorphHandler.INSTANCE.getPlayerMorphData(serverPlayer);
            for(MorphVariant morph : morphData.morphs)
            {
                MorphVariant.Variant variant = morph.getVariantById(identifier);
                if(variant != null)
                {
                    if(inputFavourite)
                    {
                        variant.isFavourite = isFavourite;

                        MorphHandler.INSTANCE.getSaveData().setDirty();
                    }
                    else if(isDelete)
                    {
                        if(!MorphVariant.IDENTIFIER_DEFAULT_PLAYER_STATE.equals(variant.identifier) && MorphHandler.INSTANCE.getMorphModeName().equals("classic") && morph.removeVariant(variant))
                        {
                            MorphHandler.INSTANCE.getSaveData().setDirty();

                            Morph.channel.sendTo(new PacketUpdateMorph(morph.write(new CompoundTag())), serverPlayer);
                        }
                    }
                    else
                    {
                        if(MorphHandler.INSTANCE.canMorph(serverPlayer))
                        {
                            MorphHandler.INSTANCE.morphTo(serverPlayer, morph.getAsVariant(variant));
                        }
                    }

                    return;
                }
            }
        });
    }
}
