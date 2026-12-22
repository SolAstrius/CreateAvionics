package ink.astrius.create_avionics.content.controller;

import ink.astrius.create_avionics.compat.Compat;
import com.simibubi.create.foundation.utility.CreateLang;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.UUID;

/**
 * Keeps track of the ship the controller is on: rescans it for sensors every couple of seconds.
 * The channels are for gauges, which can't combine sensor readings themselves; computers get
 * the sensors directly instead, through the controller's wired bridge, and do their own maths.
 */
public class AvionicsControllerBlockEntity extends BlockEntity {

    public static final int SCAN_INTERVAL = 40;

    private final ShipBridge bridge = new ShipBridge(this);
    private @Nullable Direction bow;
    private long bowSetAt = Long.MIN_VALUE;
    private @Nullable UUID placer;
    private @Nullable AvionicsControllerPeripheral peripheral;
    private @Nullable ControllerFacePeripheral face;
    /** Scan on the first tick after loading. */
    private boolean rescanSoon = true;
    private @Nullable UUID ship;
    private List<ShipScan.Found> found = List.of();
    private volatile ChannelMap channels = new ChannelMap(List.of(), Direction.NORTH);
    /** Whether this vehicle is a rail car (it has had a coupler); sticky, so uncoupling renames nothing. */
    private boolean railcar;
    /** A rail car's wagon number and name suffix, kept between scans; see {@link CarNaming}. */
    private CarNaming.State naming = CarNaming.State.NONE;
    /**
     * The number each joint's sub-level goes by ({@code <car>_hinge_<n>}), by the joint's position;
     * per joint word, kept while the joint is there.
     */
    private Map<Long, Integer> jointNumbers = new HashMap<>();
    /** The vehicle's sub-levels as of the last scan: the ship first, then those its joints carry. */
    private volatile List<ShipScan.Body> bodies = List.of();
    /** What saved positions are measured from, as of the last scan; see {@link Frames}. */
    private @Nullable Frames frames;
    /**
     * Saved entries on sub-levels joints carry, placed by the first scan that finds the sub-level
     * and saved again as they were until then.
     */
    private final List<CompoundTag> pendingNames = new ArrayList<>();
    private final List<CompoundTag> pendingOldNames = new ArrayList<>();
    private final List<CompoundTag> pendingJoints = new ArrayList<>();
    /** The last reading of the drivetrain, for computers that ask in the same tick. */
    private final Drivetrain.Cache drivetrain = new Drivetrain.Cache();
    /** The parts as of the last scan, for computers to read off the server thread. */
    private volatile ShipParts parts = ShipParts.EMPTY;

    public AvionicsControllerBlockEntity(final BlockPos pos, final BlockState state) {
        super(Controllers.BLOCK_ENTITY.get(), pos, state);
    }

    /**
     * The ship's bow, in the ship's own frame. It belongs to the ship, not to this controller: the
     * first controller placed on a ship sets it to its facing, later ones adopt it, and a wrench
     * moves it on purpose. Every controller keeps a copy with the time it was set, and the newest
     * wins, so losing any one controller changes nothing.
     */
    public Direction forward() {
        return this.bow != null ? this.bow : this.facing();
    }

    public Direction facing() {
        return this.getBlockState().getValue(HorizontalDirectionalBlock.FACING);
    }

    /** Make this controller's facing the ship's bow (the wrench action). */
    public void takeBow() {
        if (this.level == null) {
            return;
        }
        this.bow = this.facing();
        this.bowSetAt = this.level.getGameTime();
        this.setChanged();
        this.rescanSoon();
        if (this.ship != null) {
            for (final AvionicsControllerBlockEntity other : ShipControllers.on(this.ship)) {
                other.rescanSoon();
            }
        }
    }

    public boolean transponderOn() {
        return this.getBlockState().getValue(AvionicsControllerBlock.TRANSPONDER);
    }

