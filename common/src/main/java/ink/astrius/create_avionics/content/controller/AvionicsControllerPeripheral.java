package ink.astrius.create_avionics.content.controller;

import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.lua.MethodResult;
import dan200.computercraft.api.lua.ILuaContext;
import dan200.computercraft.shared.peripheral.modem.ModemState;
import dan200.computercraft.shared.peripheral.modem.wired.WiredModemLocalPeripheral;
import dan200.computercraft.shared.peripheral.modem.wired.WiredModemPeripheral;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * The ship's full-block wired modem and transponder. A computer placed against it or cabled to it
 * can reach every peripheral on the ship and on coupled train cars through
 * {@code peripheral.getNames()}. Placed directly against a computer, it also works as a wired modem
 * ({@code rednet.open} works on that side, and its type is {@code "modem"} first, then
 * {@code "avionics_controller"}). On the network, as {@code <prefix>_avionics_controller}, it only
 * has the controller methods below.
 *
 * @cc.module avionics_controller
 */
public class AvionicsControllerPeripheral extends WiredModemPeripheral {

    private final AvionicsControllerBlockEntity blockEntity;

    public AvionicsControllerPeripheral(final AvionicsControllerBlockEntity blockEntity) {
        // The controller shares no block of its own, so its local peripheral is always empty
        super(new ModemState(), blockEntity.bridge(), new WiredModemLocalPeripheral(side -> null), blockEntity);
        this.blockEntity = blockEntity;
    }

    /** The controller's peripheral type: second to {@code modem} here, the only one on the network. */
    public static final String TYPE = "avionics_controller";

    /**
     * A modem first, so {@code rednet.open} takes the controller a computer is placed against
     * (rednet checks only the first type); then a controller and a peripheral hub, which
     * {@code peripheral.find("avionics_controller")} and {@code peripheral.getNames()} go by.
     */
    @Override
    public Set<String> getAdditionalTypes() {
        return Set.of(TYPE, "peripheral_hub");
    }

    @Override
    public Vec3 getPosition() {
        return Vec3.atCenterOf(this.blockEntity.getBlockPos());
    }

    /**
     * Read or switch the ship's transponder. While it is on, radars that hit the ship read its
     * name. While it is off, the ship shows up as an unidentified contact. Switching one controller
     * switches every controller on the ship and on any coupled cars.
     *
     * @param on Nothing to read it; true to transmit, false for radio silence.
     * @return {@code true} if the transponder is on.
     * @throws LuaException If the switch can't be made.
     * @cc.tparam [opt] boolean on {@code true} to transmit, {@code false} for radio silence.
     */
    @LuaFunction
    public final MethodResult transponder(final ILuaContext context, final Optional<Boolean> on) throws LuaException {
        if (on.isEmpty()) {
            return MethodResult.of(this.blockEntity.transponderOn());
        }
        final boolean value = on.get();
        return context.executeMainThreadTask(() -> {
            this.blockEntity.setShipTransponder(value);
            return new Object[]{value};
        });
    }

    /**
     * Removed in the next release.
     *
     * @deprecated Use {@code transponder()}.
     */
    @Deprecated(forRemoval = true)
    @LuaFunction
    public final boolean isTransponderOn() {
        return this.blockEntity.transponderOn();
    }

    /**
     * Removed in the next release.
     *
     * @param on
     * @deprecated Use {@code transponder(on)}.
     */
    @Deprecated(forRemoval = true)
    @LuaFunction(mainThread = true)
    public final void setTransponder(final boolean on) {
        this.blockEntity.setShipTransponder(on);
    }

    /**
     * The cars of the train from front to back, where front is this car's bow. A standalone ship
     * counts as one car. On the ground, the list is empty. Readings are at most two seconds old.
     * <p>
     * Each car has:
     * <ul>
     *   <li>{@code prefix}: what its peripheral names start with ({@code "ship"}, its nameplate
     *       name, or {@code "train_wagon_<n>"}).</li>
     *   <li>{@code name}: its nameplate name, if it has one.</li>
     *   <li>{@code number}: its place from the front, starting at {@code 1}.</li>
     *   <li>{@code id}: the car's id.</li>
     *   <li>{@code reversed}: {@code true} if it faces the other way.</li>
     *   <li>{@code joints}: sub-levels carried on this car's joints (like a hinge arm or bearing
     *       head), nearest the car first, if any. Each entry has {@code prefix} (like
     *       {@code "<car>_hinge_1"}), {@code joint} (the joint block, like {@code "hinge"}),
     *       {@code carriedBy} (prefix of the sub-level the joint sits on), {@code jointId}, and
     *       {@code id}.</li>
     * </ul>
     */
    @LuaFunction
    public final List<Map<String, Object>> cars() {
        final List<Map<String, Object>> out = new ArrayList<>();
        final List<Car> consist = this.consist();
        for (int i = 0; i < consist.size(); i++) {
            out.add(entry(consist.get(i), i + 1));
        }
        return out;
    }

