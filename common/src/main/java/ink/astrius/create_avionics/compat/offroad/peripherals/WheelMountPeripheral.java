package ink.astrius.create_avionics.compat.offroad.peripherals;

import dan200.computercraft.api.lua.LuaFunction;
import dev.ryanhcode.offroad.content.blocks.wheel_mount.WheelMountBlockEntity;
import dev.ryanhcode.offroad.content.components.TireLike;
import dev.ryanhcode.offroad.index.OffroadDataComponents;
import ink.astrius.create_avionics.api.offroad.WheelMountExt;
import ink.astrius.create_avionics.compat.Reflect;
import ink.astrius.create_avionics.compat.TickFrame;
import ink.astrius.create_avionics.compat.simulated.peripherals.SimKineticPeripheral;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * One wheel of a vehicle. Steering and braking are set on each wheel separately, while drive power
 * comes from the shaft feeding the axle.
 *
 * @cc.module wheel_mount
 */
public class WheelMountPeripheral extends SimKineticPeripheral<WheelMountBlockEntity> {

    /** What Gadgets &amp; Gizmos gives a wheel mount to be steered by. */
    private static final String GNG_WHEEL = "com.rieno.gadgetsandgizmos.lib.control.WheelMountControl";
    private static final String GNG_RECEIVER = "com.rieno.gadgetsandgizmos.lib.control.IDirectControlReceiver";

    public WheelMountPeripheral(final WheelMountBlockEntity blockEntity) {
        super(blockEntity);
    }

    @Override
    public String getType() {
        return "wheel_mount";
    }

    private WheelMountExt ext() {
        return (WheelMountExt) this.blockEntity;
    }

    // --- Steering ---

    /**
     * Steer the wheel by {@code value} × 30°, overriding side redstone.
     *
     * @param value From -1 to 1, clamped.
     */
    @LuaFunction(mainThread = true)
    public final void setSteering(final double value) {
        final double clamped = Mth.clamp(value, -1.0, 1.0);
        this.ext().setSteeringOverride((int) Math.round(clamped * 15.0));
    }

    /**
     * Stop overriding steering and go back to reading side redstone.
     */
    @LuaFunction(mainThread = true)
    public final void clearSteering() {
        this.ext().clearSteeringOverride();
    }

    /**
     * The active steering input from -1 to 1, from {@link #setSteering} if overridden or from side
     * redstone otherwise.
     */
    @LuaFunction
    public final double getSteering() {
        return this.ext().getSteeringSignalValue() / 15.0;
    }

    /**
     * The steering angle in degrees, from -30 to 30.
     */
    @LuaFunction
    public final double getSteeringAngle() {
        return TickFrame.read(this.blockEntity, "getSteeringAngle", () -> -(this.ext().getSteeringSignalValue() / 15.0) * 45.0 * (30.0 / 45.0));
    }

    /**
     * True while steering is set by {@link #setSteering}.
     */
    @LuaFunction
    public final boolean isSteeringOverridden() {
        return this.ext().isSteeringOverridden();
    }

    // --- Brake ---

    /**
     * Apply the brake, overriding top redstone.
     *
     * @param value From 0 to 1, clamped.
     */
    @LuaFunction(mainThread = true)
    public final void setBrake(final double value) {
        final double clamped = Mth.clamp(value, 0.0, 1.0);
        this.ext().setBrakeOverride((int) Math.round(clamped * 15.0));
    }

    /**
     * Stop overriding the brake and go back to reading top redstone.
     */
    @LuaFunction(mainThread = true)
    public final void clearBrake() {
        this.ext().clearBrakeOverride();
    }

    /**
     * The active brake strength, from 0 to 1.
     */
    @LuaFunction
    public final double getBrake() {
        return this.ext().getBrakeSignalValue() / 15.0;
    }

    /**
     * True while the brake is set by {@link #setBrake}.
     */
    @LuaFunction
    public final boolean isBrakeOverridden() {
        return this.ext().isBrakeOverridden();
    }

    /**
     * Clear both the steering and brake overrides so the wheel reads redstone again. Also clears
     * Gadgets &amp; Gizmos' {@code setLeft}, {@code setRight} and {@code setControls} overrides.
     */
    @LuaFunction(mainThread = true)
    public final void clearControls() {
        this.ext().clearSteeringOverride();
        this.ext().clearBrakeOverride();
        if (Reflect.isInstance(GNG_WHEEL, this.blockEntity)) {
            Reflect.call(this.blockEntity, "ct$setDirectInputs", 0f, 0f, 0f);
        }
        if (Reflect.isInstance(GNG_RECEIVER, this.blockEntity)) {
            for (final String control : List.of("yaw_left", "yaw_right", "throttle_down")) {
                Reflect.call(this.blockEntity, "applyDirectControllerSignal", control, 0f);
            }
        }
    }

    // --- Tire / state ---

    /**
     * True if a tire is installed.
     */
    @LuaFunction
    public final boolean hasTire() {
        return this.tire() != null;
    }

    /**
     * The tire's radius in blocks, or 0 with no tire.
     */
    @LuaFunction
    public final double getTireRadius() {
        final TireLike tire = this.tire();
        return tire == null ? 0.0 : tire.radius();
    }

    /**
     * How far the wheel hangs below its mount. Larger is lower, small is compressed. Clamped to 0.5
     * with no tire.
     */
    @LuaFunction
    public final double getExtension() {
        return TickFrame.read(this.blockEntity, "getExtension", () -> this.ext().getExtension());
    }

    /**
     * How fast the wheel turns, in radians per tick, or 0 with no tire. Positive rolls the vehicle
     * towards the north or west of its own axes, and negative towards the south or east. Follows
     * the ground when touching, the axle when lifted, and between the two while slipping.
     */
    @LuaFunction
    public final double getAngularVelocity() {
        return TickFrame.read(this.blockEntity, "getAngularVelocity", () -> this.ext().getAngularVelocity());
    }

    /**
     * Friction of the block under the wheel: 1.0 on normal blocks or in the air, and lower on ice
     * and other slick surfaces.
     */
    @LuaFunction
    public final double getTouchingFriction() {
        return TickFrame.read(this.blockEntity, "getTouchingFriction", () -> this.ext().getTouchingFriction());
    }

    /**
     * True while the wheel is off the ground.
     */
    @LuaFunction
    public final boolean isLiftedUp() {
        return TickFrame.read(this.blockEntity, "isLiftedUp", () -> this.ext().isLiftedUp());
    }

    private TireLike tire() {
        final ItemStack stack = this.blockEntity.getHeldItem();
        return stack.isEmpty() ? null : stack.get(OffroadDataComponents.TIRE);
    }
}
