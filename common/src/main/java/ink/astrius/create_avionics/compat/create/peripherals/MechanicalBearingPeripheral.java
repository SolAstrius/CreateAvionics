package ink.astrius.create_avionics.compat.create.peripherals;

import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.contraptions.AssemblyException;
import com.simibubi.create.content.contraptions.IControlContraption.RotationMode;
import com.simibubi.create.content.contraptions.bearing.MechanicalBearingBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollOptionBehaviour;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import ink.astrius.create_avionics.api.create.MechanicalBearingExt;
import ink.astrius.create_avionics.compat.TickFrame;
import org.jetbrains.annotations.NotNull;

import java.util.Locale;

/**
 * Create's mechanical bearing for rotating contraptions. It turns with its shaft input and has no
 * target angle you can set directly.
 *
 * @cc.module Create_MechanicalBearing
 */
public class MechanicalBearingPeripheral extends KineticPeripheral<MechanicalBearingBlockEntity> implements ContraptionSurface {

    public MechanicalBearingPeripheral(final MechanicalBearingBlockEntity blockEntity) {
        super(blockEntity);
    }

    @NotNull
    @Override
    public String getType() {
        return "Create_MechanicalBearing";
    }

    // --- Assembly ---

    /**
     * True while the contraption is assembled.
     */
    @LuaFunction
    public final boolean isAssembled() {
        return this.blockEntity.isRunning();
    }

    /**
     * Assemble the contraption. Does nothing if it's already assembled.
     */
    @LuaFunction(mainThread = true)
    public final void assemble() {
        if (!this.blockEntity.isRunning()) {
            this.blockEntity.assemble();
        }
    }

    /**
     * Disassemble the contraption.
     */
    @LuaFunction(mainThread = true)
    public final void disassemble() {
        if (this.blockEntity.isRunning()) {
            this.blockEntity.disassemble();
        }
    }

    // --- Angle ---

    /**
     * The bearing's current angle, in degrees.
     */
    @LuaFunction
    public final double getAngle() {
        return TickFrame.read(this.blockEntity, "getAngle", () -> this.blockEntity.getInterpolatedAngle(1.0f));
    }

    /**
     * The bearing's current angle, in radians.
     */
    @LuaFunction
    public final double getAngleRad() {
        return TickFrame.read(this.blockEntity, "getAngleRad", () -> Math.toRadians(this.blockEntity.getInterpolatedAngle(1.0f)));
    }

    /**
     * How fast the bearing is turning, in degrees per tick. Multiply by 20 for degrees per second.
     */
    @LuaFunction
    public final double getAngularSpeed() {
        return TickFrame.read(this.blockEntity, "getAngularSpeed", () -> this.blockEntity.getAngularSpeed());
    }

    /**
     * True if the bearing is close enough to its starting angle to place blocks back in
     * {@code "rotate_place_returned"} mode.
     */
    @LuaFunction
    public final boolean isNearInitialAngle() {
        return TickFrame.read(this.blockEntity, "isNearInitialAngle", () -> this.blockEntity.isNearInitialAngle());
    }

    // --- Rotation mode (scriptable scroll-option) ---

    /**
     * What happens to the contraption's blocks when rotation stops:
     * <ul>
     *   <li>{@code "rotate_place"}: place blocks whenever it stops</li>
     *   <li>{@code "rotate_place_returned"}: place blocks only when stopped near the starting
     *       angle</li>
     *   <li>{@code "rotate_never_place"}: never place blocks, keeping the contraption as an
     *       entity</li>
     * </ul>
     */
    @LuaFunction
    public final String getRotationMode() {
        return this.movementMode().get().name().toLowerCase(Locale.ROOT);
    }

    /**
     * Set what happens to the contraption's blocks when rotation stops.
     *
     * @param mode {@code "rotate_place"}, {@code "rotate_place_returned"} or
     * {@code "rotate_never_place"}.
     */
    @LuaFunction(mainThread = true)
    public final void setRotationMode(final String mode) throws LuaException {
        final RotationMode parsed;
        try {
            parsed = RotationMode.valueOf(mode.toUpperCase(Locale.ROOT));
        } catch (final IllegalArgumentException e) {
            throw new LuaException("expected one of 'rotate_place', 'rotate_place_returned', 'rotate_never_place'");
        }
        this.movementMode().setValue(parsed.ordinal());
    }

    // --- Variant flags ---

    /**
     * True if the bearing has a wooden top, like a windmill bearing.
     */
    @LuaFunction
    public final boolean isWoodenTop() {
        return this.blockEntity.isWoodenTop();
    }

    // --- Errors ---

    /**
     * Why the last assembly failed, or {@code nil} if it succeeded or hasn't been tried. Same
     * message you see with goggles.
     */
    @LuaFunction
    public final String getLastAssemblyError() {
        final AssemblyException e = this.blockEntity.getLastAssemblyException();
        if (e == null || e.component == null) return null;
        return e.component.getString();
    }

    /** The assembled contraption, or nil while at rest — see {@link ContraptionSurface}. */
    @Override
    public AbstractContraptionEntity contraptionEntity() {
        return ((MechanicalBearingExt) this.blockEntity).createAvionics$movedContraption();
    }

    private ScrollOptionBehaviour<RotationMode> movementMode() {
        return ((MechanicalBearingExt) this.blockEntity).createAvionics$movementMode();
    }
}
