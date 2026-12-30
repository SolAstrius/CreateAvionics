package ink.astrius.create_avionics.compat.simulated.peripherals;

import dan200.computercraft.api.lua.LuaFunction;
import dev.simulated_team.simulated.content.blocks.rope.rope_winch.RopeWinchBlockEntity;
import ink.astrius.create_avionics.compat.TickFrame;

/**
 * A kinetic rope winch. It has no target length of its own, so control it through the drivetrain
 * feeding it.
 *
 * @cc.module rope_winch
 */
public class RopeWinchPeripheral extends SimKineticPeripheral<RopeWinchBlockEntity> {

    public RopeWinchPeripheral(final RopeWinchBlockEntity blockEntity) {
        super(blockEntity);
    }

    @Override
    public String getType() {
        return "rope_winch";
    }

    /**
     * How far the rope is extended, in blocks.
     */
    @LuaFunction
    public final int getLength() {
        return TickFrame.read(this.blockEntity, "getLength", () -> this.blockEntity.getCurrentValue());
    }

    /**
     * Maximum rope extension, in blocks.
     */
    @LuaFunction
    public final int getMaxLength() {
        return this.blockEntity.getMaxValue();
    }

    /**
     * Minimum rope extension, in blocks.
     */
    @LuaFunction
    public final int getMinLength() {
        return this.blockEntity.getMinValue();
    }

    /**
     * How fast the rope is moving, in blocks per tick: positive while extending, negative while
     * retracting.
     */
    @LuaFunction
    public final double getMovementSpeed() {
        return TickFrame.read(this.blockEntity, "getMovementSpeed", () -> this.blockEntity.getMovementSpeed());
    }

}
