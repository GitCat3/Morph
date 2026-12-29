package me.ichun.mods.morph.common.packet;

import me.ichun.mods.ichunutil.common.entity.EntityHelper;
import me.ichun.mods.ichunutil.common.network.AbstractPacket;
import me.ichun.mods.morph.client.entity.EntityAcquisition;
import me.ichun.mods.morph.common.Morph;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.Optional;
public class PacketAcquisition extends AbstractPacket
{
    public int originId;
    public int acquiredId;

    public boolean isMorphAcquisition;

    public PacketAcquisition(){}

    public PacketAcquisition(int originId, int acquiredId, boolean isMorphAcquisition)
    {
        this.originId = originId;
        this.acquiredId = acquiredId;
        this.isMorphAcquisition = isMorphAcquisition;
    }

    @Override
    public void writeTo(FriendlyByteBuf buf)
    {
        buf.writeInt(originId);
        buf.writeInt(acquiredId);
        buf.writeBoolean(isMorphAcquisition);
    }

    @Override
    public void readFrom(FriendlyByteBuf buf)
    {
        originId = buf.readInt();
        acquiredId = buf.readInt();
        isMorphAcquisition = buf.readBoolean();
    }

    @Override
    public Optional<Runnable> process(net.minecraft.world.entity.player.Player player)
    {
        if(isMorphAcquisition && (Morph.configClient.acquisitionPlayAnimation == 1 || Morph.configClient.acquisitionPlayAnimation == 3)|| !isMorphAcquisition && Morph.configClient.acquisitionPlayAnimation >= 2)
        {
            return Optional.of(this::handleClient);
        }
        return Optional.empty();
    }

    @OnlyIn(Dist.CLIENT)
    private void handleClient()
    {
        Minecraft mc = Minecraft.getInstance();
        Entity origin = mc.level.getEntity(originId);
        Entity acquired = mc.level.getEntity(acquiredId);

        if(origin instanceof LivingEntity && acquired instanceof LivingEntity)
        {
            LivingEntity livingAcquired = (LivingEntity)acquired;
            EntityAcquisition ent = Morph.EntityTypes.ACQUISITION.get().create(mc.level).setTargets((LivingEntity)origin, livingAcquired, isMorphAcquisition);
            mc.level.putNonPlayerEntity(ent.getId(), ent);
            if(livingAcquired != mc.player)
            {
                livingAcquired.remove(Entity.RemovalReason.DISCARDED);
            }
            else
            {
                livingAcquired.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, origin.position());
            }

            livingAcquired.deathTime = 0;
            livingAcquired.hurtTime = 0;
        }
    }
}
