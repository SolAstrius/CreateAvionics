package ink.astrius.create_avionics.mixin.offroad;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.foundation.blockEntity.SyncedBlockEntity;
import dev.ryanhcode.offroad.content.blocks.wheel_mount.WheelMountBlock;
import dev.ryanhcode.offroad.content.blocks.wheel_mount.WheelMountBlockEntity;
import dev.ryanhcode.offroad.content.components.TireLike;
import dev.ryanhcode.offroad.index.OffroadDataComponents;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.companion.math.JOMLConversion;
import dev.ryanhcode.sable.sublevel.SubLevel;
import ink.astrius.create_avionics.api.offroad.WheelMountExt;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = WheelMountBlockEntity.class, remap = false)
public abstract class WheelMountBlockEntityMixin implements WheelMountExt {

    @Shadow private int clientSteeringSignal;
    @Shadow protected int clientSteeringSignalLeft;
    @Shadow protected int clientSteeringSignalRight;
    @Shadow private int lastServerSteeringSignal;
    @Shadow private int lastServerSteeringSignalLeft;
    @Shadow private int lastServerSteeringSignalRight;
    @Shadow private double extension;
    @Shadow private double touchingFriction;
    @Shadow private boolean liftedUp;

    @Unique private volatile boolean createAvionics$steeringOverridden = false;
    @Unique private volatile int createAvionics$steeringOverride = 0;
    @Unique private volatile boolean createAvionics$brakeOverridden = false;
    @Unique private volatile int createAvionics$brakeOverride = 0;
    /** The brake signal in force and the wheel's angular velocity, as of the last server tick. */
    @Unique private volatile int createAvionics$brakeSignal = 0;
    @Unique private volatile double createAvionics$wheelSpeed = 0;

    @Shadow private Vector3dc getRotatedWheelAxis(final Vec3i normal) {
        throw new AssertionError();
    }

    @Shadow public abstract ItemStack getHeldItem();

    @Unique
    private void createAvionics$pushSync() {
        ((SyncedBlockEntity) (Object) this).notifyUpdate();
    }

    @Override
    public boolean isSteeringOverridden() {
        return this.createAvionics$steeringOverridden;
    }

    @Override
    public int getSteeringSignalValue() {
        return this.createAvionics$steeringOverridden
                ? this.createAvionics$steeringOverride
                : this.lastServerSteeringSignal;
    }

    @Override
    public void setSteeringOverride(final int signal) {
        final int clamped = Mth.clamp(signal, -15, 15);
        this.createAvionics$steeringOverride = clamped;
        this.createAvionics$steeringOverridden = true;
        this.lastServerSteeringSignal = clamped;
        this.lastServerSteeringSignalLeft = Math.max(clamped, 0);
        this.lastServerSteeringSignalRight = Math.max(-clamped, 0);
        this.clientSteeringSignal = clamped;
        this.clientSteeringSignalLeft = Math.max(clamped, 0);
        this.clientSteeringSignalRight = Math.max(-clamped, 0);
        this.createAvionics$pushSync();
    }

    @Override
    public void clearSteeringOverride() {
        this.createAvionics$steeringOverridden = false;
        this.createAvionics$pushSync();
    }

    @Override
    public boolean isBrakeOverridden() {
        return this.createAvionics$brakeOverridden;
    }

    @Override
    public int getBrakeSignalValue() {
        return this.createAvionics$brakeOverridden ? this.createAvionics$brakeOverride : this.createAvionics$brakeSignal;
    }

    @Override
    public void setBrakeOverride(final int signal) {
        this.createAvionics$brakeOverride = Mth.clamp(signal, 0, 15);
        this.createAvionics$brakeOverridden = true;
        this.createAvionics$pushSync();
    }

    @Override
    public void clearBrakeOverride() {
        this.createAvionics$brakeOverridden = false;
        this.createAvionics$pushSync();
    }

    @Override
    public double getExtension() {
        return this.extension;
    }

    @Override
    public double getAngularVelocity() {
        return this.createAvionics$wheelSpeed;
    }

    @Override
    public double getTouchingFriction() {
        return this.touchingFriction;
    }

    @Override
    public boolean isLiftedUp() {
        return this.liftedUp;
    }

