package ink.astrius.create_avionics.content.controller;

import dan200.computercraft.api.network.wired.WiredElement;
import dan200.computercraft.api.network.wired.WiredNode;
import dan200.computercraft.api.peripheral.IPeripheral;
import dan200.computercraft.shared.peripheral.modem.wired.WiredModemElement;
import dev.simulated_team.simulated.content.blocks.lasers.AbstractLaserBlockEntity;
import ink.astrius.create_avionics.compat.simulated.peripherals.VelocitySensorPeripheral;
import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import ink.astrius.create_avionics.CreateAvionics;
import ink.astrius.create_avionics.compat.Reflect;
import ink.astrius.create_avionics.content.radar.RadarBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * The controller's place on a ComputerCraft wired network. Cables and modems connect to it like
 * to any wired block, and the network then sees the ship's peripherals as if each were cabled
 * in: the same peripheral objects and types, under {@code <prefix>_<type>_<n>} names that stay with
 * each block. Directional sensors carry their role, e.g. {@code ship_velocity_sensor_forward_0}.
 * <p>
 * Only one controller per ship publishes (see {@link ShipControllers}); the rest join its
 * network and stand by, so a computer on any of them reaches the whole ship.
 * <p>
 * It is also the modem element behind the controller's own peripheral, which is how a computer
 * placed right against the controller sees the network without a cable.
 */
public class ShipBridge extends WiredModemElement {

    /** The wired element on a neighbouring block, or null. Set by the loader, like {@link ShipScan#lookup}. */
    public static TriFunction elementAt = (level, pos, side) -> null;

    @FunctionalInterface
    public interface TriFunction {
        @Nullable WiredElement apply(Level level, BlockPos pos, Direction side);
    }

    private final AvionicsControllerBlockEntity owner;
    private Map<String, IPeripheral> published = Map.of();
    /** Peripheral objects handed to CC, kept per block entity so a rescan doesn't swap them. */
    private final Map<BlockEntity, IPeripheral> stable = new HashMap<>();
    private final Set<WiredNode> peers = new HashSet<>();
    /** Ship peripheral names by block position; saved with the controller so they survive reloads. */
    private final Map<BlockPos, String> names = new HashMap<>();
    /**
     * Names blocks had before 0.8.0 spelled types the way handles do ({@code ship_Create_SequencedGearshift_7}),
     * by position, so scripts written for 0.7.0 still reach them; saved with the controller.
     */
    private final Map<BlockPos, String> oldNames = new HashMap<>();
    /** Old name to current name, rebuilt whenever either changes; read from computer threads. */
    private volatile Map<String, String> aliases = Map.of();
    /** Bridges with old names to answer for, so a modem can find the one on its network. */
    private static final Set<ShipBridge> ANSWERING = ConcurrentHashMap.newKeySet();
    /** The publishing controller's own peripheral (the transponder switch): {@code <prefix>} plus this. */
    public static final String CONTROLLER_SUFFIX = "_avionics_controller";
    /** The handle prefix of a ship that isn't a rail car. */
    public static final String SHIP_PREFIX = "ship";
    /** This vehicle's handle prefix: {@code ship}, or a rail car's name or {@code train_wagon_<n>}. */
    private String prefix = SHIP_PREFIX;
    /** The bow the position names were given under; null for names saved before it was recorded. */
    private @Nullable Direction namedFor;
    /** The vehicle's sub-levels (the ship and those its joints carry), by id; set on each publish. */
    private final Map<UUID, ShipScan.Body> bodies = new HashMap<>();

    /** Pure transmission (shafts, cogwheels, gearboxes...): nothing to ask, and a ship has hundreds. */
    public static final TagKey<Block> NOT_BRIDGED = tag("not_bridged");
    /**
     * Joints: blocks whose connected sub-level (a hinge's arm, a bearing's head) is part of the
     * same vehicle, named {@code <car>_<joint>_<n>_...}. Couplings to other vehicles (docking
     * connectors, ropes, couplers) aren't joints.
     */
    public static final TagKey<Block> JOINTS = tag("joints");
    /**
     * Bridged though their peripheral is a {@code peripheral_hub}: hubs of their own linked
     * blocks, not networks, such as Gadgets &amp; Gizmos' Advanced Contraption Controller.
     */
    public static final TagKey<Block> BRIDGED_HUBS = tag("bridged_hubs");
    /** Named by where on the ship they sit (propellers, engines, burners), e.g. {@code ship_propeller_bearing_aft_port_0}. */
    public static final TagKey<Block> NAMED_BY_POSITION = tag("named_by_position");
    /** Named by the side they face (docking connectors, rail car couplers), e.g. {@code ship_docking_connector_up_0}. */
    public static final TagKey<Block> NAMED_BY_FACING = tag("named_by_facing");

