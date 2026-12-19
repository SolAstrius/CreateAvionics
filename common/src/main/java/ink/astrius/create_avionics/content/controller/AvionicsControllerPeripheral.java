package ink.astrius.create_avionics.content.controller;

import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.IComputerAccess;
import dan200.computercraft.shared.peripheral.modem.ModemState;
import dan200.computercraft.shared.peripheral.modem.wired.WiredModemLocalPeripheral;
import dan200.computercraft.shared.peripheral.modem.wired.WiredModemPeripheral;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * The avionics controller: the ship's own full-block wired modem, plus its transponder. A computer
 * placed against the controller, or cabled to it, reaches every peripheral on the ship through
 * {@code peripheral.getNames()}, and has the usual wired modem methods ({@code getNamesRemote},
 * {@code callRemote}, {@code open}, {@code transmit}...) on the controller itself.
 * <p>
 * The transponder is the ship's: switching any controller switches every controller on that ship.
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

    @Override
    public String getType() {
        return "avionics_controller";
    }

    @Override
    public Vec3 getPosition() {
        return Vec3.atCenterOf(this.blockEntity.getBlockPos());
    }

    /**
     * The publishing controller is also on the network as {@link ShipBridge#CONTROLLER_NAME}. A
     * computer that reaches it that way is already on the network, so it gets the transponder
     * only, not a second copy of every ship peripheral through it.
     */
    @Override
    public void attach(final IComputerAccess computer) {
        if (!ShipBridge.CONTROLLER_NAME.equals(computer.getAttachmentName())) {
            super.attach(computer);
        }
    }

    @Override
    public void detach(final IComputerAccess computer) {
        if (!ShipBridge.CONTROLLER_NAME.equals(computer.getAttachmentName())) {
            super.detach(computer);
        }
    }

    /**
     * What is on the ship, as of the controller's last scan (at most two seconds ago). Costs no
     * tick.
     *
     * @return A table with {@code types}, how many parts of each type (spelt as names spell it),
     * and {@code zones}, the names in each zone ({@code aft_port}, {@code fore}, ...,
     * {@code centre}). Both are empty on the ground.
     */
    @LuaFunction
    public final Map<String, Object> overview() {
        return this.blockEntity.parts().overview();
    }

    /**
     * Pick parts of the ship, as of the controller's last scan. Costs no tick. Every key given
     * must match; with no table, or an empty one, every part is picked.
     * <ul>
     *   <li>{@code type}: the peripheral type, as its mod spells it ({@code "create:clutch"}) or
     *   as names do ({@code "clutch"}).</li>
     *   <li>{@code zone}: zone words that must all be in the part's zone. {@code "aft"} picks
     *   {@code aft}, {@code aft_port} and {@code aft_starboard}, {@code "port"} the whole port
     *   side, {@code "centre"} the middle only.</li>
     *   <li>{@code faces}: the side of the ship the part points to: sensors, radars and
     *   connectors by the way they face, thrusters by the face they stand on.</li>
     *   <li>{@code push}: a side one of the part's nozzles pushes the ship to; a propeller,
     *   which pushes either way along its axis with its spin, matches both ends of it.</li>
     *   <li>{@code driver}: the name (or drivetrain id) of what drives the part, as
     *   {@link #describe} gives it.</li>
     * </ul>
     * Sides are {@code "fore"}, {@code "aft"}, {@code "port"}, {@code "starboard"}, {@code "up"}
     * and {@code "down"}. For example, {@code c.select{ type = "rcs_thruster", zone = "aft" }}
     * picks the RCS thrusters at the stern.
     *
     * @param filter A table with any of {@code type}, {@code zone}, {@code faces}, {@code push} and {@code driver}.
     * @return A list of names, in the same order every time (by position).
     * @throws LuaException If the table has another key, or a value that isn't a string.
     * @cc.tparam [opt] table filter Any of {@code type}, {@code zone}, {@code faces}, {@code push} and {@code driver}.
     */
    @LuaFunction
    public final List<String> select(final Optional<Map<?, ?>> filter) throws LuaException {
        final Map<?, ?> f = filter.orElse(Map.of());
        for (final Object key : f.keySet()) {
            if (!(key instanceof String) || !SELECT_KEYS.contains(key)) {
                throw new LuaException("select: unknown key " + key + " (known: type, zone, faces, push, driver)");
            }
        }
        return this.blockEntity.parts().select(text(f, "type"), text(f, "zone"), text(f, "faces"),
                text(f, "push"), text(f, "driver"));
    }

    private static final Set<String> SELECT_KEYS = Set.of("type", "zone", "faces", "push", "driver");

    private static @Nullable String text(final Map<?, ?> filter, final String key) throws LuaException {
        final Object value = filter.get(key);
        if (value == null) {
            return null;
        }
        if (!(value instanceof final String s)) {
            throw new LuaException("select: " + key + " must be a string");
        }
        return s;
    }

    /**
     * Describe parts of the ship, as of the controller's last scan. Costs no tick, however many
     * parts are asked for.
     * <p>
     * A part's table has {@code name}, {@code type}, {@code block}, {@code id} (its drivetrain id),
     * {@code zone}, and {@code offset}: blocks from the ship's centre of mass along the ship,
     * {@code fore}, {@code starboard} and {@code up}, negative for aft, port and down. Parts that
     * point somewhere have {@code faces}, the side they point to. Parts that push have
     * {@code thrust}, a list of their nozzles with the number the part's own peripheral uses for each
     * ({@code nozzle}, 0 for a part with one line of thrust), the side it pushes the ship to
     * ({@code push}), {@code reversible} if it can push the other way too (a propeller spun
     * backwards), and {@code vectored} if it tilts away from that side in flight (a vector
     * thruster, a gyroscopic propeller). Known: Aeronautics' propellers and propeller bearings,
     * and Create Propulsion's thrusters and RCS thrusters; only the controller block of a
     * multi-block thruster pushes. Parts driven by something have {@code driver}: the name of the
     * first listed part up the drivetrain, through shafts and gearboxes the bridge doesn't list,
     * or the drivetrain id of the source at its end if that isn't listed.
     *
     * @param parts A name or drivetrain id, or a list of them, such as {@link #select} returns.
     * @return For one name, its table, or nil if it isn't a part of this ship. For a list, a list
     * of tables in the same order, with nil where a name isn't a part of this ship.
     * @throws LuaException If given something other than a string or a list of strings.
     * @cc.tparam string|{ string... } parts A name or id, or a list of them.
     */
    @LuaFunction
    public final @Nullable Object describe(final Object parts) throws LuaException {
        final ShipParts snapshot = this.blockEntity.parts();
        if (parts instanceof final String key) {
            return snapshot.describe(key);
        }
        final List<Map<String, Object>> out = new ArrayList<>();
        for (final String key : list(parts, "describe")) {
            out.add(snapshot.describe(key));
        }
        return out;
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

    /**
     * List every kinetic block on the ship: shafts, cogwheels and gearboxes as well as engines,
     * propellers and everything else that turns. The bridge leaves transmission out of
     * {@code peripheral.getNames()}; this is how a program sees the whole drivetrain, and follows
     * it with {@code sourceId} from any block back to what drives it. Read live, so it waits for
     * the next tick.
     *
     * @return A list, ordered by position and empty on the ground, of the same tables
     * {@link #getKinetic} returns.
     */
    @LuaFunction(mainThread = true)
    public final List<Map<String, Object>> getDrivetrain() {
        return Drivetrain.all(this.blockEntity);
    }

    /**
     * Read kinetic blocks on the ship live: speed, stress and where they sit in the drivetrain.
     * Waits for the next tick, once however many blocks are asked for.
     * <p>
     * A block's table has {@code id}; {@code block}, the block id such as {@code "create:shaft"};
     * {@code kind} ({@code "generator"}, {@code "split_shaft"}, {@code "consumer"} or
     * {@code "passthrough"}); {@code speed} in RPM; {@code hasSource}; {@code overstressed};
     * {@code stressImpact} and {@code stressContribution}; {@code sourceId}, {@code networkId} and
     * {@code subnetworkAnchorId} where the block has them; and {@code name}, the block's
     * {@code ship_…} name, if the bridge lists it.
     *
     * @param ids A drivetrain id, as the kinetic methods give it ({@code getSelfId},
     *            {@code getSourceId}), or a list of them.
     * @return For one id, its table, or nil if no kinetic block with that id is on this ship. For
     * a list, a list of tables in the same order, with nil for ids not on this ship.
     * @throws LuaException If given something other than a string or a list of strings.
     * @cc.tparam string|{ string... } ids An id, or a list of them.
     */
    @LuaFunction(mainThread = true)
    public final @Nullable Object getKinetic(final Object ids) throws LuaException {
        if (ids instanceof final String id) {
            return Drivetrain.one(this.blockEntity, id);
        }
        final List<Map<String, Object>> out = new ArrayList<>();
        for (final String id : list(ids, "getKinetic")) {
            out.add(Drivetrain.one(this.blockEntity, id));
        }
        return out;
    }

    /**
     * Check whether the ship's transponder is on.
     *
     * @return True if it is transmitting.
     */
    @LuaFunction
    public final boolean isTransponderOn() {
        return this.blockEntity.transponderOn();
    }

    /**
     * Switch the ship's transponder on or off.
     *
     * @param on True to transmit, false for radio silence.
     */
    @LuaFunction(mainThread = true)
    public final void setTransponder(final boolean on) {
        this.blockEntity.setShipTransponder(on);
    }
}
