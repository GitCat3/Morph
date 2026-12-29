package me.ichun.mods.morph.common.packet;

import me.ichun.mods.ichunutil.common.network.AbstractPacket;
import me.ichun.mods.morph.client.gui.mob.WorkspaceMobData;
import me.ichun.mods.morph.client.gui.nbt.WorkspaceNbt;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.util.Optional;
public class PacketOpenGenerator extends AbstractPacket
{
    public int targetId;

    public PacketOpenGenerator(){}

    public PacketOpenGenerator(int targetId)
    {
        this.targetId = targetId;
    }

    @Override
    public void writeTo(FriendlyByteBuf buf)
    {
        buf.writeInt(targetId);
    }

    @Override
    public void readFrom(FriendlyByteBuf buf)
    {
        targetId = buf.readInt();
    }

    @Override
    public Optional<Runnable> process(Player player)
    {
        return Optional.of(this::handleClient);
    }

    @OnlyIn(Dist.CLIENT)
    private void handleClient()
    {
        Minecraft mc = Minecraft.getInstance();
        if(targetId >= 0)
        {
            Entity target = mc.level.getEntity(targetId);

            if(target instanceof LivingEntity && !(target instanceof Player))
            {
                LivingEntity living = (LivingEntity)target;
                Minecraft.getInstance().setScreen(new WorkspaceNbt(Minecraft.getInstance().screen, living));
            }
        }
        else
        {
            Minecraft.getInstance().setScreen(new WorkspaceMobData(Minecraft.getInstance().screen));
        }
    }
}
