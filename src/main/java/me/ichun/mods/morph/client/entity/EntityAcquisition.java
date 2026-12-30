package me.ichun.mods.morph.client.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import me.ichun.mods.morph.client.render.MorphRenderHandler;
import me.ichun.mods.morph.common.Morph;
import net.minecraft.client.Minecraft;
import net.minecraft.client.CameraType;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.core.Direction;
import com.mojang.math.Axis;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.world.phys.AABB;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.EnumSet;

@OnlyIn(Dist.CLIENT)
public class EntityAcquisition extends Entity
{
    @Nonnull
    public LivingEntity livingOrigin;
    @Nonnull
    public LivingEntity livingAcquired;

    public boolean isMorphAcquisition;

    public ArrayList<Tendril> tendrils = new ArrayList<>();
    public ArrayList<FlyingPiece> pieces = new ArrayList<>();
    public boolean brokenApart = false;

    public int maxRequiredTendrils;
    public int age;

    public MorphRenderHandler.ModelRendererCapture acquiredCapture = new MorphRenderHandler.ModelRendererCapture();

    public EntityAcquisition(EntityType<?> entityTypeIn, Level worldIn)
    {
        super(entityTypeIn, worldIn);
        setInvisible(true);
        setInvulnerable(true);
    }

    public EntityAcquisition setTargets(@Nonnull LivingEntity origin, @Nonnull LivingEntity acquired, boolean isMorphAcquisition)
    {
        this.livingOrigin = origin;
        this.livingAcquired = acquired;
        this.isMorphAcquisition = isMorphAcquisition;

        syncWithOriginPosition();
        return this;
    }

    @Override
    public void tick()
    {
        super.tick();

        age++;

        if(!livingOrigin.isAlive() || livingOrigin.level() != level()) //parent is "dead"
        {
            if(livingOrigin.isRemoved())
            {
                discard();
            }
        }
        else if(age > Morph.configClient.acquisitionTendrilMaxChild * 10 + 100) //probably too long, kill it off
        {
            discard();
        }
        else //parent is "alive" and safe
        {
            this.setPos(livingOrigin.getX(), livingOrigin.getY() + (livingOrigin.getBbHeight() / 2D), livingOrigin.getZ());
            this.setYRot(livingOrigin.getYRot());
            this.setXRot(livingOrigin.getXRot());

            if(brokenApart)
            {
                boolean allDone = true;
                for(FlyingPiece piece : pieces)
                {
                    if(!piece.isDone())
                    {
                        piece.tick();
                        allDone = false;
                    }
                }
                if(allDone)
                {
                    discard();
                }
            }
        }
    }

    public Vec3 getTargetPos()
    {
        return livingAcquired.position().add(0D, livingAcquired.getBbHeight() / 2D, 0D);
    }

    public AABB getRenderBoundingBox()
    {
        return livingOrigin.getBoundingBox().minmax(livingAcquired.getBoundingBox());
    }

    @Override
    protected void defineSynchedData(){}

    @Override
    protected void readAdditionalSaveData(CompoundTag compound){}

    @Override
    protected void addAdditionalSaveData(CompoundTag compound){}

