package ink.astrius.create_avionics.compat.simulated.peripherals;

import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.IPeripheral;
import dev.simulated_team.simulated.content.blocks.altitude_sensor.AltitudeSensorBlockEntity;
import ink.astrius.create_avionics.api.simulated.AltitudeSensorExt;
import ink.astrius.create_avionics.compat.TickFrame;
import org.jetbrains.annotations.Nullable;

/**
 * Measures the block's world altitude, air pressure, and vertical speed.
 *
 * @cc.module altitude_sensor
 */
public class AltitudeSensorPeripheral extends dev.simulated_team.simulated.compat.computercraft.peripherals.AltitudeSensorPeripheral {

    public AltitudeSensorPeripheral(final AltitudeSensorBlockEntity blockEntity) {
        super(blockEntity);
    }

    @Override
    public boolean equals(final @Nullable IPeripheral other) {
        return other instanceof final AltitudeSensorPeripheral o && o.blockEntity == this.blockEntity; // see SimPeripheral
    }

    /**
     * The sensor's world Y coordinate, in blocks.
     */
    @Override
    @LuaFunction
    public final float getHeight() {
        return TickFrame.read(this.blockEntity, "getHeight", () -> super.getHeight());
    }

    /**
     * Air pressure as a fraction of sea level: {@code 1.0} at sea level, up to {@code 1.5} below
     * it, {@code 0.0} at build height. Above sea level it defaults to
     * {@code exp(-0.004 * (y - seaLevel))}.
     */
    @Override
    @LuaFunction
    public final double getAirPressure() {
        return TickFrame.read(this.blockEntity, "getAirPressure", () -> super.getAirPressure());
    }

    /**
     * Vertical speed in m/s (positive when climbing), one tick behind. Reads 0 for the first two
     * ticks after being placed or loaded.
     */
    @LuaFunction
    public final double getVerticalSpeed() {
        return TickFrame.read(this.blockEntity, "getVerticalSpeed", () -> ((AltitudeSensorExt) this.blockEntity).getVerticalSpeed());
    }
}
