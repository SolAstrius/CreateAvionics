package ink.astrius.create_avionics.compat.create;

import com.simibubi.create.content.kinetics.transmission.ClutchBlock;
import com.simibubi.create.content.kinetics.transmission.GearshiftBlock;
import ink.astrius.create_avionics.api.create.RedstoneHoldExt;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * Lets a script hold a clutch, gearshift or directional gearshift where it wants it. These blocks
 * have no state but their powered block state, which they take from redstone on every neighbour
 * update; while one is held, the mixins on them skip that. The hold is saved with the block entity
 * ({@link RedstoneHoldExt}), so it survives a reload and a ship's assembly.
 */
public final class RedstoneHold {

    private RedstoneHold() {
    }

    public static boolean held(final BlockGetter level, final BlockPos pos) {
        final BlockEntity be = level.getBlockEntity(pos);
        return be != null && held(be);
    }

    public static boolean held(final BlockEntity be) {
        return be instanceof final RedstoneHoldExt ext && ext.createAvionics$held();
    }

    public static void hold(final BlockEntity be) {
        if (be instanceof final RedstoneHoldExt ext) {
            ext.createAvionics$setHeld(true);
        }
    }

    /** Let go: the block takes its state from redstone again, now and from here on. */
    public static void release(final BlockEntity be) {
        if (be instanceof final RedstoneHoldExt ext) {
            ext.createAvionics$setHeld(false);
        }
        final Level level = be.getLevel();
        if (level != null) {
            final Block block = be.getBlockState().getBlock();
            level.neighborChanged(be.getBlockPos(), block, be.getBlockPos());
        }
    }

    /**
     * Whether this is Create's own clutch or gearshift. Other mods' variants (an inverted clutch)
     * may take redstone some other way, and mean something else by powered.
     */
    public static boolean holdable(final BlockEntity be) {
        final Class<?> block = be.getBlockState().getBlock().getClass();
        return block == ClutchBlock.class || block == GearshiftBlock.class;
    }

    /** Hold a clutch or gearshift, powered or not, changing over as its own redstone update does. */
    public static void power(final BlockEntity be, final boolean powered) {
        if (be.isRemoved()) {
            return; // broken a moment ago: setting its state would put it back
        }
        hold(be);
        final Level level = be.getLevel();
        final BlockPos pos = be.getBlockPos();
        final BlockState state = be.getBlockState();
        if (level == null || state.getValue(BlockStateProperties.POWERED) == powered
                || !(state.getBlock() instanceof final GearshiftBlock block)) {
            return;
        }
        if (block instanceof ClutchBlock) {
            level.setBlock(pos, state.setValue(BlockStateProperties.POWERED, powered), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            block.detachKinetics(level, pos, !powered);
        } else {
            block.detachKinetics(level, pos, true);
            level.setBlock(pos, state.setValue(BlockStateProperties.POWERED, powered), Block.UPDATE_CLIENTS);
        }
    }
}
