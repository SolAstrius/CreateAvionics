package ink.astrius.create_avionics.content.controller;

import com.simibubi.create.content.kinetics.base.IRotate;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.ryanhcode.sable.sublevel.plot.PlotChunkHolder;
import ink.astrius.create_avionics.compat.Reflect;
import ink.astrius.create_avionics.compat.create.peripherals.KineticReadback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Every kinetic block on the controller's ship, read on demand. The bridge lists what a pilot
 * flies with and leaves transmission out; this is where the rest of the drivetrain is, shafts
 * included, so a program can follow it from any propeller back to its engine. Entries use the
 * same ids as the kinetic peripheral methods ({@code getSelfId}, {@code getSourceId}...), which
 * are block positions, so an id leads straight back to its block.
 */
final class Drivetrain {

    private Drivetrain() {
    }

    /**
     * Every kinetic block on the ship and on the sub-levels its joints carry, sub-level by
     * sub-level and by position; empty on the ground.
     */
    static List<Map<String, Object>> all(final AvionicsControllerBlockEntity controller) {
        final Level level = controller.getLevel();
        final SubLevel ship = ShipScan.shipOf(controller);
        if (level == null || ship == null || ship.isRemoved()) {
            return List.of();
        }
        final List<Map<String, Object>> out = new ArrayList<>();
        for (final ShipScan.Body body : bodies(controller, ship)) {
            final SubLevel on = body.id().equals(ship.getUniqueId()) ? ship : SubLevelContainer.getContainer(level).getSubLevel(body.id());
            if (on == null || on.isRemoved()) {
                continue;
            }
            final List<KineticBlockEntity> found = new ArrayList<>();
            for (final PlotChunkHolder holder : on.getPlot().getLoadedChunks()) {
                final LevelChunk chunk = holder.getChunk();
                if (chunk == null) {
                    continue;
                }
                for (final BlockEntity be : chunk.getBlockEntities().values()) {
                    if (be instanceof final KineticBlockEntity kinetic && !kinetic.isRemoved()) {
                        found.add(kinetic);
                    }
                }
            }
            found.sort((a, b) -> Long.compare(a.getBlockPos().asLong(), b.getBlockPos().asLong()));
            for (final KineticBlockEntity kinetic : found) {
                out.add(entry(controller, kinetic, body.prefix()));
            }
        }
        return out;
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
                return entry(controller, kinetic, body.prefix());
            }
        }
        return null;
    }

    private static Map<String, Object> entry(final AvionicsControllerBlockEntity controller, final KineticBlockEntity kinetic, final String car) {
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
        putIfPresent(out, "subnetworkAnchorId", KineticReadback.subnetworkAnchorId(kinetic));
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
