package ink.astrius.create_avionics.content.controller;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * How a rail car's prefix is chosen, apart from the world: given the car's name, what it was given
 * before and the cars of its train front to back, the prefix it goes by now and what to keep.
 * <ul>
 *   <li>A named car goes by {@code train_} and its name in snake case ({@code train_dining_car}).</li>
 *   <li>An unnamed car goes by {@code train_wagon_<n>}: the number it was given, kept from then on.
 *   Cars that have none are numbered front to back with the lowest free numbers, so a new train
 *   comes out {@code 1, 2, 3} from the front, and a car added later takes the next free one
 *   wherever it is coupled. A car alone goes by {@code train_wagon_1} without keeping it, so
 *   cars built one by one are numbered when they couple. A name of the form {@code "Wagon 3"}
 *   asks for that number.</li>
 *   <li>Where two cars want the same number or prefix, the one nearer the front keeps it; the
 *   other takes another number or a suffix ({@code train_boxcar_2}), and keeps that while its
 *   name stays.</li>
 *   <li>While another car of the train was renamed and hasn't rescanned, its claim is stale, so the
 *   car keeps its current prefix rather than take a suffix from a clash that is about to go.</li>
 * </ul>
 */
final class CarNaming {

    static final String TRAIN = "train";
    static final String WAGON = TRAIN + "_wagon_";
    private static final Pattern WAGON_NAME = Pattern.compile("wagon_(\\d{1,6})");

    /** What a car keeps between scans: its wagon number, and the suffix it got for the name it had then. */
    record State(int number, int suffix, String suffixFor) {
        static final State NONE = new State(0, 0, "");
    }

    record Result(String prefix, State state) {
    }

    /**
     * A car of the train as numbering sees it: its id, the wagon number it keeps (0 for none) and
     * its name (null for none).
     */
    record Seat(UUID id, int number, @Nullable String name) {
    }

    private CarNaming() {
    }

    /**
     * @param self     the car's id
     * @param name     its name, or null if it has none (blank and Create's "Unnamed Train" count as none)
     * @param state    what it kept from before
     * @param train    the cars of its train front to back, as their records last said; this car's
     *                 own entry is taken from {@code name} and {@code state}, and it counts as the
     *                 back car if it isn't there
     * @param taken    the prefixes the other cars of its train go by, each with that car's id
     * @param settling whether another car of the train was renamed and hasn't rescanned yet
     * @param current  the prefix it went by until now
     */
    static Result prefix(final UUID self, final @Nullable String name, final State state, final List<Seat> train,
                         final Map<String, UUID> taken, final boolean settling, final String current) {
        if (settling && current.startsWith(TRAIN + "_")) {
            return new Result(current, state);
        }
        final List<Seat> seats = new ArrayList<>();
        boolean in = false;
        for (final Seat seat : train) {
            if (seat.id().equals(self)) {
                if (!in) {
                    seats.add(new Seat(self, state.number(), name));
                    in = true;
                }
            } else {
                seats.add(seat);
            }
        }
        if (!in) {
            seats.add(new Seat(self, state.number(), name));
        }
        final int asked = asked(name);
        if (named(name) && asked == 0) {
            return named(self, TRAIN + "_" + ShipBridge.snake(name), state, taken, seats);
        }
        final int n = numbers(seats).get(self);
        // Alone, a car has nothing to be numbered against: it keeps no number it wasn't asked for
        // or given before, so it is numbered with the others when it couples
        final int keep = seats.size() > 1 || asked > 0 || state.number() > 0 ? n : 0;
        return new Result(WAGON + n, new State(keep, state.suffix(), state.suffixFor()));
    }

    /**
     * The wagon number of every unnamed car of a train, given front to back. Front to back, each
     * car takes the number its name asks for, else the one it keeps, unless a car nearer the front
     * took it; then the cars still without one take the lowest free numbers, front to back.
     */
    static Map<UUID, Integer> numbers(final List<Seat> train) {
        final Map<UUID, Integer> out = new HashMap<>();
        final Set<Integer> used = new HashSet<>();
        for (final Seat seat : train) {
            final int asked = asked(seat.name());
            if (named(seat.name()) && asked == 0) {
                continue;
            }
            if (asked > 0 && used.add(asked)) {
                out.put(seat.id(), asked);
            } else if (seat.number() > 0 && used.add(seat.number())) {
                out.put(seat.id(), seat.number());
            }
        }
        int next = 1;
        for (final Seat seat : train) {
            if (out.containsKey(seat.id()) || named(seat.name()) && asked(seat.name()) == 0) {
                continue;
            }
            while (used.contains(next)) {
                next++;
            }
            used.add(next);
            out.put(seat.id(), next);
        }
        return out;
    }

    /**
     * Whether a train's cars, listed front to back as one car sees them (each with whether it faces
     * the other way), should be read the other way round, so that every car agrees which end is
     * the front: the way most cars face; on a tie, the way the end cars face; failing that, the
     * end car with the lower id first. Listing the train from the other end, with every facing
     * turned, gives the opposite answer.
     */
    static boolean backwards(final List<UUID> ids, final List<Boolean> reversed) {
        int score = 0;
        for (final boolean r : reversed) {
            score += r ? 1 : -1;
        }
        if (score != 0) {
            return score > 0;
        }
        final boolean first = reversed.get(0);
        final boolean last = reversed.get(reversed.size() - 1);
        if (first == last) {
            return first;
        }
        return ids.get(ids.size() - 1).compareTo(ids.get(0)) < 0;
    }

    private static boolean named(final @Nullable String name) {
        return name != null && !ShipBridge.snake(name).isEmpty();
    }

    private static int asked(final @Nullable String name) {
        if (name == null) {
            return 0;
        }
        final Matcher wagon = WAGON_NAME.matcher(ShipBridge.snake(name));
        return wagon.matches() ? Integer.parseInt(wagon.group(1)) : 0;
    }

    private static Result named(final UUID self, final String named, final State state, final Map<String, UUID> taken,
                                final List<Seat> seats) {
        int k = named.equals(state.suffixFor()) ? Math.max(1, state.suffix()) : 1;
        String prefix = k > 1 ? named + "_" + k : named;
        while (heldBefore(taken, prefix, self, seats)) {
            k++;
            prefix = named + "_" + k;
        }
        return new Result(prefix, new State(state.number(), k, named));
    }

    /**
     * Whether a car ahead of this one goes by the prefix: nearer the front, or with the lower id
     * where the train's order doesn't place both.
     */
    private static boolean heldBefore(final Map<String, UUID> taken, final String prefix, final UUID self,
                                      final List<Seat> seats) {
        final UUID holder = taken.get(prefix);
        if (holder == null || holder.equals(self)) {
            return false;
        }
        final int them = place(seats, holder);
        final int us = place(seats, self);
        return them >= 0 && us >= 0 ? them < us : holder.compareTo(self) < 0;
    }

    private static int place(final List<Seat> seats, final UUID id) {
        for (int i = 0; i < seats.size(); i++) {
            if (seats.get(i).id().equals(id)) {
                return i;
            }
        }
        return -1;
    }
}
