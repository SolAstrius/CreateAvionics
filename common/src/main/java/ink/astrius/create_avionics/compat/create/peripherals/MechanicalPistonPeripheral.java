package ink.astrius.create_avionics.compat.create.peripherals;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.contraptions.piston.MechanicalPistonBlock;
import com.simibubi.create.content.contraptions.piston.MechanicalPistonBlock.PistonState;
import com.simibubi.create.content.contraptions.piston.MechanicalPistonBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import org.jetbrains.annotations.NotNull;

/**
 * A mechanical piston (regular or sticky). Exposes the same surface a player
 * has — assemble/disassemble via right-click empty hand, the movement-mode
 * scroll option — plus read-only state visible through goggles or block
 * state.
 *
 * <p>Like the bearing, the piston is driven by kinetic input: its sign says
 * whether the piston extends or retracts, and zero stops it. Which sign
 * extends depends on the way the piston faces: positive {@code getSpeed()}
 * extends one facing west, south or down, negative one facing east, north or
 * up. {@link #getMovementSpeed} is positive when extending whichever way it
 * faces. There's no setpoint either in vanilla or here. To program timed extensions, drive the piston
 * via a {@code Create_SequencedGearshift} upstream and use its
 * {@code move()} / {@code setInstructions()}.</p>
 *
 * <p>This peripheral covers both the regular and sticky variants — they
 * share a block-entity class. Use {@link #isSticky} to distinguish.</p>
 *
 * @cc.module Create_MechanicalPiston
 */
public class MechanicalPistonPeripheral extends FreeActuatorPeripheral<MechanicalPistonBlockEntity> {

    public MechanicalPistonPeripheral(final MechanicalPistonBlockEntity blockEntity) {
        super(blockEntity);
    }

    @NotNull
    @Override
    public String getType() {
        return "Create_MechanicalPiston";
    }

    // --- State ---

    /**
     * Get the piston's block-state machine position.
     * One of {@code retracted}, {@code moving}, {@code extended} (matches the
     * block-state {@code state} property).
     *
     * @return The state string.
     */
    @LuaFunction
    public final String getState() {
        final PistonState s = this.blockEntity.getBlockState().getValue(MechanicalPistonBlock.STATE);
        return s.getSerializedName();
    }

    /**
     * Check whether this piston is the sticky variant (slimeball-converted).
     * Sticky pistons pull their attached contraption back on retraction;
     * non-sticky leave it where it ended up. Visually distinguished by the
     * slime-coated head.
     *
     * @return True if sticky.
     */
    @LuaFunction
    public final boolean isSticky() {
        return AllBlocks.STICKY_MECHANICAL_PISTON.has(this.blockEntity.getBlockState());
    }
}
