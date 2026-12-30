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
     * True if the cabin is assembled.
     */
    @LuaFunction
    public final boolean isAssembled() {
        return this.blockEntity.running;
    }

    /**
     * Assemble the cabin. Does nothing if already assembled.
     */
    @LuaFunction(mainThread = true)
    public final void assemble() {
        if (!this.blockEntity.running) {
            this.blockEntity.assembleNextTick = true;
        }
    }

    /**
     * Turn the cabin back into blocks. Does nothing if not assembled.
     */
    @LuaFunction(mainThread = true)
    public final void disassemble() {
        if (this.blockEntity.running) {
            this.blockEntity.disassemble();
        }
    }

    // --- State ---

    /**
     * How far down the cable is extended, in blocks. 0 is at the pulley and positive is below it,
     * fractional while moving.
     */
    @LuaFunction
    public final double getOffset() {
        return TickFrame.read(this.blockEntity, "getOffset", this::offsetNow);
    }

    /**
     * Current vertical speed in blocks per tick: positive going down, negative going up, 0 when
     * stopped.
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
     * Why the last assembly failed (the same message Engineer's Goggles show), or {@code nil} if it
     * succeeded or no attempt has been made.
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
