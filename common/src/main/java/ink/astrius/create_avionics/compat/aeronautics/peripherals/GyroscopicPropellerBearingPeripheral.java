package ink.astrius.create_avionics.compat.aeronautics.peripherals;

import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dev.eriksonn.aeronautics.content.blocks.propeller.bearing.gyroscopic_propeller_bearing.GyroscopicPropellerBearingBlockEntity;
import ink.astrius.create_avionics.api.aero.GyroscopicPropellerBearingExt;
import ink.astrius.create_avionics.compat.TickFrame;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.joml.Vector3d;
import org.joml.Vector3dc;

import java.util.List;
import java.util.Map;

/**
 * A propeller bearing that tilts up to 12° from its block face. By default it tilts against
 * gravity, or you can aim it yourself on top of the standard propeller bearing methods. Redstone
 * power snaps it back to rest, and {@link #getStabilizationStrength} scales any tilt.
 *
 * @cc.module gyroscopic_propeller_bearing
 */
public class GyroscopicPropellerBearingPeripheral extends PropellerBearingPeripheral<GyroscopicPropellerBearingBlockEntity> {

    public GyroscopicPropellerBearingPeripheral(final GyroscopicPropellerBearingBlockEntity blockEntity) {
        super(blockEntity, "gyroscopic_propeller_bearing");
    }

    private static Vector3d toVec(final Map<?, ?> table) throws LuaException {
        if (table == null || table.size() != 3) {
            throw new LuaException("expected a 3-element list of numbers");
        }
        return new Vector3d(num(table, 1), num(table, 2), num(table, 3));
    }

    private static Vector3d toUnitVec(final Map<?, ?> table) throws LuaException {
        final Vector3d v = toVec(table);
        if (!Double.isFinite(v.x) || !Double.isFinite(v.y) || !Double.isFinite(v.z)) {
            throw new LuaException("direction components must be finite");
        }
        final double lenSq = v.lengthSquared();
        if (lenSq < 1.0e-12) {
            throw new LuaException("direction must be non-zero");
        }
        return v.normalize();
    }

    private static double num(final Map<?, ?> table, final int idx) throws LuaException {
        final Object v = table.get((double) idx);
        if (!(v instanceof Number n)) {
            throw new LuaException("expected number at index " + idx);
        }
        return n.doubleValue();
    }

    private Vector3d blockNormalVec() {
        final Direction facing = this.blockEntity.getBlockState().getValue(BlockStateProperties.FACING);
        return new Vector3d(facing.getStepX(), facing.getStepY(), facing.getStepZ());
    }

    private GyroscopicPropellerBearingExt ext() {
        return (GyroscopicPropellerBearingExt) this.blockEntity;
    }

    // --- Diagnostics ---

    /**
     * Which way the bearing block faces, as a unit vector {@code {x, y, z}}. The thrust axis
     * returns here when stabilization is inactive.
     */
    @LuaFunction
    public final List<Double> getBlockNormal() {
        final Vector3dc n = this.blockNormalVec();
        return List.of(n.x(), n.y(), n.z());
    }

    /**
     * How far the thrust axis is tilted from {@code getBlockNormal}, in degrees (0 to 12).
     */
    @LuaFunction
    public final double getTiltAngle() {
        return TickFrame.read(this.blockEntity, "getTiltAngle", () -> {
            final Vector3dc thrust = this.blockEntity.thrustDirection;
            final Vector3d normal = this.blockNormalVec();
            final double dot = Math.max(-1.0, Math.min(1.0, thrust.dot(normal)));
            return Math.toDegrees(Math.acos(dot));
        });
    }

    /**
     * How strongly the bearing tilts toward its target, from 0 to 1. At 0 it stays at
     * {@link #getBlockNormal}. It reads 0 when unassembled, and drops below 1 when
     * {@code |speed| < 1} or while slowing down to disassemble.
     */
    @LuaFunction
    public final double getStabilizationStrength() {
        return TickFrame.read(this.blockEntity, "getStabilizationStrength", () -> {
            double lerp = this.blockEntity.getMovedContraption() == null ? 0.0 : 1.0;
            final double speed = Math.abs(this.blockEntity.getSpeed());
            if (speed < 1.0) {
                lerp *= speed;
            }
            if (this.blockEntity.disassemblySlowdown) {
                final float countdown = this.blockEntity.slowdownController.getCountdown();
                final float maxTime = this.blockEntity.slowdownController.getMaxTime();
                if (maxTime > 0) {
                    lerp *= countdown / maxTime;
                }
            }
            return lerp;
        });
    }

    // --- Manual target override ---

    /**
     * Tilt {@link #getThrustVector} toward a world-space direction instead of countering gravity,
     * up to the 12° limit. Keeps tracking that world direction as the ship turns until
     * {@link #clearManualTarget} is called.
     *
     * @param target Non-zero {@code {x, y, z}} direction in world coordinates.
     */
    @LuaFunction(mainThread = true)
    public final void setManualTarget(final Map<?, ?> target) throws LuaException {
        this.ext().setManualTarget(toUnitVec(target));
    }

    /**
     * Clear the manual target and return to tilting against gravity.
     */
    @LuaFunction(mainThread = true)
    public final void clearManualTarget() {
        this.ext().clearManualTarget();
    }

    /**
     * The manual target as {@code {x, y, z}} in world coordinates, or {@code nil} if tilting
     * against gravity.
     */
    @LuaFunction
    public final List<Double> getManualTarget() {
        final Vector3dc t = this.ext().getManualTarget();
        return t == null ? null : List.of(t.x(), t.y(), t.z());
    }
}
