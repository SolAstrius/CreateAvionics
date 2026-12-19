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
 * cancel in pairs, and a single thruster pushes towards its facing.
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
    void singlePushesTowardsItsFacing() {
        for (final Direction facing : Direction.values()) {
            final Thrust.Geometry g = Thrust.singleRcs(facing);
            assertEquals(facing, g.nozzles().get(0).push());
            assertEquals(facing.getOpposite(), g.faces());
        }
    }
}
