package ink.astrius.create_avionics.compat.simulated.peripherals;

import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.IPeripheral;
import dev.simulated_team.simulated.content.blocks.nav_table.NavTableBlockEntity;
import dev.simulated_team.simulated.content.blocks.nav_table.navigation_target.NavigationTarget;
import dev.simulated_team.simulated.index.SimRegistries;
import ink.astrius.create_avionics.api.simulated.NavTableExt;
import ink.astrius.create_avionics.api.simulated.NavigationTargetExt;
import ink.astrius.create_avionics.compat.TickFrame;
import ink.astrius.create_avionics.content.ship.ShipState;
import ink.astrius.create_avionics.content.ship.ShipStates;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniond;
import org.joml.Quaterniondc;
import org.joml.Vector3d;

import java.util.List;
import java.util.Map;

/**
 * Tracks the waypoint on the compass or map placed on it, and gives the ship's orientation and
 * heading.
 *
 * @cc.module navigation_table
 */
public class NavTablePeripheral extends dev.simulated_team.simulated.compat.computercraft.peripherals.NavTablePeripheral {

    public NavTablePeripheral(final NavTableBlockEntity blockEntity) {
        super(blockEntity);
    }

    @Override
    public boolean equals(final @Nullable IPeripheral other) {
        return other instanceof final NavTablePeripheral o && o.blockEntity == this.blockEntity; // see SimPeripheral
    }

    /**
     * True if the table is locked onto a target. Even when {@code false}, {@link #getTargetType}
     * and the other item getters still read the held item.
     */
    @LuaFunction
    public final boolean hasTarget() {
        return this.blockEntity.currentTarget != null;
    }

    /**
     * The registry ID of the held target type (such as {@code "simulated:compass"}), or {@code nil}
     * if the table is empty.
     */
    @LuaFunction
    public final String getTargetType() {
        final NavigationTarget nti = this.blockEntity.getNavTableItem();
        if (nti == null) {
            return null;
        }
        final ResourceLocation key = SimRegistries.NAVIGATION_TARGET.getKey(nti);
        return key != null ? key.toString() : null;
    }

    /**
     * The name given to the held item on an anvil, or {@code nil} if it wasn't renamed or nothing
     * is held. For a fallback to the item's default name, use {@link #getTargetDisplayName}.
     */
    @LuaFunction
    public final String getTargetName() {
        final ItemStack held = this.blockEntity.getHeldItem();
        if (held.isEmpty()) {
            return null;
        }
        final Component custom = held.get(DataComponents.CUSTOM_NAME);
        return custom != null ? custom.getString() : null;
    }

    /**
     * The held item's anvil name, or its default name if it wasn't renamed ({@code nil} when
     * empty). On a dedicated server, an unnamed modded item can come back as its translation key
     * like {@code "item.simulated.magnet"}.
     */
    @LuaFunction
    public final String getTargetDisplayName() {
        final ItemStack held = this.blockEntity.getHeldItem();
        if (held.isEmpty()) {
            return null;
        }
        return held.getHoverName().getString();
    }

    /**
     * Extra details about the held item, keyed by {@link #getTargetType}, or {@code {}} if the
     * table is empty or the item has none.
     * <table>
     *   <caption>What each item gives</caption>
     *   <tr>
     * <th><code>getTargetType()</code></th>
     * <th>Fields</th>
     *   </tr>
     *   <tr>
     * <td><code>"simulated:compass"</code></td>
     * <td><code>kind</code> (<code>"lodestone"</code> or <code>"spawn"</code>), and
     *   <code>sublevel_id</code> (tracker UUID string) when bound</td>
     *   </tr>
     *   <tr>
     * <td><code>"simulated:recovery_compass"</code></td>
     * <td><code>placer_uuid</code> (string, the player whose death it tracks; absent until a
     *   player has put the compass in the table)</td>
     *   </tr>
     *   <tr>
     * <td><code>"simulated:map"</code></td>
     * <td><code>map_id</code> (number, absent on a blank map)</td>
     *   </tr>
     *   <tr>
     * <td><code>"simulated:magnet"</code></td>
     * <td><code>&#123;&#125;</code> (always points 10 blocks north of the table)</td>
     *   </tr>
     * </table>
     * <p>
     * {@code "simulated:explorers_compass"} and {@code "simulated:natures_compass"} also return
     * {@code {}}.
     */
    @LuaFunction
    public final Map<String, Object> getTargetMetadata() {
        final NavigationTarget nti = this.blockEntity.getNavTableItem();
        if (nti == null) {
            return Map.of();
        }
        return ((NavigationTargetExt) nti).getPeripheralMetadata(this.blockEntity, this.blockEntity.getHeldItem());
    }

    /**
     * Raw angle to the target in the table's plane, in degrees ({@code atan2(z, x)}, so 90 is
     * straight ahead of the arrow). Most scripts want {@link #getBearing}, which puts 0 straight
     * ahead.
     */
    @Override
    @LuaFunction
    public final Float getRelativeAngle() {
        return TickFrame.read(this.blockEntity, "getRelativeAngle", () -> super.getRelativeAngle());
    }

