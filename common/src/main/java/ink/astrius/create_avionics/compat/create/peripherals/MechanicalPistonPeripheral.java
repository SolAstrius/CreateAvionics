package ink.astrius.create_avionics.compat.create.peripherals;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.contraptions.piston.MechanicalPistonBlock;
import com.simibubi.create.content.contraptions.piston.MechanicalPistonBlock.PistonState;
import com.simibubi.create.content.contraptions.piston.MechanicalPistonBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import org.jetbrains.annotations.NotNull;

/**
 * Create's mechanical piston, regular or sticky.
 * <p>
 * Shaft rotation drives it, and 0 stops it. Positive {@code getSpeed()} extends a piston facing
 * west, south or down. Negative extends one facing east, north or up. {@link #getMovementSpeed} is
 * positive whenever it's extending. To move a set distance, drive it with a
 * {@code Create_SequencedGearshift}.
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
     * The piston's state: {@code "retracted"}, {@code "moving"} or {@code "extended"}.
     */
    @LuaFunction
    public final String getState() {
        final PistonState s = this.blockEntity.getBlockState().getValue(MechanicalPistonBlock.STATE);
        return s.getSerializedName();
    }

    /**
     * True if this is a sticky piston.
     */
    @LuaFunction
    public final boolean isSticky() {
        return AllBlocks.STICKY_MECHANICAL_PISTON.has(this.blockEntity.getBlockState());
    }
}
