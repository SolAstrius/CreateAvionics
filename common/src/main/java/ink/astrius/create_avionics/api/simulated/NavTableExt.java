package ink.astrius.create_avionics.api.simulated;

import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public interface NavTableExt {

    /**
     * The ship the table is on, as of its last server tick; null on the ground. Its pose is
     * {@code ShipStates.get(getShip())}.
     */
    @Nullable UUID getShip();

    /**
     * The resolved target's world position, as of the table's last server tick; null with no
     * target.
     */
    @Nullable Vec3 getTargetWorld();

    /**
     * The rate of change of the bearing to the resolved target, in degrees per
     * second, sampled once per server tick. Zero while no target is resolved,
     * and for the first tick after the target changes.
     */
    double getBearingRate();

    /** The distance to the target in blocks, as of the table's last server tick; -1 with no target. */
    double getDistance();

    /**
     * How fast the table closes on the target, in blocks per second, over the last eleven ticks or as
     * many as it has had this target for; 0 with none.
     */
    double getClosureRate();
}
