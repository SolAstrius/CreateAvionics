package ink.astrius.create_avionics.mixin.simulated;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollOptionBehaviour;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.simulated_team.simulated.content.blocks.swivel_bearing.SwivelBearingBlockEntity;
import dev.simulated_team.simulated.content.blocks.swivel_bearing.SwivelBearingBlockEntity.LockingSetting;
import ink.astrius.create_avionics.api.simulated.SwivelBearingExt;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniond;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Locale;
import java.util.UUID;

@Mixin(value = SwivelBearingBlockEntity.class, remap = false)
public abstract class SwivelBearingBlockEntityMixin extends BlockEntity implements SwivelBearingExt {

    @Shadow private ScrollOptionBehaviour<LockingSetting> lockedDefaultOption;
    @Shadow private double targetAngleDegrees;
    @Shadow private UUID subLevelID;
    @Shadow private BlockPos swivelPlatePos;

    @Unique private volatile @Nullable Double createAvionics$turnTarget;

    private SwivelBearingBlockEntityMixin() {
        super(null, null, null);
    }

    @Override
    public String createAvionics$getLockingMode() {
        return this.lockedDefaultOption.get().name().toLowerCase(Locale.ROOT);
    }

    @Override
    public void createAvionics$setLockingModeOrdinal(final int ordinal) {
        this.lockedDefaultOption.setValue(ordinal);
    }

    @Override
    public boolean createAvionics$isLocking() {
        return this.getBlockState().getValue(BlockStateProperties.POWERED);
    }

    @Override
    public @Nullable Double createAvionics$getTurnTarget() {
        return this.createAvionics$turnTarget;
    }

    @Override
    public void createAvionics$setTurnTarget(final @Nullable Double degrees) {
        this.createAvionics$turnTarget = degrees == null ? null : Mth.wrapDegrees(degrees);
        this.setChanged();
    }

    @Override
    public @Nullable Double createAvionics$getAngle() {
        final BlockPos platePos = this.swivelPlatePos;
        final SubLevelContainer container = this.getLevel() == null ? null : SubLevelContainer.getContainer(this.getLevel());
        final SubLevel carried = container == null || this.subLevelID == null ? null : container.getSubLevel(this.subLevelID);
        if (platePos == null || carried == null) {
            return null;
        }
        final BlockState plate = this.getLevel().getBlockState(platePos);
        if (!plate.hasProperty(BlockStateProperties.FACING)) {
            return null;
        }
        // The turn about the facing that takes the bearing to the plate, as setTargetAngleFromCurrentOrientation has it
        final SubLevel on = Sable.HELPER.getContaining(this);
        final Quaterniond from = on == null ? new Quaterniond() : new Quaterniond(on.logicalPose().orientation());
        from.mul(new Quaterniond(this.getBlockState().getValue(BlockStateProperties.FACING).getRotation()));
        final Quaterniond to = new Quaterniond(carried.logicalPose().orientation())
                .mul(new Quaterniond(plate.getValue(BlockStateProperties.FACING).getRotation()));
        final Quaterniond turn = from.conjugate().mul(to);
        return Mth.wrapDegrees(Math.toDegrees(2.0 * Math.atan2(turn.y(), turn.w())));
    }

    /**
     * How far the bearing turns this tick. With an angle to turn to, the cog's speed is how fast it may
     * go there, the short way round, whichever way the cog turns; there, or with the cog at rest, it stays.
     */
    @ModifyExpressionValue(
            method = "tick",
            at = @At(
                    value = "INVOKE",
                    target = "Ldev/simulated_team/simulated/content/blocks/swivel_bearing/SwivelBearingBlockEntity;convertToAngular(F)F"
            )
    )
    private float createAvionics$turnTo(final float step) {
        final Double target = this.createAvionics$turnTarget;
        if (target == null) {
            return step;
        }
        final double limit = Math.abs(step);
        final double turn = Mth.clamp(Mth.wrapDegrees(target - this.targetAngleDegrees), -limit, limit);
        // tick turns the other way for a bearing that faces down, north or west
        return (float) (this.getBlockState().getValue(BlockStateProperties.FACING).getAxisDirection() == Direction.AxisDirection.NEGATIVE ? -turn : turn);
    }

    @Inject(method = "write", at = @At("TAIL"))
    private void createAvionics$writeTurnTarget(final CompoundTag compound, final HolderLookup.Provider registries,
                                                final boolean clientPacket, final CallbackInfo ci) {
        if (!clientPacket && this.createAvionics$turnTarget != null) {
            compound.putDouble("CreateAvionicsTurnTarget", this.createAvionics$turnTarget);
        }
    }

    @Inject(method = "read", at = @At("TAIL"))
    private void createAvionics$readTurnTarget(final CompoundTag compound, final HolderLookup.Provider registries,
                                               final boolean clientPacket, final CallbackInfo ci) {
        if (!clientPacket) {
            this.createAvionics$turnTarget = compound.contains("CreateAvionicsTurnTarget")
                    ? compound.getDouble("CreateAvionicsTurnTarget") : null;
        }
    }
}