    /**
     * One car of the train or one sub-level carried on a joint, at most two seconds old. For a car,
     * this has the same fields as {@link #cars}. For a joint sub-level, it is that joint's table
     * with {@code car} set to its car's prefix. {@code nil} if nothing matches.
     *
     * @param key A number, counting cars from the head of the train ({@code 1} is the front car, as
     * {@link #cars} orders them); or a car's prefix ({@code "train_wagon_2"}), its nameplate name
     * ({@code "Dining Car"}), or its {@code id}; or a joint's prefix ({@code "ship_hinge_1"}) or
     * {@code id}.
     * @throws LuaException If the key is neither a number nor a string.
     * @cc.tparam number|string key Place from the front ({@code 1} is first), prefix, nameplate
     * name, or id.
     */
    @LuaFunction
    public final @Nullable Map<String, Object> car(final Object key) throws LuaException {
        final List<Car> consist = this.consist();
        if (key instanceof final Number n) {
            final int i = n.intValue();
            return i >= 1 && i <= consist.size() && i == n.doubleValue() ? entry(consist.get(i - 1), i) : null;
        }
        if (!(key instanceof final String s)) {
            throw new LuaException("car: the key must be a number or a string");
        }
        for (int i = 0; i < consist.size(); i++) {
            final Car c = consist.get(i);
            if (c.parts().isCar(s) || c.id().toString().equals(s)) {
                return entry(c, i + 1);
            }
            for (final Map<String, Object> joint : c.parts().joints()) {
                if (s.equals(joint.get("prefix")) || s.equals(joint.get("id"))) {
                    final Map<String, Object> out = new LinkedHashMap<>(joint);
                    out.put("car", c.parts().car());
                    return out;
                }
            }
        }
        return null;
    }

    /** A car's table for Lua, with its place from the head. */
    private static Map<String, Object> entry(final Car car, final int number) {
        final Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("number", number);
        entry.put("prefix", car.parts().car());
        if (car.parts().carName() != null) {
            entry.put("name", car.parts().carName());
        }
        entry.put("id", car.id().toString());
        entry.put("reversed", car.reversed());
        if (!car.parts().joints().isEmpty()) {
            entry.put("joints", car.parts().joints());
        }
        return entry;
    }

    /**
     * The {@code car} key of a filter as the prefix it means: a number counts cars from the head,
     * an id names a car or a joint's sub-level; a prefix or a nameplate name passes as it is.
     */
    private @Nullable String carKey(final Map<?, ?> filter, final String method, final List<Car> consist) throws LuaException {
        final Object value = filter.get("car");
        if (value == null) {
            return null;
        }
        if (value instanceof final Number n) {
            final int i = n.intValue();
            if (i < 1 || i > consist.size() || i != n.doubleValue()) {
                throw new LuaException(method + ": no car " + n + " (the train has " + consist.size() + ")");
            }
            return consist.get(i - 1).parts().car();
        }
        if (!(value instanceof final String s)) {
            throw new LuaException(method + ": car must be a number or a string");
        }
        for (final Car c : consist) {
            if (c.id().toString().equals(s)) {
                return c.parts().car();
            }
            for (final Map<String, Object> joint : c.parts().joints()) {
                if (s.equals(joint.get("id"))) {
                    return (String) joint.get("prefix");
                }
            }
        }
        return s;
    }

    /** A car of this controller's consist, front to back, with its parts as of its last scan. */
    private record Car(UUID id, boolean reversed, ShipParts parts, AvionicsControllerBlockEntity leader) {
    }

    /**
     * The cars of this controller's consist, front to back from this car's bow, each read from its
     * publishing controller's snapshot. A ship that isn't a rail car is a consist of one. Safe
     * from any thread.
     */
    private List<Car> consist() {
        final UUID ship = this.blockEntity.ship();
        if (ship == null) {
            return List.of();
        }
        final List<Car> out = new ArrayList<>();
        for (final ShipControllers.Placed placed : ShipControllers.ordered(ship)) {
            final List<AvionicsControllerBlockEntity> on = ShipControllers.on(placed.car().ship());
            if (!on.isEmpty()) {
                out.add(new Car(placed.car().ship(), placed.reversed(), on.get(0).parts(), on.get(0)));
            }
        }
        if (out.isEmpty()) {
            out.add(new Car(ship, false, this.blockEntity.parts(), this.blockEntity));
        }
        return out;
    }

