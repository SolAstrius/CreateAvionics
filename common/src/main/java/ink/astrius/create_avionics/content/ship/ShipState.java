package ink.astrius.create_avionics.content.ship;

import dev.ryanhcode.sable.companion.math.Pose3dc;
import net.minecraft.core.BlockPos;
import org.joml.Matrix3dc;
import org.joml.Vector3d;
import org.joml.Vector3dc;

import java.util.UUID;

/**
 * One ship's physical state at the end of one server tick. Built on the server thread by
 * {@link ShipStates#refresh} and never changed afterwards, so CC's thread can read it while the
 * next tick runs without seeing half of one tick and half of the next.
 *
 * <p>"Plot" positions are in the frame the ship's blocks live in (the sub-level's plot, the same
 * frame as a block entity's {@code getBlockPos()} on the ship). A difference of two plot positions
 * is a vector in ship axes, in blocks. "Body" vectors are in ship axes; "world" vectors in the
 * dimension's axes.</p>
 *
 * @param id                  the sub-level's UUID
 * @param gameTime            the tick this was taken at
 * @param pose                the ship's pose (a private copy)
 * @param linearVelocity      the centre of mass's velocity, world frame [m/s]
 * @param angularVelocity     world frame [rad/s]
 * @param linearAcceleration  the centre of mass's acceleration, world frame [m/s²]; zero on the
 *                            first snapshot of a ship
 * @param angularAcceleration world frame [rad/s²]; zero on the first snapshot of a ship
 * @param mass                [kg]
 * @param centerOfMass        plot position, or null if Sable has no mass data for the ship
 * @param inertiaTensor       about the centre of mass, ship axes [kg·m²], or null with no mass data
 */
public record ShipState(UUID id, long gameTime, Pose3dc pose,
                        Vector3dc linearVelocity, Vector3dc angularVelocity,
                        Vector3dc linearAcceleration, Vector3dc angularAcceleration,
                        double mass, Vector3dc centerOfMass, Matrix3dc inertiaTensor) {

    /** A plot position in world coordinates. */
    public Vector3d toWorld(final Vector3dc plot) {
        return this.pose.transformPosition(plot, new Vector3d());
    }

    /** A world-frame vector in ship axes. */
    public Vector3d toBody(final Vector3dc world) {
        return this.pose.orientation().transformInverse(world, new Vector3d());
    }

    /** The centre of mass in world coordinates, or null with no mass data. */
    public Vector3d centerOfMassWorld() {
        return this.centerOfMass == null ? null : this.toWorld(this.centerOfMass);
    }

    /** From a block's centre to the centre of mass, in ship axes [blocks]; null with no mass data. */
    public Vector3d centerOfMassFrom(final BlockPos pos) {
        return this.centerOfMass == null ? null : new Vector3d(this.centerOfMass).sub(center(pos));
    }

    /**
     * The acceleration of a point fixed to the ship, in ship axes [m/s²]: the centre of mass's,
     * plus what the ship's rotation adds away from it, {@code α × r + ω × (ω × r)}. With no mass
     * data, the centre of mass's alone.
     */
    public Vector3d accelerationAtBody(final Vector3dc plot) {
        final Vector3d a = this.toBody(this.linearAcceleration);
        if (this.centerOfMass == null) {
            return a;
        }
        final Vector3d r = new Vector3d(plot).sub(this.centerOfMass).mul(this.pose.scale());
        final Vector3d w = this.toBody(this.angularVelocity);
        final Vector3d alpha = this.toBody(this.angularAcceleration);
        a.add(alpha.cross(r, new Vector3d()));
        a.add(w.cross(w.cross(r, new Vector3d()), new Vector3d()));
        return a;
    }

    /** A block's centre as a plot position. */
    public static Vector3d center(final BlockPos pos) {
        return new Vector3d(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
    }
}
