package ink.astrius.create_avionics.compat.create.peripherals;

import com.simibubi.create.content.kinetics.transmission.GearshiftBlockEntity;
import dan200.computercraft.api.lua.GenericSource;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import ink.astrius.create_avionics.compat.create.RedstoneHold;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * Create's gearshift passes rotation straight through or reverses it. It follows redstone
 * (reversing while powered) until you call {@code setReversed}, and ignores redstone after that
 * until {@code releaseSignal}. Also has the kinetic methods.
 * <p>
 * Every change stops and restarts everything turning after it. Do that more than about twice a
 * second for long and Create breaks what it drives.
 *
 * @cc.module gearshift
 */
public class GearshiftSource implements GenericSource {

    @Override
    public String id() {
        return "gearshift";
    }

    /**
     * Set whether the gearshift reverses rotation, and hold it there against redstone.
     *
     * @param reversed {@code true} to reverse rotation, {@code false} to pass it on as is.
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
     * True if the gearshift is reversing rotation.
     *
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
     * True if a script holds the gearshift with {@code setReversed}, ignoring redstone until
     * {@link #releaseSignal}.
     */
    @LuaFunction(mainThread = true)
    public final boolean isExternallyControlled(final GearshiftBlockEntity be) {
        return RedstoneHold.held(be);
    }
}
