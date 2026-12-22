package ink.astrius.create_avionics.content.controller;

import com.simibubi.create.content.kinetics.RotationPropagator;
import com.simibubi.create.content.kinetics.base.GeneratingKineticBlockEntity;
import com.simibubi.create.content.kinetics.base.IRotate;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.transmission.SplitShaftBlockEntity;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.simulated_team.simulated.util.extra_kinetics.ExtraKinetics;
import ink.astrius.create_avionics.compat.Reflect;
import ink.astrius.create_avionics.compat.create.peripherals.KineticReadback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Every kinetic block on the controller's ship, read on demand. The bridge lists what a pilot
 * flies with and leaves transmission out; this is where the rest of the drivetrain is, shafts
 * included, so a program can follow it from any propeller back to its engine. Entries use the
 * same ids as the kinetic peripheral methods ({@code getSelfId}, {@code getSourceId}...), which
 * are block positions, so an id leads straight back to its block.
 */
final class Drivetrain {

    /** How long links are kept while no kinetic block changes: chains and belts can be joined without one changing. */
    private static final int LINKS_KEPT = 40;

    /**
     * What a controller keeps of its last reading. Reading a ship visits every block entity on it, so
     * computers that ask in the same tick share one reading; which blocks are joined only changes when
     * someone builds, so that is kept for as long as the kinetic blocks are the same.
     */
    static final class Cache {
        private long readAt = Long.MIN_VALUE;
        private List<Map<String, Object>> reading = List.of();
        private long linkedAt = Long.MIN_VALUE;
        private long blocks;
        private Map<BlockPos, List<String>> links = Map.of();
    }

    private Drivetrain() {
    }

    /**
     * Every kinetic block on the ship and on the sub-levels its joints carry, sub-level by
     * sub-level and by position; empty on the ground. Server thread only.
     */
    static List<Map<String, Object>> all(final AvionicsControllerBlockEntity controller) {
        final Level level = controller.getLevel();
        final SubLevel ship = ShipScan.shipOf(controller);
        if (level == null || ship == null || ship.isRemoved()) {
            return List.of();
        }
        final Cache cache = controller.drivetrain();
        final long now = level.getGameTime();
        if (cache.readAt != now) {
            cache.reading = read(controller, level, ship, cache, now);
            cache.readAt = now;
        }
        return cache.reading;
    }

    private static List<Map<String, Object>> read(final AvionicsControllerBlockEntity controller, final Level level,
                                                  final SubLevel ship, final Cache cache, final long now) {
        final Map<KineticBlockEntity, String> found = new LinkedHashMap<>();
        long blocks = 1;
        for (final ShipScan.Body body : bodies(controller, ship)) {
            final SubLevel on = body.id().equals(ship.getUniqueId()) ? ship : SubLevelContainer.getContainer(level).getSubLevel(body.id());
            if (on == null || on.isRemoved()) {
                continue;
            }
            final List<KineticBlockEntity> here = new ArrayList<>();
            for (final BlockEntity be : ShipScan.blockEntities(on)) {
                if (be instanceof final KineticBlockEntity kinetic && !kinetic.isRemoved()) {
                    here.add(kinetic);
                }
            }
            here.sort(Comparator.comparingLong(k -> k.getBlockPos().asLong()));
            for (final KineticBlockEntity kinetic : here) {
                found.put(kinetic, body.prefix());
                blocks = 31 * (31 * blocks + kinetic.getBlockPos().asLong()) + System.identityHashCode(kinetic.getBlockState());
            }
        }
        if (cache.blocks != blocks || now - cache.linkedAt >= LINKS_KEPT || now < cache.linkedAt) {
            final Map<BlockPos, List<String>> links = new HashMap<>();
            found.keySet().forEach(k -> links.put(k.getBlockPos(), links(k, level)));
            cache.links = links;
            cache.blocks = blocks;
            cache.linkedAt = now;
        }
        final Map<BlockPos, Optional<String>> anchors = new HashMap<>();
        final List<Map<String, Object>> out = new ArrayList<>(found.size());
        found.forEach((kinetic, car) -> out.add(entry(controller, kinetic, car, anchor(kinetic, level, anchors), cache.links.get(kinetic.getBlockPos()))));
        return Collections.unmodifiableList(out);
    }

