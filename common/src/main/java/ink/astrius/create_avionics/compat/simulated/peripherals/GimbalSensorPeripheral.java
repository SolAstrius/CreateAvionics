package ink.astrius.create_avionics.compat.simulated.peripherals;

import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.IPeripheral;
import dev.simulated_team.simulated.content.blocks.gimbal_sensor.GimbalSensorBlockEntity;
import ink.astrius.create_avionics.api.simulated.GimbalSensorExt;
import ink.astrius.create_avionics.compat.TickFrame;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3dc;

import java.util.List;

/**
 * Measures the ship's tilt, turn rates, gravity, and acceleration in the ship's own axes (+X east,
 * +Y up, +Z south before the ship turns). Which way the sensor block faces doesn't affect any
 * reading.
 *
 * @cc.module gimbal_sensor
 */
public class GimbalSensorPeripheral extends dev.simulated_team.simulated.compat.computercraft.peripherals.GimbalSensorPeripheral {

    public GimbalSensorPeripheral(final GimbalSensorBlockEntity blockEntity) {
        super(blockEntity);
    }

    @Override
    public boolean equals(final @Nullable IPeripheral other) {
        return other instanceof final GimbalSensorPeripheral o && o.blockEntity == this.blockEntity; // see SimPeripheral
    }

    /**
     * The ship's {@code {pitch, roll}} in degrees, both 0 when upright. Pitch is around X, and roll
     * is around Z (positive when the +X side tips down, opposite the right-hand rule). Near ±90° of
     * tilt, the other angle swings wildly. Use {@link #getGravity} or
     * {@code navigation_table.getOrientation()} for steep angles, and
     * {@code navigation_table.getHeading()} for yaw.
     */
    @Override
    @LuaFunction
    public final List<Double> getAngles() {
        return TickFrame.read(this.blockEntity, "getAngles", () -> super.getAngles());
    }

    /**
     * {@link #getAngles} in radians.
     */
    @Override
    @LuaFunction
    public final List<Double> getAnglesRad() {
        return TickFrame.read(this.blockEntity, "getAnglesRad", () -> super.getAnglesRad());
    }

    /**
     * How fast the ship is turning about its own axes, in degrees per second:
     * {@code {pitch, yaw, roll}}, positive by the right-hand rule. Roll runs opposite to
     * {@link #getAngles}: while this is positive, the roll angle falls.
     */
    @LuaFunction
    public final List<Double> getAngularRates() {
        return TickFrame.read(this.blockEntity, "getAngularRates", () -> {
            final Vector3dc w = ((GimbalSensorExt) this.blockEntity).getAngularVelocityBody();
            return List.of(Math.toDegrees(w.x()), Math.toDegrees(w.y()), Math.toDegrees(w.z()));
        });
    }

    /**
     * {@link #getAngularRates} in radians per second.
     */
    @LuaFunction
    public final List<Double> getAngularRatesRad() {
        return TickFrame.read(this.blockEntity, "getAngularRatesRad", () -> {
            final Vector3dc w = ((GimbalSensorExt) this.blockEntity).getAngularVelocityBody();
            return List.of(w.x(), w.y(), w.z());
        });
    }

    /**
     * Gravity in the ship's axes as {@code {gx, gy, gz}} in m/s². When level, this is
     * {@code {0, -11, 0}} unless a mod or datapack changes the dimension's gravity.
     */
    @LuaFunction
    public final List<Double> getGravity() {
        return TickFrame.read(this.blockEntity, "getGravity", () -> {
            final Vector3dc g = ((GimbalSensorExt) this.blockEntity).getGravityBody();
            return List.of(g.x(), g.y(), g.z());
        });
    }

    /**
     * Felt acceleration {@code {ax, ay, az}} in m/s² in the ship's axes, one tick behind. Still or
     * steady flight reads {@code -getGravity()} ({@code {0, 11, 0}} when level) and free fall reads
     * {@code {0, 0, 0}}. Add {@link #getGravity} to get actual velocity change. Measured at the
     * sensor itself, so spinning adds to the reading when placed off the center of mass.
     */
    @LuaFunction
    public final List<Double> getLinearAcceleration() {
        return TickFrame.read(this.blockEntity, "getLinearAcceleration", () -> {
            final Vector3dc a = ((GimbalSensorExt) this.blockEntity).getLinearAccelerationBody();
            return List.of(a.x(), a.y(), a.z());
        });
    }
}
