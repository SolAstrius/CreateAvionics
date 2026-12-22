package ink.astrius.create_avionics.compat.simurail;

import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.IPeripheral;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.SubLevel;
import ink.astrius.create_avionics.compat.Reflect;
import ink.astrius.create_avionics.compat.create.peripherals.KineticReadback;
import ink.astrius.create_avionics.content.controller.ShipControllers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * A Create Simurail automatic coupler: one end of a rail car. Tells whether it is coupled and to
 * what, whether its knuckle is open, and how far its spring is stretched, and opens or closes
 * the knuckle as a sneak-click does. Cars couple by Simurail's own rules, when their couplers
 * touch with both knuckles closed. Read from the coupler by reflection, so Simurail isn't a
 * build dependency.
 *
 * @cc.module automatic_coupler
 */
public final class CouplerPeripheral implements IPeripheral {

    private final BlockEntity coupler;

    private CouplerPeripheral(final BlockEntity coupler) {
        this.coupler = coupler;
    }

    /** The coupler's peripheral. A new one on every lookup; two are equal while they are of the same coupler. */
    public static CouplerPeripheral of(final BlockEntity coupler) {
        return new CouplerPeripheral(coupler);
    }

    @Override
    public String getType() {
        return "automatic_coupler";
    }

    @Override
    public boolean equals(@Nullable final IPeripheral other) {
        return other instanceof final CouplerPeripheral o && o.coupler == this.coupler;
    }

    /**
     * Check whether this coupler holds another car.
     *
     * @return True if coupled.
     */
    @LuaFunction
    public final boolean isCoupled() {
        return this.partnerPos() != null;
    }

    /**
     * Check whether the knuckle is held open. An open knuckle uncouples its cars (an open knuckle
     * at either end of a coupling is enough) and won't couple again while it stays open. It is
     * held open by a redstone signal on it, or latched open by a sneak-click with an empty hand
     * or by {@link #setHeld}.
     *
     * @return True while it is open.
     */
    @LuaFunction
    public final boolean isHeld() {
        final BlockState state = this.coupler.getBlockState();
        return state.hasProperty(BlockStateProperties.POWERED) && state.getValue(BlockStateProperties.POWERED);
    }

    /**
     * Open or close the knuckle, as a sneak-click with an empty hand does. Opened this way it
     * stays open with no redstone, until it is closed again or a redstone signal arrives and
     * goes. Closing only undoes such a latch: a knuckle held open by redstone stays open while
     * the signal lasts.
     * <p>
     * A closed knuckle couples again as soon as the ends touch, so to cut a train, open it, move
     * the cars apart, then close it.
     *
     * @param held True to open the knuckle, false to close it.
     * @return True if the knuckle is now as asked, false if redstone keeps it open.
     */
    @LuaFunction(mainThread = true)
    public final boolean setHeld(final boolean held) {
        final Level level = this.coupler.getLevel();
        final BlockState state = this.coupler.getBlockState();
        // The bridge may hand out a coupler for a moment after it was broken: setting its state would put it back
        if (level == null || this.coupler.isRemoved() || !state.hasProperty(BlockStateProperties.POWERED) || !state.hasProperty(BlockStateProperties.TRIGGERED)) {
            return false;
        }
        final boolean open = state.getValue(BlockStateProperties.POWERED);
        final boolean latched = state.getValue(BlockStateProperties.TRIGGERED);
        if (held) {
            if (!open) {
                level.setBlock(this.coupler.getBlockPos(), state.setValue(BlockStateProperties.POWERED, true)
                        .setValue(BlockStateProperties.TRIGGERED, true), Block.UPDATE_CLIENTS);
                Reflect.call(this.coupler, "tryDisconnectGangway", level, 15);
            }
            return true;
        }
        if (open && latched) {
            level.setBlock(this.coupler.getBlockPos(), state.setValue(BlockStateProperties.POWERED, false)
                    .setValue(BlockStateProperties.TRIGGERED, false), Block.UPDATE_CLIENTS);
            return true;
        }
        return !open;
    }

    /**
     * Get the coupler's type. Only couplers of the same type couple.
     *
     * @return Its id, such as {@code "simurail:knuckle"}, or nil if it can't be read.
     */
    @LuaFunction
    public final @Nullable String getCouplerType() {
        final Object type = Reflect.call(this.coupler, "getCouplerType");
        final Object id = type == null ? null : Reflect.call(type, "id");
        return id == null ? null : id.toString();
    }

    /**
     * Get how far the coupler reaches out of its block.
     *
     * @return The length in blocks.
     */
    @LuaFunction
    public final double getLength() {
        return Reflect.call(this.coupler, "getCouplerLength") instanceof final Number n ? n.doubleValue() : 0;
    }