    /**
     * {@link KineticReadback#subnetworkAnchorId} for a whole ship: a line of shafts shares its
     * anchor, so each block's source is followed once and not from every block after it.
     */
    private static @Nullable String anchor(final KineticBlockEntity start, final Level level, final Map<BlockPos, Optional<String>> known) {
        final List<BlockPos> line = new ArrayList<>();
        KineticBlockEntity at = start;
        Optional<String> anchor = Optional.empty();
        while (at != null) {
            final BlockPos pos = at.getBlockPos();
            final Optional<String> had = known.get(pos);
            if (had != null) {
                anchor = had;
                break;
            }
            line.add(pos);
            if (at instanceof GeneratingKineticBlockEntity || at instanceof SplitShaftBlockEntity) {
                anchor = Optional.of(KineticReadback.idOf(pos));
                break;
            }
            known.put(pos, Optional.empty());
            at = at.source != null && level.getBlockEntity(at.source) instanceof final KineticBlockEntity next ? next : null;
        }
        for (final BlockPos pos : line) {
            known.put(pos, anchor);
        }
        return anchor.orElse(null);
    }

    /**
     * The ids of the kinetic blocks this one is joined to, turning or not. Create only remembers
     * what drives a block while it turns, but what may drive it follows from the blocks.
     */
    private static List<String> links(final KineticBlockEntity be, final Level level) {
        final Set<String> out = new LinkedHashSet<>();
        for (final KineticBlockEntity half : halves(be)) {
            final IRotate rotate = rotate(half);
            if (rotate == null) {
                continue;
            }
            final List<BlockPos> near = new ArrayList<>();
            for (final Direction side : Direction.values()) {
                near.add(be.getBlockPos().relative(side));
            }
            for (final BlockPos pos : half.addPropagationLocations(rotate, half.getBlockState(), near)) {
                if (!level.isLoaded(pos) || !(level.getBlockEntity(pos) instanceof final KineticBlockEntity other) || other == be) {
                    continue;
                }
                for (final KineticBlockEntity otherHalf : halves(other)) {
                    if (RotationPropagator.isConnected(half, otherHalf) || RotationPropagator.isConnected(otherHalf, half)
                            || shaftsMeet(level, half, otherHalf)) {
                        out.add(KineticReadback.idOf(pos));
                    }
                }
            }
        }
        return List.copyOf(out);
    }

    /**
     * A block's kinetic block entity, and the second one some of Simulated's blocks keep in the same
     * place: a torsion spring's output, the cog on an analog transmission or a swivel bearing.
     */
    private static List<KineticBlockEntity> halves(final KineticBlockEntity be) {
        final KineticBlockEntity extra = be instanceof final ExtraKinetics kinetics ? kinetics.getExtraKinetics() : null;
        return extra == null ? List.of(be) : List.of(be, extra);
    }

    /** How a block, or its second half, is laid out. */
    private static @Nullable IRotate rotate(final KineticBlockEntity half) {
        final Block block = half.getBlockState().getBlock();
        if (half instanceof ExtraKinetics.ExtraKineticsBlockEntity && block instanceof final ExtraKinetics.ExtraKineticsBlock extra) {
            return extra.getExtraKineticsRotationConfiguration();
        }
        return block instanceof final IRotate rotate ? rotate : null;
    }

    /** Whether two blocks' shafts meet. Create doesn't count that as joined through a clutch that is disengaged. */
    private static boolean shaftsMeet(final Level level, final KineticBlockEntity a, final KineticBlockEntity b) {
        final IRotate from = rotate(a);
        final IRotate to = rotate(b);
        final BlockPos way = b.getBlockPos().subtract(a.getBlockPos());
        final Direction side = Direction.fromDelta(way.getX(), way.getY(), way.getZ());
        return side != null && from != null && to != null && from.hasShaftTowards(level, a.getBlockPos(), a.getBlockState(), side)
                && to.hasShaftTowards(level, b.getBlockPos(), b.getBlockState(), side.getOpposite());
    }

