package ink.astrius.create_avionics.compat.simulated.peripherals;

import dan200.computercraft.api.lua.LuaFunction;
import dev.simulated_team.simulated.content.blocks.torsion_spring.TorsionSpringBlockEntity;
import ink.astrius.create_avionics.compat.TickFrame;

/**
 * A torsion spring that twists up to a configurable angle limit.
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
     * Set the spring's angle limit. Ignored while the spring is moving.
     *
     * @param limit
     */
    @LuaFunction(mainThread = true)
    public final void setLimit(final int limit) {
        if(this.blockEntity.isSpringStatic()) {
            this.blockEntity.angleInput.setValue(limit);
        }
    }

    /**
     * How far the spring is twisted, in degrees.
     */
    @LuaFunction
    public final double getAngle() {
        return TickFrame.read(this.blockEntity, "getAngle", () -> this.blockEntity.getAngle());
    }

    /**
     * How far the spring is twisted, in radians.
     */
    @LuaFunction
    public final double getAngleRad() {
        return TickFrame.read(this.blockEntity, "getAngleRad", () -> Math.toRadians(this.blockEntity.getAngle()));
    }

    /**
     * The spring's angle limit.
     */
    @LuaFunction
    public final int getLimit() {
        return this.blockEntity.angleInput.getValue();
    }

    /**
     * True while the spring is moving.
     */
    @LuaFunction
    public final boolean isRunning() {
        return !this.blockEntity.isSpringStatic();
    }

}
