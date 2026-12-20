package ink.astrius.create_avionics.content.controller;

import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * The controllers on each ship, server side. Every controller works; the one at the lowest
 * position publishes the ship's peripherals and the others stand by, so when it is destroyed
 * the next takes over with the same peripheral names.
 */
public final class ShipControllers {

    private static final Map<UUID, Set<AvionicsControllerBlockEntity>> SHIPS = new HashMap<>();
    /** What each ship's publishing controller last saw of its car: name prefix and couplers. */
    private static final Map<UUID, Car> CARS = new HashMap<>();

    /**
     * A ship as one car of a train: its handle prefix ({@code ship}, a nameplate name, or
     * {@code train_wagon_<n>}), its nameplate name, the wagon number it keeps (0 for none), and its
     * couplers, each with the end of the car it sits on ({@code fore} or {@code aft} of the car's own
     * bow) and the car it is coupled to.
     */
    public record Car(UUID ship, String prefix, @Nullable String name, int number, List<End> ends) {
    }

    /**
     * One coupling at an end of a car: which end it is on and the car it holds. A coupler
     * (Simurail's or a Loconautics knuckle) gives its position and its partner's; a coupling
     * that is no block at either end (a screw link, a steel cable) has neither, and its end is
     * the one the other car lies beyond.
     */
    public record End(@Nullable BlockPos pos, String side, @Nullable UUID partnerShip, @Nullable BlockPos partnerPos) {
    }

    /** A car of a consist, as seen from one car: its place front to back, and whether it faces backwards. */
    public record Placed(Car car, boolean reversed) {
    }

    private ShipControllers() {
    }

    public static synchronized void join(final UUID ship, final AvionicsControllerBlockEntity controller) {
        SHIPS.computeIfAbsent(ship, s -> new LinkedHashSet<>()).add(controller);
    }

    public static synchronized void leave(final UUID ship, final AvionicsControllerBlockEntity controller) {
        final Set<AvionicsControllerBlockEntity> set = SHIPS.get(ship);
        if (set != null) {
            set.remove(controller);
            if (set.isEmpty()) {
                SHIPS.remove(ship);
                CARS.remove(ship);
            }
        }
    }

    /** Record what a ship's publishing controller sees of its car. */
    public static synchronized void car(final Car car) {
        CARS.put(car.ship(), car);
    }

    public static synchronized @Nullable Car carOf(final UUID ship) {
        return CARS.get(ship);
    }

    /**
     * The ships coupled to this one, directly or through other cars, itself included. Only cars
     * with a controller count: a car without one can't say what is coupled to its far end.
     */
    public static synchronized Set<UUID> consist(final UUID ship) {
        final Set<UUID> seen = new LinkedHashSet<>();
        final Deque<UUID> todo = new ArrayDeque<>();
        todo.add(ship);
        while (!todo.isEmpty()) {
            final UUID next = todo.poll();
            if (!seen.add(next)) {
                continue;
            }
            for (final UUID other : neighbours(next)) {
                if (!seen.contains(other)) {
                    todo.add(other);
                }
            }
        }
        return seen;
    }

    /** Ships coupled to this one directly, by its own couplers or theirs. */
    private static Set<UUID> neighbours(final UUID ship) {
        final Set<UUID> out = new LinkedHashSet<>();
        final Car car = CARS.get(ship);
        if (car != null) {
            for (final End end : car.ends()) {
                if (end.partnerShip() != null && SHIPS.containsKey(end.partnerShip())) {
                    out.add(end.partnerShip());
                }
            }
        }
        for (final Car other : CARS.values()) {
            for (final End end : other.ends()) {
                if (ship.equals(end.partnerShip())) {
                    out.add(other.ship());
                }
            }
        }
        return out;
    }

    /**
     * The controllers this ship's controllers link to: every controller on every car of its
     * consist while no other car there goes by the same prefix, else only the ship's own until
     * one of them has renamed (within one scan).
     */
    public static synchronized List<AvionicsControllerBlockEntity> linkable(final UUID ship, final String prefix) {
        for (final UUID other : consist(ship)) {
            final Car car = CARS.get(other);
            if (!other.equals(ship) && car != null && car.prefix().equals(prefix)) {
                return on(ship);
            }
        }
        return onConsist(ship);
    }

    /** Every live controller on every car of this ship's consist. */
    public static synchronized List<AvionicsControllerBlockEntity> onConsist(final UUID ship) {
        final List<AvionicsControllerBlockEntity> list = new ArrayList<>();
        for (final UUID car : consist(ship)) {
            list.addAll(on(car));
        }
        return list;
    }

    /**
     * The cars of this ship's consist front to back, front being the far end in this car's fore
     * direction. Walks from this car out through its fore coupler and its aft coupler; a car
     * entered through its own fore coupler faces backwards. Cars that are coupled but can't be
     * placed in a line (no recorded end) follow at the back, in id order.
     */
    public static synchronized List<Placed> ordered(final UUID ship) {
        final Car self = CARS.get(ship);
        if (self == null) {
            return List.of();
        }
        return withUnplaced(ship, line(self));
    }

    /**
     * The cars of this ship's consist front to back, the same list whichever car asks: the order
     * {@link #ordered} gives, turned round where most cars face the other way (see
     * {@link CarNaming#backwards}). Rail cars are numbered in this order.
     */
    public static synchronized List<Car> train(final UUID ship) {
        final Car self = CARS.get(ship);
        if (self == null) {
            return List.of();
        }
        final List<Placed> line = line(self);
        final List<UUID> ids = new ArrayList<>();
        final List<Boolean> reversed = new ArrayList<>();
        for (final Placed p : line) {
            ids.add(p.car().ship());
            reversed.add(p.reversed());
        }
        final List<Placed> out = new ArrayList<>(line);
        if (CarNaming.backwards(ids, reversed)) {
            Collections.reverse(out);
        }
        return withUnplaced(ship, out).stream().map(Placed::car).toList();
    }

