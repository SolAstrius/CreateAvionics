package ink.astrius.create_avionics.content.controller;

import dan200.computercraft.api.peripheral.IPeripheral;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.block.BlockEntitySubLevelActor;
import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.plot.PlotChunkHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiFunction;

/**
 * Finds everything on a ship that a computer could talk to. A ship is a Sable sub-level; its
 * blocks live in the sub-level's plot, a region of ordinary chunks in the same level.
 */
public final class ShipScan {

    /**
     * The peripheral a cable would see at a position, or null. Set by the loader: the capability
     * lookup is a NeoForge addition to {@code Level}, which {@code common} can't call.
     */
    public static BiFunction<Level, BlockPos, @Nullable IPeripheral> lookup = (level, pos) -> null;

    /** A peripheral on the vehicle, and the sub-level it sits on (the ship, or one a joint carries). */
    public record Found(BlockPos pos, BlockEntity blockEntity, IPeripheral peripheral, UUID body) {
    }

    /**
     * One sub-level of a vehicle: the ship itself, or one a joint carries (a hinge's arm, a
     * bearing's head). Its parts' names start with {@code prefix}; its position names are measured
     * from its own {@code bounds}. A carried one has the joint's word ({@code hinge}), the joint's
     * position, and the prefix of the sub-level the joint is on.
     */
    public record Body(UUID id, String prefix, BoundingBox3ic bounds, @Nullable String joint,
                       @Nullable BlockPos jointPos, @Nullable String carriedBy) {
    }

    /** A joint on one sub-level and the sub-level it carries. */
    record Link(SubLevel on, BlockPos joint, String word, SubLevel carried) {
    }

    /** How deep joints may carry joints. */
    private static final int MAX_DEPTH = 8;

    private ShipScan() {
    }

    /** The ship a block entity is on, or null on the ground. */
    public static @Nullable SubLevel shipOf(final BlockEntity blockEntity) {
        return Sable.HELPER.getContaining(blockEntity);
    }

    /** Every Create Simurail coupler on the ship, by position. */
    static List<Couplers.Coupler> couplers(final SubLevel ship) {
        final List<Couplers.Coupler> found = new ArrayList<>();
        for (final PlotChunkHolder holder : ship.getPlot().getLoadedChunks()) {
            final LevelChunk chunk = holder.getChunk();
            if (chunk == null) {
                continue;
            }
            for (final BlockEntity be : chunk.getBlockEntities().values()) {
                final Couplers.Coupler coupler = Couplers.read(be);
                if (coupler != null) {
                    found.add(coupler);
                }
            }
        }
        found.sort((a, b) -> Long.compare(a.pos().asLong(), b.pos().asLong()));
        return found;
    }

    /**
     * The sub-levels joints on this ship carry, and joints on those, nearest first: blocks tagged
     * {@code create_avionics:joints} that report a connected sub-level to Sable. A carried sub-level
     * with avionics controllers of its own is its own vehicle and is left out, with what it carries.
     */
    static List<Link> carried(final SubLevel ship) {
        final List<Link> out = new ArrayList<>();
        final Set<UUID> seen = new HashSet<>();
        final Map<UUID, Integer> depth = new HashMap<>();
        final Deque<SubLevel> todo = new ArrayDeque<>();
        seen.add(ship.getUniqueId());
        depth.put(ship.getUniqueId(), 0);
        todo.add(ship);
        while (!todo.isEmpty()) {
            final SubLevel on = todo.poll();
            final int d = depth.get(on.getUniqueId());
            if (d >= MAX_DEPTH) {
                continue;
            }
            final List<BlockEntity> joints = new ArrayList<>();
            for (final PlotChunkHolder holder : on.getPlot().getLoadedChunks()) {
                final LevelChunk chunk = holder.getChunk();
                if (chunk == null) {
                    continue;
                }
                for (final BlockEntity be : chunk.getBlockEntities().values()) {
                    if (be instanceof BlockEntitySubLevelActor && be.getBlockState().is(ShipBridge.JOINTS)) {
                        joints.add(be);
                    }
                }
            }
            joints.sort((a, b) -> Long.compare(a.getBlockPos().asLong(), b.getBlockPos().asLong()));
            for (final BlockEntity joint : joints) {
                final Iterable<SubLevel> deps;
                try {
                    deps = ((BlockEntitySubLevelActor) joint).sable$getConnectionDependencies();
                } catch (final RuntimeException e) {
                    continue;
                }
                if (deps == null) {
                    continue;
                }
                for (final SubLevel carried : deps) {
                    if (carried == null || carried.isRemoved() || !seen.add(carried.getUniqueId())
                            || !ShipControllers.on(carried.getUniqueId()).isEmpty()) {
                        continue;
                    }
                    final String word = BuiltInRegistries.BLOCK.getKey(joint.getBlockState().getBlock()).getPath();
                    out.add(new Link(on, joint.getBlockPos().immutable(), word, carried));
                    depth.put(carried.getUniqueId(), d + 1);
                    todo.add(carried);
                }
            }
        }
        return out;
    }

    /** Every peripheral on the ship, in a stable order (by position). */
    public static List<Found> scan(final Level level, final SubLevel ship) {
        final List<Found> found = new ArrayList<>();
        for (final PlotChunkHolder holder : ship.getPlot().getLoadedChunks()) {
            final LevelChunk chunk = holder.getChunk();
            if (chunk == null) {
                continue;
            }
            for (final BlockEntity be : chunk.getBlockEntities().values()) {
                final IPeripheral peripheral = lookup.apply(level, be.getBlockPos());
                if (peripheral != null) {
                    found.add(new Found(be.getBlockPos().immutable(), be, peripheral, ship.getUniqueId()));
                }
            }
        }
        found.sort((a, b) -> Long.compare(a.pos().asLong(), b.pos().asLong()));
        return found;
    }
}
