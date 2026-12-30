package ink.astrius.create_avionics.compat.create.peripherals;

import com.simibubi.create.content.kinetics.transmission.ClutchBlockEntity;
import dan200.computercraft.api.lua.GenericSource;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import ink.astrius.create_avionics.compat.create.RedstoneHold;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * Create's clutch engages or cuts the shaft after it. It follows redstone (disengaging while
 * powered) until you call {@code setEngaged}, and ignores redstone after that until
 * {@code releaseSignal}. Also has the kinetic methods.
 * <p>
 * Every change stops and restarts everything turning after it. Do that more than about twice a
 * second for long and Create breaks what it drives.
 *
 * @cc.module clutch
 */
public class ClutchSource implements GenericSource {

    @Override
    public String id() {
        return "clutch";
    }

    /**
     * Engage or disengage the clutch, and hold it there against redstone.
     *
     * @param engaged {@code true} to pass rotation on, {@code false} to cut it.
     * @throws LuaException If the block is another mod's variant of a clutch.
     */
    @LuaFunction(mainThread = true)
    public final void setEngaged(final ClutchBlockEntity be, final boolean engaged) throws LuaException {
        if (!RedstoneHold.holdable(be)) {
            throw new LuaException("this kind of clutch only follows redstone");
        }
        RedstoneHold.power(be, !engaged);
    }

    /**
     * True if the clutch is passing rotation on.
     *
     * @throws LuaException If the block is another mod's variant of a clutch.
     */
    @LuaFunction(mainThread = true)
    public final boolean isEngaged(final ClutchBlockEntity be) throws LuaException {
        if (!RedstoneHold.holdable(be)) {
            throw new LuaException("this kind of clutch only follows redstone");
        }
        return !be.getBlockState().getValue(BlockStateProperties.POWERED);
    }

    /**
     * Go back to following redstone, starting with what it says now.
     */
    @LuaFunction(mainThread = true)
    public final void releaseSignal(final ClutchBlockEntity be) {
        RedstoneHold.release(be);
    }

    /**
     * True if a script holds the clutch with {@code setEngaged}, ignoring redstone until
     * {@link #releaseSignal}.
     */
    @LuaFunction(mainThread = true)
    public final boolean isExternallyControlled(final ClutchBlockEntity be) {
        return RedstoneHold.held(be);
    }
}
