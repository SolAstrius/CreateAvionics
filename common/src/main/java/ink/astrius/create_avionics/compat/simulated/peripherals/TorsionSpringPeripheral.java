package ink.astrius.create_avionics.compat.simulated.peripherals;

import dan200.computercraft.api.lua.LuaFunction;
import dev.simulated_team.simulated.content.blocks.torsion_spring.TorsionSpringBlockEntity;
import ink.astrius.create_avionics.compat.TickFrame;

/**
 * A torsion spring. Reports the current twist angle and angular limit, and lets
 * scripts adjust the limit while the spring is static.
 *
 * @cc.module torsion_spring
 */
public class TorsionSpringPeripheral extends SimKineticPeripheral<TorsionSpringBlockEntity>{
    public TorsionSpringPeripheral(final TorsionSpringBlockEntity blockEntity) {
        super(blockEntity);
    }

    @Override
    public String getType() {
        return "torsion_spring";
    }

    /**
     * Set the spring's angular limit. Only takes effect while the spring is static.
     *
     * @param limit The new angular limit.
     */
    @LuaFunction(mainThread = true)
    public final void setLimit(final int limit) {
        if(this.blockEntity.isSpringStatic()) {
            this.blockEntity.angleInput.setValue(limit);
        }
    }

    /**
     * Get the spring's current twist angle, in degrees.
     *
     * @return The angle in degrees.
     */
    @LuaFunction
    public final double getAngle() {
        return TickFrame.read(this.blockEntity, "getAngle", () -> this.blockEntity.getAngle());
    }

    /**
     * Get the spring's current twist angle, in radians.
     *
     * @return The angle in radians.
     */
    @LuaFunction
    public final double getAngleRad() {
        return TickFrame.read(this.blockEntity, "getAngleRad", () -> Math.toRadians(this.blockEntity.getAngle()));
    }

    /**
     * Get the spring's configured angular limit.
     *
     * @return The angular limit.
     */
    @LuaFunction
    public final int getLimit() {
        return this.blockEntity.angleInput.getValue();
    }

    /**
     * Check whether the spring is currently running (non-static).
     *
     * @return True if the spring is running.
     */
    @LuaFunction
    public final boolean isRunning() {
        return !this.blockEntity.isSpringStatic();
    }

}
