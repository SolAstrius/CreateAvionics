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
 * A gearshift with left and right redstone inputs that select forward, reverse, or stop on the
 * output faces. It follows redstone until you call {@code setMode}, then holds that setting until
 * {@code releaseSignal}.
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
     * The axis name of the input shaft, or {@code nil} if nothing drives the gearshift.
     */
    @LuaFunction
    public final String getSourceAxis() {
        final Direction d = this.blockEntity.getSourceFacing();
        return d == null ? null : d.getSerializedName();
    }

    /**
     * True if the left redstone input is powered.
     */
    @LuaFunction
    public final boolean isLeftPowered() {
        return this.blockEntity.getBlockState().getValue(DirectionalGearshiftBlock.LEFT_POWERED);
    }

    /**
     * True if the right redstone input is powered.
     */
    @LuaFunction
    public final boolean isRightPowered() {
        return this.blockEntity.getBlockState().getValue(DirectionalGearshiftBlock.RIGHT_POWERED);
    }

    /**
     * The current mode on the output faces:
     * <ul>
     *   <li>{@code "forward"}: only left input powered, passes rotation through.</li>
     *   <li>{@code "reverse"}: only right input powered, reverses rotation.</li>
     *   <li>{@code "stop"}: both or neither powered, output stopped.</li>
     *   <li>{@code "neutral"}: no kinetic source connected.</li>
     * </ul>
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
     * Set the gearshift's mode and hold it there against redstone until {@link #releaseSignal}.
     * With a torsion spring and a bearing after it, this drives a flap or rudder: turn it either
     * way, or {@code "stop"} to let the spring pull it back.
     * <p>
     * Every change stops and restarts everything turning after it. Do that more than about twice a
     * second for long and Create breaks what it drives.
     *
     * @param mode {@code "forward"}, {@code "reverse"}, or {@code "stop"}, as {@link #getMode}
     * gives them.
     * @throws LuaException If {@code mode} is none of those.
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
     * True if a script holds the gearshift with {@link #setMode}, ignoring redstone until
     * {@link #releaseSignal}.
     */
    @LuaFunction(mainThread = true)
    public final boolean isExternallyControlled() {
        return RedstoneHold.held(this.blockEntity);
    }
}
