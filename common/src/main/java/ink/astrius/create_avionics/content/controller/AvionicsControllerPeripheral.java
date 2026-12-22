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
 * The avionics controller: the ship's own full-block wired modem, plus its transponder. A computer
 * placed against the controller, or cabled to it, reaches every peripheral on the ship through
 * {@code peripheral.getNames()}. Placed against it, the computer also has the controller as its
 * modem: the usual wired modem methods ({@code getNamesRemote}, {@code callRemote}, {@code open},
 * {@code transmit}...), and {@code rednet.open} on that side, so rednet reaches every computer on
 * the ship and on every car coupled to it. Its type is {@code modem} first, then
 * {@code avionics_controller}; on the network, as {@code <prefix>_avionics_controller}, it is an
 * {@code avionics_controller} only, without the modem methods.
 * <p>
 * The transponder is the ship's: switching any controller switches every controller on that ship,
 * and on every car coupled to it.
 * While it is on, a radar that hits this ship reads its name; while it is off, the ship shows up
 * as an unidentified contact.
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
     * Read or switch the transponder. The transponder is the ship's, and a train's: switching it
     * switches every controller on every coupled car. While it is on, a radar that hits the ship
     * reads its name; while it is off, the ship shows up as an unidentified contact.
     *
     * @param on Nothing to read it; true to transmit, false for radio silence.
     * @return Whether it is on, after switching. Reading costs no tick; switching waits for the next one.
     * @throws LuaException If the switch can't be made.
     * @cc.tparam [opt] boolean on True to transmit, false for radio silence.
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
     * Check whether the transponder is on. Deprecated: use {@link #transponder} with no argument.
     * Kept for scripts written for 0.7.0, and removed in the next release.
     *
     * @return True if it is transmitting.
     * @deprecated Use {@code transponder()}.
     */
    @Deprecated(forRemoval = true)
    @LuaFunction
    public final boolean isTransponderOn() {
        return this.blockEntity.transponderOn();
    }

    /**
     * Switch the transponder on or off. Deprecated: use {@link #transponder} with an argument.
     * Kept for scripts written for 0.7.0, and removed in the next release.
     *
     * @param on True to transmit, false for radio silence.
     * @deprecated Use {@code transponder(on)}.
     */
    @Deprecated(forRemoval = true)
    @LuaFunction(mainThread = true)
    public final void setTransponder(final boolean on) {
        this.blockEntity.setShipTransponder(on);
    }

    /**
     * List the cars of the train front to back, front being this car's bow end; a ship that isn't
     * a rail car is one car. As of each controller's last scan (at most two seconds ago); costs no
     * tick.
     *
     * @return A list of cars, each with {@code prefix} (what its parts' names start with:
     * {@code ship}, its nameplate name, or {@code train_wagon_<n>}), {@code name} if it has a nameplate,
     * {@code number} (its place from the head, {@code 1} at the front), {@code id}, {@code reversed} if it faces
     * the other way, and {@code joints} if joints on it
     * carry sub-levels of their own (a hinge's arm, a bearing's head): each with {@code prefix}
     * (its parts' names start with it, {@code <car>_hinge_1}), {@code joint} (the joint's block,
     * {@code hinge}), {@code carriedBy} (the prefix of the sub-level the joint is on),
     * {@code jointId} and {@code id}, nearest the car first. Empty on the ground.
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
     * Find one car of the train, or one sub-level a car's joints carry. As of each controller's
     * last scan; costs no tick.
     *
     * @param key A number, counting cars from the head of the train ({@code 1} is the front car,
     * as {@link #cars} orders them); or a car's prefix ({@code "train_wagon_2"}), its nameplate name
     * ({@code "Dining Car"}), or its {@code id}; or a joint's prefix ({@code "ship_hinge_1"}) or
     * {@code id}.
     * @return The car's table as {@link #cars} gives it, with {@code number}, its place from the
     * head; for a joint's sub-level, the joint's table with {@code car}, the prefix of the car it is
     * on. Nil if nothing on the train matches.
     * @throws LuaException If the key is neither a number nor a string.
     * @cc.tparam number|string key A place from the head, a prefix, a nameplate name or an id.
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
     * List the parts of the ship, or of every car of the train, that match a filter. As of each
     * controller's last scan (at most two seconds ago); costs no tick however many parts match.
     * Every key given must match; with no filter, every part.
     * <ul>
     *   <li>{@code name}, {@code id}: one part, by its name or its drivetrain id.</li>
     *   <li>{@code car}: one car or one sub-level a joint carries: a number from the head of the
     *   train ({@code 1}), a prefix ({@code "train_wagon_1"}, {@code "train_wagon_1_hinge_1"}), a nameplate name
     *   ({@code "Dining Car"}) or an id, as {@link #car} takes them.</li>
     *   <li>{@code type}: the peripheral type, as its mod spells it ({@code "create:clutch"}) or
     *   as names do ({@code "clutch"}).</li>
     *   <li>{@code zone}: zone words that must all be in the part's zone: {@code "aft"} picks
     *   {@code aft}, {@code aft_port} and {@code aft_starboard}, {@code "port"} the whole port
     *   side, {@code "centre"} the middle only.</li>
     *   <li>{@code faces}: the side of the ship the part points to: sensors, radars and
     *   connectors by the way they face, thrusters by the face they stand on.</li>
     *   <li>{@code push}: a side one of the part's nozzles pushes the ship to; a propeller, which
     *   pushes either way along its axis with its spin, matches both ends of it.</li>
     *   <li>{@code driver}: the name (or drivetrain id) of what drives the part.</li>
     *   <li>{@code near}: a part's name or drivetrain id. Picks the other parts on the same car or
     *   arm as that part, nearest first, and gives each {@code near}: blocks from that part,
     *   {@code fore}, {@code starboard} and {@code up}, and {@code distance}, the straight-line
     *   distance.</li>
     * </ul>
     * Sides are {@code "fore"}, {@code "aft"}, {@code "port"}, {@code "starboard"}, {@code "up"}
     * and {@code "down"}, from the part's own car's bow.
     * <p>
     * A part's table has {@code name} (what {@code peripheral.wrap} takes), {@code car},
     * {@code type}, {@code block}, {@code id} (its drivetrain id), {@code zone}, and
     * {@code offset}: blocks from its car's centre of mass along that car, {@code fore},
     * {@code starboard} and {@code up}, negative for aft, port and down. Parts that point
     * somewhere have {@code faces}. Parts that push have {@code thrust}, a list of their nozzles
     * with the number the part's own peripheral uses for each ({@code nozzle}, 0 for a part with
     * one line of thrust), the side it pushes the ship to ({@code push}; for a propeller, while its
     * {@code getThrust} is positive), {@code reversible} if it
     * can push the other way too (a propeller, while its thrust is negative) and {@code vectored} if it tilts in
     * flight (a vector thruster, a gyroscopic propeller); known for Aeronautics' propellers and
     * Create Propulsion's thrusters and RCS thrusters, and only the controller block of a
     * multi-block thruster pushes. Parts driven by something have {@code driver}: the name of the
     * first listed part up the drivetrain, through shafts and gearboxes the bridge doesn't list,
     * or the drivetrain id of the source at its end if that isn't listed.
     * <p>
     * {@code type = "wing"} lists what air acts on instead: Create's sails and Simulated's symmetric
     * sails, those that touch and face the same way as one wing. A wing is no peripheral, so it has no
     * {@code name}, and the list leaves wings out unless asked for them or for one's {@code id}. It has
     * {@code offset} (its middle) and {@code zone}; {@code area} in blocks; {@code faces}, the side it
     * lifts towards; {@code lift}, the force in pN it lifts with per m/s of air along it, 0 for a
     * symmetric sail; {@code drag}, the force against its motion through its own face per m/s, both at
     * sea level pressure; and, on a flap or rudder, {@code bearing}: the name of what turns it. A flap's
     * place and facing are those at the bearing's starting angle.
     *
     * @param filter A table with any of {@code name}, {@code id}, {@code car}, {@code type},
     *               {@code zone}, {@code faces}, {@code push}, {@code driver} and {@code near}.
     * @return A list of parts, car by car front to back, and by position within a car; with
     * {@code near}, nearest first.
     * @throws LuaException If the filter has another key, a value that isn't a string, or a
     * {@code near} that names no part.
     * @cc.tparam [opt] table filter Any of {@code name}, {@code id}, {@code car}, {@code type},
     * {@code zone}, {@code faces}, {@code push}, {@code driver} and {@code near}.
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
     * List kinetic blocks of the ship or train, read live: shafts, cogwheels and gearboxes as
     * well as engines, propellers and everything else that turns. The bridge leaves transmission
     * out of {@code peripheral.getNames()}; this is how a program sees the whole drivetrain, and
     * follows {@code sourceId} from any block back to what drives it. A block at rest has no
     * source; {@code links} tells what it is joined to all the same. Waits for the next tick, once
     * however many blocks are read, and computers that ask in the same tick share one reading.
     * <ul>
     *   <li>{@code id}: one drivetrain id, as the kinetic methods give it ({@code getSelfId},
     *   {@code getSourceId}), or a list of them; the result follows their order.</li>
     *   <li>{@code car}: as for {@link #parts}: a number from the head, a prefix, a nameplate name or an id.</li>
     *   <li>{@code block}: a block id, such as {@code "create:shaft"}.</li>
     * </ul>
     * A block's table has {@code id}; {@code block}; {@code car}; {@code kind}
     * ({@code "generator"}, {@code "split_shaft"}, {@code "consumer"} or {@code "passthrough"}; Create
     * counts every bearing as a generator, as windmills are, so look for a {@code stressContribution}
     * above 0 too);
     * {@code speed} in RPM; {@code hasSource}; {@code overstressed}; {@code stressImpact} and
     * {@code stressContribution} (both per RPM); {@code sourceId}, {@code networkId} and
     * {@code subnetworkAnchorId} where the block has them; {@code links}, a list of the ids of the
     * blocks it is joined to, turning or not, also through a clutch that is disengaged; and
     * {@code name}, if the bridge lists the block.
     *
     * @param filter A table with any of {@code id}, {@code car} and {@code block}.
     * @return A list of blocks, car by car and by position, or in the order of the ids asked for;
     * ids not on this ship or train are left out. Empty on the ground.
     * @throws LuaException If the filter has another key, or a value of the wrong kind.
     * @cc.tparam [opt] table filter Any of {@code id} (a string or a list of strings), {@code car} and {@code block}.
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
