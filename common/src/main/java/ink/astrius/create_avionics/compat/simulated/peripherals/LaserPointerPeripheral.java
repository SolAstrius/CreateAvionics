package ink.astrius.create_avionics.compat.simulated.peripherals;

import dan200.computercraft.api.lua.LuaFunction;
import dev.simulated_team.simulated.content.blocks.lasers.laser_pointer.LaserPointerBlockEntity;
import ink.astrius.create_avionics.compat.simulated.SimulatedCompat;

/**
 * A pointable laser.
 *
 * @cc.module laser_pointer
 */
public class LaserPointerPeripheral extends SimPeripheral<LaserPointerBlockEntity> {

    public LaserPointerPeripheral(final LaserPointerBlockEntity blockEntity) {
        super(blockEntity);
    }

    @Override
    public String getType() {
        return "laser_pointer";
    }

    /**
     * Which way the laser points.
     */
    @LuaFunction
    public final String getAxis() {
        return this.blockEntity.getDirection().getSerializedName();
    }

    /**
     * True while the laser is firing.
     */
    @LuaFunction
    public final boolean isFiring() {
        return this.blockEntity.shouldCast();
    }

    /**
     * Output redstone power from 0 to 15, after inversion.
     */
    @LuaFunction
    public final int getPower() {
        return this.blockEntity.getPower();
    }

    /**
     * The laser's effective range.
     */
    @LuaFunction
    public final double getRange() {
        // Renamed getLaserRange -> getRaycastLength in Simulated 1.3.0; see SimulatedCompat.
        return SimulatedCompat.laserRange(this.blockEntity);
    }

    /**
     * The beam color as a packed ARGB integer.
     */
    @LuaFunction
    public final int getColor() {
        return this.blockEntity.getLaserColor();
    }

    /**
     * Set the beam color.
     *
     * @param color Packed ARGB integer.
     */
    @LuaFunction(mainThread = true)
    public final void setColor(final int color) {
        this.blockEntity.setLaserColor(color);
    }

    /**
     * True if rainbow mode is on.
     */
    @LuaFunction
    public final boolean isRainbow() {
        return this.blockEntity.isRainbow();
    }

    /**
     * Turn rainbow mode on or off.
     *
     * @param rainbow {@code true} to turn it on.
     */
    @LuaFunction(mainThread = true)
    public final void setRainbow(final boolean rainbow) {
        this.blockEntity.setRainbow(rainbow);
    }
}
