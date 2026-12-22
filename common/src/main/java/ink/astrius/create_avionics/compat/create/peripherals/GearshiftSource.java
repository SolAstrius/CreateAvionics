package ink.astrius.create_avionics.compat.create.peripherals;

import com.simibubi.create.content.kinetics.transmission.GearshiftBlockEntity;
import dan200.computercraft.api.lua.GenericSource;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import ink.astrius.create_avionics.compat.create.RedstoneHold;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * Create's gearshift: the shaft after it turns the same way as the one before it, or the other way. It
 * follows redstone, reversing while powered, until a script calls {@code setReversed}; then it stays
 * as set, whatever the redstone does, until {@code releaseSignal}. Comes on top of the kinetic methods.
 *
 * <p>Every change stops and restarts all that turns after it, which Create counts: what changes
 * more than about twice a second for long breaks.</p>
 *
 * @cc.module gearshift
 */
public class GearshiftSource implements GenericSource {

    @Override
    public String id() {
        return "gearshift";
    }

    /**
     * Set which way the gearshift passes the rotation on, and hold it there against redstone.
     *
     * @param reversed True to reverse the rotation, false to pass it on as it is.
     * @throws LuaException If the block is another mod's variant of a gearshift.
     */
    @LuaFunction(mainThread = true)
    public final void setReversed(final GearshiftBlockEntity be, final boolean reversed) throws LuaException {
        if (!RedstoneHold.holdable(be)) {
            throw new LuaException("this kind of gearshift only follows redstone");
        }
        RedstoneHold.power(be, reversed);
    }

    /**
     * Check whether the gearshift reverses the rotation.
     *
     * @return True if it does.
     * @throws LuaException If the block is another mod's variant of a gearshift.
     */
    @LuaFunction(mainThread = true)
    public final boolean isReversed(final GearshiftBlockEntity be) throws LuaException {
        if (!RedstoneHold.holdable(be)) {
            throw new LuaException("this kind of gearshift only follows redstone");
        }
        return be.getBlockState().getValue(BlockStateProperties.POWERED);
    }

    /**
     * Go back to following redstone, starting with what it says now.
     */
    @LuaFunction(mainThread = true)
    public final void releaseSignal(final GearshiftBlockEntity be) {
        RedstoneHold.release(be);
    }

    /**
     * Check whether a script holds the gearshift, so that it ignores redstone.
     *
     * @return True from a script's {@code setReversed} until {@link #releaseSignal}.
     */
    @LuaFunction(mainThread = true)
    public final boolean isExternallyControlled(final GearshiftBlockEntity be) {
        return RedstoneHold.held(be);
    }
}
