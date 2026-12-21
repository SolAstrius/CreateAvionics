package ink.astrius.create_avionics.content.controller;

import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/**
 * The RCS geometry against what Create Propulsion's own {@code RcsOrientationTest} checks of its
 * physics: on every face, the four nozzles push along the face in four different directions that
 * cancel in pairs, and a single thruster pushes towards its facing. Gadgets &amp; Gizmos' RCS against
 * its {@code RcsThrusterBlockEntity#nozzleDirection}: the same on every face, its nozzles named.
 */
class ThrustTest {

    @Test
    void upIsTheFaceItStandsOn() {
        for (final Direction normal : Direction.values()) {
            assertEquals(normal, Thrust.onFace(Direction.UP, normal));
        }
    }

    @Test
    void fourNozzlesPushAlongTheFaceInFourDirections() {
        for (final Direction normal : Direction.values()) {
            final List<Thrust.Nozzle> nozzles = Thrust.rcs(normal).nozzles();
            final Set<Direction> pushes = new HashSet<>();
            for (final Thrust.Nozzle n : nozzles) {
                assertNotEquals(normal.getAxis(), n.push().getAxis(), "nozzle " + n.nozzle() + " on " + normal);
                pushes.add(n.push());
            }
            assertEquals(4, pushes.size(), "on " + normal);
            assertEquals(nozzles.get(0).push().getOpposite(), nozzles.get(1).push());
            assertEquals(nozzles.get(2).push().getOpposite(), nozzles.get(3).push());
        }
    }

    @Test
    void onTheDeckNozzleOneExhaustsSouthAndPushesNorth() {
        assertEquals(Direction.NORTH, Thrust.rcs(Direction.UP).nozzles().get(0).push());
        assertEquals(Direction.EAST, Thrust.rcs(Direction.UP).nozzles().get(2).push());
    }

    @Test
    void propellerPushesAwayFromWhereItBlows() {
        for (final Direction direction : Direction.values()) {
            final Thrust.Geometry g = Thrust.propeller(direction, true, false);
            assertEquals(direction, g.faces());
            assertEquals(1, g.nozzles().size());
            assertEquals(direction.getOpposite(), g.nozzles().get(0).push());
        }
    }

    @Test
    void singlePushesTowardsItsFacing() {
        for (final Direction facing : Direction.values()) {
            final Thrust.Geometry g = Thrust.singleRcs(facing);
            assertEquals(facing, g.nozzles().get(0).push());
            assertEquals(facing.getOpposite(), g.faces());
        }
    }

    @Test
    void gngNozzlesPushAlongTheFaceInFourDirections() {
        for (final Direction bottom : Direction.values()) {
            final Thrust.Geometry g = Thrust.gngRcs(bottom);
            assertEquals(bottom.getOpposite(), g.faces());
            final List<Thrust.Nozzle> nozzles = g.nozzles();
            assertEquals(List.of("north", "east", "south", "west"), nozzles.stream().map(Thrust.Nozzle::nozzle).toList());
            final Set<Direction> pushes = new HashSet<>();
            for (final Thrust.Nozzle n : nozzles) {
                assertNotEquals(bottom.getAxis(), n.push().getAxis(), "nozzle " + n.nozzle() + " on " + bottom);
                pushes.add(n.push());
            }
            assertEquals(4, pushes.size(), "on " + bottom);
            assertEquals(nozzles.get(0).push().getOpposite(), nozzles.get(2).push());
            assertEquals(nozzles.get(1).push().getOpposite(), nozzles.get(3).push());
        }
    }

    @Test
    void gngOnTheFloorNozzlesAreTheCompass() {
        // standing on the floor its facing points down; the north nozzle exhausts north, pushing south
        final List<Thrust.Nozzle> nozzles = Thrust.gngRcs(Direction.DOWN).nozzles();
        assertEquals(Direction.SOUTH, nozzles.get(0).push());
        assertEquals(Direction.WEST, nozzles.get(1).push());
        assertEquals(Direction.NORTH, nozzles.get(2).push());
        assertEquals(Direction.EAST, nozzles.get(3).push());
    }

    @Test
    void gngOnAWallNorthIsDown() {
        // on a wall to the north its facing points north; north exhausts down, east along down x south = west
        final List<Thrust.Nozzle> nozzles = Thrust.gngRcs(Direction.NORTH).nozzles();
        assertEquals(Direction.UP, nozzles.get(0).push());
        assertEquals(Direction.EAST, nozzles.get(1).push());
    }
}