    @Override
    public Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getAddEntityPacket()
    {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    public void syncWithOriginPosition()
    {
        double height = livingOrigin.getBbHeight() / 2D;
        setPos(livingOrigin.getX(), livingOrigin.getY() + height, livingOrigin.getZ());
        setYRot(livingOrigin.getYRot());
        setXRot(livingOrigin.getXRot());
    }

    public void breakApart(Vec3 acquiredOffset)
    {
        if(brokenApart || acquiredCapture == null)
        {
            return;
        }
        brokenApart = true;
        pieces.clear();

        if(acquiredCapture.infos.isEmpty())
        {
            discard();
            return;
        }

        double dist = livingOrigin.distanceTo(livingAcquired);
        for(MorphRenderHandler.ModelRendererCapture.CaptureInfo info : acquiredCapture.infos)
        {
            Vector3f localCenter = new Vector3f(
                    (info.cube.minX + info.cube.maxX) * 0.5F / 16F,
                    (info.cube.minY + info.cube.maxY) * 0.5F / 16F,
                    (info.cube.minZ + info.cube.maxZ) * 0.5F / 16F
            );
            info.pose.pose().transformPosition(localCenter);
            Vec3 partCenter = acquiredOffset.add(localCenter.x, localCenter.y, localCenter.z);

            double burstX = (random.nextDouble() - 0.5D) * 0.9D;
            double burstY = random.nextDouble() * 0.7D + 0.15D;
            double burstZ = (random.nextDouble() - 0.5D) * 0.9D;
            Vec3 controlOffset = partCenter.add(burstX, burstY, burstZ);

            int delay = random.nextInt(8);
            int duration = Math.max(10, (int)(12 + dist * 2.0D) + random.nextInt(8));

            pieces.add(new FlyingPiece(info, localCenter, partCenter, controlOffset, delay, duration,
                    (float)(random.nextGaussian() * 14D),
                    (float)(random.nextGaussian() * 14D),
                    (float)(random.nextGaussian() * 14D)));
        }

        acquiredCapture = null;
    }

    public class FlyingPiece
    {
        private final MorphRenderHandler.ModelRendererCapture.CaptureInfo info;
        private final Vector3f localCenter;
        private final Vec3 startPos;
        private final Vec3 controlPos;
        private final int delay;
        private final int duration;
        private final float spinX;
        private final float spinY;
        private final float spinZ;

        private int elapsed;
        private float rotX;
        private float rotY;
        private float rotZ;
        private float prevRotX;
        private float prevRotY;
        private float prevRotZ;

        public FlyingPiece(MorphRenderHandler.ModelRendererCapture.CaptureInfo info, Vector3f localCenter,
                           Vec3 startPos, Vec3 controlPos, int delay, int duration,
                           float spinX, float spinY, float spinZ)
        {
            this.info = info;
            this.localCenter = localCenter;
            this.startPos = startPos;
            this.controlPos = controlPos;
            this.delay = delay;
            this.duration = duration;
            this.spinX = spinX;
            this.spinY = spinY;
            this.spinZ = spinZ;
        }

        public void tick()
        {
            elapsed++;
            prevRotX = rotX;
            prevRotY = rotY;
            prevRotZ = rotZ;
            if(elapsed > delay)
            {
                rotX += spinX;
                rotY += spinY;
                rotZ += spinZ;
            }
        }

        public boolean isDone()
        {
            return elapsed >= delay + duration;
        }

        public void render(EntityAcquisition acquisition, PoseStack stack, VertexConsumer vertexBuilder, int light, int overlay, float partialTick)
        {
            if(isDone())
            {
                return;
            }

            float rawT = (elapsed - delay + partialTick) / (float)duration;
            float t = Mth.clamp(rawT, 0F, 1F);
            // Ease-in so pieces break apart cleanly before accelerating into the player
            float easedT = t * t * (1.2F - 0.2F * t);
            float inv = 1F - easedT;

            // Quadratic Bezier from startPos through controlPos to (0, 0, 0) (player center)
            double x = inv * inv * startPos.x + 2D * inv * easedT * controlPos.x;
            double y = inv * inv * startPos.y + 2D * inv * easedT * controlPos.y;
            double z = inv * inv * startPos.z + 2D * inv * easedT * controlPos.z;

            float scale = 1F - t * t * t;
            float alpha = 1F;
            Minecraft minecraft = Minecraft.getInstance();
            if(acquisition.livingOrigin == minecraft.getCameraEntity() && minecraft.options.getCameraType() == CameraType.FIRST_PERSON)
            {
                alpha = 1F - Mth.clamp((t - 0.6F) / 0.4F, 0F, 1F);
            }
            if(scale <= 0.01F || alpha <= 0.01F)
            {
                return;
            }

            float rx = Mth.lerp(partialTick, prevRotX, rotX);
            float ry = Mth.lerp(partialTick, prevRotY, rotY);
            float rz = Mth.lerp(partialTick, prevRotZ, rotZ);

            stack.pushPose();
            stack.translate(x, y, z);
            stack.scale(scale, scale, scale);
            stack.mulPose(Axis.XP.rotationDegrees(rx));
            stack.mulPose(Axis.YP.rotationDegrees(ry));
            stack.mulPose(Axis.ZP.rotationDegrees(rz));
            stack.translate(-localCenter.x, -localCenter.y, -localCenter.z);
            info.createAndRender(stack, vertexBuilder, light, overlay, alpha);
            stack.popPose();
        }
    }

    public class Tendril
    {
        @Nullable
        private Tendril parent; //if null, is the base tendril

        private Tendril child;
        private Vec3 offset;
        private float yaw;
        private float pitch;
        private float lastHeight = 1F;
        private float height = 1F;

        private float maxGrowth = 7F + (float)random.nextGaussian() * 2F;

        private boolean retract;
        private int retractTime;

        private float prevRotateSpin;
        private float rotateSpin;
        private float spinFactor = (float)random.nextGaussian() * 15F;

        public int depth = 0;

        private MorphRenderHandler.ModelRendererCapture capture;

        public Tendril(Tendril parent)
        {
            this.parent = parent;
            if(parent != null)
            {
                this.offset = parent.getReachOffset().subtract(Vec3.directionFromRotation(parent.pitch, parent.yaw).scale(0.025D));
                this.depth = parent.depth + 1;
            }
            else
            {
                this.offset = new Vec3(0D, 0D, 0D);
            }
        }

        public Tendril headTowards(Vec3 pos, boolean rev)
        {
            float randGaus = 5F;
            if(parent != null)
            {
                yaw = parent.yaw;
                pitch = parent.pitch;

                Vec3 origin = parent.getReachCoord();
                double d0 = pos.x - origin.x;
                double d1 = pos.y - origin.y;
                double d2 = pos.z - origin.z;

                float maxChange = isMorphAcquisition ? 30F : 60F;

                double dist = Math.sqrt(d0 * d0 + d2 * d2);
                float newYaw = (float)(Mth.atan2(d2, d0) * (double)(180F / (float)Math.PI)) - 90.0F;
                float newPitch = (float)(-(Mth.atan2(d1, dist) * (double)(180F / (float)Math.PI)));
                this.pitch = Mth.approachDegrees(this.pitch, newPitch, maxChange);
                this.yaw = Mth.approachDegrees(this.yaw, newYaw, maxChange);
            }
            else
            {
                yaw = (rev ? (livingOrigin.yBodyRot + 180F) : livingOrigin.yBodyRot) % 360F;
                pitch = 0;

                if(!isMorphAcquisition)
                {
                    randGaus = 30F;
                }

                yaw += (5F + 25F * random.nextFloat()) * (random.nextBoolean() ? 1F : -1F);
                pitch += (float)random.nextGaussian() * randGaus;
            }

            yaw += (float)random.nextGaussian() * randGaus;
            pitch += (float)random.nextGaussian() * randGaus;

            return this;
        }

        public void tick()
        {
            lastHeight = height;
            if(retract)
            {
                retractTime++;
            }

            if(child != null)
            {
                child.tick();
            }
            else
            {
                float distToEnt = livingOrigin.distanceTo(livingAcquired);
                if(!isMorphAcquisition)
                {
                    distToEnt *= 2F;
                }
                if(!retract)
                {
                    if(height < maxGrowth)
                    {
                        float maxTendrilGrowth = Math.max(0.0625F, distToEnt / Morph.configClient.acquisitionTendrilMaxChild + (float)random.nextGaussian() * 0.125F); //in blocks
                        height += maxTendrilGrowth * 16F;
                        if(getReachCoord().distanceTo(getTargetPos()) < Math.max(0.3F, maxTendrilGrowth)) //close enough?
                        {
                            if(!isMorphAcquisition && age <= 10)
                            {
                                height -= maxTendrilGrowth * 16F; //wait for age to finish
                                return;
                            }

                            child = new Tendril(this);

                            Vec3 pos = getTargetPos();
                            Vec3 origin = getReachCoord();
                            double d0 = pos.x - origin.x;
                            double d1 = pos.y - origin.y;
                            double d2 = pos.z - origin.z;

                            double dist = Math.sqrt(d0 * d0 + d2 * d2);
                            child.yaw = (float)(Mth.atan2(d2, d0) * (double)(180F / (float)Math.PI)) - 90.0F;
                            child.pitch = (float)(-(Mth.atan2(d1, dist) * (double)(180F / (float)Math.PI)));
                            child.lastHeight = child.height = (float)Math.sqrt(d0 * d0 + d1 * d1 + d2 * d2) / 16F;

                            if(isMorphAcquisition)
                            {
                                child.capture = acquiredCapture;
                                acquiredCapture = null;
                            }
                            else if(!acquiredCapture.infos.isEmpty())
                            {
                                child.capture = new MorphRenderHandler.ModelRendererCapture();
                                int count = (int)Math.ceil(Math.max(acquiredCapture.infos.size() / 10F, 1));
                                for(int x = 0; x < count && !acquiredCapture.infos.isEmpty(); x++)
                                {
                                    int i = random.nextInt(acquiredCapture.infos.size());
                                    child.capture.infos.add(acquiredCapture.infos.get(i));
                                    acquiredCapture.infos.remove(i);
                                    if(x > 0)
                                    {
                                        maxRequiredTendrils--;
                                    }
                                }
                            }

                            child.propagateRetractToParent();
                        }

                        if(!isMorphAcquisition && acquiredCapture.infos.isEmpty()) //oops we're out of blocks. retract
                        {
                            propagateRetractToParent();
                        }
                    }
                    else
                    {
                        child = new Tendril(this).headTowards(getTargetPos(), false);
                    }
                }
                else if(retractTime <= 3)
                {
                    float maxTendrilGrowth = Math.max(0.0625F, distToEnt / Morph.configClient.acquisitionTendrilMaxChild + (float)random.nextGaussian() * 0.125F); //in blocks
                    if(getReachCoord().distanceTo(getTargetPos()) > Math.max(0.5F, maxTendrilGrowth))
                    {
                        Vec3 pos = getTargetPos();
                        Vec3 origin = getReachCoord();
                        double d0 = pos.x - origin.x;
                        double d1 = pos.y - origin.y;
                        double d2 = pos.z - origin.z;

                        double dist = Math.sqrt(d0 * d0 + d2 * d2);
                        yaw = (float)(Mth.atan2(d2, d0) * (double)(180F / (float)Math.PI)) - 90.0F;
                        pitch = (float)(-(Mth.atan2(d1, dist) * (double)(180F / (float)Math.PI)));

                        height += maxTendrilGrowth * 16F;
                    }
                }
                else if(height > 0 && retractTime > 6)
                {
                    prevRotateSpin = rotateSpin;
                    if(capture != null)
                    {
                        rotateSpin += spinFactor;
                    }

                    float maxTendrilGrowth = Math.max(0.0625F, distToEnt / (Morph.configClient.acquisitionTendrilMaxChild * 2F) + (float)random.nextGaussian() * 0.125F); //in blocks
                    height -= maxTendrilGrowth * 16F;
                    if(height <= 0)
                    {
                        height = 0;

                        if(parent != null)
                        {
                            parent.child = null; //remove ourselves.
                            if(capture != null)
                            {
                                parent.capture = capture;
                                parent.prevRotateSpin = prevRotateSpin;
                                parent.rotateSpin = rotateSpin;
                            }
                        }
                    }
                }
            }
        }

        public boolean isDone()
        {
            return retract && height <= 0F;
        }

        public void propagateRetractToParent()
        {
            retract = true;
            if(parent != null)
            {
                parent.propagateRetractToParent();
            }
        }

        public void propagateRetractToChild()
        {
            retract = true;
            if(child != null)
            {
                child.propagateRetractToChild();
            }
        }

        public Vec3 getReachOffset()
        {
            float growth = height / 16F;
            return offset.add(Vec3.directionFromRotation(pitch, yaw).scale(growth));
        }

        public Vec3 getReachCoord()
        {
            return EntityAcquisition.this.position().add(getReachOffset());
        }

        public float getWidth(float partialTick)
        {
            float width = 1F + (0.2F * remainingDepth(partialTick));
            if(width > 3.5F)
            {
                width = 3.5F;
            }
            return width;
        }

        public float remainingDepth(float partialTick)
        {
            int depth = 0;
            Tendril aParent = this;
            Tendril aChild = aParent.child;

            while(aChild != null)
            {
                depth += Math.min((aChild.lastHeight + (aChild.height - aChild.lastHeight) * partialTick) / aChild.maxGrowth, 1F);

                aParent = aChild;
                aChild = aParent.child;
            }

            return depth;
        }

        public void renderSegments(EntityAcquisition acquisition, PoseStack stack, VertexConsumer vertexBuilder, int light, int overlay, float partialTick)
        {
            if(child != null)
            {
                child.renderSegments(acquisition, stack, vertexBuilder, light, overlay, partialTick);
            }

            float renderHeight = Math.max(0F, lastHeight + (height - lastHeight) * partialTick);
            if(renderHeight <= 0F)
            {
                return;
            }

            float alpha = 1F;
            Minecraft minecraft = Minecraft.getInstance();
            if(acquisition.livingOrigin == minecraft.getCameraEntity() && minecraft.options.getCameraType() == CameraType.FIRST_PERSON)
            {
                alpha = Mth.clamp((depth + 1) / (float)Morph.configClient.acquisitionTendrilPartOpacity, 0F, 1F);
            }
            if(alpha <= 0F)
            {
                return;
            }

            float width = getWidth(partialTick);
            float halfWidth = width / 2F;
            ModelPart.Cube segment = new ModelPart.Cube(depth * 7 % 64, depth * 11 % 64,
                    -halfWidth, -halfWidth, 0F, width, width, renderHeight,
                    0F, 0F, 0F, false, 64F, 64F, EnumSet.allOf(Direction.class));

            stack.pushPose();
            stack.translate(offset.x, offset.y, offset.z);
            stack.mulPose(Axis.YP.rotationDegrees(-yaw));
            stack.mulPose(Axis.XP.rotationDegrees(pitch));
            segment.compile(stack.last(), vertexBuilder, light, overlay, 1F, 1F, 1F, alpha);
            stack.popPose();
        }

        public void renderCapture(EntityAcquisition acquisition, PoseStack stack, VertexConsumer vertexBuilder, int light, int overlay, float partialTick)
        {
            if(child != null)
            {
                child.renderCapture(acquisition, stack, vertexBuilder, light, overlay, partialTick);
            }
            else if(capture != null) //only at tendril endpoints.
            {
                float renderHeight = lastHeight + (height - lastHeight) * partialTick;
                float heightOffset = renderHeight / 16F;
                Vec3 look = Vec3.directionFromRotation(pitch, yaw);
                Vec3 renderPoint = offset.add(look.scale(heightOffset));

                float alpha = 1F;
                if(acquisition.livingOrigin == Minecraft.getInstance().getCameraEntity() && Minecraft.getInstance().options.getCameraType() == CameraType.FIRST_PERSON)
                {
                    alpha = Mth.clamp((depth + 1) / (float)Morph.configClient.acquisitionTendrilPartOpacity, 0F, 1F);
                }

                if(alpha > 0F)
                {
                    float scale;
                    double distToEnt = acquisition.livingOrigin.distanceTo(acquisition.livingAcquired);
                    double distToRenderPoint = Math.sqrt(acquisition.distanceToSqr(acquisition.position().add(renderPoint)));
                    if(distToEnt > 0D)
                    {
                        scale = (float)(Math.min(distToEnt, (distToRenderPoint + 0.5D)) / distToEnt); //+1 to make the render still show the entity slightly as it's being pulled in.
                    }
                    else
                    {
                        scale = 0F;
                    }

                    stack.pushPose();
                    stack.translate(renderPoint.x, renderPoint.y, renderPoint.z);
                    stack.scale(scale, scale, scale);
                    float rot = prevRotateSpin + (rotateSpin - prevRotateSpin) * partialTick;
                    stack.mulPose(new org.joml.Quaternionf().rotationZ((float)Math.toRadians(rot)));
                    stack.mulPose(new org.joml.Quaternionf().rotationY((float)Math.toRadians(rot)));
                    stack.translate(0D, -(acquisition.livingAcquired.getBbHeight() / 2D), 0D);
                    if(isMorphAcquisition)
                    {
                        for(MorphRenderHandler.ModelRendererCapture.CaptureInfo info : capture.infos)
                        {
                            info.createAndRender(stack, vertexBuilder, light, overlay, alpha);
                        }
                    }
                    else
                    {
                        for(MorphRenderHandler.ModelRendererCapture.CaptureInfo info : capture.infos)
                        {
                            stack.pushPose();
                            stack.scale(scale, scale, scale);
                            info.createAndRender(stack, vertexBuilder, light, overlay, alpha);
                            stack.popPose();
                        }
                    }
                    stack.popPose();
                }
            }
        }
    }
}
