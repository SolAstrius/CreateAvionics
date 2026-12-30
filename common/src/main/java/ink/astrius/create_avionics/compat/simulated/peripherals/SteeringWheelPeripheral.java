package ink.astrius.create_avionics.compat.simulated.peripherals;

import dan200.computercraft.api.lua.LuaFunction;
import dev.simulated_team.simulated.content.blocks.steering_wheel.SteeringWheelBlockEntity;
import ink.astrius.create_avionics.compat.TickFrame;

/**
 * A pilot's steering wheel for reading player steering input.
 *
 * @cc.module steering_wheel
 */
public class SteeringWheelPeripheral extends SimKineticPeripheral<SteeringWheelBlockEntity> {

    public SteeringWheelPeripheral(final SteeringWheelBlockEntity blockEntity) {
        super(blockEntity);
    }

    @Override
    public String getType() {
        return "steering_wheel";
    }

    /**
     * True while a player is holding the wheel.
     */
    @LuaFunction
    public final boolean isHeld() {
        return TickFrame.read(this.blockEntity, "isHeld", () -> this.blockEntity.held);
    }

    /**
     * The wheel's angle in degrees, between {@code -getMaxAngle()} and {@code getMaxAngle()}.
     */
    @LuaFunction
    public final double getAngle() {
        return TickFrame.read(this.blockEntity, "getAngle", () -> this.blockEntity.getAngle());
    }

    /**
     * The wheel's angle, in radians.
     */
    @LuaFunction
    public final double getAngleRad() {
        return TickFrame.read(this.blockEntity, "getAngleRad", () -> Math.toRadians(this.blockEntity.getAngle()));
    }

    /**
     * The angle the player is steering toward, in degrees.
     */
    @LuaFunction
    public final double getTargetAngle() {
        return this.blockEntity.targetAngle;
    }

    /**
     * The angle the player is steering toward, in radians.
     */
    @LuaFunction
    public final double getTargetAngleRad() {
        return Math.toRadians(this.blockEntity.targetAngle);
    }

    /**
     * How far the wheel can turn each way in degrees (1 to 360), as set on the block.
     */
    @LuaFunction
    public final int getMaxAngle() {
        return this.blockEntity.angleInput.getValue();
    }

    /**
     * The wheel's angle as a fraction of {@code getMaxAngle}, from -1 to 1.
     */
    @LuaFunction
    public final double getNormalizedAngle() {
        return TickFrame.read(this.blockEntity, "getNormalizedAngle", () -> {
            final int max = this.blockEntity.angleInput.getValue();
            return max == 0 ? 0 : this.blockEntity.getAngle() / (float) max;
        });
    }
}
