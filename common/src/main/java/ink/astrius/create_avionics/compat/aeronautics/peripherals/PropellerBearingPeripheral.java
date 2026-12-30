package ink.astrius.create_avionics.compat.aeronautics.peripherals;

import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dev.eriksonn.aeronautics.content.blocks.propeller.bearing.propeller_bearing.PropellerBearingBlockEntity;
import ink.astrius.create_avionics.compat.TickFrame;
import ink.astrius.create_avionics.compat.simulated.peripherals.SimKineticPeripheral;
import net.minecraft.core.Direction;
import org.joml.Vector3dc;

import java.util.List;
import java.util.Set;

/**
 * A bearing that spins a sail contraption as a propeller. Every variant also shares the
 * {@code "propeller_bearing"} peripheral type.
 *
 * @cc.module propeller_bearing
 */
public class PropellerBearingPeripheral<T extends PropellerBearingBlockEntity> extends SimKineticPeripheral<T> {

    private final String typeName;

    public PropellerBearingPeripheral(final T blockEntity, final String typeName) {
        super(blockEntity);
        this.typeName = typeName;
    }

    public PropellerBearingPeripheral(final T blockEntity) {
        this(blockEntity, "propeller_bearing");
    }

    @Override
    public String getType() {
        return this.typeName;
    }

    @Override
    public Set<String> getAdditionalTypes() {
        return Set.of("propeller_bearing");
    }

    // --- Orientation ---

    /**
     * Which way the bearing faces, or {@code nil}.
     */
    @LuaFunction
    public final String getAxis() {
        final Direction d = this.blockEntity.getBlockDirection();
        return d == null ? null : d.getSerializedName();
    }

    /**
     * The axis thrust acts along, as {@code {x, y, z}} in the ship's own axes. When
     * {@link #getThrust} is positive, the propeller blows air this way and pushes the ship the
     * opposite way.
     */
    @LuaFunction
    public final List<Double> getThrustVector() {
        return TickFrame.read(this.blockEntity, "getThrustVector", () -> {
            final Vector3dc v = this.blockEntity.thrustDirection;
            return List.of(v.x(), v.y(), v.z());
        });
    }

    /**
     * Which way the bearing faces, as {@code {x, y, z}}.
     */
    @LuaFunction
    public final List<Double> getFacingVector() {
        return TickFrame.read(this.blockEntity, "getFacingVector", () -> {
            final Vector3dc v = this.blockEntity.facingDirection;
            return List.of(v.x(), v.y(), v.z());
        });
    }

    // --- Rotation ---

    /**
     * How fast the propeller is turning, in degrees per tick. It has the same sign as
     * {@link #getSpeed}, and multiplying by {@code 10 / 3} gives RPM (76.8 at 256 RPM).
     * <p>
     * The propeller closes {@code 0.4 / sqrt(sailPower)} of the gap to the shaft speed each tick,
     * so more sails mean slower spin-up. Reads 0 when unassembled, and holds its speed while lining
     * up to disassemble.
     */
    @LuaFunction
    public final double getRotationSpeed() {
        return TickFrame.read(this.blockEntity, "getRotationSpeed", () -> this.blockEntity.getRotationSpeed());
    }

    /**
     * Same as {@link #getRotationSpeed}, in degrees per tick.
     */
    @LuaFunction
    public final double getAngularSpeed() {
        return TickFrame.read(this.blockEntity, "getAngularSpeed", () -> this.blockEntity.getAngularSpeed());
    }

    /**
     * The propeller's angle, in degrees.
     */
    @LuaFunction
    public final double getAngle() {
        return TickFrame.read(this.blockEntity, "getAngle", () -> this.blockEntity.getInterpolatedAngle(1.0f));
    }

    // --- Output ---

    /**
     * Raw thrust in pixel-Newtons (pN), before air pressure and airflow scaling. Positive blows air
     * along {@link #getThrustVector} and pushes the ship the opposite way.
     * <p>
     * Scales with {@code sailPower^1.5} and rotation speed.
     */
    @LuaFunction
    public final double getThrust() {
        return TickFrame.read(this.blockEntity, "getThrust", () -> this.blockEntity.getThrust());
    }

    /**
     * Airflow in m/s. Scales with {@code sqrt(sailPower)} and rotation speed.
     */
    @LuaFunction
    public final double getAirflow() {
        return TickFrame.read(this.blockEntity, "getAirflow", () -> this.blockEntity.getAirflow());
    }

    /**
     * How many {@code create:windmill_sails} blocks are in the assembled contraption.
     */
    @LuaFunction
    public final double getSailPower() {
        return this.blockEntity.totalSailPower;
    }

    /**
     * True if the bearing is active.
     */
    @LuaFunction
    public final boolean isActive() {
        return this.blockEntity.isActive();
    }

    // --- Thrust direction (scriptable scroll-option) ---

    /**
     * Thrust handedness: {@code "right_handed"} or {@code "left_handed"}.
     */
    @LuaFunction
    public final String getThrustHandedness() {
        return this.blockEntity.getThrustDirectionOption().value == 0 ? "right_handed" : "left_handed";
    }

    /**
     * Set the bearing's thrust handedness.
     *
     * @param handedness {@code "right_handed"} or {@code "left_handed"}.
     */
    @LuaFunction(mainThread = true)
    public final void setThrustHandedness(final String handedness) throws LuaException {
        final int value = switch (handedness) {
            case "right_handed" -> 0;
            case "left_handed" -> 1;
            default -> throw new LuaException("expected 'right_handed' or 'left_handed'");
        };
        this.blockEntity.getThrustDirectionOption().setValue(value);
    }

    // --- Assembly ---

    /**
     * True if the contraption is assembled.
     */
    @LuaFunction
    public final boolean isAssembled() {
        return this.blockEntity.getMovedContraption() != null;
    }

    /**
     * Assemble the contraption, if it isn't already.
     */
    @LuaFunction(mainThread = true)
    public final void assemble() {
        if (this.isAssembled()) return; // or the one it has would be left spinning on its own
        this.blockEntity.assemble();
    }

    /**
     * Disassemble the contraption.
     */
    @LuaFunction(mainThread = true)
    public final void disassemble() {
        this.blockEntity.disassemble();
    }

    // --- Variant flags ---

    /**
     * True if this is the wooden-top variant.
     */
    @LuaFunction
    public final boolean isWoodenTop() {
        return this.blockEntity.isWoodenTop();
    }
}