    /**
     * Switch the transponder on every controller on this ship and every car coupled to it (or
     * just this one on the ground),
     * so a redundant controller can't keep broadcasting by accident.
     */
    public void setShipTransponder(final boolean on) {
        if (this.level == null) {
            return;
        }
        final List<AvionicsControllerBlockEntity> all = this.ship == null ? List.of(this) : ShipControllers.onConsist(this.ship);
        for (final AvionicsControllerBlockEntity c : all.isEmpty() ? List.of(this) : all) {
            final BlockState state = c.getBlockState();
            if (state.getValue(AvionicsControllerBlock.TRANSPONDER) != on) {
                this.level.setBlock(c.getBlockPos(), state.setValue(AvionicsControllerBlock.TRANSPONDER, on), Block.UPDATE_ALL);
            }
        }
    }

    public AvionicsControllerPeripheral peripheral() {
        if (this.peripheral == null) {
            this.peripheral = new AvionicsControllerPeripheral(this);
        }
        return this.peripheral;
    }

    /** The controller as the network sees it; server side, where the bridge publishes it. */
    ControllerFacePeripheral face() {
        if (this.face == null && this.level != null && this.level.getServer() != null) {
            this.face = new ControllerFacePeripheral(this, this.level.getServer());
        }
        return this.face;
    }

    /** Remember who placed this, to tell them whether it set the bow or followed it. */
    public void placedBy(final UUID player) {
        this.placer = player;
    }

    public @Nullable UUID ship() {
        return this.ship;
    }

    public List<ShipScan.Found> found() {
        return this.found;
    }

    /** The vehicle's sub-levels as of the last scan: the ship first, then those its joints carry. */
    public List<ShipScan.Body> bodies() {
        return this.bodies;
    }

    public List<Channel> channels() {
        return this.channels.channels();
    }

    /** A channel's current value, or empty if the ship can't measure it right now. */
    public OptionalDouble read(final Channel channel) {
        return this.channels.read(channel);
    }

    /** The ship's parts as of the last scan; empty on the ground. Safe from any thread. */
    public ShipParts parts() {
        return this.parts;
    }

    public ShipBridge bridge() {
        return this.bridge;
    }

    Drivetrain.Cache drivetrain() {
        return this.drivetrain;
    }

    /** Rescan on the next tick instead of waiting, e.g. after a neighbour or peer changed. */
    public void rescanSoon() {
        this.rescanSoon = true;
    }

    public static void serverTick(final Level level, final BlockPos pos, final BlockState state,
                                  final AvionicsControllerBlockEntity be) {
        if (be.rescanSoon || (level.getGameTime() + pos.hashCode()) % SCAN_INTERVAL == 0) {
            be.rescanSoon = false;
            be.rescan(level);
            be.parts = ShipParts.build(be);
        }
    }