    /** The controller's sub-levels, or just its ship before the first scan names them. */
    private static List<ShipScan.Body> bodies(final AvionicsControllerBlockEntity controller, final SubLevel ship) {
        final List<ShipScan.Body> bodies = controller.bodies();
        return bodies.isEmpty()
                ? List.of(new ShipScan.Body(ship.getUniqueId(), controller.bridge().prefix(), ship.getPlot().getBoundingBox(), null, null, null))
                : bodies;
    }

    /** The kinetic block with this id, if it is on the controller's ship; else null. */
    static @Nullable Map<String, Object> one(final AvionicsControllerBlockEntity controller, final String id) {
        final Level level = controller.getLevel();
        final SubLevel ship = ShipScan.shipOf(controller);
        final BlockPos pos = posOf(id);
        if (level == null || ship == null || ship.isRemoved() || pos == null || !level.isLoaded(pos)) {
            return null;
        }
        if (!(level.getBlockEntity(pos) instanceof final KineticBlockEntity kinetic)) {
            return null;
        }
        final SubLevel on = ShipScan.shipOf(kinetic);
        if (on == null) {
            return null;
        }
        for (final ShipScan.Body body : bodies(controller, ship)) {
            if (body.id().equals(on.getUniqueId())) {
                return entry(controller, kinetic, body.prefix(), KineticReadback.subnetworkAnchorId(kinetic), links(kinetic, level));
            }
        }
        return null;
    }

    private static Map<String, Object> entry(final AvionicsControllerBlockEntity controller, final KineticBlockEntity kinetic, final String car,
                                             final @Nullable String anchor, final List<String> links) {
        final Map<String, Object> out = new HashMap<>();
        out.put("id", KineticReadback.selfId(kinetic));
        out.put("car", car);
        out.put("block", BuiltInRegistries.BLOCK.getKey(kinetic.getBlockState().getBlock()).toString());
        out.put("kind", KineticReadback.kindOf(kinetic));
        out.put("speed", KineticReadback.speed(kinetic));
        out.put("hasSource", KineticReadback.hasSource(kinetic));
        out.put("overstressed", KineticReadback.isOverstressed(kinetic));
        out.put("stressImpact", KineticReadback.stressImpact(kinetic));
        out.put("stressContribution", KineticReadback.stressContribution(kinetic));
        putIfPresent(out, "sourceId", KineticReadback.sourceId(kinetic));
        putIfPresent(out, "networkId", KineticReadback.networkId(kinetic));
        putIfPresent(out, "subnetworkAnchorId", anchor);
        out.put("links", links);
        putIfPresent(out, "name", controller.bridge().names().get(kinetic.getBlockPos()));
        putIfPresent(out, "angle", heldAngle(kinetic));
        return out;
    }

    /**
     * The exact angle a block holds, in degrees, where Gadgets &amp; Gizmos' library publishes one
     * (Smart Gearbox faces, sequenced gearshifts, valve handles, servos): it mixes a held angle
     * into every kinetic block and keeps it per axis. Null without it, or if the block holds none;
     * Create's own angle is only a guess from speed and time, so it isn't given.
     */
    private static @Nullable Double heldAngle(final KineticBlockEntity kinetic) {
        final BlockState state = kinetic.getBlockState();
        if (!(state.getBlock() instanceof final IRotate rotate)) {
            return null;
        }
        final Direction.Axis axis = rotate.getRotationAxis(state);
        if (axis == null || !Boolean.TRUE.equals(Reflect.call(kinetic, "ct$hasHeldAngle", axis))) {
            return null;
        }
        return Reflect.call(kinetic, "ct$getAbsoluteRotationAngle", axis) instanceof final Float angle && Float.isFinite(angle)
                ? (double) angle : null;
    }

    private static void putIfPresent(final Map<String, Object> out, final String key, final @Nullable Object value) {
        if (value != null) {
            out.put(key, value);
        }
    }

    /** The position an id stands for, or null if it isn't one. */
    static @Nullable BlockPos posOf(final String id) {
        if (id.length() != 16) {
            return null;
        }
        try {
            return BlockPos.of(Long.parseUnsignedLong(id, 16));
        } catch (final NumberFormatException e) {
            return null;
        }
    }
}
