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
 * A Create: Loconautics knuckle coupler: one end of a rail car. Tells whether it is coupled and
 * to what, whether a redstone signal keeps it open, and how far the coupling is stretched, and
 * uncouples it as a wrench does. Knuckles couple by Loconautics' own rules, when two meet face
 * to face with neither held open. Read from the knuckle by reflection, so Loconautics isn't a
 * build dependency.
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
     * Check whether this knuckle holds another car.
     *
     * @return True if coupled.
     */
    @LuaFunction
    public final boolean isCoupled() {
        return Boolean.TRUE.equals(Reflect.call(this.knuckle, "isConnected"));
    }

    /**
     * Check whether a redstone signal keeps the knuckle open: a signal on the block behind it, or
     * from a locomotive panel. An open knuckle doesn't couple, and a coupling lets go while either
     * of its knuckles is open.
     *
     * @return True while it is held open.
     */
    @LuaFunction(mainThread = true)
    public final boolean isHeld() {
        return Boolean.TRUE.equals(Reflect.call(this.knuckle, "isRedstoneLocked"));
    }

    /**
     * Check whether the knuckle has let go of a car because a redstone signal opened it, and still
     * remembers that car. When the signal goes and the cars still stand together, it takes the
     * same car again.
     *
     * @return True while it is letting go.
     */
    @LuaFunction
    public final boolean isReleasing() {
        return Boolean.TRUE.equals(Reflect.call(this.knuckle, "isReleasing"));
    }

    /**
     * Uncouple, as a wrench does: both knuckles of the coupling let go. In Loconautics 0.1.4 they
     * couple again after 3 seconds if they still meet, so move the cars apart by then, or hold
     * the knuckle open with redstone to keep the train cut where it stands.
     *
     * @return True if it was coupled.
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
     * Get what this knuckle holds.
     *
     * @return Nil if it isn't coupled. Otherwise a table with {@code id}, the other knuckle's
     * drivetrain-style id; and, if the other car has an avionics controller, {@code car} (that
     * car's prefix, as its names start), {@code knuckle} (the other knuckle's name) and
     * {@code side} ({@code "fore"} or {@code "aft"}, which end of that car it is on).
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
     * Get how far the coupling is stretched from its rest length, hinge to hinge: positive when
     * the cars pull apart (the car ahead is hauling this one), negative when they press together.
     * Loconautics lets go when the hinges are more than 8 blocks apart, which is a stretch of about 6.
     *
     * @return The stretch in blocks, or nil if the knuckle isn't coupled.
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
