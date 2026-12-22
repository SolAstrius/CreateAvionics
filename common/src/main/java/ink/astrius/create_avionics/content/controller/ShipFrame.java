package ink.astrius.create_avionics.content.controller;

import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import dev.ryanhcode.sable.api.physics.mass.MassData;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3dc;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A ship in ship terms: its bow, its hull's extent and its centre of mass, all in the frame its
 * blocks live in (the sub-level's plot). Turns block positions and directions into the words the
 * bridge names things with: fore, aft, port, starboard, up, down.
 */
record ShipFrame(Direction forward, BoundingBox3ic bounds, @Nullable Vector3dc centreOfMass) {

    /** The frame of the controller's ship, or null on the ground. */
    static @Nullable ShipFrame of(final AvionicsControllerBlockEntity controller) {
        final SubLevel ship = ShipScan.shipOf(controller);
        if (ship == null || ship.isRemoved()) {
            return null;
        }
        Vector3dc com = null;
        if (ship instanceof final ServerSubLevel server) {
            final MassData mass = server.getMassTracker();
            com = mass == null ? null : mass.getCenterOfMass();
        }
        return new ShipFrame(controller.forward(), ship.getPlot().getBoundingBox(), com);
    }

    /**
     * The frame of a sub-level a joint carries: the car's bow (the joint at rest keeps the car's
     * orientation), that sub-level's own extent and centre of mass.
     */
    static ShipFrame of(final Direction forward, final @Nullable SubLevel ship, final BoundingBox3ic bounds) {
        Vector3dc com = null;
        if (ship instanceof final ServerSubLevel server && !server.isRemoved()) {
            final MassData mass = server.getMassTracker();
            com = mass == null ? null : mass.getCenterOfMass();
        }
        return new ShipFrame(forward, bounds, com);
    }

    /** A direction as the side of the ship it points to. */
    String side(final Direction direction) {
        return ShipBridge.side(direction, this.forward);
    }

    /** The zone a block sits in, as names use it without the underscore; {@code "centre"} for none. */
    String zone(final BlockPos pos) {
        final String zone = ShipBridge.zone(pos, this.bounds, this.forward);
        return zone.isEmpty() ? "centre" : zone.substring(1);
    }

    /**
     * Where a block's centre sits relative to the centre of mass, in blocks along the ship's axes:
     * {@code fore} (negative aft), {@code starboard} (negative port) and {@code up}. Relative to the
     * hull's centre if the ship has no mass data yet.
     */
    Map<String, Object> offset(final BlockPos pos) {
        return this.offset(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
    }

    /** {@link #offset(BlockPos)} for any point in the ship's block grid. */
    Map<String, Object> offset(final double x, final double y, final double z) {
        final double cx;
        final double cy;
        final double cz;
        if (this.centreOfMass != null) {
            cx = this.centreOfMass.x();
            cy = this.centreOfMass.y();
            cz = this.centreOfMass.z();
        } else {
            cx = (this.bounds.minX() + this.bounds.maxX() + 1) / 2.0;
            cy = (this.bounds.minY() + this.bounds.maxY() + 1) / 2.0;
            cz = (this.bounds.minZ() + this.bounds.maxZ() + 1) / 2.0;
        }
        final double dx = x - cx;
        final double dy = y - cy;
        final double dz = z - cz;
        final Direction starboard = this.forward.getClockWise();
        final Map<String, Object> out = new LinkedHashMap<>();
        out.put("fore", dx * this.forward.getStepX() + dz * this.forward.getStepZ());
        out.put("starboard", dx * starboard.getStepX() + dz * starboard.getStepZ());
        out.put("up", dy);
        return out;
    }
}
