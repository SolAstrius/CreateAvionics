package ink.astrius.create_avionics.compat.simulated.peripherals;

import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.IPeripheral;
import dev.simulated_team.simulated.content.blocks.lasers.optical_sensor.OpticalSensorBlockEntity;
import ink.astrius.create_avionics.compat.TickFrame;
import org.jetbrains.annotations.Nullable;

/**
 * An optical sensor that checks what its beam hits and how far away it is. All three readings come
 * from the same tick.
 *
 * @cc.module optical_sensor
 */
public class OpticalSensorPeripheral extends dev.simulated_team.simulated.compat.computercraft.peripherals.OpticalSensorPeripheral {

    public OpticalSensorPeripheral(final OpticalSensorBlockEntity blockEntity) {
        super(blockEntity);
    }

    @Override
    public boolean equals(final @Nullable IPeripheral other) {
        return other instanceof final OpticalSensorPeripheral o && o.blockEntity == this.blockEntity; // see SimPeripheral
    }

    /**
     * True if the beam hits something within range.
     */
    @Override
    @LuaFunction
    public final boolean hasHit() {
        return TickFrame.read(this.blockEntity, "hasHit", () -> super.hasHit());
    }

    /**
     * Distance to what the beam hits, in blocks.
     */
    @Override
    @LuaFunction
    public final float getDistance() {
        return TickFrame.read(this.blockEntity, "getDistance", () -> super.getDistance());
    }

    /**
     * Block ID of what the beam hits, such as {@code "minecraft:stone"}.
     */
    @Override
    @LuaFunction
    public final String getBlock() {
        return TickFrame.read(this.blockEntity, "getBlock", () -> super.getBlock());
    }
}
