package ink.astrius.create_avionics.content.controller;

import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;

/**
 * Which way the parts that push a ship push, read from their block state. Each part has one entry
 * per nozzle, in the order its own peripheral numbers them; a part with one line of thrust has one
 * entry with nozzle 0. Directions are in the world frame of the ship's plot; {@link ShipFrame}
 * turns them into ship terms.
 * <p>
 * Read from block ids and vanilla properties only, so no thruster mod is needed at compile time.
 */
final class Thrust {

    /** One line of thrust: the nozzle's number as the part's peripheral counts it (0 if it has none), and the way it pushes the ship. */
    record Nozzle(int nozzle, Direction push) {
    }

    /** Where a part is mounted and how it pushes. {@code faces} is the side it points out of. */
    record Geometry(Direction faces, List<Nozzle> nozzles) {
    }

    @FunctionalInterface
    private interface Adapter {
        @Nullable Geometry of(BlockState state);
    }

    private static final Map<String, Adapter> ADAPTERS = Map.of(
            "createpropulsion:rcs_thruster", Thrust::rcs,
            "createpropulsion:single_rcs_thruster", Thrust::singleRcs);

    private Thrust() {
    }

    /** The part's thrust geometry, or null if it doesn't push or isn't known. */
    static @Nullable Geometry of(final BlockState state) {
        final Adapter adapter = ADAPTERS.get(BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString());
        return adapter == null ? null : adapter.of(state);
    }

    /**
     * Create Propulsion's four-nozzle RCS thruster. It stands on the face its {@code facing} points
     * out of; in its own frame (that face up) nozzles 1 to 4 exhaust south, north, west and east,
     * all along the face, and each pushes the ship the opposite way. Matches Propulsion's
     * {@code RcsOrientation} and {@code RcsThrusterBlockEntity#sable$physicsTick}.
     */
    private static @Nullable Geometry rcs(final BlockState state) {
        if (!state.hasProperty(BlockStateProperties.FACING)) {
            return null;
        }
        return rcs(state.getValue(BlockStateProperties.FACING));
    }

    /** A four-nozzle RCS thruster standing on the face that points {@code normal}. */
    static Geometry rcs(final Direction normal) {
        final Direction[] exhausts = {Direction.SOUTH, Direction.NORTH, Direction.WEST, Direction.EAST};
        final Nozzle[] nozzles = new Nozzle[exhausts.length];
        for (int i = 0; i < exhausts.length; i++) {
            nozzles[i] = new Nozzle(i + 1, onFace(exhausts[i], normal).getOpposite());
        }
        return new Geometry(normal, List.of(nozzles));
    }

    /**
     * The single RCS thruster: its {@code facing} points back at the block it stands on, and its
     * one nozzle exhausts out along the other way, so it pushes the ship towards its facing.
     */
    private static @Nullable Geometry singleRcs(final BlockState state) {
        if (!state.hasProperty(BlockStateProperties.FACING)) {
            return null;
        }
        return singleRcs(state.getValue(BlockStateProperties.FACING));
    }

    /** A single RCS thruster whose {@code facing} property is {@code facing}. */
    static Geometry singleRcs(final Direction facing) {
        return new Geometry(facing.getOpposite(), List.of(new Nozzle(1, facing)));
    }

    /**
     * A direction in a block's own frame, where up is the face it stands on, turned to the world
     * for a block whose face points {@code normal}. The same table as Propulsion's
     * {@code RcsOrientation#direction}.
     */
    static Direction onFace(final Direction local, final Direction normal) {
        final int x = local.getStepX();
        final int y = local.getStepY();
        final int z = local.getStepZ();
        return switch (normal) {
            case UP -> Direction.getNearest(x, y, z);
            case DOWN -> Direction.getNearest(x, -y, -z);
            case NORTH -> Direction.getNearest(x, z, -y);
            case EAST -> Direction.getNearest(y, z, x);
            case SOUTH -> Direction.getNearest(-x, z, y);
            case WEST -> Direction.getNearest(-y, z, -x);
        };
    }
}
