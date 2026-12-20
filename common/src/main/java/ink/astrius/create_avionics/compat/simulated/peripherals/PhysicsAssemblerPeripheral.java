package ink.astrius.create_avionics.compat.simulated.peripherals;

import dan200.computercraft.api.lua.LuaFunction;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.physics.mass.MassData;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.simulated_team.simulated.content.blocks.physics_assembler.PhysicsAssemblerBlockEntity;
import ink.astrius.create_avionics.content.ship.ShipState;
import ink.astrius.create_avionics.content.ship.ShipStates;
import org.joml.Matrix3dc;
import org.joml.Vector3dc;

import java.util.List;

/**
 * A physics assembler. Reports whether the host sub-level is assembled and
 * exposes its mass, center of mass, and inertia tensor.
 *
 * @cc.module physics_assembler
 */
public class PhysicsAssemblerPeripheral extends SimPeripheral<PhysicsAssemblerBlockEntity> {

    public PhysicsAssemblerPeripheral(final PhysicsAssemblerBlockEntity blockEntity) {
        super(blockEntity);
    }

    @Override
    public String getType() {
        return "physics_assembler";
    }

    /**
     * Check whether the host sub-level is currently assembled.
     *
     * @return True if assembled.
     */
    @LuaFunction(mainThread = true)
    public final boolean isAssembled() {
        return this.getMassData() != null;
    }

    /**
     * Get the assembled sub-level's total mass.
     *
     * @return The mass, or 0 if not assembled.
     */
    @LuaFunction(mainThread = true)
    public final double getMass() {
        final MassData data = this.getMassData();
        return data == null ? 0.0 : data.getMass();
    }

    /**
     * Get the assembled sub-level's center of mass in world coordinates.
     *
     * @return A three-element list {x, y, z}, or {0, 0, 0} if not assembled.
     */
    @LuaFunction(mainThread = true)
    public final List<Double> getCenterOfMass() {
        final ShipState s = this.getState();
        final Vector3dc com = s == null ? null : s.centerOfMassWorld();
        return com == null ? List.of(0.0, 0.0, 0.0) : List.of(com.x(), com.y(), com.z());
    }

    /**
     * Get the vector from this assembler to the sub-level's center of mass, in the sub-level's own
     * axes. Unlike {@link #getCenterOfMass} it doesn't change as the sub-level moves or turns; it
     * changes only when blocks are added or removed. The inertia tensor is taken about this point.
     *
     * @return A three-element list {x, y, z} in blocks, or {0, 0, 0} if not assembled.
     */
    @LuaFunction(mainThread = true)
    public final List<Double> getCenterOfMassOffset() {
        final ShipState s = this.getState();
        final Vector3dc r = s == null ? null : s.centerOfMassFrom(this.blockEntity.getBlockPos());
        return r == null ? List.of(0.0, 0.0, 0.0) : List.of(r.x(), r.y(), r.z());
    }

    /**
     * Get the assembled sub-level's inertia tensor.
     * Row-major 3x3: [Ixx, Ixy, Ixz, Iyx, Iyy, Iyz, Izx, Izy, Izz]. Symmetric, so
     * off-diagonal pairs (Ixy vs Iyx etc.) are equal; ordering between them doesn't matter.
     *
     * @return A nine-element list of tensor entries.
     */
    @LuaFunction(mainThread = true)
    public final List<Double> getInertiaTensor() {
        final MassData data = this.getMassData();
        if (data == null) return List.of(0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0);
        final Matrix3dc m = data.getInertiaTensor();
        return List.of(
                m.m00(), m.m10(), m.m20(),
                m.m01(), m.m11(), m.m21(),
                m.m02(), m.m12(), m.m22()
        );
    }

    /**
     * Get the UUID of the sub-level this assembler belongs to, or nil if the
     * assembler isn't currently sitting on a sub-level (e.g. placed on
     * stationary ground). Stable for the life of the contraption.
     *
     * @return The sub-level UUID string, or nil.
     */
    @LuaFunction(mainThread = true)
    public final String getSubLevelId() {
        final SubLevel subLevel = Sable.HELPER.getContaining(this.blockEntity);
        return subLevel == null ? null : subLevel.getUniqueId().toString();
    }

    /**
     * Get the display name of the sub-level this assembler belongs to, or
     * nil if there's no sub-level or the sub-level has no name set.
     *
     * @return The sub-level name, or nil.
     */
    @LuaFunction(mainThread = true)
    public final String getSubLevelName() {
        final SubLevel subLevel = Sable.HELPER.getContaining(this.blockEntity);
        return subLevel == null ? null : subLevel.getName();
    }

    private ShipState getState() {
        final SubLevel subLevel = Sable.HELPER.getContaining(this.blockEntity);
        if (!(subLevel instanceof final ServerSubLevel serverSubLevel) || this.blockEntity.getLevel() == null) return null;
        return ShipStates.refresh(serverSubLevel, this.blockEntity.getLevel().getGameTime());
    }

    private MassData getMassData() {
        final SubLevel subLevel = Sable.HELPER.getContaining(this.blockEntity);
        if (!(subLevel instanceof final ServerSubLevel serverSubLevel)) return null;
        return serverSubLevel.getMassTracker();
    }
}
