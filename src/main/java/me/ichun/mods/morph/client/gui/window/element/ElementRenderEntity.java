package me.ichun.mods.morph.client.gui.window.element;

import com.mojang.blaze3d.vertex.PoseStack;
import me.ichun.mods.ichunutil.client.gui.bns.Fragment;
import me.ichun.mods.ichunutil.client.gui.bns.window.view.element.Element;
import me.ichun.mods.ichunutil.client.render.RenderHelper;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.Util;
import javax.annotation.Nonnull;

public class ElementRenderEntity extends Element<Fragment<?>>
{
    private static final PoseStack LIGHT_STACK = Util.make(new PoseStack(), stack -> stack.translate(1D, -1D, 0D));

    @Nonnull
    public LivingEntity entToRender;

    public float renderScale;

    public ElementRenderEntity(@Nonnull Fragment<?> parent)
    {
        super(parent);
        renderScale = 1.0F;
    }

    public ElementRenderEntity(@Nonnull Fragment<?> parent, float scale)
    {
        super(parent);
        renderScale = scale;
    }

    public ElementRenderEntity setEntityToRender(LivingEntity ent)
    {
        entToRender = ent;
        return this;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick)
    {
        PoseStack stack = graphics.pose();
        if(renderMinecraftStyle() > 0)
        {
            bindTexture(resourceHorse());
            cropAndStitch(stack, getLeft() - 1, getTop() - 1, width + 2, height + 2, 2, 79, 17, 90, 54, 256, 256);
        }
        else
        {
            RenderHelper.drawColour(graphics, getTheme().elementListBorder, 255, getLeft() - 1, getTop() - 1, width + 2, 1, 0); //top
            RenderHelper.drawColour(graphics, getTheme().elementListBorder, 255, getLeft() - 1, getTop() - 1, 1, height + 2, 0); //left
            RenderHelper.drawColour(graphics, getTheme().elementListBorder, 255, getLeft() - 1, getBottom(), width + 2, 1, 0); //bottom
            RenderHelper.drawColour(graphics, getTheme().elementListBorder, 255, getRight(), getTop() - 1, 1, height + 2, 0); //right
        }

        graphics.fill(getLeft(), getTop(), getRight(), getBottom(), 0xFF000000);

        EntityDimensions livingSize = entToRender.getDimensions(Pose.STANDING);
        float entSize = Math.max(livingSize.width, livingSize.height) / 1.95F; //1.95F = zombie height

        float entScale = renderScale * (1F / Math.max(1F, entSize));

        InventoryScreen.renderEntityInInventoryFollowsMouse(graphics, getLeft() + width / 2, getBottom() - 15,
                Math.max(1, Math.round(35 * entScale)), (float)mouseX, (float)mouseY, entToRender);
    }

    @Override
    public int getMinHeight()
    {
        return height;
    }
}
