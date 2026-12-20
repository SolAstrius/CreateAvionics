package ink.astrius.create_avionics.content.controller;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The couplers at the ends of rail cars, as the compat modules register their kinds (Create
 * Simurail's automatic couplers, Create: Loconautics' knuckles), read by reflection so no train mod
 * is a build dependency. A coupler sits at one end of a car and faces out of it; when it is coupled
 * it knows the other car (its sub-level) and the partner coupler's position there.
 */
public final class Couplers {

    /**
     * One kind of coupler: the class or interface its block entities are (matched by name), and the
     * no-argument methods that give the partner car's id and the partner coupler's position, and,
     * where the coupler keeps its partner while it lets go, whether it holds it.
     */
    public record Kind(String className, String partnerShip, String partnerPos, @Nullable String connected) {
    }

    private static final List<Kind> KINDS = new CopyOnWriteArrayList<>();

    /** Add a kind of coupler; a compat module calls this for its mod's. */
    public static void register(final Kind kind) {
        KINDS.add(kind);
        ACCESS.clear();
    }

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
        for (final Kind kind : KINDS) {
            if (isA(type, kind.className())) {
                return new Access(method(type, kind.partnerShip()), method(type, kind.partnerPos()),
                        kind.connected() == null ? null : method(type, kind.connected()));
            }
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