    private static TagKey<Block> tag(final String name) {
        return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(CreateAvionics.MOD_ID, name));
    }

    public ShipBridge(final AvionicsControllerBlockEntity owner) {
        this.owner = owner;
    }

    @Override
    public Level getLevel() {
        return this.owner.getLevel();
    }

    @Override
    public Vec3 getPosition() {
        return Vec3.atCenterOf(this.owner.getBlockPos());
    }

    @Override
    public String getSenderID() {
        return "avionics_controller";
    }

    /** A peripheral joined the network: offer it to the computers against the controller. */
    @Override
    protected void attachPeripheral(final String name, final IPeripheral peripheral) {
        this.owner.peripheral().attachPeripheral(name, peripheral);
    }

    @Override
    protected void detachPeripheral(final String name) {
        this.owner.peripheral().detachPeripheral(name);
    }

    /** Connect to the wired blocks around the controller (cables, modems, computers). */
    public void connectNeighbours() {
        final Level level = this.owner.getLevel();
        if (level == null || level.isClientSide) {
            return;
        }
        for (final Direction side : Direction.values()) {
            final BlockPos pos = this.owner.getBlockPos().relative(side);
            if (!level.isLoaded(pos)) {
                continue;
            }
            final WiredElement neighbour = elementAt.apply(level, pos, side.getOpposite());
            if (neighbour != null) {
                this.getNode().connectTo(neighbour.getNode());
            }
        }
    }

    /** Join the other controllers on the ship, and drop the ones that left it. */
    public void linkPeers(final List<AvionicsControllerBlockEntity> controllers) {
        final Set<WiredNode> now = new HashSet<>();
        for (final AvionicsControllerBlockEntity other : controllers) {
            if (other != this.owner) {
                now.add(other.bridge().getNode());
            }
        }
        for (final WiredNode gone : this.peers) {
            if (!now.contains(gone)) {
                this.getNode().disconnectFrom(gone);
            }
        }
        for (final WiredNode peer : now) {
            this.getNode().connectTo(peer);
        }
        this.peers.clear();
        this.peers.addAll(now);
    }

    /**
     * Publish the ship's peripherals. Only the leader may call this: CC removes a withdrawn name
     * from the whole network whichever node published it, so the leader first makes every other
     * controller {@link #standDown}, then publishes.
     */
    public void publish(final List<ShipScan.Found> found, final List<ShipScan.Body> bodies, final String prefix) {
        this.bodies.clear();
        bodies.forEach(b -> this.bodies.put(b.id(), b));
        this.prefix = prefix;
        this.update(this.assign(found));
    }

    /** The prefix a part's name starts with: its sub-level's (the car's, or a joint's). */
    private String prefixOf(final ShipScan.Found found) {
        final ShipScan.Body body = this.bodies.get(found.body());
        return body != null ? body.prefix() : this.prefix;
    }

    /** The extent position names are measured in: the part's sub-level's. */
    private @Nullable BoundingBox3ic boundsOf(final ShipScan.Found found) {
        final ShipScan.Body body = this.bodies.get(found.body());
        return body != null ? body.bounds() : null;
    }

    /** The prefix every handle on this vehicle starts with. */
    public String prefix() {
        return this.prefix;
    }

    /** Take the publishing controller's prefix, standing by. */
    public void prefix(final String prefix) {
        this.prefix = prefix;
    }

    /** The name the vehicle's controller is published under, e.g. {@code ship_avionics_controller}. */
    public String controllerName() {
        return this.prefix + CONTROLLER_SUFFIX;
    }

    /** Withdraw everything this controller published; it now stands by and mirrors the leader's names. */
    public void standDown(final Map<BlockPos, String> leaderNames, final @Nullable Direction leaderNamedFor) {
        this.loadNames(leaderNames, leaderNamedFor);
        this.update(Map.of());
    }

    /** Withdraw everything this controller published and keep its names, off any ship. */
    public void withdraw() {
        this.update(Map.of());
    }

    /** Names this controller assigned (as leader) or mirrors (standing by), by block position. */
    public Map<BlockPos, String> names() {
        return this.names;
    }

    /** The bow the position names were given under. */
    public @Nullable Direction namedFor() {
        return this.namedFor;
    }

    private void update(final Map<String, IPeripheral> next) {
        if (!next.equals(this.published)) {
            this.published = next;
            this.getNode().updatePeripherals(next);
            this.owner.setChanged();
        }
    }

    /**
     * Give every bridgeable peripheral a name. A block keeps its name for as long as it stays on
     * the ship; a new one takes the lowest free number for its type. Names carry a {@code ship_}
     * prefix so they can't collide with the names CC gives modem-shared peripherals.
     */
    private Map<String, IPeripheral> assign(final List<ShipScan.Found> found) {
        final Map<BlockEntity, IPeripheral> keep = new HashMap<>();
        final Map<BlockPos, String> kept = new HashMap<>();
        final List<ShipScan.Found> fresh = new ArrayList<>();
        final Set<String> taken = new HashSet<>();
        for (final ShipScan.Found f : found) {
            if (!bridgeable(f)) {
                continue;
            }
            // Reuse the objects CC already has; only a replaced block gets a new one
            keep.put(f.blockEntity(), this.stable.getOrDefault(f.blockEntity(), f.peripheral()));
            final String old = this.names.get(f.pos());
            final String base = this.base(f);
            if (old != null && this.stillFits(f, old, base)) {
                kept.put(f.pos(), old);
                taken.add(old);
            } else {
                if (old != null && oldSpelling(f.peripheral().getType(), old)) {
                    this.oldNames.put(f.pos(), old);
                }
                fresh.add(f);
            }
        }
        for (final ShipScan.Found f : fresh) {
            final String base = this.base(f);
            int n = 0;
            while (taken.contains(base + "_" + n)) {
                n++;
            }
            final String name = base + "_" + n;
            kept.put(f.pos(), name);
            taken.add(name);
        }
        this.stable.clear();
        this.stable.putAll(keep);
        this.names.clear();
        this.names.putAll(kept);
        this.namedFor = this.owner.forward();
        this.oldNames.keySet().retainAll(kept.keySet());
        this.refreshAliases();

        final Map<String, IPeripheral> out = new LinkedHashMap<>();
        for (final ShipScan.Found f : found) {
            final String name = kept.get(f.pos());
            if (name != null) {
                out.put(name, keep.get(f.blockEntity()));
            }
        }
        // The transponder switch is ship-wide, so the ship has one, whichever controller publishes
        // The controller's own methods, not its modem: computers elsewhere on the network open their own modems
        final ControllerFacePeripheral face = this.owner.face();
        if (face != null) {
            out.put(this.controllerName(), face);
        }
        return out;
    }

    /**
     * The name a peripheral is numbered under. Usually {@code <prefix>_<type>}; peripherals that
     * measure in a direction are named by that direction relative to the controller's facing:
     * velocity sensors by axis ({@code ship_velocity_sensor_forward}, {@code _vertical},
     * {@code _lateral}; an axis, not a side), laser and optical sensors by where the beam points,
     * docking connectors and rail car couplers by the side they face ({@code _fore}, {@code _aft}, {@code _port},
     * {@code _starboard}, {@code _up}, {@code _down}).
     */
    private String base(final ShipScan.Found found) {
        final IPeripheral peripheral = found.peripheral();
        final String base = this.prefixOf(found) + "_" + handleType(peripheral.getType());
        final Direction forward = this.owner.forward();
        if (peripheral instanceof final VelocitySensorPeripheral velocity) {
            final Direction.Axis axis = Direction.Axis.byName(velocity.getAxis());
            return base + "_" + (axis == Direction.Axis.Y ? "vertical" : axis == forward.getAxis() ? "forward" : "lateral");
        }
        if (found.blockEntity() instanceof final AbstractLaserBlockEntity laser) {
            return base + "_" + side(laser.getDirection(), forward);
        }
        if (found.blockEntity() instanceof final RadarBlockEntity radar) {
            return base + "_" + side(radar.facing(), forward);
        }
        final BlockState state = found.blockEntity().getBlockState();
        // Docking connectors, rail car couplers and knuckles: by the side they face
        if (state.is(NAMED_BY_FACING)) {
            final Direction facing = state.hasProperty(BlockStateProperties.FACING) ? state.getValue(BlockStateProperties.FACING)
                    : state.hasProperty(BlockStateProperties.HORIZONTAL_FACING) ? state.getValue(BlockStateProperties.HORIZONTAL_FACING) : null;
            if (facing != null) {
                return base + "_" + side(facing, forward);
            }
        }
        final BoundingBox3ic bounds = this.boundsOf(found);
        if (state.is(NAMED_BY_POSITION) && bounds != null) {
            return base + zone(found.pos(), bounds, forward);
        }
        return base;
    }

    /**
     * A peripheral type as it goes into a handle: lower snake case, without a namespace
     * ({@code create:clutch} is a {@code clutch}) and without the {@code <Mod>_} prefix of the
     * {@code <Mod>_CamelCase} style Create and others give their types
     * ({@code Create_SequencedGearshift} is a {@code sequenced_gearshift},
     * {@code Simurail_PhysicsBogey} a {@code physics_bogey}). {@code getType} on the part still
     * returns the type as its mod gives it.
     */
    public static String handleType(final String type) {
        String t = type.substring(type.lastIndexOf(':') + 1);
        if (MOD_PREFIXED.matcher(t).matches()) {
            t = t.substring(t.indexOf('_') + 1);
        }
        final String snake = snake(t);
        return snake.isEmpty() ? "peripheral" : snake;
    }

    /** {@code Mod_CamelCase}: a capitalised word, an underscore, then a capital. */
    private static final Pattern MOD_PREFIXED = Pattern.compile("[A-Z][A-Za-z0-9]*_[A-Z].*");

    /**
     * Text as a handle word: lower snake case, camel case split, anything else than letters and
     * digits a single underscore ({@code "Dining Car"} is {@code dining_car}); empty if nothing is left.
     */
    static String snake(final String text) {
        final StringBuilder out = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            final char c = text.charAt(i);
            if (Character.isUpperCase(c) && i > 0 && (Character.isLowerCase(text.charAt(i - 1)) || Character.isDigit(text.charAt(i - 1))
                    || i + 1 < text.length() && Character.isUpperCase(text.charAt(i - 1)) && Character.isLowerCase(text.charAt(i + 1)))) {
                out.append('_');
            }
            out.append(Character.isLetterOrDigit(c) && c < 128 ? Character.toLowerCase(c) : '_');
        }
        return out.toString().replaceAll("_+", "_").replaceAll("^_|_$", "");
    }

    /**
     * Where on the ship a block sits: {@code _fore} or {@code _aft} outside the middle third of
     * its length, then {@code _port} or {@code _starboard} off the centreline. Neutral parts are
     * left out, so a central block gets no zone at all.
     */
    static String zone(final BlockPos pos, final BoundingBox3ic bounds, final Direction forward) {
        final Direction starboard = forward.getClockWise();
        final double cx = (bounds.minX() + bounds.maxX()) / 2.0;
        final double cz = (bounds.minZ() + bounds.maxZ()) / 2.0;
        final double dx = pos.getX() - cx;
        final double dz = pos.getZ() - cz;
        final double along = dx * forward.getStepX() + dz * forward.getStepZ();
        final double across = dx * starboard.getStepX() + dz * starboard.getStepZ();
        final double halfLength = (forward.getAxis() == Direction.Axis.X
                ? bounds.maxX() - bounds.minX() : bounds.maxZ() - bounds.minZ()) / 2.0;
        final StringBuilder zone = new StringBuilder();
        if (along > halfLength / 3) {
            zone.append("_fore");
        } else if (along < -halfLength / 3) {
            zone.append("_aft");
        }
        // Half a block off-centre already counts: on an even-width ship the centreline runs between blocks
        if (across >= 0.5) {
            zone.append("_starboard");
        } else if (across <= -0.5) {
            zone.append("_port");
        }
        return zone.toString();
    }

    /**
     * Whether a block may keep the name it has. Position names stay put when the ship grows (the
     * block hasn't moved, only the hull around it) but are zoned again when the bow changes, since
     * fore, aft, port and starboard now mean other places; every other name must still match the role.
     */
    private boolean stillFits(final ShipScan.Found found, final String old, final String base) {
        if (found.blockEntity().getBlockState().is(NAMED_BY_POSITION)) {
            if (this.namedFor != null && this.namedFor != this.owner.forward()) {
                return false;
            }
            final String type = this.prefixOf(found) + "_" + handleType(found.peripheral().getType());
            return old.matches(Pattern.quote(type) + "(_fore|_aft)?(_port|_starboard)?_\\d+");
        }
        return old.startsWith(base + "_") && old.substring(base.length() + 1).matches("\\d+");
    }

    /**
     * Which side of the ship a direction points to, in ship terms with the controller's facing as
     * the bow: fore, aft, port (left), starboard (right), up or down.
     */
    static String side(final Direction direction, final Direction forward) {
        if (direction == Direction.UP) {
            return "up";
        }
        if (direction == Direction.DOWN) {
            return "down";
        }
        if (direction == forward) {
            return "fore";
        }
        if (direction == forward.getOpposite()) {
            return "aft";
        }
        return direction == forward.getClockWise() ? "starboard" : "port";
    }

    /**
     * Modems, computers, turtles and anything else that is a {@code peripheral_hub} network
     * themselves (bridging them would loop or mirror a computer to itself), except hubs tagged
     * {@code create_avionics:bridged_hubs}, which only reach blocks they link; controllers are
     * published once as {@link #controllerName} (the transponder is ship-wide, so which one leads
     * mustn't change what computers see), and blocks tagged {@code create_avionics:not_bridged}
     * are pure transmission.
     */
    private static boolean bridgeable(final ShipScan.Found found) {
        if (found.blockEntity().getBlockState().is(NOT_BRIDGED)) {
            return false;
        }
        final IPeripheral peripheral = found.peripheral();
        if (found.blockEntity().getBlockState().is(BRIDGED_HUBS)) {
            return !networksItselfAlways(peripheral.getType())
                    && peripheral.getAdditionalTypes().stream().noneMatch(ShipBridge::networksItselfAlways);
        }
        return !networksItself(peripheral.getType())
                && peripheral.getAdditionalTypes().stream().noneMatch(ShipBridge::networksItself);
    }

    private static boolean networksItself(final String type) {
        return "peripheral_hub".equals(type) || networksItselfAlways(type);
    }

    /** Never bridged, tag or not. */
    private static boolean networksItselfAlways(final String type) {
        return switch (type) {
            case "modem", "computer", "turtle", "avionics_controller" -> true;
            default -> false;
        };
    }

    public void loadNames(final Map<BlockPos, String> saved, final @Nullable Direction savedFor) {
        if (!this.names.equals(saved) || this.namedFor != savedFor) {
            this.names.clear();
            this.names.putAll(saved);
            this.namedFor = savedFor;
            this.owner.setChanged();
        }
        this.refreshAliases();
    }

    /**
     * Take saved names that could only be placed once the sub-levels joints carry were scanned.
     * A position or name the ship already uses keeps what it has.
     */
    public void adopt(final Map<BlockPos, String> saved, final Map<BlockPos, String> savedOld) {
        final Set<String> used = new HashSet<>(this.names.values());
        boolean changed = false;
        for (final Map.Entry<BlockPos, String> e : saved.entrySet()) {
            if (!this.names.containsKey(e.getKey()) && used.add(e.getValue())) {
                this.names.put(e.getKey(), e.getValue());
                changed = true;
            }
        }
        for (final Map.Entry<BlockPos, String> e : savedOld.entrySet()) {
            changed |= this.oldNames.putIfAbsent(e.getKey(), e.getValue()) == null;
        }
        if (changed) {
            this.owner.setChanged();
            this.refreshAliases();
        }
    }

    /** Old names by position, for saving. */
    public Map<BlockPos, String> oldNames() {
        return this.oldNames;
    }

    /** Restore old names saved with the controller. */
    public void loadOldNames(final Map<BlockPos, String> saved) {
        this.oldNames.clear();
        this.oldNames.putAll(saved);
        this.refreshAliases();
    }

    /**
     * Whether a saved name is a 0.7.0 name that only the new spelling of its type changed:
     * {@code ship_} and the type as its mod spells it, where handles now spell it otherwise.
     */
    static boolean oldSpelling(final String type, final String old) {
        return !type.equals(handleType(type)) && old.startsWith(SHIP_PREFIX + "_" + type + "_");
    }

    private void refreshAliases() {
        final Map<String, String> next = new HashMap<>();
        this.oldNames.forEach((pos, old) -> {
            final String now = this.names.get(pos);
            if (now != null && !now.equals(old)) {
                next.put(old, now);
            }
        });
        this.aliases = Map.copyOf(next);
        if (next.isEmpty()) {
            ANSWERING.remove(this);
        } else {
            ANSWERING.add(this);
        }
    }

    /**
     * The current name of a block a script asks for by its 0.7.0 name, on the network of the
     * modem with this node, or null. Called by wired modems for a name they don't have; any thread.
     */
    public static @Nullable String currentName(final WiredNode modem, final String old) {
        final Object network = networkOf(modem);
        if (network == null) {
            return null;
        }
        for (final ShipBridge bridge : ANSWERING) {
            final String now = bridge.aliases.get(old);
            if (now != null && networkOf(bridge.getNode()) == network) {
                return now;
            }
        }
        return null;
    }

    /**
     * The network a node is on. CC's API doesn't give it; its node keeps it in a field, read by
     * name because the getter's return type differs between CC versions.
     */
    private static @Nullable Object networkOf(final WiredNode node) {
        return Reflect.field(node, "network");
    }

    /** Leave the network: called when the controller is removed or unloaded. */
    public void remove() {
        ANSWERING.remove(this);
        this.getNode().remove();
        this.published = Map.of();
        this.peers.clear();
        this.stable.clear();
    }
}
