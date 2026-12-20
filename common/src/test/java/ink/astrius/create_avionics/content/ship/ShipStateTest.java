package ink.astrius.create_avionics.content.ship;

import dev.ryanhcode.sable.companion.math.Pose3d;
import net.minecraft.core.BlockPos;
import org.joml.Matrix3d;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ShipStateTest {

    private static final double EPS = 1e-9;

    /** Centre of mass at plot (0.5, 0.5, 0.5): the centre of block (0, 0, 0). */
    private static ShipState state(final Quaterniond orientation, final Vector3dc linearAcceleration,
                                   final Vector3dc angularVelocity, final Vector3dc angularAcceleration) {
        final Vector3d com = new Vector3d(0.5, 0.5, 0.5);
        final Pose3d pose = new Pose3d(new Vector3d(100, 64, -20), orientation, new Vector3d(com), new Vector3d(1, 1, 1));
        return new ShipState(UUID.randomUUID(), 0, pose, new Vector3d(), angularVelocity,
                linearAcceleration, angularAcceleration, 1000, com, new Matrix3d());
    }

    private static void assertVec(final double x, final double y, final double z, final Vector3dc v) {
        assertEquals(x, v.x(), EPS, "x");
        assertEquals(y, v.y(), EPS, "y");
        assertEquals(z, v.z(), EPS, "z");
    }

    @Test
    void spinningShipPullsAnOffCentreSensorTowardsTheAxis() {
        // Spinning at 2 rad/s about Y; a sensor 3 blocks out along X feels ω²r = 12 m/s² inwards
        final ShipState s = state(new Quaterniond(), new Vector3d(), new Vector3d(0, 2, 0), new Vector3d());
        assertVec(-12, 0, 0, s.accelerationAtBody(ShipState.center(new BlockPos(3, 0, 0))));
    }

    @Test
    void angularAccelerationPushesAnOffCentreSensorSideways() {
        // α = 1 rad/s² about Y, r = 2 along X: α × r = (0, 0, -2)
        final ShipState s = state(new Quaterniond(), new Vector3d(), new Vector3d(), new Vector3d(0, 1, 0));
        assertVec(0, 0, -2, s.accelerationAtBody(ShipState.center(new BlockPos(2, 0, 0))));
    }

    @Test
    void sensorAtTheCentreOfMassReadsTheShipsAccelerationInShipAxes() {
        // Ship yawed 90° left (+90° about Y): world +X is the ship's +Z
        final Quaterniond yaw = new Quaterniond().rotateY(Math.PI / 2);
        final ShipState s = state(yaw, new Vector3d(5, 0, 0), new Vector3d(0, 3, 0), new Vector3d());
        assertVec(0, 0, 5, s.accelerationAtBody(ShipState.center(BlockPos.ZERO)));
        assertVec(0, 3, 0, s.toBody(s.angularVelocity()));
    }

    @Test
    void centreOfMassComesOutInTheWorldAndRelativeToABlock() {
        final ShipState s = state(new Quaterniond(), new Vector3d(), new Vector3d(), new Vector3d());
        // The pose's rotation point is the centre of mass, so it lands on the pose's position
        assertVec(100, 64, -20, s.centerOfMassWorld());
        assertVec(-4, 0.0, 2, s.centerOfMassFrom(new BlockPos(4, 0, -2)));
    }
}
