package ink.astrius.create_avionics.compat.loconautics;

import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.IPeripheral;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.SubLevel;
import ink.astrius.create_avionics.compat.Reflect;
import ink.astrius.create_avionics.compat.create.peripherals.KineticReadback;
import ink.astrius.create_avionics.content.controller.ShipControllers;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;
import org.joml.Vector3dc;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * A Create: Loconautics knuckle coupler on the end of a rail car. Cars couple automatically when
 * two knuckles meet face to face with neither held open.
 *
 * @cc.module knuckle
 */
public final class KnucklePeripheral implements IPeripheral {

    private static final String MANAGER = "com.lycoris.loconautics.content.knuckle.KnuckleConnectionManager";
    private static final String TUNING = "com.lycoris.loconautics.content.knuckle.KnuckleTuning";
    /** Hinge to hinge, in blocks, of a coupling at rest; Loconautics' own figure, if it can be read. */
    private static final double REST_LENGTH = 2.0;

    private final BlockEntity knuckle;

    private KnucklePeripheral(final BlockEntity knuckle) {
        this.knuckle = knuckle;
    }

    /** The knuckle's peripheral. A new one on every lookup; two are equal while they are of the same knuckle. */
    public static KnucklePeripheral of(final BlockEntity knuckle) {
        return new KnucklePeripheral(knuckle);
    }

    @Override
    public String getType() {
        return "knuckle";
    }

    @Override
    public boolean equals(@Nullable final IPeripheral other) {
        return other instanceof final KnucklePeripheral o && o.knuckle == this.knuckle;
    }

    /**
     * True if coupled to another car.
     */
    @LuaFunction
    public final boolean isCoupled() {
        return Boolean.TRUE.equals(Reflect.call(this.knuckle, "isConnected"));
    }

    /**
     * True while redstone (on the block behind it or from a locomotive panel) holds the knuckle
     * open. While either knuckle is open, the coupling lets go and won't couple.
     */
    @LuaFunction(mainThread = true)
    public final boolean isHeld() {
        return Boolean.TRUE.equals(Reflect.call(this.knuckle, "isRedstoneLocked"));
    }

    /**
     * True while the knuckle has let go of a car because redstone opened it and still remembers
     * that car. If the signal turns off while the cars still touch, it couples to the same car
     * again.
     */
    @LuaFunction
    public final boolean isReleasing() {
        return Boolean.TRUE.equals(Reflect.call(this.knuckle, "isReleasing"));
    }

    /**
     * Uncouple both knuckles, like clicking with a wrench. In Loconautics 0.1.4 they couple again
     * after 3 seconds if they still touch, so pull the cars apart before then or hold the knuckle
     * open with redstone.
     *
     * @return {@code true} if it was coupled.
     */
    @LuaFunction(mainThread = true)
    public final boolean uncouple() {
        final Level level = this.knuckle.getLevel();
        if (level == null || !this.isCoupled()) {
            return false;
        }
        Reflect.callStatic(MANAGER, "disconnect", level, this.knuckle.getBlockPos());
        return !this.isCoupled();
    }

    /**
     * The knuckle on the other car, or {@code nil} if uncoupled. {@code car}, {@code knuckle}, and
     * {@code side} are only included when the other car has an avionics controller:
     * <ul>
     *   <li>{@code id}: the other knuckle's drivetrain-style id.</li>
     *   <li>{@code car}: the other car's peripheral prefix.</li>
     *   <li>{@code knuckle}: the other knuckle's peripheral name.</li>
     *   <li>{@code side}: which end of the other car it sits on ({@code "fore"} or
     *       {@code "aft"}).</li>
     * </ul>
     */
    @LuaFunction(mainThread = true)
    public final @Nullable Map<String, Object> getPartner() {
        final BlockPos pos = this.partnerPos();
        final UUID ship = this.partnerShip();
        if (pos == null || ship == null || !this.isCoupled()) {
            return null;
        }
        final Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", KineticReadback.idOf(pos));
        final ShipControllers.Car car = ShipControllers.carOf(ship);
        if (car != null) {
            out.put("car", car.prefix());
            for (final ShipControllers.End end : car.ends()) {
                if (pos.equals(end.pos())) {
                    out.put("side", end.side());
                }
            }
            final String name = ShipControllers.nameOf(ship, pos);
            if (name != null) {
                out.put("knuckle", name);
            }
        }
        return out;
    }

    /**
     * How far the coupling is stretched from rest, hinge to hinge in blocks, or {@code nil} if
     * uncoupled. Positive when the cars pull apart, negative when they push together. The coupling
     * lets go when the hinges are more than 8 blocks apart (a stretch of about 6).
     */
    @LuaFunction(mainThread = true)
    public final @Nullable Double getStretch() {
        final Level level = this.knuckle.getLevel();
        final BlockPos pos = this.partnerPos();
        if (level == null || pos == null || !this.isCoupled() || !level.isLoaded(pos)) {
            return null;
        }
        final BlockEntity partner = level.getBlockEntity(pos);
        final Vector3d self = hinge(this.knuckle, Sable.HELPER.getContaining(this.knuckle));
        final Vector3d other = partner == null ? null : hinge(partner, Sable.HELPER.getContaining(level, pos));
        if (self == null || other == null) {
            return null;
        }
        final double rest = Reflect.staticField(TUNING, "REST_LENGTH") instanceof final Double d ? d : REST_LENGTH;
        return self.distance(other) - rest;
    }

    private @Nullable BlockPos partnerPos() {
        return Reflect.call(this.knuckle, "getPartnerLocalPos") instanceof final BlockPos pos ? pos : null;
    }

    private @Nullable UUID partnerShip() {
        return Reflect.call(this.knuckle, "getPartnerSubLevelId") instanceof final UUID id ? id : null;
    }

    /** Where a knuckle's hinge is, in the world. */
    private static @Nullable Vector3d hinge(final BlockEntity knuckle, final @Nullable SubLevel ship) {
        if (!(Reflect.call(knuckle, "hingePlot") instanceof final Vector3dc local)) {
            return null;
        }
        final Vector3d out = new Vector3d(local);
        return ship == null ? out : ship.logicalPose().transformPosition(out);
    }
}
