package ink.astrius.create_avionics.compat.simulated.peripherals;

import dan200.computercraft.api.lua.ILuaContext;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.lua.MethodResult;
import dan200.computercraft.api.peripheral.IPeripheral;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.companion.math.JOMLConversion;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.simulated_team.simulated.content.blocks.util.AbstractDirectionalAxisBlock;
import dev.simulated_team.simulated.content.blocks.velocity_sensor.VelocitySensorBlockEntity;
import ink.astrius.create_avionics.compat.TickFrame;
import ink.astrius.create_avionics.content.instrument.Atmosphere;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;

/**
 * Measures the ship's speed, over the ground and through the air, along the axis the block is
 * placed on (+X east, +Y up, +Z south before the ship turns). Place three at right angles to get
 * the full velocity vector in the ship's own axes.
 *
 * @cc.module velocity_sensor
 */
public class VelocitySensorPeripheral extends dev.simulated_team.simulated.compat.computercraft.peripherals.VelocitySensorPeripheral {

    public VelocitySensorPeripheral(final VelocitySensorBlockEntity blockEntity) {
        super(blockEntity);
    }

    @Override
    public boolean equals(final @Nullable IPeripheral other) {
        return other instanceof final VelocitySensorPeripheral o && o.blockEntity == this.blockEntity; // see SimPeripheral
    }

    /**
     * Speed over the ground along the sensor's axis in m/s, positive in the +X, +Y, or +Z
     * direction. Reads 0 below 0.05 m/s or when on the ground.
     * <p>
     * The sign follows the ship's +X, +Y or +Z, not the bow. If the bow points to -X or -Z, flying
     * forward reads negative. <a href="../guide/directions.html#axes">Why that is</a>.
     */
    @Override
    @LuaFunction
    public final float getVelocity() {
        return TickFrame.read(this.blockEntity, "getVelocity", () -> super.getVelocity());
    }

    /**
     * Speed through the air along the sensor's axis in m/s, with the same sign as
     * {@code getVelocity}. The wind comes from Advanced Weather or ProtoManly's Weather. Without
     * either, this equals {@code getVelocity}.
     * <p>
     * {@code getVelocity() - getAirspeed()} is the wind along the axis. On the ground
     * {@code getVelocity} is 0, so the sensor measures the wind alone. Walls don't shelter it.
     * <p>
     * Wings and propellers don't feel the wind: for lift, use {@code getVelocity}.
     * <p>
     * The first call waits for the next tick. After that it returns at once, as long as the script
     * calls it at least every 5 seconds.
     *
     * @return The airspeed in m/s.
     * @throws LuaException If the sensor can't be read.
     * @cc.treturn number The airspeed in m/s.
     */
    @LuaFunction
    public final MethodResult getAirspeed(final ILuaContext context) throws LuaException {
        final Object known = TickFrame.kept(this.blockEntity, "getAirspeed");
        if (known != null) {
            return MethodResult.of(known);
        }
        // the weather mods answer on the server thread only
        return context.executeMainThreadTask(() ->
                new Object[]{TickFrame.read(this.blockEntity, "getAirspeed", this::airspeed)});
    }

    private float airspeed() {
        final Vector3d centre = JOMLConversion.atCenterOf(this.blockEntity.getBlockPos());
        final Vector3d axis = JOMLConversion.toJOML(Vec3.atLowerCornerOf(
                AbstractDirectionalAxisBlock.getDirectionOfAxis(this.blockEntity.getBlockState()).getNormal()));
        final SubLevel ship = Sable.HELPER.getContaining(this.blockEntity);
        if (ship != null) {
            ship.logicalPose().transformPosition(centre);
            ship.logicalPose().transformNormal(axis);
        }
        final Vec3 wind = Atmosphere.wind(this.blockEntity.getLevel(), new Vec3(centre.x, centre.y, centre.z));
        return (float) (super.getVelocity() - axis.dot(wind.x, wind.y, wind.z));
    }

    /**
     * Which of the ship's axes the sensor is placed along: {@code "x"}, {@code "y"}, or
     * {@code "z"}.
     */
    @LuaFunction
    public final String getAxis() {
        return AbstractDirectionalAxisBlock.getAxis(this.blockEntity.getBlockState()).getSerializedName();
    }
}
