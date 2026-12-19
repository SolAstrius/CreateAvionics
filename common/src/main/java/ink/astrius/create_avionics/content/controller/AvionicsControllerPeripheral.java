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
     * List the cars of the train front to back, front being this car's bow end; a ship that isn't
     * a rail car is one car. As of each controller's last scan (at most two seconds ago); costs no
     * tick.
     *
     * @return A list of cars, each with {@code prefix} (what its parts' names start with:
     * {@code ship}, its nameplate name, or {@code car_<n>}), {@code name} if it has a nameplate,
     * {@code id}, {@code reversed} if it faces the other way, and {@code joints} if joints on it
     * carry sub-levels of their own (a hinge's arm, a bearing's head): each with {@code prefix}
     * (its parts' names start with it, {@code <car>_hinge_1}), {@code joint} (the joint's block,
     * {@code hinge}), {@code carriedBy} (the prefix of the sub-level the joint is on),
     * {@code jointId} and {@code id}, nearest the car first. Empty on the ground.
     */
    @LuaFunction
    public final List<Map<String, Object>> cars() {
        final List<Map<String, Object>> out = new ArrayList<>();
        for (final Car car : this.consist()) {
            final Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("prefix", car.parts().car());
            if (car.parts().carName() != null) {
                entry.put("name", car.parts().carName());
            }
            entry.put("id", car.id().toString());
            entry.put("reversed", car.reversed());
            if (!car.parts().joints().isEmpty()) {
                entry.put("joints", car.parts().joints());
            }
            out.add(entry);
        }
        return out;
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
     *   <li>{@code car}: a car's prefix ({@code "car_1"}) or nameplate name ({@code "Dining Car"}).</li>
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
     * one line of thrust), the side it pushes the ship to ({@code push}), {@code reversible} if it
     * can push the other way too (a propeller spun backwards) and {@code vectored} if it tilts in
     * flight (a vector thruster, a gyroscopic propeller); known for Aeronautics' propellers and
     * Create Propulsion's thrusters and RCS thrusters, and only the controller block of a
     * multi-block thruster pushes. Parts driven by something have {@code driver}: the name of the
     * first listed part up the drivetrain, through shafts and gearboxes the bridge doesn't list,
     * or the drivetrain id of the source at its end if that isn't listed.
     *
     * @param filter A table with any of {@code name}, {@code id}, {@code car}, {@code type},
     *               {@code zone}, {@code faces}, {@code push} and {@code driver}.
     * @return A list of parts, car by car front to back, and by position within a car.
     * @throws LuaException If the filter has another key, or a value that isn't a string.
     * @cc.tparam [opt] table filter Any of {@code name}, {@code id}, {@code car}, {@code type},
     * {@code zone}, {@code faces}, {@code push} and {@code driver}.
     */
    @LuaFunction
    public final List<Map<String, Object>> parts(final Optional<Map<?, ?>> filter) throws LuaException {
        final Map<?, ?> f = filter.orElse(Map.of());
        keys(f, PART_KEYS, "parts");
        final ShipParts.Filter query = new ShipParts.Filter(text(f, "name", "parts"), text(f, "id", "parts"),
                text(f, "type", "parts"), text(f, "zone", "parts"), text(f, "faces", "parts"),
                text(f, "push", "parts"), text(f, "driver", "parts"));
        final String car = text(f, "car", "parts");
        final List<Map<String, Object>> out = new ArrayList<>();
        for (final Car c : this.consist()) {
            if (car == null || c.parts().hasCar(car)) {
                out.addAll(c.parts().parts(query, car));
            }
        }
        return out;
    }

    private static final Set<String> PART_KEYS = Set.of("name", "id", "car", "type", "zone", "faces", "push", "driver");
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
     * follows {@code sourceId} from any block back to what drives it. Waits for the next tick,
     * once however many blocks are read.
     * <ul>
     *   <li>{@code id}: one drivetrain id, as the kinetic methods give it ({@code getSelfId},
     *   {@code getSourceId}), or a list of them; the result follows their order.</li>
     *   <li>{@code car}: a car's prefix or nameplate name.</li>
     *   <li>{@code block}: a block id, such as {@code "create:shaft"}.</li>
     * </ul>
     * A block's table has {@code id}; {@code block}; {@code car}; {@code kind}
     * ({@code "generator"}, {@code "split_shaft"}, {@code "consumer"} or {@code "passthrough"});
     * {@code speed} in RPM; {@code hasSource}; {@code overstressed}; {@code stressImpact} and
     * {@code stressContribution}; {@code sourceId}, {@code networkId} and
     * {@code subnetworkAnchorId} where the block has them; and {@code name}, if the bridge lists
     * the block.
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
        final String car = text(f, "car", "drivetrain");
        final String block = text(f, "block", "drivetrain");
        final List<Car> cars = new ArrayList<>();
        for (final Car c : this.consist()) {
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
