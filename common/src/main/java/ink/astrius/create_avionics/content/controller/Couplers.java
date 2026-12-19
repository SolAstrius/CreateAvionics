package ink.astrius.create_avionics.content.controller;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The couplers at the ends of rail cars: Create Simurail's automatic couplers and Create:
 * Loconautics' knuckles, read by reflection so neither mod is a build dependency. A coupler sits
 * at one end of a car and faces out of it; when it is coupled it knows the other car (its
 * sub-level) and the partner coupler's position there.
 */
final class Couplers {

    /** Simurail's couplers, plain and copycat, implement this. */
    private static final String SIMURAIL_COUPLER = "com.crystaelix.simurail.content.automatic_coupler.AutomaticCoupler";
    /** Loconautics' knuckle coupler. */
    private static final String LOCONAUTICS_KNUCKLE = "com.lycoris.loconautics.content.knuckle.KnuckleBlockEntity";

    /** Per block entity class: its coupler methods, or {@link #NONE} if it isn't a coupler. */
    private static final Map<Class<?>, Access> ACCESS = new ConcurrentHashMap<>();
    private static final Access NONE = new Access(null, null, null);

    /**
     * How to read one kind of coupler. {@code connected}, where there is one, says whether the
     * partner it remembers is held: a knuckle keeps its partner while it lets go.
     */
    private record Access(@Nullable Method partnerShip, @Nullable Method partnerPos, @Nullable Method connected) {
    }

    /** One coupler, as the controller reads it: where it is, which way it points, and what it holds. */
    record Coupler(BlockPos pos, Direction facing, @Nullable UUID partnerShip, @Nullable BlockPos partnerPos) {
    }

    private Couplers() {
    }

    /** The block entity as a coupler, or null if it isn't one. */
    static @Nullable Coupler read(final BlockEntity be) {
        final Access access = ACCESS.computeIfAbsent(be.getClass(), Couplers::access);
        if (access == NONE) {
            return null;
        }
        UUID partnerShip = null;
        BlockPos partnerPos = null;
        try {
            final boolean held = access.connected() == null || Boolean.TRUE.equals(access.connected().invoke(be));
            if (held && access.partnerShip() != null && access.partnerShip().invoke(be) instanceof final UUID id) {
                partnerShip = id;
            }
            if (held && access.partnerPos() != null && access.partnerPos().invoke(be) instanceof final BlockPos pos) {
                partnerPos = pos.immutable();
            }
        } catch (final ReflectiveOperationException | RuntimeException e) {
            return null;
        }
        final Direction facing = be.getBlockState().hasProperty(BlockStateProperties.HORIZONTAL_FACING)
                ? be.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING) : Direction.NORTH;
        return new Coupler(be.getBlockPos().immutable(), facing, partnerPos == null ? null : partnerShip, partnerPos);
    }

    private static Access access(final Class<?> type) {
        if (isA(type, SIMURAIL_COUPLER)) {
            return new Access(method(type, "getCouplerPartnerSubLevelID"), method(type, "getCouplerPartner"), null);
        }
        if (isA(type, LOCONAUTICS_KNUCKLE)) {
            return new Access(method(type, "getPartnerSubLevelId"), method(type, "getPartnerLocalPos"), method(type, "isConnected"));
        }
        return NONE;
    }

    /** Whether the class is, extends or implements the named type, compared by name. */
    private static boolean isA(final @Nullable Class<?> type, final String name) {
        if (type == null) {
            return false;
        }
        if (type.getName().equals(name) || isA(type.getSuperclass(), name)) {
            return true;
        }
        for (final Class<?> i : type.getInterfaces()) {
            if (isA(i, name)) {
                return true;
            }
        }
        return false;
    }

    private static @Nullable Method method(final Class<?> type, final String name) {
        try {
            final Method m = type.getMethod(name);
            m.setAccessible(true);
            return m;
        } catch (final ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }
}