    /**
     * Offroad only works out how fast a wheel turns on the client, to draw it, so do the same on
     * the server for {@link #getAngularVelocity}.
     */
    @Inject(method = "tick", at = @At("RETURN"))
    private void createAvionics$readWheel(final CallbackInfo ci) {
        final WheelMountBlockEntity self = (WheelMountBlockEntity) (Object) this;
        final Level level = self.getLevel();
        if (level == null || level.isClientSide()) {
            return;
        }
        this.createAvionics$brakeSignal = level.getSignal(self.getBlockPos().above(), Direction.UP);
        final TireLike tire = this.getHeldItem().get(OffroadDataComponents.TIRE);
        if (tire == null) {
            this.createAvionics$wheelSpeed = 0;
            return;
        }
        final Direction facing = self.getBlockState().getValue(WheelMountBlock.HORIZONTAL_FACING);
        final Direction.Axis axis = facing.getAxis();
        final double rpm = axis == Direction.Axis.X ? -self.getSpeed() : self.getSpeed();
        final double axle = rpm * Math.PI * 2.0 / 60.0 / 20.0 * (15 - this.getBrakeSignalValue()) / 15.0;
        final double driven = Mth.lerp(0.2, this.createAvionics$wheelSpeed, axle);
        final SubLevel subLevel = Sable.HELPER.getContaining(self);
        if (subLevel == null || this.liftedUp) {
            this.createAvionics$wheelSpeed = driven;
            return;
        }
        final Vector3d velocity = Sable.HELPER.getVelocity(level, JOMLConversion.atCenterOf(self.getBlockPos().relative(facing)));
        final Vector3d local = subLevel.logicalPose().transformNormalInverse(velocity).div(20.0);
        final Vec3i along = axis == Direction.Axis.X ? new Vec3i(0, 0, 1) : new Vec3i(1, 0, 0);
        final double rolling = -local.dot(this.getRotatedWheelAxis(along)) / tire.radius();
        this.createAvionics$wheelSpeed = this.touchingFriction < 1.0
                ? Mth.lerp(this.touchingFriction, driven, rolling)
                : rolling;
    }

    /**
     * Replace the entire steering-signal computation when override is active.
     * Bypasses both redstone reads on each side and the sendData diff check;
     * setSteeringOverride already pushed the latest value to the synced fields.
     */
    @Inject(method = "getSteeringSignal", at = @At("HEAD"), cancellable = true)
    private void createAvionics$overrideSteering(final CallbackInfoReturnable<Integer> cir) {
        if (this.createAvionics$steeringOverridden) {
            cir.setReturnValue(this.createAvionics$steeringOverride);
        }
    }

    /**
     * Server-side physics brake read (in sable$physicsTick). One call per tick
     * with (pos.above(), UP).
     */
    @WrapOperation(
            method = "sable$physicsTick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;getSignal(Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;)I")
    )
    private int createAvionics$overrideBrakePhysics(final Level level, final BlockPos pos, final Direction dir, final Operation<Integer> orig) {
        return this.createAvionics$brakeOverridden ? this.createAvionics$brakeOverride : orig.call(level, pos, dir);
    }

    /**
     * Client-side visual brake read (in tick(), after the isClientSide gate).
     * Slows the wheel's drawn angular velocity to match braking.
     */
    @WrapOperation(
            method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;getSignal(Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;)I")
    )
    private int createAvionics$overrideBrakeTick(final Level level, final BlockPos pos, final Direction dir, final Operation<Integer> orig) {
        return this.createAvionics$brakeOverridden ? this.createAvionics$brakeOverride : orig.call(level, pos, dir);
    }

    @Inject(method = "write", at = @At("TAIL"))
    private void createAvionics$writeOverrides(final CompoundTag tag, final HolderLookup.Provider registries,
                                               final boolean clientPacket, final CallbackInfo ci) {
        if (this.createAvionics$steeringOverridden) {
            tag.putInt("CreateAvionicsSteeringOverride", this.createAvionics$steeringOverride);
        }
        if (this.createAvionics$brakeOverridden) {
            tag.putInt("CreateAvionicsBrakeOverride", this.createAvionics$brakeOverride);
        }
    }

    @Inject(method = "read", at = @At("TAIL"))
    private void createAvionics$readOverrides(final CompoundTag tag, final HolderLookup.Provider registries,
                                              final boolean clientPacket, final CallbackInfo ci) {
        if (tag.contains("CreateAvionicsSteeringOverride", 3)) {
            this.createAvionics$steeringOverride = Mth.clamp(tag.getInt("CreateAvionicsSteeringOverride"), -15, 15);
            this.createAvionics$steeringOverridden = true;
        } else {
            this.createAvionics$steeringOverridden = false;
        }
        if (tag.contains("CreateAvionicsBrakeOverride", 3)) {
            this.createAvionics$brakeOverride = Mth.clamp(tag.getInt("CreateAvionicsBrakeOverride"), 0, 15);
            this.createAvionics$brakeOverridden = true;
        } else {
            this.createAvionics$brakeOverridden = false;
        }
    }
}