    /** The cars in a line through this one, front (its fore direction) to back. */
    private static List<Placed> line(final Car self) {
        final List<Placed> ahead = walk(self, "fore", false);
        final List<Placed> behind = walk(self, "aft", true);
        final List<Placed> out = new ArrayList<>();
        for (int i = ahead.size() - 1; i >= 0; i--) {
            out.add(ahead.get(i));
        }
        out.add(new Placed(self, false));
        out.addAll(behind);
        return out;
    }

    /** The line, then the cars of the consist it doesn't place, in id order. */
    private static List<Placed> withUnplaced(final UUID ship, final List<Placed> line) {
        final List<Placed> out = new ArrayList<>(line);
        final Set<UUID> placed = new HashSet<>();
        out.forEach(p -> placed.add(p.car().ship()));
        consist(ship).stream().filter(id -> !placed.contains(id)).sorted()
                .map(CARS::get).filter(Objects::nonNull).forEach(c -> out.add(new Placed(c, false)));
        return out;
    }

    /**
     * The cars beyond one end of a car, nearest first. {@code backwards} is whether that end
     * leads towards the back of the train; each car's facing is reported against the train's
     * front.
     */
    private static List<Placed> walk(final Car start, final String side, final boolean backwards) {
        final List<Placed> out = new ArrayList<>();
        final Set<UUID> seen = new HashSet<>();
        seen.add(start.ship());
        Car car = start;
        String exit = side;
        boolean towardsBack = backwards;
        for (int guard = 0; guard < 256; guard++) {
            final End end = endOn(car, exit);
            if (end == null || end.partnerShip() == null || seen.contains(end.partnerShip())) {
                break;
            }
            final Car next = CARS.get(end.partnerShip());
            if (next == null || !SHIPS.containsKey(next.ship())) {
                break;
            }
            seen.add(next.ship());
            final String entry = entrySide(next, car.ship(), end.partnerPos());
            // Walking to the front, a car entered at its aft end faces forwards; walking to the
            // back, one entered at its fore end does
            final boolean reversed = towardsBack ? "aft".equals(entry) : "fore".equals(entry);
            out.add(new Placed(next, reversed));
            exit = "fore".equals(entry) ? "aft" : "fore";
            car = next;
        }
        return out;
    }

    private static @Nullable End endOn(final Car car, final String side) {
        for (final End end : car.ends()) {
            if (side.equals(end.side()) && end.partnerShip() != null) {
                return end;
            }
        }
        return null;
    }

    /**
     * Which end of a car the car it was reached from holds on to: the end of the coupler at
     * that position if it is known, else the end that car's own record puts it on; fore if
     * neither says.
     */
    private static String entrySide(final Car car, final UUID from, final @Nullable BlockPos pos) {
        if (pos != null) {
            for (final End end : car.ends()) {
                if (pos.equals(end.pos())) {
                    return end.side();
                }
            }
        }
        for (final End end : car.ends()) {
            if (from.equals(end.partnerShip())) {
                return end.side();
            }
        }
        return "fore";
    }

    /**
     * What a ship's transponder says, or empty if no controller on it is transmitting: the ship's
     * name, or a short code from its id when it has none.
     */
    public static synchronized Optional<String> transponder(final UUID ship, final @Nullable String name) {
        for (final AvionicsControllerBlockEntity c : SHIPS.getOrDefault(ship, Set.of())) {
            if (!c.isRemoved() && c.getBlockState().getValue(AvionicsControllerBlock.TRANSPONDER)) {
                return Optional.of(name != null && !name.isBlank()
                        ? name : ship.toString().substring(0, 6).toUpperCase(Locale.ROOT));
            }
        }
        return Optional.empty();
    }

    /**
     * The bridge's name for a block on a ship, or null if no controller names it: the ship's own
     * controllers first, then whichever controller bridges it, for a sub-level a joint carries.
     */
    public static @Nullable String nameOf(final UUID ship, final BlockPos pos) {
        final List<AvionicsControllerBlockEntity> on = on(ship);
        final String own = on.isEmpty() ? null : on.get(0).bridge().names().get(pos);
        if (own != null) {
            return own;
        }
        final AvionicsControllerBlockEntity bridging = bridging(pos);
        return bridging == null ? null : bridging.bridge().names().get(pos);
    }

    /** The controller whose bridge names the block at this position, on any vehicle, or null; for goggles. */
    public static synchronized @Nullable AvionicsControllerBlockEntity bridging(final BlockPos pos) {
        for (final Set<AvionicsControllerBlockEntity> controllers : SHIPS.values()) {
            for (final AvionicsControllerBlockEntity c : controllers) {
                if (!c.isRemoved()) {
                    if (c.bridge().names().containsKey(pos)) {
                        return c;
                    }
                    break;
                }
            }
        }
        return null;
    }

    /** Live controllers on the ship, the publishing one first. */
    public static synchronized List<AvionicsControllerBlockEntity> on(final UUID ship) {
        final List<AvionicsControllerBlockEntity> list = new ArrayList<>();
        for (final AvionicsControllerBlockEntity c : SHIPS.getOrDefault(ship, Set.of())) {
            if (!c.isRemoved()) {
                list.add(c);
            }
        }
        list.sort(Comparator.comparingLong(c -> c.getBlockPos().asLong()));
        return list;
    }
}
