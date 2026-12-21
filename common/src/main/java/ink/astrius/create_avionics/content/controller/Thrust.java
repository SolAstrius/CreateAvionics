package ink.astrius.create_avionics.content.controller;

import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Which way the parts that push a ship push, read from their block state by the {@link Rule}s the
 * compat modules register for their mods' blocks (Aeronautics' propellers, Create Propulsion's and
 * Gadgets &amp; Gizmos' thrusters and RCS thrusters), using the geometries here. Each part has one
 * entry per nozzle, in the order its own peripheral numbers them, keyed the way that peripheral
 * takes them (a number, or for a Gadgets &amp; Gizmos RCS a name); a part with one line of thrust has
 * one entry with nozzle 0. Directions are in the world frame of the ship's plot; {@link ShipFrame}
 * turns them into ship terms.
 * <p>
 * Read from block ids and vanilla properties only, so no thruster mod is needed at compile time.
 */
public final class Thrust {

    /**
     * One line of thrust: the nozzle as the part's peripheral names it, an {@link Integer} or a
     * {@link String} (0 if it has none), the way it pushes the ship, whether it can push the other way too (a propeller spun
     * backwards), and whether it can tilt away from that line in flight (a vector thruster).
     */
    public record Nozzle(Object nozzle, Direction push, boolean reversible, boolean vectored) {
        Nozzle(final Object nozzle, final Direction push) {
            this(nozzle, push, false, false);
        }
    }

    /** Where a part is mounted and how it pushes. {@code faces} is the side it points out of. */
    public record Geometry(Direction faces, List<Nozzle> nozzles) {
    }

    /** How one block pushes: its geometry from its state (and block entity, for multi-blocks), or null. */
    @FunctionalInterface
    public interface Rule {
        @Nullable Geometry of(BlockState state, BlockEntity blockEntity);
    }

    /** Rules by block id, registered by the compat modules of the mods whose blocks they are. */
    private static final Map<String, Rule> RULES = new ConcurrentHashMap<>();

    private Thrust() {
    }

    /** Say how a block pushes; a compat module calls this for its mod's blocks. */
    public static void register(final String blockId, final Rule rule) {
        RULES.put(blockId, rule);
    }

    /** The part's thrust geometry, or null if it doesn't push or isn't known. */
    static @Nullable Geometry of(final BlockState state, final BlockEntity blockEntity) {
        final Rule rule = RULES.get(BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString());
        return rule == null ? null : rule.of(state, blockEntity);
    }

    /**
     * A part that pushes the ship along its own facing, the way Create Propulsion's thrusters do;
     * null if the block has no facing.
     */
    public static @Nullable Geometry along(final BlockState state, final boolean reversible, final boolean vectored) {
        if (!state.hasProperty(BlockStateProperties.FACING)) {
            return null;
        }
        final Direction facing = state.getValue(BlockStateProperties.FACING);
        return new Geometry(facing, List.of(new Nozzle(0, facing, reversible, vectored)));
    }

    /**
     * A Sable propeller that points along its {@code facing}: Aeronautics' propellers and Gadgets
     * &amp; Gizmos' thruster; null if the block has no facing.
     */
    public static @Nullable Geometry propeller(final BlockState state, final boolean reversible, final boolean vectored) {
        return state.hasProperty(BlockStateProperties.FACING)
                ? propeller(state.getValue(BlockStateProperties.FACING), reversible, vectored)
                : null;
    }

    /**
     * A Sable propeller whose block direction is {@code direction}. While its thrust is positive it
     * blows air that way and pushes the ship the other way: Sable applies
     * {@code BlockEntityPropeller#getScaledThrust}, which is minus the thrust, along the direction.
     */
    public static Geometry propeller(final Direction direction, final boolean reversible, final boolean vectored) {
        return new Geometry(direction, List.of(new Nozzle(0, direction.getOpposite(), reversible, vectored)));
    }

    /**
     * Create Propulsion's four-nozzle RCS thruster. It stands on the face its {@code facing} points
     * out of; in its own frame (that face up) nozzles 1 to 4 exhaust south, north, west and east,
     * all along the face, and each pushes the ship the opposite way. Matches Propulsion's
     * {@code RcsOrientation} and {@code RcsThrusterBlockEntity#sable$physicsTick}.
     */
    public static @Nullable Geometry rcs(final BlockState state) {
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
    public static @Nullable Geometry singleRcs(final BlockState state) {
        if (!state.hasProperty(BlockStateProperties.FACING)) {
            return null;
        }
        return singleRcs(state.getValue(BlockStateProperties.FACING));
    }

    /** A single RCS thruster whose {@code facing} property is {@code facing}. */
    static Geometry singleRcs(final Direction facing) {
        return new Geometry(facing.getOpposite(), List.of(new Nozzle(1, facing)));
    }

    /** The names Gadgets &amp; Gizmos' RCS peripheral takes for its nozzles, in the order it lists them. */
    private static final List<String> GNG_NOZZLES = List.of("north", "east", "south", "west");

    /**
     * Gadgets &amp; Gizmos' four-nozzle RCS thruster. Its {@code facing} points back at the block it
     * stands on. Its nozzles exhaust along that face: {@code north} towards a reference direction
     * (down for a thruster on a wall, north on a floor or ceiling), {@code east} towards the cross
     * product of that with the outward normal, {@code south} and {@code west} the other ways; each
     * pushes the ship opposite to its exhaust. On a floor the names are the world's compass. Matches
     * {@code RcsThrusterBlockEntity#nozzleDirection} and {@code #getLocalForceDirection}.
     */
    public static @Nullable Geometry gngRcs(final BlockState state) {
        if (!state.hasProperty(BlockStateProperties.FACING)) {
            return null;
        }
        return gngRcs(state.getValue(BlockStateProperties.FACING));
    }

    /** A Gadgets &amp; Gizmos RCS thruster whose {@code facing} property is {@code bottom}. */
    static Geometry gngRcs(final Direction bottom) {
        final Direction outward = bottom.getOpposite();
        final Direction north = bottom.getAxis().isHorizontal() ? Direction.DOWN : Direction.NORTH;
        final Direction east = cross(north, outward);
        final Direction[] exhausts = {north, east, north.getOpposite(), east.getOpposite()};
        final Nozzle[] nozzles = new Nozzle[exhausts.length];
        for (int i = 0; i < exhausts.length; i++) {
            nozzles[i] = new Nozzle(GNG_NOZZLES.get(i), exhausts[i].getOpposite());
        }
        return new Geometry(outward, List.of(nozzles));
    }

    /** The cross product of two perpendicular directions. */
    private static Direction cross(final Direction a, final Direction b) {
        return Direction.getNearest(
                a.getStepY() * b.getStepZ() - a.getStepZ() * b.getStepY(),
                a.getStepZ() * b.getStepX() - a.getStepX() * b.getStepZ(),
                a.getStepX() * b.getStepY() - a.getStepY() * b.getStepX());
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
