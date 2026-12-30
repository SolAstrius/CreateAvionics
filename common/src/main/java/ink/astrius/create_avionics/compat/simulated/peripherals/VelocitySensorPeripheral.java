package ink.astrius.create_avionics.compat.simulated.peripherals;

import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.IPeripheral;
import dev.simulated_team.simulated.content.blocks.util.AbstractDirectionalAxisBlock;
import dev.simulated_team.simulated.content.blocks.velocity_sensor.VelocitySensorBlockEntity;
import ink.astrius.create_avionics.compat.TickFrame;
import org.jetbrains.annotations.Nullable;

/**
 * Measures the ship's speed along the axis the block is placed on (+X east, +Y up, +Z south before
 * the ship turns). Place three at right angles to get the full velocity vector in the ship's own
 * axes.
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
     * Speed along the sensor's axis in m/s, positive in the +X, +Y, or +Z direction. Reads 0 below
     * 0.05 m/s or when on the ground.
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
     * Which of the ship's axes the sensor is placed along: {@code "x"}, {@code "y"}, or
     * {@code "z"}.
     */
    @LuaFunction
    public final String getAxis() {
        return AbstractDirectionalAxisBlock.getAxis(this.blockEntity.getBlockState()).getSerializedName();
    }
}
