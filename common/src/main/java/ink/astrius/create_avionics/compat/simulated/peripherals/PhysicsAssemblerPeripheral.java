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
 * A physics assembler. Reads the ship's mass, center of mass, and inertia tensor.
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
     * True if the ship is assembled.
     */
    @LuaFunction(mainThread = true)
    public final boolean isAssembled() {
        return this.getMassData() != null;
    }

    /**
     * The ship's total mass, or {@code 0} if not assembled.
     */
    @LuaFunction(mainThread = true)
    public final double getMass() {
        final MassData data = this.getMassData();
        return data == null ? 0.0 : data.getMass();
    }

    /**
     * The ship's center of mass in world coordinates as {@code {x, y, z}}, or {@code {0, 0, 0}} if
     * not assembled.
     */
    @LuaFunction(mainThread = true)
    public final List<Double> getCenterOfMass() {
        final ShipState s = this.getState();
        final Vector3dc com = s == null ? null : s.centerOfMassWorld();
        return com == null ? List.of(0.0, 0.0, 0.0) : List.of(com.x(), com.y(), com.z());
    }

    /**
     * The offset from this assembler to the ship's center of mass in the ship's own axes, as
     * {@code {x, y, z}} in blocks, or {@code {0, 0, 0}} if not assembled. Unlike
     * {@link #getCenterOfMass}, this only changes when blocks are added or removed.
     */
    @LuaFunction(mainThread = true)
    public final List<Double> getCenterOfMassOffset() {
        final ShipState s = this.getState();
        final Vector3dc r = s == null ? null : s.centerOfMassFrom(this.blockEntity.getBlockPos());
        return r == null ? List.of(0.0, 0.0, 0.0) : List.of(r.x(), r.y(), r.z());
    }

    /**
     * The ship's symmetric 3x3 inertia tensor about its center of mass, in row-major order:
     * {@code {Ixx, Ixy, Ixz, Iyx, Iyy, Iyz, Izx, Izy, Izz}}.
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
     * The ship's UUID, or {@code nil} on the ground. Stays the same for the life of the ship.
     */
    @LuaFunction(mainThread = true)
    public final String getSubLevelId() {
        final SubLevel subLevel = Sable.HELPER.getContaining(this.blockEntity);
        return subLevel == null ? null : subLevel.getUniqueId().toString();
    }

    /**
     * The ship's display name, or {@code nil} if there's no ship or it has no name.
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
