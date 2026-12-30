package ink.astrius.create_avionics.compat.simulated.peripherals;

import dan200.computercraft.api.lua.LuaFunction;
import dev.simulated_team.simulated.content.blocks.lasers.laser_sensor.LaserSensorBlockEntity;
import ink.astrius.create_avionics.compat.TickFrame;

/**
 * A sensor that detects laser beams hitting it.
 *
 * @cc.module laser_sensor
 */
public class LaserSensorPeripheral extends SimPeripheral<LaserSensorBlockEntity> {

    public LaserSensorPeripheral(final LaserSensorBlockEntity blockEntity) {
        super(blockEntity);
    }

    @Override
    public String getType() {
        return "laser_sensor";
    }

    /**
     * Redstone power the sensor is emitting, from 0 to 15.
     */
    @LuaFunction
    public final int getPower() {
        return TickFrame.read(this.blockEntity, "getPower", () -> this.blockEntity.currentPower);
    }

    /**
     * Distance to the nearest laser pointer hitting the sensor last tick, or {@code nil} if none
     * hit it.
     */
    @LuaFunction
    public final Double getClosestHitDistance() {
        return TickFrame.read(this.blockEntity, "getClosestHitDistance", () -> {
            final double d = this.blockEntity.closestHitDistance;
            return d == Double.MAX_VALUE ? null : d;
        });
    }
}