    /**
     * Parts on the ship or train that match every key in {@code filter}, or all parts if omitted.
     * Results are ordered car by car from front to back, then by position within each car. Readings
     * are at most two seconds old.
     * <p>
     * Sides are {@code "fore"}, {@code "aft"}, {@code "port"}, {@code "starboard"}, {@code "up"},
     * and {@code "down"} relative to the part's own car's bow.
     * <p>
     * Filter keys:
     * <ul>
     *   <li>{@code name}, {@code id}: one part by peripheral name or drivetrain id.</li>
     *   <li>{@code car}: one car or joint sub-level by number from the front ({@code 1}), prefix
     *       ({@code "train_wagon_1"}, {@code "train_wagon_1_hinge_1"}), nameplate name
     *       ({@code "Dining Car"}), or id, as {@link #car} takes them.</li>
     *   <li>{@code type}: peripheral type with or without namespace ({@code "create:clutch"} or
     *       {@code "clutch"}), or {@code "wing"}.</li>
     *   <li>{@code zone}: zone words that must all appear in the part's zone. {@code "aft"} matches
     *       {@code "aft"}, {@code "aft_port"}, and {@code "aft_starboard"}. {@code "port"} matches
     *       the whole port side. {@code "centre"} matches only the middle.</li>
     *   <li>{@code faces}: side of the ship the part points toward (facing for sensors, radars, and
     *       connectors, or mounting face for thrusters).</li>
     *   <li>{@code push}: side one of the part's nozzles pushes the ship toward. Propellers match
     *       both ends of their axis.</li>
     *   <li>{@code driver}: peripheral name or drivetrain id of what drives the part.</li>
     *   <li>{@code near}: a part's name or drivetrain id. Picks other parts on the same car or arm,
     *       sorted nearest first, and adds {@code near} to each ({@code fore}, {@code starboard},
     *       {@code up}, and straight-line {@code distance} in blocks from that part).</li>
     * </ul>
     * <p>
     * Each part has:
     * <ul>
     *   <li>{@code name}: peripheral name for {@code peripheral.wrap}.</li>
     *   <li>{@code car}: prefix of its car or joint sub-level.</li>
     *   <li>{@code type}: peripheral type.</li>
     *   <li>{@code block}: block id.</li>
     *   <li>{@code id}: drivetrain id.</li>
     *   <li>{@code zone}: where it sits on the car.</li>
     *   <li>{@code offset}: blocks from its car's center of mass ({@code fore}, {@code starboard},
     *       and {@code up}, negative for aft, port, and down).</li>
     *   <li>{@code faces}: side it points toward, if applicable.</li>
     *   <li>{@code driver}: peripheral name of the first listed part upstream in the drivetrain
     *       (skipping unlisted shafts and gearboxes), or the drivetrain id of the source at the end
     *       if unlisted.</li>
     *   <li>{@code thrust}: list of nozzles for parts that push (Aeronautics propellers and Create
     *       Propulsion thrusters and RCS thrusters; for multi-block thrusters, only the controller
     *       block has {@code thrust}). Each entry has {@code nozzle} (index used by the peripheral,
     *       {@code 0} if it has one line of thrust), {@code push} (side it pushes toward, or while
     *       {@code getThrust} is positive for a propeller), {@code reversible} ({@code true} if it
     *       can push the other way), and {@code vectored} ({@code true} if it tilts in flight, like
     *       a vector thruster or gyroscopic propeller).</li>
     * </ul>
     * <p>
     * {@code type = "wing"} lists wings instead (touching Create sails or Simulated symmetric sails
     * that face the same way, grouped as one wing). Wings are left out unless you filter by
     * {@code type = "wing"} or a wing's {@code id}. A wing has no {@code name}. It has {@code id},
     * {@code car}, {@code offset} (its middle), {@code zone}, {@code area} in blocks, {@code faces}
     * (the side it lifts toward), {@code lift} (lift in pN per m/s of airflow along it at sea
     * level, {@code 0} for symmetric sails), {@code drag} (drag in pN per m/s against motion
     * through its face at sea level), and, on a flap or rudder, {@code bearing} (the peripheral
     * name of what turns it, with {@code offset} and {@code faces} taken at the bearing's starting
     * angle).
     *
     * @param filter A table with any of {@code name}, {@code id}, {@code car}, {@code type},
     * {@code zone}, {@code faces}, {@code push}, {@code driver} and {@code near}.
     * @throws LuaException If the filter has an unknown key, a non-string value, or a {@code near}
     * name that matches no part.
     * @cc.tparam [opt] table filter Any of {@code name}, {@code id}, {@code car}, {@code type},
     * {@code zone}, {@code faces}, {@code push}, {@code driver}, and {@code near}.
     */
    @LuaFunction
    public final List<Map<String, Object>> parts(final Optional<Map<?, ?>> filter) throws LuaException {
        final Map<?, ?> f = filter.orElse(Map.of());
        keys(f, PART_KEYS, "parts");
        final ShipParts.Filter query = new ShipParts.Filter(text(f, "name", "parts"), text(f, "id", "parts"),
                text(f, "type", "parts"), text(f, "zone", "parts"), text(f, "faces", "parts"),
                text(f, "push", "parts"), text(f, "driver", "parts"));
        final List<Car> consist = this.consist();
        final String car = this.carKey(f, "parts", consist);
        final List<Map<String, Object>> out = new ArrayList<>();
        for (final Car c : consist) {
            if (car == null || c.parts().hasCar(car)) {
                out.addAll(c.parts().parts(query, car));
            }
        }
        final String near = text(f, "near", "parts");
        return near == null ? out : near(out, anchor(near, consist));
    }

