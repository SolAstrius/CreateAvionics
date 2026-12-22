package ink.astrius.create_avionics.content.ship;

import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.physics.mass.MassData;
import dev.ryanhcode.sable.companion.math.Pose3d;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3d;
import org.joml.Vector3d;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The latest {@link ShipState} of every ship something of ours is on. Blocks that read a ship's
 * state call {@link #refresh} from their server tick; the first one each tick takes the snapshot
 * and the rest of that tick's callers get it for free. Readers on CC's thread call {@link #get}.
 *
 * <p>Block entities tick before Sable's physics step, so a snapshot shows the ship as the previous
 * tick left it: at most one tick old, and the same age for every reader on the ship.</p>
 */
public final class ShipStates {

    /** Ticks a ship's snapshot is kept after the last refresh, so a briefly unloaded reader finds it. */
    private static final long KEEP = 200;

    /** The longest gap between snapshots that velocities are differenced across for accelerations. */
    private static final long MAX_GAP = 5;

    private static final Map<UUID, ShipState> STATES = new ConcurrentHashMap<>();
    private static volatile long lastSweep;

    private ShipStates() {}

    /** The latest snapshot of a ship, or null if none was taken. Any thread. */
    public static @Nullable ShipState get(final @Nullable UUID ship) {
        return ship == null ? null : STATES.get(ship);
    }

    /**
     * This tick's snapshot of a ship, taking it if no one has this tick. Server thread only.
     *
     * @return The snapshot, or null if the ship is gone.
     */
    public static @Nullable ShipState refresh(final ServerSubLevel ship, final long gameTime) {
        final UUID id = ship.getUniqueId();
        if (ship.isRemoved()) {
            STATES.remove(id);
            return null;
        }
        final ShipState previous = STATES.get(id);
        if (previous != null && previous.gameTime() == gameTime) {
            return previous;
        }

        final RigidBodyHandle body = RigidBodyHandle.of(ship);
        final Vector3d linear = body.getLinearVelocity(new Vector3d());
        final Vector3d angular = body.getAngularVelocity(new Vector3d());
        final Vector3d linearAcceleration = new Vector3d();
        final Vector3d angularAcceleration = new Vector3d();
        // Across a longer gap (a reader unloaded and came back) the difference isn't an acceleration.
        if (previous != null && gameTime > previous.gameTime() && gameTime - previous.gameTime() <= MAX_GAP) {
            final double seconds = (gameTime - previous.gameTime()) / 20.0;
            linear.sub(previous.linearVelocity(), linearAcceleration).div(seconds);
            angular.sub(previous.angularVelocity(), angularAcceleration).div(seconds);
        }

        final MassData mass = ship.getMassTracker();
        final ShipState state = new ShipState(id, gameTime, new Pose3d(ship.logicalPose()),
                linear, angular, linearAcceleration, angularAcceleration,
                mass == null ? 0.0 : mass.getMass(),
                mass == null || mass.getCenterOfMass() == null ? null : new Vector3d(mass.getCenterOfMass()),
                mass == null ? null : new Matrix3d(mass.getInertiaTensor()));
        STATES.put(id, state);
        sweep(gameTime);
        return state;
    }

    /** Forget every ship, as the server stops: in singleplayer the next world is another one. */
    public static void clear() {
        STATES.clear();
        lastSweep = 0;
    }

    private static void sweep(final long gameTime) {
        if (gameTime - lastSweep < KEEP) {
            return;
        }
        lastSweep = gameTime;
        STATES.values().removeIf(s -> gameTime - s.gameTime() > KEEP);
    }
}
