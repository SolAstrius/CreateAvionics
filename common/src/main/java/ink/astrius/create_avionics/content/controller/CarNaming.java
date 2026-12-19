package ink.astrius.create_avionics.content.controller;

import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * How a rail car's prefix is chosen, apart from the world: given the car's name, what it was given
 * before and what the other cars of its train go by, the prefix it goes by now and what to keep.
 * <ul>
 *   <li>A named car goes by {@code train_} and its name in snake case ({@code train_dining_car}).</li>
 *   <li>An unnamed car goes by {@code train_wagon_<n>}: the number it was given, kept from then on,
 *   else the lowest free one. A name of the form {@code "Wagon 3"} asks for that number.</li>
 *   <li>Where two cars want the same prefix, the one with the lower id keeps it; the other takes a
 *   suffix ({@code train_boxcar_2}) or another number, and keeps that while its name stays.</li>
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

    private CarNaming() {
    }

    /**
     * @param self     the car's id
     * @param name     its name, or null if it has none (blank and Create's "Unnamed Train" count as none)
     * @param state    what it kept from before
     * @param taken    the prefixes the other cars of its train go by, each with that car's id
     * @param settling whether another car of the train was renamed and hasn't rescanned yet
     * @param current  the prefix it went by until now
     */
    static Result prefix(final UUID self, final @Nullable String name, final State state, final Map<String, UUID> taken,
                         final boolean settling, final String current) {
        if (settling && current.startsWith(TRAIN + "_")) {
            return new Result(current, state);
        }
        final String snake = name == null ? "" : ShipBridge.snake(name);
        final Matcher wagon = WAGON_NAME.matcher(snake);
        final int asked = wagon.matches() ? Integer.parseInt(wagon.group(1)) : 0;
        if (!snake.isEmpty() && asked == 0) {
            return named(self, TRAIN + "_" + snake, state, taken);
        }
        return numbered(self, asked, state, taken);
    }

    private static Result named(final UUID self, final String named, final State state, final Map<String, UUID> taken) {
        int k = named.equals(state.suffixFor()) ? Math.max(1, state.suffix()) : 1;
        String prefix = k > 1 ? named + "_" + k : named;
        while (heldBelow(taken, prefix, self)) {
            k++;
            prefix = named + "_" + k;
        }
        return new Result(prefix, new State(state.number(), k, named));
    }

    private static Result numbered(final UUID self, final int asked, final State state, final Map<String, UUID> taken) {
        int n = state.number();
        if (asked > 0 && asked != n && !heldBelow(taken, WAGON + asked, self)) {
            n = asked;
        }
        if (n <= 0 || heldBelow(taken, WAGON + n, self)) {
            n = 1;
            while (taken.containsKey(WAGON + n)) {
                n++;
            }
        }
        return new Result(WAGON + n, new State(n, state.suffix(), state.suffixFor()));
    }

    /** Whether a car with a lower id than this one goes by the prefix. */
    private static boolean heldBelow(final Map<String, UUID> taken, final String prefix, final UUID self) {
        final UUID holder = taken.get(prefix);
        return holder != null && holder.compareTo(self) < 0;
    }
}
