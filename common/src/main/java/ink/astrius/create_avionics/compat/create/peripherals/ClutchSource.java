package ink.astrius.create_avionics.compat.create.peripherals;

import com.simibubi.create.content.kinetics.transmission.ClutchBlockEntity;
import dan200.computercraft.api.lua.GenericSource;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import ink.astrius.create_avionics.compat.create.RedstoneHold;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * Create's clutch: the shaft after it turns with the one before it, or stands still. It follows
 * redstone, disengaging while powered, until a script calls {@code setEngaged}; then it stays as set,
 * whatever the redstone does, until {@code releaseSignal}. Comes on top of the kinetic methods.
 *
 * <p>Every change stops and restarts all that turns after it, which Create counts: what changes
 * more than about twice a second for long breaks.</p>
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
     * @param engaged True to pass the rotation on, false to cut it.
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
     * Check whether the clutch passes the rotation on.
     *
     * @return True if engaged.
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
     * Check whether a script holds the clutch, so that it ignores redstone.
     *
     * @return True from a script's {@code setEngaged} until {@link #releaseSignal}.
     */
    @LuaFunction(mainThread = true)
    public final boolean isExternallyControlled(final ClutchBlockEntity be) {
        return RedstoneHold.held(be);
    }
}
