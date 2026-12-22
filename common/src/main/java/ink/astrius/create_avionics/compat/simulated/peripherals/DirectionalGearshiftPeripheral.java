package ink.astrius.create_avionics.compat.simulated.peripherals;

import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dev.simulated_team.simulated.content.blocks.directional_gearshift.DirectionalGearshiftBlock;
import dev.simulated_team.simulated.content.blocks.directional_gearshift.DirectionalGearshiftBlockEntity;
import ink.astrius.create_avionics.compat.create.RedstoneHold;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A gearshift with separate left and right power inputs that select between
 * forward, reverse, and stop on the non-source faces. It follows redstone until a
 * script calls {@code setMode}, then holds that until {@code releaseSignal}.
 *
 * @cc.module directional_gearshift
 */
public class DirectionalGearshiftPeripheral extends SimKineticPeripheral<DirectionalGearshiftBlockEntity> {

    public DirectionalGearshiftPeripheral(final DirectionalGearshiftBlockEntity blockEntity) {
        super(blockEntity);
    }

    @Override
    public String getType() {
        return "directional_gearshift";
    }

    /**
     * Source-shaft axis name, or nil when the gearshift has no kinetic input.
     *
     * @return The serialized axis name, or nil.
     */
    @LuaFunction
    public final String getSourceAxis() {
        final Direction d = this.blockEntity.getSourceFacing();
        return d == null ? null : d.getSerializedName();
    }

    /**
     * Check whether the left input is powered.
     *
     * @return True if left is powered.
     */
    @LuaFunction
    public final boolean isLeftPowered() {
        return this.blockEntity.getBlockState().getValue(DirectionalGearshiftBlock.LEFT_POWERED);
    }

    /**
     * Check whether the right input is powered.
     *
     * @return True if right is powered.
     */
    @LuaFunction
    public final boolean isRightPowered() {
        return this.blockEntity.getBlockState().getValue(DirectionalGearshiftBlock.RIGHT_POWERED);
    }

    /**
     * Get the gearshift's current mode.
     * Output behavior of non-source faces:
     *   "forward" — left-only powered, output × +1
     *   "reverse" — right-only powered, output × -1
     *   "stop"    — both or neither powered, output × 0
     *   "neutral" — no kinetic source connected
     *
     * @return The mode string.
     */
    @LuaFunction
    public final String getMode() {
        if (this.blockEntity.getSourceFacing() == null) return "neutral";
        final boolean l = this.isLeftPowered();
        final boolean r = this.isRightPowered();
        if (l && r) return "stop";
        if (l) return "forward";
        if (r) return "reverse";
        return "stop";
    }


    /**
     * Set the gearshift's mode, and hold it there against redstone until {@link #releaseSignal}.
     * <p>
     * With a torsion spring and a bearing after it this moves a flap or a rudder: one way, the other
     * way, or let the spring bring it back.
     * <p>
     * Every change stops and restarts all that turns after it, which Create counts: what changes
     * more than about twice a second for long breaks.
     *
     * @param mode {@code "forward"}, {@code "reverse"} or {@code "stop"}, as {@link #getMode} gives them.
     * @throws LuaException If the mode is none of those.
     */
    @LuaFunction(mainThread = true)
    public final void setMode(final String mode) throws LuaException {
        final boolean left;
        final boolean right;
        switch (mode) {
            case "forward" -> { left = true; right = false; }
            case "reverse" -> { left = false; right = true; }
            case "stop" -> { left = false; right = false; }
            default -> throw new LuaException("expected 'forward', 'reverse' or 'stop'");
        }
        if (this.blockEntity.isRemoved()) {
            return; // broken a moment ago: setting its state would put it back
        }
        RedstoneHold.hold(this.blockEntity);
        final Level level = this.blockEntity.getLevel();
        final BlockState state = this.blockEntity.getBlockState();
        final BlockState next = state.setValue(DirectionalGearshiftBlock.LEFT_POWERED, left)
                .setValue(DirectionalGearshiftBlock.RIGHT_POWERED, right);
        if (level != null && next != state && state.getBlock() instanceof final DirectionalGearshiftBlock block) {
            block.detachKinetics(level, this.blockEntity.getBlockPos(), true);
            level.setBlock(this.blockEntity.getBlockPos(), next, Block.UPDATE_CLIENTS);
        }
    }

    /**
     * Go back to following redstone, starting with what it says now.
     */
    @LuaFunction(mainThread = true)
    public final void releaseSignal() {
        RedstoneHold.release(this.blockEntity);
    }

    /**
     * Check whether a script holds the gearshift, so that it ignores redstone.
     *
     * @return True from a script's {@link #setMode} until {@link #releaseSignal}.
     */
    @LuaFunction(mainThread = true)
    public final boolean isExternallyControlled() {
        return RedstoneHold.held(this.blockEntity);
    }
}
