package ink.astrius.create_avionics.content.controller;

import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;

/**
 * Which way the parts that push a ship push, read from their block state: Create Propulsion's
 * and Gadgets & Gizmos' thrusters and RCS thrusters and Aeronautics' propellers. Each part has one
 * entry per nozzle, in the order its own peripheral numbers them, keyed the way that peripheral
 * takes them (a number, or for a Gadgets & Gizmos RCS a name); a part with one line of thrust has
 * one entry with nozzle 0. Directions are in the world frame of the ship's plot; {@link ShipFrame}
 * turns them into ship terms.
 * <p>
 * Read from block ids and vanilla properties only, so no thruster mod is needed at compile time.
 */
final class Thrust {

    /**
     * One line of thrust: the nozzle as the part's peripheral names it, an {@link Integer} or a
     * {@link String} (0 if it has none), the way it pushes the ship, whether it can push the other way too (a propeller spun
     * backwards), and whether it can tilt away from that line in flight (a vector thruster).
     */
    record Nozzle(Object nozzle, Direction push, boolean reversible, boolean vectored) {
        Nozzle(final Object nozzle, final Direction push) {
            this(nozzle, push, false, false);
        }
    }

    /** Where a part is mounted and how it pushes. {@code faces} is the side it points out of. */
    record Geometry(Direction faces, List<Nozzle> nozzles) {
    }

    @FunctionalInterface
    private interface Adapter {
        @Nullable Geometry of(BlockState state);
    }

    private static final Map<String, Adapter> ADAPTERS = Map.ofEntries(
            // Create Propulsion: RCS
            Map.entry("createpropulsion:rcs_thruster", Thrust::rcs),
            Map.entry("createpropulsion:single_rcs_thruster", Thrust::singleRcs),
            // Create Propulsion: thrusters push the ship towards their facing (ThrusterForceProvider)
            Map.entry("createpropulsion:thruster", s -> along(s, false, false)),
            Map.entry("createpropulsion:ion_thruster", s -> along(s, false, false)),
            Map.entry("createpropulsion:solid_fuel_thruster", s -> along(s, false, false)),
            Map.entry("createpropulsion:creative_thruster", s -> along(s, false, false)),
            // ...and vector thrusters around it, tilted within a cone
            Map.entry("createpropulsion:vector_thruster", s -> along(s, false, true)),
            Map.entry("createpropulsion:liquid_vector_thruster", s -> along(s, false, true)),
            Map.entry("createpropulsion:creative_vector_thruster", s -> along(s, false, true)),
            // Aeronautics: propellers push along their facing, either way with the spin
            Map.entry("aeronautics:propeller_bearing", s -> along(s, true, false)),
            Map.entry("aeronautics:gyroscopic_propeller_bearing", s -> along(s, true, true)),
            Map.entry("aeronautics:andesite_propeller", s -> along(s, true, false)),
            Map.entry("aeronautics:wooden_propeller", s -> along(s, true, false)),
            Map.entry("aeronautics:smart_propeller", s -> along(s, true, false)),
            // Gadgets & Gizmos: every block of a thruster cluster pushes towards its facing
            // (ThrusterBlockEntity#sable$physicsTick)
            Map.entry("createthrusters:thruster", s -> along(s, false, false)),
            Map.entry("createthrusters:celebration_thruster", s -> along(s, false, false)),
            // ...and its RCS thrusters along the face they stand on, one way per named nozzle
            Map.entry("createthrusters:rcs_thruster", Thrust::gngRcs),
            Map.entry("createthrusters:creative_rcs_thruster", Thrust::gngRcs));

    /** The name of the field Create Propulsion sets on every block of a multi-block thruster but its controller. */
    private static final String PROPULSION_CONTROLLER_FIELD = "controllerPos";

    private Thrust() {
    }

    /** The part's thrust geometry, or null if it doesn't push or isn't known. */
    static @Nullable Geometry of(final BlockState state, final BlockEntity blockEntity) {
        final String id = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
        final Adapter adapter = ADAPTERS.get(id);
        if (adapter == null || id.startsWith("createpropulsion:") && isMultiblockMember(blockEntity)) {
            return null;
        }
        return adapter.of(state);
    }

    /**
     * A part that pushes along its own facing, the way Create Propulsion's thrusters and
     * Aeronautics' propellers do; null if the block has no facing.
     */
    private static @Nullable Geometry along(final BlockState state, final boolean reversible, final boolean vectored) {
        if (!state.hasProperty(BlockStateProperties.FACING)) {
            return null;
        }
        final Direction facing = state.getValue(BlockStateProperties.FACING);
        return new Geometry(facing, List.of(new Nozzle(0, facing, reversible, vectored)));
    }

    /**
     * Whether a Create Propulsion thruster is one of the outer blocks of a bigger thruster: only
     * the controller of a multi-block thruster pushes. Read reflectively, so Propulsion isn't a
     * build dependency; a block without the field counts as pushing on its own.
     */
    private static boolean isMultiblockMember(final BlockEntity blockEntity) {
        for (Class<?> c = blockEntity.getClass(); c != null && c != BlockEntity.class; c = c.getSuperclass()) {
            try {
                final Field field = c.getDeclaredField(PROPULSION_CONTROLLER_FIELD);
                field.setAccessible(true);
                return field.get(blockEntity) != null;
            } catch (final NoSuchFieldException e) {
                // look in the superclass
            } catch (final ReflectiveOperationException | RuntimeException e) {
                return false;
            }
        }
        return false;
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

    /** The names Gadgets & Gizmos' RCS peripheral takes for its nozzles, in the order it lists them. */
    private static final List<String> GNG_NOZZLES = List.of("north", "east", "south", "west");

    /**
     * Gadgets & Gizmos' four-nozzle RCS thruster. Its {@code facing} points back at the block it
     * stands on. Its nozzles exhaust along that face: {@code north} towards a reference direction
     * (down for a thruster on a wall, north on a floor or ceiling), {@code east} towards the cross
     * product of that with the outward normal, {@code south} and {@code west} the other ways; each
     * pushes the ship opposite to its exhaust. On a floor the names are the world's compass. Matches
     * {@code RcsThrusterBlockEntity#nozzleDirection} and {@code #getLocalForceDirection}.
     */
    private static @Nullable Geometry gngRcs(final BlockState state) {
        if (!state.hasProperty(BlockStateProperties.FACING)) {
            return null;
        }
        return gngRcs(state.getValue(BlockStateProperties.FACING));
    }

    /** A Gadgets & Gizmos RCS thruster whose {@code facing} property is {@code bottom}. */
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