    private static final Set<String> PART_KEYS = Set.of("name", "id", "car", "type", "zone", "faces", "push", "driver", "near");

    /** The part a {@code near} filter names, by its name or else its drivetrain id. */
    private static Map<String, Object> anchor(final String key, final List<Car> consist) throws LuaException {
        final ShipParts.Filter byName = new ShipParts.Filter(key, null, null, null, null, null, null);
        final ShipParts.Filter byId = new ShipParts.Filter(null, key, null, null, null, null, null);
        for (final ShipParts.Filter by : List.of(byName, byId)) {
            for (final Car c : consist) {
                final List<Map<String, Object>> found = c.parts().parts(by, null);
                if (!found.isEmpty()) {
                    return found.get(0);
                }
            }
        }
        throw new LuaException("parts: near: no part " + key);
    }

    /**
     * The parts on the anchor's car or arm, without the anchor, nearest first, each with its
     * offset from the anchor ({@code near}) and its distance. Offsets on one sub-level share a
     * frame, so the difference of two is in that car's terms too.
     */
    private static List<Map<String, Object>> near(final List<Map<String, Object>> parts, final Map<String, Object> anchor) {
        final Map<?, ?> from = (Map<?, ?>) anchor.get("offset");
        final List<Map<String, Object>> out = new ArrayList<>();
        for (final Map<String, Object> part : parts) {
            if (!part.get("car").equals(anchor.get("car")) || part.get("id").equals(anchor.get("id"))) {
                continue;
            }
            final Map<?, ?> at = (Map<?, ?>) part.get("offset");
            final Map<String, Object> offset = new LinkedHashMap<>();
            double squared = 0;
            for (final String axis : List.of("fore", "starboard", "up")) {
                final double d = (Double) at.get(axis) - (Double) from.get(axis);
                offset.put(axis, d);
                squared += d * d;
            }
            final Map<String, Object> record = new LinkedHashMap<>(part);
            record.put("near", offset);
            record.put("distance", Math.sqrt(squared));
            out.add(record);
        }
        out.sort(Comparator.comparingDouble(r -> (Double) r.get("distance")));
        return out;
    }
    private static final Set<String> DRIVETRAIN_KEYS = Set.of("id", "car", "block");

    private static void keys(final Map<?, ?> filter, final Set<String> known, final String method) throws LuaException {
        for (final Object key : filter.keySet()) {
            if (!(key instanceof String) || !known.contains(key)) {
                throw new LuaException(method + ": unknown key " + key + " (known: " + String.join(", ", known.stream().sorted().toList()) + ")");
            }
        }
    }

    private static @Nullable String text(final Map<?, ?> filter, final String key, final String method) throws LuaException {
        final Object value = filter.get(key);
        if (value == null) {
            return null;
        }
        if (!(value instanceof final String s)) {
            throw new LuaException(method + ": " + key + " must be a string");
        }
        return s;
    }

