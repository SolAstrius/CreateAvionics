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
 * A Create Simurail automatic coupler on the end of a rail car. Cars couple automatically when
 * their couplers touch with both knuckles closed.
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
     * True if coupled to another car.
     */
    @LuaFunction
    public final boolean isCoupled() {
        return this.partnerPos() != null;
    }

    /**
     * True while the knuckle is held open. An open knuckle at either end uncouples the cars and
     * stops them from coupling again while open. A knuckle is held open by redstone, by
     * sneak-clicking with an empty hand, or by {@link #setHeld}.
     */
    @LuaFunction
    public final boolean isHeld() {
        final BlockState state = this.coupler.getBlockState();
        return state.hasProperty(BlockStateProperties.POWERED) && state.getValue(BlockStateProperties.POWERED);
    }

    /**
     * Latch the knuckle open or closed, like sneak-clicking with an empty hand. A latched knuckle
     * stays open without redstone until you close it or a redstone pulse clears the latch. Closing
     * only clears the latch; redstone still holds the knuckle open while the signal lasts.
     * <p>
     * Closed knuckles couple as soon as they touch. To cut a train, open the knuckle, pull the cars
     * apart, and then close it.
     *
     * @param held {@code true} to open the knuckle, {@code false} to close it.
     * @return {@code true} if the knuckle is now in the requested state, {@code false} if redstone
     * is keeping it open.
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
     * The coupler's type id, such as {@code "simurail:knuckle"}, or {@code nil} if it can't be
     * read. Only couplers of the same type can couple.
     */
    @LuaFunction
    public final @Nullable String getCouplerType() {
        final Object type = Reflect.call(this.coupler, "getCouplerType");
        final Object id = type == null ? null : Reflect.call(type, "id");
        return id == null ? null : id.toString();
    }

    /**
     * How far the coupler reaches out of its block, in blocks.
     */
    @LuaFunction
    public final double getLength() {
        return Reflect.call(this.coupler, "getCouplerLength") instanceof final Number n ? n.doubleValue() : 0;
    }

    /**
     * True if a gangway connects this coupler to the next car so players can walk across.
     */
    @LuaFunction(mainThread = true)
    public final boolean hasGangway() {
        return Reflect.call(this.coupler, "getGangwayPartner") != null;
    }

    /**
     * The coupler on the other car, or {@code nil} if uncoupled. {@code car}, {@code coupler}, and
     * {@code side} are only included when the other car has an avionics controller:
     * <ul>
     *   <li>{@code id}: the other coupler's drivetrain-style id.</li>
     *   <li>{@code car}: the other car's peripheral prefix.</li>
     *   <li>{@code coupler}: the other coupler's peripheral name.</li>
     *   <li>{@code side}: which end of the other car it sits on ({@code "fore"} or
     *       {@code "aft"}).</li>
     * </ul>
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
     * The peripheral name of the bogey this coupler is linked to on its own car, or its
     * drivetrain-style id if the bogey isn't listed as a peripheral. {@code nil} if not linked to a
     * bogey.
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
     * How far the coupling spring is stretched from rest, in blocks, or {@code nil} if uncoupled.
     * Positive when the cars pull apart, negative when they push together.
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
