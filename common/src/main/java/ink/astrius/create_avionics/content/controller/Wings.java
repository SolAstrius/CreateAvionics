package ink.astrius.create_avionics.content.controller;

import com.simibubi.create.content.contraptions.bearing.MechanicalBearingBlockEntity;
import dev.ryanhcode.sable.api.block.BlockSubLevelLiftProvider;
import dev.ryanhcode.sable.api.sublevel.KinematicContraption;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.plot.ServerLevelPlot;
import ink.astrius.create_avionics.api.create.MechanicalBearingExt;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.List;
import java.util.SortedMap;
import java.util.TreeMap;

/**
 * The surfaces air acts on, as Sable has them: Create's sails, which lift, and Simulated's symmetric
 * sails, which only resist. Sails next to each other that face the same way are one wing.
 */
final class Wings {

    /**
     * One sail. Sable pushes it towards {@code faces}, by {@code lift} per m/s of air along it, and
     * against its motion through its own face by {@code drag} per m/s.
     */
    record Sail(BlockPos pos, Direction faces, double lift, double drag, String block) {
        boolean joins(final Sail other) {
            return this.faces == other.faces && this.lift == other.lift && this.drag == other.drag;
        }
    }

    /** A wing: its lowest block position, its middle in the ship's grid, and its sails' figures added up. */
    record Wing(BlockPos pos, double x, double y, double z, Direction faces, int area, double lift, double drag, String block) {
    }

    private Wings() {
    }

    /** The wings fixed to a sub-level. */
    static List<Wing> on(final SubLevel subLevel) {
        return subLevel.getPlot() instanceof final ServerLevelPlot plot
                ? group(sails(plot.getLiftProviders(), BlockPos.ZERO)) : List.of();
    }

    /** The wings a Create bearing carries, where they are while it is at its starting angle. */
    static List<Wing> on(final MechanicalBearingBlockEntity bearing) {
        if (!(((MechanicalBearingExt) bearing).createAvionics$movedContraption() instanceof final KinematicContraption contraption)) {
            return List.of();
        }
        final BlockPos anchor = bearing.getBlockPos().relative(bearing.getBlockState().getValue(BlockStateProperties.FACING));
        return group(sails(contraption.sable$liftProviders().values(), anchor));
    }

    private static List<Sail> sails(final Collection<BlockSubLevelLiftProvider.LiftProviderContext> providers, final BlockPos from) {
        final List<Sail> out = new ArrayList<>(providers.size());
        for (final BlockSubLevelLiftProvider.LiftProviderContext p : providers) {
            final BlockState state = p.state();
            if (state.getBlock() instanceof final BlockSubLevelLiftProvider sail) {
                // Sable's force comes out against the normal
                out.add(new Sail(p.pos().offset(from).immutable(), sail.sable$getNormal(state).getOpposite(), sail.sable$getLiftScalar(),
                        sail.sable$getParallelDragScalar(), BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString()));
            }
        }
        return out;
    }

    static List<Wing> group(final List<Sail> sails) {
        final SortedMap<BlockPos, Sail> left = new TreeMap<>();
        sails.forEach(s -> left.put(s.pos(), s));
        final List<Wing> out = new ArrayList<>();
        while (!left.isEmpty()) {
            final Sail first = left.remove(left.firstKey());
            final Deque<Sail> todo = new ArrayDeque<>(List.of(first));
            double x = 0;
            double y = 0;
            double z = 0;
            double lift = 0;
            double drag = 0;
            int area = 0;
            while (!todo.isEmpty()) {
                final Sail sail = todo.poll();
                area++;
                x += sail.pos().getX() + 0.5;
                y += sail.pos().getY() + 0.5;
                z += sail.pos().getZ() + 0.5;
                lift += sail.lift();
                drag += sail.drag();
                for (final Direction d : Direction.values()) {
                    final BlockPos next = sail.pos().relative(d);
                    final Sail neighbour = left.get(next);
                    if (neighbour != null && neighbour.joins(sail)) {
                        left.remove(next);
                        todo.add(neighbour);
                    }
                }
            }
            out.add(new Wing(first.pos(), x / area, y / area, z / area, first.faces(), area, lift, drag, first.block()));
        }
        return out;
    }
}
