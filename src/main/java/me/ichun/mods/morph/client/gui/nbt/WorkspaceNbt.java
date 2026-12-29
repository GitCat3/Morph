package me.ichun.mods.morph.client.gui.nbt;

import me.ichun.mods.ichunutil.client.gui.bns.Workspace;
import me.ichun.mods.ichunutil.client.gui.bns.constraint.Constraint;
import me.ichun.mods.morph.client.gui.nbt.window.WindowNbt;
import me.ichun.mods.morph.common.Morph;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.network.chat.Component;

public class WorkspaceNbt extends Workspace
{
    public static final int PADDING_VERTICAL = 15;

    public final LivingEntity target;
    public final WindowNbt windowNbt;

    public WorkspaceNbt(Screen lastScreen, LivingEntity target)
    {
        super(lastScreen, Component.translatable("morph.gui.workspace.nbt.title"));
        setMinecraftStyle(Morph.configClient.guiMinecraftStyle);

        this.target = target;

        windowNbt = new WindowNbt(this);
        windowNbt.size(0, 20);
        windowNbt.constraints().top(this, Constraint.Property.Type.TOP, PADDING_VERTICAL).bottom(this, Constraint.Property.Type.BOTTOM, PADDING_VERTICAL).width(this, Constraint.Property.Type.WIDTH, 85);
        windows.add(windowNbt); //add to end of list
    }

    @Override
    public boolean canDockWindows()
    {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics graphics)
    {
        super.renderBackground(graphics);
    }
}
