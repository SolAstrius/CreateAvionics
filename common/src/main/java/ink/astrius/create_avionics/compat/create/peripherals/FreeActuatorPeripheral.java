package ink.astrius.create_avionics.compat.create.peripherals;

import com.simibubi.create.content.contraptions.IControlContraption.MovementMode;
import com.simibubi.create.content.contraptions.piston.LinearActuatorBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollOptionBehaviour;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import ink.astrius.create_avionics.api.create.LinearActuatorExt;
import ink.astrius.create_avionics.compat.TickFrame;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Locale;

/**
 * Base class for the linear actuators that run freely with their shaft (mechanical piston, rope
 * pulley), which have a movement mode saying what becomes of the blocks when they stop. An elevator
 * pulley drives to a floor instead and has none.
 */
public abstract class FreeActuatorPeripheral<T extends LinearActuatorBlockEntity> extends LinearActuatorPeripheral<T> {

    protected FreeActuatorPeripheral(final T blockEntity) {
        super(blockEntity);
    }

    /**
     * Get the current motion vector, in the ship's own axes if the block is on a ship (the world's
     * if not). Its length is {@link #getMovementSpeed}; it lies along the way a piston faces, and
     * is always vertical for a rope pulley.
     *
     * @return A three-element list {x, y, z} in blocks/tick.
     */
    @LuaFunction
    public final List<Double> getMotionVector() {
        return TickFrame.read(this.blockEntity, "getMotionVector", () -> {
            final Vec3 v = this.blockEntity.getMotionVector();
            return List.of(v.x(), v.y(), v.z());
        });
    }

    // --- Movement mode (scriptable scroll-option) ---

    /**
     * Get the movement mode — what happens to the contraption's blocks when
     * motion stops.
     * <p>
     * One of:
     * <ul>
     *   <li>{@code move_place} — place blocks back on stop</li>
     *   <li>{@code move_place_returned} — place blocks back only when stopped
     *       at the starting offset</li>
     *   <li>{@code move_never_place} — never place blocks back (contraption
     *       stays as an entity)</li>
     * </ul>
     *
     * @return The mode string.
     */
    @LuaFunction
    public final String getMovementMode() {
        return this.movementMode().get().name().toLowerCase(Locale.ROOT);
    }

    /**
     * Set the movement mode. Matches the in-game scroll option.
     *
     * @param mode {@code move_place}, {@code move_place_returned}, or
     *             {@code move_never_place}.
     */
    @LuaFunction(mainThread = true)
    public final void setMovementMode(final String mode) throws LuaException {
        final MovementMode parsed;
        try {
            parsed = MovementMode.valueOf(mode.toUpperCase(Locale.ROOT));
        } catch (final IllegalArgumentException e) {
            throw new LuaException("expected one of 'move_place', 'move_place_returned', 'move_never_place'");
        }
        this.movementMode().setValue(parsed.ordinal());
    }

    private ScrollOptionBehaviour<MovementMode> movementMode() {
        return ((LinearActuatorExt) this.blockEntity).createAvionics$movementMode();
    }
}