    private void rescan(final Level level) {
        final SubLevel subLevel = ShipScan.shipOf(this);
        final UUID now = subLevel == null || subLevel.isRemoved() ? null : subLevel.getUniqueId();
        if (this.ship != null && !this.ship.equals(now)) {
            this.leaveShip();
        }
        this.ship = now;
        this.found = now == null ? List.of() : ShipScan.scan(level, subLevel);
        this.channels = new ChannelMap(this.found, this.forward());

        this.bridge.connectNeighbours();
        if (now == null) {
            this.bodies = List.of();
            this.frames = Frames.own(this.getBlockPos(), this.facing());
            this.bridge.linkPeers(List.of());
            // Publish nothing, but keep the names: they come back when the ship is assembled again
            this.bridge.withdraw();
            return;
        }
        ShipControllers.join(now, this);
        final List<AvionicsControllerBlockEntity> peers = ShipControllers.on(now);
        this.agreeOnBow(level, peers);
        final AvionicsControllerBlockEntity leader = peers.get(0);
        if (leader != this) {
            // The leader publishes; make sure this one isn't, and keep a copy of its names
            this.bridge.prefix(leader.bridge().prefix());
            this.railcar = leader.railcar;
            this.naming = leader.naming;
            this.jointNumbers = new HashMap<>(leader.jointNumbers);
            this.bodies = leader.bodies;
            this.frames = leader.frames == null ? null : leader.frames.from(this.getBlockPos(), this.facing());
            // The leader's names are the ship's; this one's saved leftovers would only clash
            this.pendingNames.clear();
            this.pendingOldNames.clear();
            this.pendingJoints.clear();
            this.bridge.linkPeers(ShipControllers.linkable(now, leader.bridge().prefix()));
            this.bridge.standDown(leader.bridge().names(), leader.bridge().namedFor());
            return;
        }
        final String prefix = this.carPrefix(level, subLevel, now);
        if (!prefix.equals(this.bridge.prefix())) {
            // Renamed: withdraw the old names on this car's own network before joining any
            // other. CC drops a withdrawn name network-wide, and the car this one renamed away
            // from goes by the old prefix, so withdrawn on the train its names would go too
            this.bridge.linkPeers(peers);
        }
        // A controller that just became leader starts from the names the ship already uses
        if (this.bridge.names().isEmpty()) {
            for (final AvionicsControllerBlockEntity other : peers) {
                if (other != this && !other.bridge().names().isEmpty()) {
                    this.bridge.loadNames(other.bridge().names(), other.bridge().namedFor());
                    break;
                }
            }
        }
        // CC drops a withdrawn name network-wide, so the others step down before this publishes
        for (final AvionicsControllerBlockEntity other : peers) {
            if (other != this) {
                other.bridge().standDown(this.bridge.names(), this.bridge.namedFor());
            }
        }
        // The sub-levels its joints carry are part of this vehicle: scanned and published with it
        final List<ShipScan.Link> links = ShipScan.carried(subLevel);
        final List<Frames.Carried> carried = new ArrayList<>();
        for (final ShipScan.Link link : links) {
            carried.add(new Frames.Carried(link.carried().getUniqueId(), link.on().getUniqueId(), link.word(), link.joint(),
                    link.carried().getPlot().getCenterBlock(), link.carried().getPlot().getBoundingBox()));
        }
        this.frames = Frames.of(this.getBlockPos(), this.facing(), now, carried);
        this.placePending();
        final List<ShipScan.Body> bodies = new ArrayList<>();
        bodies.add(new ShipScan.Body(now, prefix, subLevel.getPlot().getBoundingBox(), null, null, null));
        final List<ShipScan.Found> all = new ArrayList<>(this.found);
        final Map<UUID, String> prefixes = new HashMap<>();
        prefixes.put(now, prefix);
        for (final ShipScan.Link link : this.numberJoints(links)) {
            final int n = this.jointNumbers.get(link.joint().asLong());
            final String jointPrefix = prefix + "_" + link.word() + "_" + n;
            prefixes.put(link.carried().getUniqueId(), jointPrefix);
            bodies.add(new ShipScan.Body(link.carried().getUniqueId(), jointPrefix, link.carried().getPlot().getBoundingBox(),
                    link.word(), link.joint(), prefixes.get(link.on().getUniqueId())));
            all.addAll(ShipScan.scan(level, link.carried()));
        }
        this.found = List.copyOf(all);
        this.bodies = List.copyOf(bodies);
        this.bridge.publish(this.found, this.bodies, prefix);
        for (final AvionicsControllerBlockEntity other : peers) {
            if (other != this) {
                other.bridge().loadNames(this.bridge.names(), this.bridge.namedFor());
            }
        }
        // One network for the whole train, but only while no other car goes by this prefix:
        // CC drops a withdrawn name network-wide, so two cars must never publish the same one
        this.bridge.linkPeers(ShipControllers.linkable(now, prefix));
    }

