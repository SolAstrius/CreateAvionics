package ink.astrius.create_avionics.compat.simulated.peripherals;

import dan200.computercraft.api.lua.LuaFunction;
import dev.simulated_team.simulated.content.blocks.lasers.optical_sensor.OpticalSensorBlockEntity;
import ink.astrius.create_avionics.compat.TickFrame;

/**
 * An optical sensor: what its beam meets, and how far off. The three readings of one tick belong together.
 *
 * @cc.module optical_sensor
 */
public class OpticalSensorPeripheral extends dev.simulated_team.simulated.compat.computercraft.peripherals.OpticalSensorPeripheral {

    public OpticalSensorPeripheral(final OpticalSensorBlockEntity blockEntity) {
        super(blockEntity);
    }

    /**
     * Check whether the beam meets anything within range.
     *
     * @return True if it does.
     */
    @Override
    @LuaFunction
    public final boolean hasHit() {
        return TickFrame.read(this.blockEntity, "hasHit", () -> super.hasHit());
    }

    /**
     * Get the distance to what the beam meets.
     *
     * @return The distance in blocks.
     */
    @Override
    @LuaFunction
    public final float getDistance() {
        return TickFrame.read(this.blockEntity, "getDistance", () -> super.getDistance());
    }

    /**
     * Get the block the beam meets.
     *
     * @return Its id, such as {@code "minecraft:stone"}.
     */
    @Override
    @LuaFunction
    public final String getBlock() {
        return TickFrame.read(this.blockEntity, "getBlock", () -> super.getBlock());
    }
}
