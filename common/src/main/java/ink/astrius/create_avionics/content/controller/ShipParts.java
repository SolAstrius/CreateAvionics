package ink.astrius.create_avionics.content.controller;

import com.simibubi.create.content.kinetics.base.GeneratingKineticBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import dan200.computercraft.api.peripheral.IPeripheral;
import ink.astrius.create_avionics.compat.create.peripherals.KineticReadback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * What the controller knows about the parts of its ship, as of its last scan: every bridged part's
 * handle, type, zone, offset from the centre of mass, the side it faces, its nozzles and what drives
 * it. Built on the server thread each scan and never changed after, so computers read it from their
 * own thread without waiting for a tick. None of it changes unless someone builds, except the
 * offset, which follows the centre of mass as cargo moves.
 */
final class ShipParts {

    static final ShipParts EMPTY = new ShipParts(List.of());

    private static final int MAX_WALK = 256;

    /** One part: what select filters on, and the record describe hands to Lua. */
    private record Part(String name, String id, String handleType, Set<String> types, String zone,
                        @Nullable String faces, Set<String> push, @Nullable String driver, Map<String, Object> record) {
    }

    private final List<Part> parts;
    private final Map<String, Part> byKey;
    private final Map<String, Object> overview;

    private ShipParts(final List<Part> parts) {
        this.parts = parts;
        final Map<String, Part> byKey = new HashMap<>();
        final Map<String, Integer> types = new TreeMap<>();
        final Map<String, List<String>> zones = new TreeMap<>();
        for (final Part p : parts) {
            byKey.put(p.name(), p);
            byKey.put(p.id(), p);
            types.merge(p.handleType(), 1, Integer::sum);
            zones.computeIfAbsent(p.zone(), z -> new ArrayList<>()).add(p.name());
        }
        this.byKey = byKey;
        final Map<String, Object> overview = new LinkedHashMap<>();
        overview.put("types", Collections.unmodifiableMap(types));
        overview.put("zones", Collections.unmodifiableMap(zones));
        this.overview = Collections.unmodifiableMap(overview);
    }

    /** Read the controller's ship from its last scan and the bridge's names. Server thread only. */
    static ShipParts build(final AvionicsControllerBlockEntity controller) {
        final ShipFrame frame = ShipFrame.of(controller);
        final Level level = controller.getLevel();
        if (frame == null || level == null) {
            return EMPTY;
        }
        final Map<BlockPos, String> names = controller.bridge().names();
        final List<Part> parts = new ArrayList<>();
        for (final ShipScan.Found found : controller.found()) {
            final String name = names.get(found.pos());
            if (name != null && !found.blockEntity().isRemoved()) {
                parts.add(part(name, found.pos(), found.blockEntity(), found.peripheral(), frame, names, level));
            }
        }
        return new ShipParts(List.copyOf(parts));
    }

    private static Part part(final String name, final BlockPos pos, final BlockEntity be, final IPeripheral peripheral,
                             final ShipFrame frame, final Map<BlockPos, String> names, final Level level) {
        final BlockState state = be.getBlockState();
        final String id = KineticReadback.idOf(pos);
        final String type = peripheral.getType();
        final String zone = frame.zone(pos);
        final Thrust.Geometry geometry = Thrust.of(state, be);
        final Direction facing = geometry != null ? geometry.faces() : faces(state);
        final String faces = facing == null ? null : frame.side(facing);
        final String driver = be instanceof final KineticBlockEntity kinetic ? driverOf(kinetic, names, level) : null;

        final Map<String, Object> record = new LinkedHashMap<>();
        record.put("name", name);
        record.put("type", type);
        record.put("block", BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString());
        record.put("id", id);
        record.put("zone", zone);
        record.put("offset", Collections.unmodifiableMap(frame.offset(pos)));
        if (faces != null) {
            record.put("faces", faces);
        }
        final Set<String> push = new HashSet<>();
        if (geometry != null) {
            final List<Map<String, Object>> thrust = new ArrayList<>();
            for (final Thrust.Nozzle n : geometry.nozzles()) {
                final String side = frame.side(n.push());
                push.add(side);
                final Map<String, Object> entry = new LinkedHashMap<>();
                entry.put("nozzle", n.nozzle());
                entry.put("push", side);
                if (n.reversible()) {
                    // a propeller pushes either way along its axis, with its spin
                    push.add(frame.side(n.push().getOpposite()));
                    entry.put("reversible", true);
                }
                if (n.vectored()) {
                    entry.put("vectored", true);
                }
                thrust.add(Collections.unmodifiableMap(entry));
            }
            record.put("thrust", List.copyOf(thrust));
        }
        if (driver != null) {
            record.put("driver", driver);
        }
        final Set<String> types = new HashSet<>(peripheral.getAdditionalTypes());
        types.add(type);
        return new Part(name, id, ShipBridge.handleType(type), Set.copyOf(types), zone, faces, Set.copyOf(push), driver,
                Collections.unmodifiableMap(record));
    }

    /**
     * What drives a kinetic block: following its source back through blocks the bridge doesn't
     * list, the first listed part (its handle) or else the source at the end of the line (its
     * drivetrain id); null if nothing drives it.
     */
    private static @Nullable String driverOf(final KineticBlockEntity start, final Map<BlockPos, String> names, final Level level) {
        BlockPos cursor = start.source;
        for (int i = 0; i < MAX_WALK && cursor != null; i++) {
            final String name = names.get(cursor);
            if (name != null) {
                return name;
            }
            if (!(level.getBlockEntity(cursor) instanceof final KineticBlockEntity next)
                    || next instanceof GeneratingKineticBlockEntity || next.source == null) {
                return KineticReadback.idOf(cursor);
            }
            cursor = next.source;
        }
        return null;
    }

    /** {@code types} (count per type, spelt as handles spell it) and {@code zones} (handles per zone). */
    Map<String, Object> overview() {
        return this.overview;
    }

    /**
     * The handles of the parts that match every filter given, in position order; a null filter
     * matches anything.
     *
     * @param type   a type, as its mod spells it or as handles do
     * @param zone   zone words that must all be in the part's zone
     * @param faces  the side of the ship the part points to
     * @param push   a side one of the part's nozzles pushes the ship to
     * @param driver the handle or id of what drives the part
     */
    List<String> select(final @Nullable String type, final @Nullable String zone, final @Nullable String faces,
                        final @Nullable String push, final @Nullable String driver) {
        final Set<String> words = zone == null ? Set.of() : Set.of(zone.split("_"));
        final List<String> out = new ArrayList<>();
        for (final Part p : this.parts) {
            if (type != null && !p.handleType().equals(type) && !p.types().contains(type)) {
                continue;
            }
            if (zone != null && !Set.of(p.zone().split("_")).containsAll(words)) {
                continue;
            }
            if (faces != null && !faces.equals(p.faces())) {
                continue;
            }
            if (push != null && !p.push().contains(push)) {
                continue;
            }
            if (driver != null && !driver.equals(p.driver())) {
                continue;
            }
            out.add(p.name());
        }
        return out;
    }

    /** One part's record by handle or id, or null. */
    @Nullable Map<String, Object> describe(final String key) {
        final Part p = this.byKey.get(key);
        return p == null ? null : p.record();
    }

    /** The way a block points, from its facing property; null if it has none. */
    private static @Nullable Direction faces(final BlockState state) {
        if (state.hasProperty(BlockStateProperties.FACING)) {
            return state.getValue(BlockStateProperties.FACING);
        }
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            return state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        }
        return null;
    }
}
