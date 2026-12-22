package ink.astrius.create_avionics.content.controller;

import com.simibubi.create.content.contraptions.bearing.MechanicalBearingBlockEntity;
import com.simibubi.create.content.kinetics.base.GeneratingKineticBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import dan200.computercraft.api.peripheral.IPeripheral;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.SubLevel;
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
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.UUID;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * What the controller knows about the parts of its ship, as of its last scan: every bridged part's
 * handle, type, zone, offset from the centre of mass, the side it faces, its nozzles and what drives
 * it. Built on the server thread each scan and never changed after, so computers read it from their
 * own thread without waiting for a tick. None of it changes unless someone builds, except the
 * offset, which follows the centre of mass as cargo moves.
 */
public final class ShipParts {

    static final ShipParts EMPTY = new ShipParts(ShipBridge.SHIP_PREFIX, null, List.of(), List.of());

    private static final int MAX_WALK = 256;

    /** The type of a wing. Wings can't be wrapped, so only a filter that asks for them gets them. */
    private static final String WING = "wing";

    /** One part: what {@link #parts} filters on, and the record it hands to Lua. */
    private record Part(@Nullable String name, String car, String id, String handleType, Set<String> types, String zone,
                        @Nullable String faces, Set<String> push, @Nullable String driver, Map<String, Object> record) {
    }

    private final String car;
    private final @Nullable String carName;
    private final List<Part> parts;
    /** The sub-levels the car's joints carry, nearest first, as {@link #joints} hands them to Lua. */
    private final List<Map<String, Object>> joints;

    private ShipParts(final String car, final @Nullable String carName, final List<Part> parts,
                      final List<Map<String, Object>> joints) {
        this.car = car;
        this.carName = carName;
        this.parts = parts;
        this.joints = joints;
    }

    /** Read the controller's ship from its last scan and the bridge's names. Server thread only. */
    static ShipParts build(final AvionicsControllerBlockEntity controller) {
        final ShipFrame frame = ShipFrame.of(controller);
        final Level level = controller.getLevel();
        if (frame == null || level == null) {
            return EMPTY;
        }
        final Map<BlockPos, String> names = controller.bridge().names();
        final String car = controller.bridge().prefix();
        final ShipControllers.Car record = controller.ship() == null ? null : ShipControllers.carOf(controller.ship());
        // Parts on a sub-level a joint carries go by its prefix and are measured in its own frame
        final Map<UUID, ShipScan.Body> bodies = new HashMap<>();
        controller.bodies().forEach(b -> bodies.put(b.id(), b));
        final Map<UUID, ShipFrame> frames = new HashMap<>();
        final List<Part> parts = new ArrayList<>();
        for (final ShipScan.Found found : controller.found()) {
            final String name = names.get(found.pos());
            if (name == null || found.blockEntity().isRemoved()) {
                continue;
            }
            final ShipScan.Body body = bodies.get(found.body());
            ShipFrame on = frame;
            String partCar = car;
            if (body != null && body.joint() != null) {
                on = frames.computeIfAbsent(found.body(), id -> ShipFrame.of(controller.forward(), ShipScan.shipOf(found.blockEntity()), body.bounds()));
                partCar = body.prefix();
            }
            parts.add(part(name, partCar, found.pos(), found.blockEntity(), found.peripheral(), on, names, level));
        }
        final SubLevelContainer container = SubLevelContainer.getContainer(level);
        for (final ShipScan.Body body : controller.bodies()) {
            final SubLevel on = container == null ? null : container.getSubLevel(body.id());
            if (on == null || on.isRemoved()) {
                continue;
            }
            final ShipFrame wingFrame = body.joint() == null ? frame
                    : frames.computeIfAbsent(body.id(), id -> ShipFrame.of(controller.forward(), on, body.bounds()));
            final String bearing = body.jointPos() == null ? null : names.get(body.jointPos());
            Wings.on(on).forEach(wing -> parts.add(wing(wing, body.joint() == null ? car : body.prefix(), bearing, wingFrame)));
        }
        for (final ShipScan.Found found : controller.found()) {
            if (found.blockEntity() instanceof final MechanicalBearingBlockEntity bearing && !bearing.isRemoved()) {
                final ShipScan.Body body = bodies.get(found.body());
                final boolean carried = body != null && body.joint() != null;
                final ShipFrame wingFrame = carried ? frames.getOrDefault(found.body(), frame) : frame;
                Wings.on(bearing).forEach(wing -> parts.add(wing(wing, carried ? body.prefix() : car, names.get(found.pos()), wingFrame)));
            }
        }
        final List<Map<String, Object>> joints = new ArrayList<>();
        for (final ShipScan.Body body : controller.bodies()) {
            if (body.joint() != null) {
                final Map<String, Object> entry = new LinkedHashMap<>();
                entry.put("prefix", body.prefix());
                entry.put("joint", body.joint());
                entry.put("carriedBy", body.carriedBy());
                entry.put("jointId", KineticReadback.idOf(body.jointPos()));
                entry.put("id", body.id().toString());
                joints.add(Collections.unmodifiableMap(entry));
            }
        }
        return new ShipParts(car, record == null ? null : record.name(), List.copyOf(parts), List.copyOf(joints));
    }