    /**
     * Whether another car of this one's train has been renamed since it last scanned: its record
     * then holds a prefix it is about to drop.
     */
    private boolean othersSettling(final Level level, final UUID ship) {
        final SubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container == null) {
            return false;
        }
        for (final UUID other : ShipControllers.consist(ship)) {
            final ShipControllers.Car car = other.equals(ship) ? null : ShipControllers.carOf(other);
            final SubLevel live = car == null ? null : container.getSubLevel(other);
            if (live != null && !java.util.Objects.equals(realName(live.getName()), car.name())) {
                return true;
            }
        }
        return false;
    }

    /**
     * A vehicle's name if it is one: not blank, and not the name Create gives every train that has
     * none ("Unnamed Train", which Loconautics gives its cars), which would make every unnamed car
     * clash with every other.
     */
    private static @Nullable String realName(final @Nullable String name) {
        if (name == null || name.isBlank()) {
            return null;
        }
        final String unnamed = CreateLang.translateDirect("train.unnamed").getString();
        return name.equals(unnamed) || name.equals("Unnamed Train") || name.equals("create.train.unnamed") ? null : name;
    }

    /** Place the saved entries whose sub-levels this scan found; the rest wait. */
    private void placePending() {
        if (this.frames == null || this.pendingNames.isEmpty() && this.pendingOldNames.isEmpty() && this.pendingJoints.isEmpty()) {
            return;
        }
        final int before = this.pendingNames.size() + this.pendingOldNames.size() + this.pendingJoints.size();
        final Map<BlockPos, String> names = place(this.frames, this.pendingNames);
        final Map<BlockPos, String> old = place(this.frames, this.pendingOldNames);
        this.bridge.adopt(names, old);
        for (final Map.Entry<BlockPos, Integer> e : placeNumbers(this.frames, this.pendingJoints).entrySet()) {
            this.jointNumbers.putIfAbsent(e.getKey().asLong(), e.getValue());
        }
        if (this.pendingNames.size() + this.pendingOldNames.size() + this.pendingJoints.size() != before) {
            this.setChanged();
        }
    }

    /** The names among {@code pending} the frames can place; those are taken out of it. */
    private static Map<BlockPos, String> place(final Frames frames, final List<CompoundTag> pending) {
        final Map<BlockPos, String> out = new HashMap<>();
        pending.removeIf(entry -> {
            final BlockPos pos = frames.read(entry);
            if (pos == null) {
                return false;
            }
            out.put(pos, entry.getString("Name"));
            return true;
        });
        return out;
    }

    private static Map<BlockPos, Integer> placeNumbers(final Frames frames, final List<CompoundTag> pending) {
        final Map<BlockPos, Integer> out = new HashMap<>();
        pending.removeIf(entry -> {
            final BlockPos pos = frames.read(entry);
            if (pos == null) {
                return false;
            }
            out.put(pos, entry.getInt("Number"));
            return true;
        });
        return out;
    }

    /**
     * Give every joint a number for its word, kept while the joint stays: a joint that had one
     * keeps it unless another joint of the same word has it; a new one takes the lowest free.
     * Nested joints are numbered with the others, nearest the ship first.
     */
    private List<ShipScan.Link> numberJoints(final List<ShipScan.Link> links) {
        final Map<Long, Integer> next = new HashMap<>();
        final Set<String> used = new HashSet<>();
        for (final ShipScan.Link link : links) {
            final Integer n = this.jointNumbers.get(link.joint().asLong());
            if (n != null && used.add(link.word() + "#" + n)) {
                next.put(link.joint().asLong(), n);
            }
        }
        for (final ShipScan.Link link : links) {
            if (!next.containsKey(link.joint().asLong())) {
                int n = 1;
                while (!used.add(link.word() + "#" + n)) {
                    n++;
                }
                next.put(link.joint().asLong(), n);
            }
        }
        if (!next.equals(this.jointNumbers)) {
            this.jointNumbers = next;
            this.setChanged();
        }
        return links;
    }

    /**
     * This vehicle's handle prefix, and its record as a car of a train. A vehicle that has ever
     * had a coupler (Create Simurail's or a Create: Loconautics knuckle), or that Loconautics
     * runs as a train car, is a rail car: it goes by its nameplate name if it has one
     * ({@code "Dining Car"} is {@code train_dining_car}), else by {@code train_wagon_<n>}, numbered front to
     * back in its consist and kept from then on. Anything else is {@code ship}. Where two cars of a
     * consist would share a prefix, the one nearer the front keeps it.
     */
    private String carPrefix(final Level level, final SubLevel subLevel, final UUID ship) {
        final List<Couplers.Coupler> couplers = ShipScan.couplers(subLevel);
        if ((!couplers.isEmpty() || Compat.isRailCar(ship)) && !this.railcar) {
            this.railcar = true;
            this.setChanged();
        }
        final List<ShipControllers.End> ends = new ArrayList<>();
        final Set<UUID> held = new HashSet<>();
        for (final Couplers.Coupler c : couplers) {
            ends.add(new ShipControllers.End(c.pos(), ShipBridge.side(c.facing(), this.forward()), c.partnerShip(), c.partnerPos()));
            if (c.partnerShip() != null) {
                held.add(c.partnerShip());
            }
        }
        if (this.railcar && level instanceof final ServerLevel server) {
            // Cars Loconautics couples by what is no block at either end: screw links, steel
            // cables, ropes. Only rail cars count, so a ship docked or stuck to a car stays apart
            for (final UUID other : Compat.coupled(server, ship)) {
                if (held.contains(other) || !isRailCar(other)) {
                    continue;
                }
                final String side = sideOf(server, subLevel, other);
                if (side != null) {
                    ends.add(new ShipControllers.End(null, side, other, null));
                }
            }
        }
        final String name = realName(subLevel.getName());
        // Recorded first with the prefix it had, so the train can be ordered with this car in it
        final ShipControllers.Car before = ShipControllers.carOf(ship);
        ShipControllers.car(new ShipControllers.Car(ship, before != null ? before.prefix() : this.bridge.prefix(), name,
                this.naming.number(), List.copyOf(ends)));
        String prefix = ShipBridge.SHIP_PREFIX;
        if (this.railcar) {
            // The other cars of the train front to back, and which car holds each prefix
            final List<CarNaming.Seat> train = new ArrayList<>();
            final Map<String, UUID> taken = new HashMap<>();
            for (final ShipControllers.Car car : ShipControllers.train(ship)) {
                if (!car.ship().equals(ship)) {
                    taken.put(car.prefix(), car.ship());
                    if (!car.prefix().startsWith(CarNaming.TRAIN + "_")) {
                        continue;
                    }
                }
                train.add(new CarNaming.Seat(car.ship(), car.number(), car.name()));
            }
            final CarNaming.Result result = CarNaming.prefix(ship, name, this.naming, train, taken,
                    this.othersSettling(level, ship), this.bridge.prefix());
            prefix = result.prefix();
            if (!result.state().equals(this.naming)) {
                this.naming = result.state();
                this.setChanged();
            }
        }
        ShipControllers.car(new ShipControllers.Car(ship, prefix, name, this.naming.number(), List.copyOf(ends)));
        return prefix;
    }

    /** Whether a vehicle is a rail car: Loconautics runs it as one, or its controller calls it one. */
    private static boolean isRailCar(final UUID ship) {
        if (Compat.isRailCar(ship)) {
            return true;
        }
        final ShipControllers.Car car = ShipControllers.carOf(ship);
        return car != null && !ShipBridge.SHIP_PREFIX.equals(car.prefix());
    }

    /**
     * Which end of this car another one lies beyond: the centre of its hull, taken into this
     * car's frame, ahead of or behind this hull's centre along the bow. Null if it isn't loaded.
     */
    private @Nullable String sideOf(final ServerLevel level, final SubLevel subLevel, final UUID other) {
        final SubLevelContainer container = SubLevelContainer.getContainer(level);
        final SubLevel them = container == null ? null : container.getSubLevel(other);
        if (them == null || them.isRemoved()) {
            return null;
        }
        final Vector3d there = them.logicalPose().transformPosition(centre(them.getPlot().getBoundingBox()));
        final Vector3d here = subLevel.logicalPose().transformPositionInverse(there);
        final Vector3d own = centre(subLevel.getPlot().getBoundingBox());
        final Direction forward = this.forward();
        final double ahead = (here.x - own.x) * forward.getStepX() + (here.z - own.z) * forward.getStepZ();
        return ahead >= 0 ? "fore" : "aft";
    }

    private static Vector3d centre(final BoundingBox3ic box) {
        return new Vector3d((box.minX() + box.maxX() + 1) / 2.0, (box.minY() + box.maxY() + 1) / 2.0,
                (box.minZ() + box.maxZ() + 1) / 2.0);
    }

    @Override
    protected void saveAdditional(final CompoundTag tag, final HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        // Positions and directions relative to this controller, which turns with the ship: the
        // ship is reassembled into a fresh plot, possibly turned, and this is saved and loaded across it
        final Frames frames = this.frames().from(this.getBlockPos(), this.facing());
        this.writeNames(tag, frames);
        if (this.bridge.namedFor() != null) {
            tag.putString("NamedFor", this.bridge.namedFor().getSerializedName());
            tag.putInt("NamedForTurns", Frames.turns(this.facing(), this.bridge.namedFor()));
        }
        if (this.bow != null) {
            tag.putString("Bow", this.bow.getSerializedName());
            tag.putInt("BowTurns", Frames.turns(this.facing(), this.bow));
            tag.putLong("BowSetAt", this.bowSetAt);
        }
        if (this.railcar) {
            tag.putBoolean("RailCar", true);
            tag.putInt("CarNumber", this.naming.number());
            if (this.naming.suffix() > 1) {
                tag.putInt("NameSuffix", this.naming.suffix());
                tag.putString("SuffixFor", this.naming.suffixFor());
            }
        }
        if (!this.jointNumbers.isEmpty() || !this.pendingJoints.isEmpty()) {
            final ListTag joints = new ListTag();
            this.jointNumbers.forEach((pos, n) -> {
                final CompoundTag entry = new CompoundTag();
                frames.write(entry, BlockPos.of(pos));
                entry.putInt("Number", n);
                joints.add(entry);
            });
            this.pendingJoints.forEach(entry -> joints.add(entry.copy()));
            tag.put("JointNumbers", joints);
        }
    }

    /** What saved positions are measured from: the last scan's frames, or only this controller's own. */
    private Frames frames() {
        return this.frames != null ? this.frames : Frames.own(this.getBlockPos(), this.facing());
    }

    private void writeNames(final CompoundTag tag, final Frames frames) {
        tag.put("PeripheralNames", namesTag(this.bridge.names(), this.pendingNames, frames));
        if (!this.bridge.oldNames().isEmpty() || !this.pendingOldNames.isEmpty()) {
            tag.put("OldPeripheralNames", namesTag(this.bridge.oldNames(), this.pendingOldNames, frames));
        }
    }

    private static ListTag namesTag(final Map<BlockPos, String> byPos, final List<CompoundTag> pending, final Frames frames) {
        final ListTag names = new ListTag();
        byPos.forEach((pos, name) -> {
            final CompoundTag entry = new CompoundTag();
            frames.write(entry, pos);
            entry.putString("Name", name);
            names.add(entry);
        });
        pending.forEach(entry -> names.add(entry.copy()));
        return names;
    }

    /** A saved list's entries, copied. */
    private static List<CompoundTag> entries(final CompoundTag tag, final String key) {
        final List<CompoundTag> out = new ArrayList<>();
        for (final Tag t : tag.getList(key, Tag.TAG_COMPOUND)) {
            out.add(((CompoundTag) t).copy());
        }
        return out;
    }

    /** A saved direction: turned from this controller's facing, or as saved before turns were. */
    private @Nullable Direction direction(final CompoundTag tag, final String key) {
        if (tag.contains(key + "Turns")) {
            return Frames.turn(this.facing(), tag.getInt(key + "Turns"));
        }
        return tag.contains(key) ? Direction.byName(tag.getString(key)) : null;
    }

    @Override
    protected void loadAdditional(final CompoundTag tag, final HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        // Only this controller's own frame is known until the first scan; see saveAdditional
        final Frames own = Frames.own(this.getBlockPos(), this.facing());
        this.frames = null;
        this.pendingNames.clear();
        this.pendingNames.addAll(entries(tag, "PeripheralNames"));
        this.pendingOldNames.clear();
        this.pendingOldNames.addAll(entries(tag, "OldPeripheralNames"));
        this.pendingJoints.clear();
        this.pendingJoints.addAll(entries(tag, "JointNumbers"));
        this.bridge.loadNames(place(own, this.pendingNames), this.direction(tag, "NamedFor"));
        this.bridge.loadOldNames(place(own, this.pendingOldNames));
        this.bow = this.direction(tag, "Bow");
        this.bowSetAt = tag.contains("BowSetAt") ? tag.getLong("BowSetAt") : Long.MIN_VALUE;
        this.railcar = tag.getBoolean("RailCar");
        this.naming = new CarNaming.State(tag.getInt("CarNumber"), tag.getInt("NameSuffix"), tag.getString("SuffixFor"));
        this.jointNumbers = new HashMap<>();
        placeNumbers(own, this.pendingJoints).forEach((pos, n) -> this.jointNumbers.put(pos.asLong(), n));
    }

    /**
     * Adopt the newest bow any controller on the ship knows. If none has one, this controller is
     * the first and sets it. Then point the arrow on top at it and tell whoever placed this.
     */
    private void agreeOnBow(final Level level, final List<AvionicsControllerBlockEntity> peers) {
        AvionicsControllerBlockEntity newest = null;
        for (final AvionicsControllerBlockEntity c : peers) {
            if (c.bow != null && (newest == null || c.bowSetAt > newest.bowSetAt)) {
                newest = c;
            }
        }
        final boolean setsIt = newest == null;
        if (setsIt) {
            this.bow = this.facing();
            this.bowSetAt = level.getGameTime();
            this.setChanged();
        } else if (newest != this && (this.bow != newest.bow || this.bowSetAt != newest.bowSetAt)) {
            this.bow = newest.bow;
            this.bowSetAt = newest.bowSetAt;
            this.setChanged();
        }
        final BlockState state = this.getBlockState();
        final AvionicsControllerBlock.BowSide side = AvionicsControllerBlock.BowSide.of(this.forward(), this.facing());
        if (state.getValue(AvionicsControllerBlock.BOW) != side) {
            level.setBlock(this.worldPosition, state.setValue(AvionicsControllerBlock.BOW, side), Block.UPDATE_CLIENTS);
        }
        if (this.placer != null) {
            final Player player = level.getPlayerByUUID(this.placer);
            if (player != null) {
                player.displayClientMessage(Component.translatable(setsIt
                        ? "create_avionics.controller.bow_set" : "create_avionics.controller.bow_followed"), true);
            }
            this.placer = null;
        }
    }

    private void leaveShip() {
        if (this.ship == null) {
            return;
        }
        ShipControllers.leave(this.ship, this);
        // The next controller in line takes over publishing straight away
        for (final AvionicsControllerBlockEntity other : ShipControllers.on(this.ship)) {
            other.rescanSoon();
        }
    }

    /** Also called when the chunk unloads. */
    @Override
    public void setRemoved() {
        super.setRemoved();
        if (this.peripheral != null) {
            this.peripheral.removed();
        }
        if (this.level != null && !this.level.isClientSide) {
            this.leaveShip();
            this.bridge.remove();
        }
    }

}