    /**
     * Check whether a gangway joins this coupler to the next car, so people can walk across.
     *
     * @return True if it has a gangway partner.
     */
    @LuaFunction(mainThread = true)
    public final boolean hasGangway() {
        return Reflect.call(this.coupler, "getGangwayPartner") != null;
    }

    /**
     * Get what this coupler holds.
     *
     * @return Nil if it isn't coupled. Otherwise a table with {@code id}, the other coupler's
     * drivetrain-style id; and, if the other car has an avionics controller, {@code car} (that
     * car's prefix, as its names start), {@code coupler} (the other coupler's name) and
     * {@code side} ({@code "fore"} or {@code "aft"}, which end of that car it is on).
     */
    @LuaFunction(mainThread = true)
    public final @Nullable Map<String, Object> getPartner() {
        final BlockPos pos = this.partnerPos();
        if (pos == null) {
            return null;
        }
        final Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", KineticReadback.idOf(pos));
        final UUID ship = Reflect.call(this.coupler, "getCouplerPartnerSubLevelID") instanceof final UUID id ? id : null;
        final ShipControllers.Car car = ship == null ? null : ShipControllers.carOf(ship);
        if (car != null) {
            out.put("car", car.prefix());
            for (final ShipControllers.End end : car.ends()) {
                if (pos.equals(end.pos())) {
                    out.put("side", end.side());
                }
            }
            final String name = ShipControllers.nameOf(ship, pos);
            if (name != null) {
                out.put("coupler", name);
            }
        }
        return out;
    }

    /**
     * Get the bogey this coupler is linked to on its own car, if any.
     *
     * @return The bogey's name if the bridge lists it, else its drivetrain-style id; nil if the
     * coupler isn't linked to a bogey.
     */
    @LuaFunction(mainThread = true)
    public final @Nullable String getBogey() {
        if (!(Reflect.call(this.coupler, "getConnectedBogeyPos") instanceof final BlockPos pos)) {
            return null;
        }
        final SubLevel ship = Sable.HELPER.getContaining(this.coupler);
        final String name = ship == null ? null : ShipControllers.nameOf(ship.getUniqueId(), pos);
        return name != null ? name : KineticReadback.idOf(pos);
    }

    /**
     * Get how far the coupling's spring is stretched from its rest length: positive when the cars
     * pull apart (the car ahead is hauling this one), negative when they press together (this one
     * is pushing or being pushed).
     *
     * @return The stretch in blocks, or nil if the coupler isn't coupled.
     */
    @LuaFunction(mainThread = true)
    public final @Nullable Double getStretch() {
        final Level level = this.coupler.getLevel();
        final BlockPos pos = this.partnerPos();
        if (level == null || pos == null || !level.isLoaded(pos)) {
            return null;
        }
        final BlockEntity partner = level.getBlockEntity(pos);
        if (partner == null) {
            return null;
        }
        final Vector3d self = joint(this.coupler, Sable.HELPER.getContaining(this.coupler));
        final Vector3d other = joint(partner, Sable.HELPER.getContaining(level, pos));
        if (self == null || other == null) {
            return null;
        }
        final double rest = length(this.coupler, Sable.HELPER.getContaining(this.coupler))
                + length(partner, Sable.HELPER.getContaining(level, pos));
        return self.distance(other) - rest;
    }

    private @Nullable BlockPos partnerPos() {
        return Reflect.call(this.coupler, "getCouplerPartner") instanceof final BlockPos pos ? pos : null;
    }

    /** Where a coupler's joint is, in the world. */
    private static @Nullable Vector3d joint(final BlockEntity coupler, final @Nullable SubLevel ship) {
        if (!(Reflect.call(coupler, "getCouplerJointPos", new Vector3d()) instanceof final Vector3d local)) {
            return null;
        }
        return ship == null ? local : ship.logicalPose().transformPosition(local, new Vector3d());
    }

    /** A coupler's reach, scaled with its car along the axis it points, as Simurail scales it. */
    private static double length(final BlockEntity coupler, final @Nullable SubLevel ship) {
        final double length = Reflect.call(coupler, "getCouplerLength") instanceof final Number n ? n.doubleValue() : 0;
        if (ship == null) {
            return length;
        }
        final BlockState state = coupler.getBlockState();
        final Direction facing = state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)
                ? state.getValue(BlockStateProperties.HORIZONTAL_FACING) : Direction.NORTH;
        return length * (facing.getAxis() != Direction.Axis.Z ? ship.logicalPose().scale().x() : ship.logicalPose().scale().z());
    }
}