    private static Part part(final String name, final String car, final BlockPos pos, final BlockEntity be, final IPeripheral peripheral,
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
        record.put("car", car);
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
        return new Part(name, car, id, ShipBridge.handleType(type), Set.copyOf(types), zone, faces, Set.copyOf(push), driver,
                Collections.unmodifiableMap(record));
    }

    /** A wing's record. It is no peripheral, so it has no name; {@code bearing} is what turns it, if anything does. */
    private static Part wing(final Wings.Wing wing, final String car, final @Nullable String bearing, final ShipFrame frame) {
        final String id = KineticReadback.idOf(wing.pos());
        final String zone = frame.zone(BlockPos.containing(wing.x(), wing.y(), wing.z()));
        final String faces = frame.side(wing.faces());
        final Map<String, Object> record = new LinkedHashMap<>();
        record.put("car", car);
        record.put("type", WING);
        record.put("block", wing.block());
        record.put("id", id);
        record.put("zone", zone);
        record.put("offset", Collections.unmodifiableMap(frame.offset(wing.x(), wing.y(), wing.z())));
        record.put("faces", faces);
        record.put("area", wing.area());
        record.put("lift", wing.lift());
        record.put("drag", wing.drag());
        if (bearing != null) {
            record.put("bearing", bearing);
        }
        return new Part(null, car, id, WING, Set.of(WING), zone, faces, Set.of(), null, Collections.unmodifiableMap(record));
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

    /** The handle prefix of this vehicle: {@code ship}, a rail car's name, or {@code train_wagon_<n>}. */
    String car() {
        return this.car;
    }

    /** The vehicle's nameplate name, or null. */
    @Nullable String carName() {
        return this.carName;
    }

    /** The record of the part at a position, as {@code parts{}} gives it, or null. */
    public @Nullable Map<String, Object> at(final BlockPos pos) {
        final String id = KineticReadback.idOf(pos);
        for (final Part p : this.parts) {
            if (p.id().equals(id)) {
                return p.record();
            }
        }
        return null;
    }

    /** The sub-levels this car's joints carry, for {@code cars()}. */
    List<Map<String, Object>> joints() {
        return this.joints;
    }

    /**
     * Whether something on the sub-level with this prefix is what a {@code car} filter picks: no
     * filter, the sub-level's own prefix, or the car's nameplate name for the car body itself.
     */
    boolean onCar(final @Nullable String filter, final String prefix) {
        return filter == null || filter.equals(prefix) || prefix.equals(this.car) && this.isCar(filter);
    }

    /** Whether any sub-level of this car is what a {@code car} filter picks. */
    boolean hasCar(final String filter) {
        if (this.isCar(filter)) {
            return true;
        }
        for (final Map<String, Object> joint : this.joints) {
            if (filter.equals(joint.get("prefix"))) {
                return true;
            }
        }
        return false;
    }

    /** Whether this is the car a {@code car} filter means: its prefix, or its nameplate name as written or as a handle word. */
    boolean isCar(final String filter) {
        return filter.equals(this.car) || this.carName != null
                && (filter.equals(this.carName) || filter.equals(ShipBridge.snake(this.carName)));
    }

    /** What {@link #parts} filters on; a null field matches anything. */
    record Filter(@Nullable String name, @Nullable String id, @Nullable String type, @Nullable String zone,
                  @Nullable String faces, @Nullable String push, @Nullable String driver) {
    }

    /**
     * The records of the parts that match every filter given, in position order.
     * {@code type} matches as its mod spells it or as handles do; {@code zone} matches when
     * every word of it is in the part's zone; {@code push} when one of the part's nozzles pushes
     * the ship that way.
     */
    List<Map<String, Object>> parts(final Filter f, final @Nullable String car) {
        final Set<String> words = f.zone() == null ? Set.of() : Set.of(f.zone().split("_"));
        final List<Map<String, Object>> out = new ArrayList<>();
        for (final Part p : this.parts) {
            if (WING.equals(p.handleType()) && !WING.equals(f.type()) && f.id() == null) {
                continue;
            }
            if (!this.onCar(car, p.car())
                    || f.name() != null && !f.name().equals(p.name())
                    || f.id() != null && !f.id().equals(p.id())
                    || f.type() != null && !p.handleType().equals(f.type()) && !p.types().contains(f.type())
                    || f.zone() != null && !Set.of(p.zone().split("_")).containsAll(words)
                    || f.faces() != null && !f.faces().equals(p.faces())
                    || f.push() != null && !p.push().contains(f.push())
                    || f.driver() != null && !f.driver().equals(p.driver())) {
                continue;
            }
            out.add(p.record());
        }
        return out;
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