    /**
     * {@link #getRelativeAngle} in radians.
     */
    @Override
    @LuaFunction
    public final double getRelativeAngleRad() {
        return TickFrame.read(this.blockEntity, "getRelativeAngleRad", () -> super.getRelativeAngleRad());
    }

    /**
     * Horizontal angle from the table's arrow to the target, in degrees from -180 to 180: 0
     * straight ahead, 90 right, -90 left, ±180 behind.
     */
    @LuaFunction
    public final double getBearing() {
        return TickFrame.read(this.blockEntity, "getBearing", () -> {
            final double raw = this.blockEntity.getRelativeAngle() - 90.0;
            return ((raw % 360.0) + 540.0) % 360.0 - 180.0;
        });
    }

    /**
     * {@link #getBearing} in radians.
     */
    @LuaFunction
    public final double getBearingRad() {
        return TickFrame.read(this.blockEntity, "getBearingRad", () -> Math.toRadians(this.getBearing()));
    }

    /**
     * How far the held item works, in blocks: {@code math.huge} for compasses and maps, 200 for
     * most others, {@code nil} if nothing is held. Past that the needle goes dead, which looks the
     * same as having arrived.
     */
    @LuaFunction
    public final Double getMaxRange() {
        final NavigationTarget nti = this.blockEntity.getNavTableItem();
        if (nti == null) {
            return null;
        }
        final float max = nti.getMaxRange();
        return max > 0 ? (double) max : Double.POSITIVE_INFINITY;
    }

    /**
     * How fast {@link #getBearing} is changing in degrees per second, positive as the target drifts
     * right. It reads 0 with no target or for one tick after swapping the item, and spikes right on
     * top of the target.
     */
    @LuaFunction
    public final double getBearingRate() {
        return TickFrame.read(this.blockEntity, "getBearingRate", () -> ((NavTableExt) this.blockEntity).getBearingRate());
    }

    /**
     * {@link #getBearingRate} in radians per second.
     */
    @LuaFunction
    public final double getBearingRateRad() {
        return TickFrame.read(this.blockEntity, "getBearingRateRad", () -> Math.toRadians(((NavTableExt) this.blockEntity).getBearingRate()));
    }

    /**
     * 3D distance from the table to the target in blocks, or -1 if there's no target.
     */
    @LuaFunction
    public final double getDistanceToTarget() {
        return TickFrame.read(this.blockEntity, "getDistanceToTarget", () -> ((NavTableExt) this.blockEntity).getDistance());
    }

    /**
     * How fast you're closing on the target in blocks per second (positive when approaching),
     * averaged over the last 11 ticks. Reads 0 with no target or for the first tick after swapping
     * the item.
     */
    @LuaFunction
    public final double getClosureRate() {
        return TickFrame.read(this.blockEntity, "getClosureRate", () -> ((NavTableExt) this.blockEntity).getClosureRate());
    }

    /**
     * World height difference ({@code target.y - self.y}) in blocks, positive when the target is
     * above the table.
     */
    @LuaFunction
    public final double getVerticalOffsetToTarget() {
        return TickFrame.read(this.blockEntity, "getVerticalOffsetToTarget", () -> {
            final NavTableExt ext = (NavTableExt) this.blockEntity;
            final Vec3 target = ext.getTargetWorld();
            if (target == null) {
                return 0.0;
            }
            final ShipState s = ShipStates.get(ext.getShip());
            final Vector3d self = ShipState.center(this.blockEntity.getBlockPos());
            return target.y - (s == null ? self.y : s.toWorld(self).y);
        });
    }

    /**
     * The ship's orientation as a quaternion {@code {x, y, z, w}}.
     */
    @LuaFunction
    public final List<Double> getOrientation() {
        return TickFrame.read(this.blockEntity, "getOrientation", () -> {
            final Quaterniondc q = this.orientation();
            return List.of(q.x(), q.y(), q.z(), q.w());
        });
    }

    /**
     * Which way the ship's +Z side points, in degrees: 0 south, 90 east, ±180 north, -90 west. The
     * yaw on the F3 screen turns the other way, so negate one to compare them.
     */
    @LuaFunction
    public final double getHeading() {
        return TickFrame.read(this.blockEntity, "getHeading", () -> Math.toDegrees(this.computeHeadingRad()));
    }

    /**
     * {@link #getHeading} in radians.
     */
    @LuaFunction
    public final double getHeadingRad() {
        return TickFrame.read(this.blockEntity, "getHeadingRad", () -> this.computeHeadingRad());
    }

    /** The ship's orientation from its last snapshot; identity on the ground. */
    private Quaterniondc orientation() {
        final ShipState s = ShipStates.get(((NavTableExt) this.blockEntity).getShip());
        return s == null ? new Quaterniond() : s.pose().orientation();
    }

    private double computeHeadingRad() {
        final Quaterniondc q = this.orientation();
        final Vector3d v = new Vector3d(0, 0, 1);
        q.transform(v);
        return Math.atan2(v.x, v.z);
    }
}
