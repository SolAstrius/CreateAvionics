package ink.astrius.create_avionics.compat.create.peripherals;

import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.contraptions.AssemblyException;
import com.simibubi.create.content.contraptions.piston.LinearActuatorBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import ink.astrius.create_avionics.compat.TickFrame;

/**
 * Base class for the peripherals of Create's linear actuators (mechanical piston, rope pulley,
 * elevator pulley): assembly, how far they are extended and how fast they move. Subclasses add
 * their block-specific surface.
 */
public abstract class LinearActuatorPeripheral<T extends LinearActuatorBlockEntity> extends KineticPeripheral<T> implements ContraptionSurface {

    protected LinearActuatorPeripheral(final T blockEntity) {
        super(blockEntity);
    }

    // --- Assembly ---

    /**
     * Check whether the block has assembled its contraption (for an elevator, its cabin) and is
     * running.
     *
     * @return True if running.
     */
    @LuaFunction
    public final boolean isAssembled() {
        return this.blockEntity.running;
    }

    /**
     * Assemble the contraption. Equivalent to a player right-clicking the block with an empty hand
     * while it's stopped. No-op if already assembled.
     */
    @LuaFunction(mainThread = true)
    public final void assemble() {
        if (!this.blockEntity.running) {
            this.blockEntity.assembleNextTick = true;
        }
    }

    /**
     * Disassemble the contraption. A rope pulley also puts back its rope blocks and the magnet
     * block beneath them. No-op if not assembled.
     */
    @LuaFunction(mainThread = true)
    public final void disassemble() {
        if (this.blockEntity.running) {
            this.blockEntity.disassemble();
        }
    }

    // --- State ---

    /**
     * Get the current extension distance, in blocks. For a pulley, 0 is the platform or cabin at
     * the pulley's level and positive is below it. Continuous; interpolated to the current tick.
     *
     * @return The current offset in blocks.
     */
    @LuaFunction
    public final double getOffset() {
        return TickFrame.read(this.blockEntity, "getOffset", this::offsetNow);
    }

    /**
     * Get the current movement speed in blocks per tick. Signed: positive means extending (for a
     * pulley, descending), negative means retracting (ascending), 0 when stopped.
     *
     * @return The movement speed.
     */
    @LuaFunction
    public final double getMovementSpeed() {
        return TickFrame.read(this.blockEntity, "getMovementSpeed", this::speedNow);
    }

    /** How far out it is. An elevator's own answer to this and the next isn't only a reading, so it has others. */
    protected double offsetNow() {
        return this.blockEntity.getInterpolatedOffset(1.0f);
    }

    protected double speedNow() {
        return this.blockEntity.getMovementSpeed();
    }

    // --- Errors ---

    /**
     * Get the last assembly error message, or nil if the last attempt
     * succeeded or no attempt has been made. Same text the goggles show on a
     * block whose last assembly failed.
     *
     * @return The error message, or nil.
     */
    @LuaFunction
    public final String getLastAssemblyError() {
        final AssemblyException e = this.blockEntity.getLastAssemblyException();
        if (e == null || e.component == null) return null;
        return e.component.getString();
    }

    /** The assembled contraption, or nil while idle — see {@link ContraptionSurface}. */
    @Override
    public AbstractContraptionEntity contraptionEntity() {
        return this.blockEntity.movedContraption;
    }
}