    /**
     * Kinetic blocks on the ship or train, read live. Includes shafts, cogwheels, and gearboxes
     * that are left out of {@code peripheral.getNames()}, so you can trace {@code sourceId} from
     * any block back to what drives it. A stopped block has no {@code sourceId}, though
     * {@code links} still lists what it connects to. Empty on the ground.
     * <p>
     * Filter keys:
     * <ul>
     *   <li>{@code id}: one drivetrain id (from {@code getSelfId} or {@code getSourceId}) or a list
     *       of them. Results follow the list's order and skip ids not on this ship or train.</li>
     *   <li>{@code car}: a number from the front, prefix, nameplate name, or id, as {@link #parts}
     *       takes it.</li>
     *   <li>{@code block}: a block id, such as {@code "create:shaft"}.</li>
     * </ul>
     * <p>
     * Each block has:
     * <ul>
     *   <li>{@code id}: drivetrain id.</li>
     *   <li>{@code block}: block id.</li>
     *   <li>{@code car}: prefix of its car or joint sub-level.</li>
     *   <li>{@code kind}: {@code "generator"}, {@code "split_shaft"}, {@code "consumer"}, or
     *       {@code "passthrough"}. Create marks every bearing as a {@code "generator"} like a
     *       windmill, so check {@code stressContribution > 0} to find real power sources.</li>
     *   <li>{@code speed}: rotation speed in RPM.</li>
     *   <li>{@code hasSource}: {@code true} if driven by a source.</li>
     *   <li>{@code overstressed}: {@code true} if the network is overstressed.</li>
     *   <li>{@code stressImpact}, {@code stressContribution}: stress per RPM.</li>
     *   <li>{@code sourceId}, {@code networkId}, {@code subnetworkAnchorId}: network ids, when
     *       present.</li>
     *   <li>{@code links}: list of drivetrain ids of connected blocks, turning or stopped, even
     *       across a disengaged clutch.</li>
     *   <li>{@code name}: peripheral name, if the block has one.</li>
     * </ul>
     *
     * @param filter A table with any of {@code id}, {@code car} and {@code block}.
     * @throws LuaException If the filter has an unknown key or a value of the wrong type.
     * @cc.tparam [opt] table filter Any of {@code id} (a string or list of strings), {@code car},
     * and {@code block}.
     */
    @LuaFunction(mainThread = true)
    public final List<Map<String, Object>> drivetrain(final Optional<Map<?, ?>> filter) throws LuaException {
        final Map<?, ?> f = filter.orElse(Map.of());
        keys(f, DRIVETRAIN_KEYS, "drivetrain");
        final List<Car> consist = this.consist();
        final String car = this.carKey(f, "drivetrain", consist);
        final String block = text(f, "block", "drivetrain");
        final List<Car> cars = new ArrayList<>();
        for (final Car c : consist) {
            if (car == null || c.parts().hasCar(car)) {
                cars.add(c);
            }
        }
        final List<Map<String, Object>> out = new ArrayList<>();
        final Object ids = f.get("id");
        if (ids != null) {
            for (final String id : ids instanceof final String one ? List.of(one) : list(ids, "drivetrain")) {
                final Map<String, Object> entry = kinetic(cars, id);
                if (entry != null && (block == null || block.equals(entry.get("block")))) {
                    out.add(entry);
                }
            }
            return out;
        }
        for (final Car c : cars) {
            for (final Map<String, Object> entry : Drivetrain.all(c.leader())) {
                if ((block == null || block.equals(entry.get("block"))) && c.parts().onCar(car, (String) entry.get("car"))) {
                    out.add(entry);
                }
            }
        }
        return out;
    }

    /** A kinetic block anywhere on the consist, by id; ids are plot positions, so one car holds it. */
    private static @Nullable Map<String, Object> kinetic(final List<Car> cars, final String id) {
        for (final Car c : cars) {
            final Map<String, Object> entry = Drivetrain.one(c.leader(), id);
            if (entry != null) {
                return entry;
            }
        }
        return null;
    }

    /** The strings in a Lua list ({1 = "a", 2 = "b"}), in order. */
    private static List<String> list(final Object value, final String method) throws LuaException {
        if (!(value instanceof final Map<?, ?> table)) {
            throw new LuaException(method + ": expected a string or a list of strings");
        }
        final List<String> out = new ArrayList<>();
        for (int i = 1; i <= table.size(); i++) {
            if (!(table.get((double) i) instanceof final String s)) {
                throw new LuaException(method + ": expected a list of strings");
            }
            out.add(s);
        }
        return out;
    }
}
