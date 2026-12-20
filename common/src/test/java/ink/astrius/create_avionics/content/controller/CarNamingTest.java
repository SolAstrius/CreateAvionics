package ink.astrius.create_avionics.content.controller;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CarNamingTest {

    private static final UUID LOW = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID SELF = UUID.fromString("00000000-0000-0000-0000-000000000005");
    private static final UUID HIGH = UUID.fromString("00000000-0000-0000-0000-000000000009");

    private static CarNaming.Result name(final String name, final CarNaming.State state, final Map<String, UUID> taken) {
        return CarNaming.prefix(SELF, name, state, List.of(), taken, false, "ship");
    }

    /** Wagon numbers given by prefix, as a train of other cars to number against: {@code holder} behind {@code SELF}. */
    private static CarNaming.Result behind(final CarNaming.State state, final UUID holder, final int number) {
        return CarNaming.prefix(SELF, null, state,
                List.of(new CarNaming.Seat(SELF, state.number(), null), new CarNaming.Seat(holder, number, null)),
                Map.of(CarNaming.WAGON + number, holder), false, "ship");
    }

    private static CarNaming.Result ahead(final CarNaming.State state, final UUID holder, final int number) {
        return CarNaming.prefix(SELF, null, state,
                List.of(new CarNaming.Seat(holder, number, null), new CarNaming.Seat(SELF, state.number(), null)),
                Map.of(CarNaming.WAGON + number, holder), false, "ship");
    }

    /** A car named {@code name} behind one that goes by {@code number}. */
    private static CarNaming.Result asking(final String name, final int number) {
        return CarNaming.prefix(SELF, name, CarNaming.State.NONE,
                List.of(new CarNaming.Seat(LOW, number, null), new CarNaming.Seat(SELF, 0, name)),
                Map.of(CarNaming.WAGON + number, LOW), false, "ship");
    }

    private static UUID id(final int n) {
        return new UUID(0, n);
    }

    /**
     * Cars of a train, front to back, each scanning in turn as its controller would: against the
     * others' records as of their last scan. Returns each car's wagon number after a few rounds.
     */
    private static List<Integer> run(final List<UUID> front, final Map<UUID, CarNaming.State> states,
                                     final List<UUID> scanOrder) {
        final Map<UUID, String> prefixes = new HashMap<>();
        for (int round = 0; round < 3; round++) {
            for (final UUID car : scanOrder) {
                final List<CarNaming.Seat> train = new ArrayList<>();
                final Map<String, UUID> taken = new HashMap<>();
                for (final UUID other : front) {
                    train.add(new CarNaming.Seat(other, states.get(other).number(), null));
                    if (!other.equals(car) && prefixes.containsKey(other)) {
                        taken.put(prefixes.get(other), other);
                    }
                }
                final CarNaming.Result r = CarNaming.prefix(car, null, states.get(car), train, taken, false,
                        prefixes.getOrDefault(car, "ship"));
                states.put(car, r.state());
                prefixes.put(car, r.prefix());
            }
        }
        return front.stream().map(c -> Integer.parseInt(prefixes.get(c).substring(CarNaming.WAGON.length()))).toList();
    }

    @Test
    void namedCarGoesByTrainAndItsName() {
        assertEquals("train_dining_car", name("Dining Car", CarNaming.State.NONE, Map.of()).prefix());
    }

    @Test
    void unnamedCarTakesTheLowestFreeWagonNumberAndKeepsIt() {
        final CarNaming.Result first = behind(CarNaming.State.NONE, HIGH, 1);
        assertEquals("train_wagon_2", first.prefix());
        assertEquals(2, first.state().number());
        // Car 1 leaves: the number stays
        assertEquals("train_wagon_2", name(null, first.state(), Map.of()).prefix());
    }

    @Test
    void aLoneCarGoesByOneWithoutKeepingIt() {
        final CarNaming.Result alone = name(null, CarNaming.State.NONE, Map.of());
        assertEquals("train_wagon_1", alone.prefix());
        assertEquals(0, alone.state().number());
        // A number it was given before it keeps alone
        assertEquals("train_wagon_4", name(null, new CarNaming.State(4, 0, ""), Map.of()).prefix());
    }

    @Test
    void theCarNearerTheFrontKeepsAClashingNumber() {
        final CarNaming.State had = new CarNaming.State(1, 0, "");
        // Whatever the ids: the car ahead keeps it, the one behind takes the next free
        assertEquals("train_wagon_2", ahead(had, HIGH, 1).prefix());
        assertEquals("train_wagon_1", behind(had, LOW, 1).prefix());
    }

    @Test
    void sixCarsCoupledBeforeTheyHadNumbersAreNumberedFrontToBack() {
        final List<UUID> front = List.of(id(3), id(2), id(4), id(1), id(5), id(6));
        final Map<UUID, CarNaming.State> states = new HashMap<>();
        front.forEach(c -> states.put(c, CarNaming.State.NONE));
        // Scanned in id order, the order that gave 3 2 4 1 5 6 before
        assertEquals(List.of(1, 2, 3, 4, 5, 6), run(front, states, List.of(id(1), id(2), id(3), id(4), id(5), id(6))));
        // Numbers stay once given, whichever order the cars scan in later
        assertEquals(List.of(1, 2, 3, 4, 5, 6), run(front, states, List.of(id(6), id(4), id(5), id(1), id(3), id(2))));
    }

    @Test
    void sixCarsThatEachTookOneAloneAreNumberedFrontToBack() {
        final List<UUID> front = List.of(id(3), id(2), id(4), id(1), id(5), id(6));
        final Map<UUID, CarNaming.State> states = new HashMap<>();
        front.forEach(c -> states.put(c, new CarNaming.State(1, 0, "")));
        assertEquals(List.of(1, 2, 3, 4, 5, 6), run(front, states, List.of(id(1), id(2), id(3), id(4), id(5), id(6))));
    }

    @Test
    void aCarAddedLaterAtTheFrontTakesTheNextFreeNumber() {
        final List<UUID> front = List.of(id(1), id(2), id(3));
        final Map<UUID, CarNaming.State> states = new HashMap<>();
        front.forEach(c -> states.put(c, CarNaming.State.NONE));
        assertEquals(List.of(1, 2, 3), run(front, states, List.of(id(3), id(1), id(2))));
        states.put(id(9), CarNaming.State.NONE);
        final List<UUID> longer = List.of(id(9), id(1), id(2), id(3));
        assertEquals(List.of(4, 1, 2, 3), run(longer, states, List.of(id(9), id(3), id(2), id(1))));
    }

    @Test
    void aCarThatLeftFreesNothingAndTheGapIsFilledNext() {
        final Map<UUID, Integer> n = CarNaming.numbers(List.of(new CarNaming.Seat(id(5), 0, null),
                new CarNaming.Seat(id(1), 1, null), new CarNaming.Seat(id(3), 3, null),
                new CarNaming.Seat(id(7), 0, "Dining Car")));
        assertEquals(Map.of(id(5), 2, id(1), 1, id(3), 3), n);
    }

    @Test
    void theFrontIsTheSameWhicheverCarLooks() {
        final List<UUID> ids = List.of(id(1), id(2), id(3));
        // Most cars face forwards: as listed
        assertFalse(CarNaming.backwards(ids, List.of(false, false, true)));
        // Seen from the car facing the other way the list is turned round, every facing with it
        assertTrue(CarNaming.backwards(ids.reversed(), List.of(false, true, true)));
        // A tie, the end cars facing different ways: the lower id end first, from either end
        final List<UUID> two = List.of(id(2), id(1));
        assertTrue(CarNaming.backwards(two, List.of(false, true)));
        assertFalse(CarNaming.backwards(two.reversed(), List.of(false, true)));
        // A tie, both end cars facing the same way: the way they face
        assertFalse(CarNaming.backwards(List.of(id(1), id(2), id(3), id(4)), List.of(false, true, true, false)));
        assertTrue(CarNaming.backwards(List.of(id(4), id(3), id(2), id(1)), List.of(true, false, false, true)));
    }

    @Test
    void wagonNameAsksForThatNumber() {
        assertEquals("train_wagon_3", name("Wagon 3", CarNaming.State.NONE, Map.of()).prefix());
        // Held by a lower id: the lowest free number instead, never a suffix
        assertEquals("train_wagon_1", asking("Wagon 3", 3).prefix());
        assertEquals("train_wagon_2", asking("Wagon 1", 1).prefix());
        // Held by a car behind: this one takes it
        assertEquals("train_wagon_3", CarNaming.prefix(SELF, "Wagon 3", CarNaming.State.NONE,
                List.of(new CarNaming.Seat(SELF, 0, "Wagon 3"), new CarNaming.Seat(LOW, 3, null)),
                Map.of("train_wagon_3", LOW), false, "ship").prefix());
    }

    @Test
    void sharedNameGivesTheHigherIdASuffixThatStays() {
        final CarNaming.Result clash = name("Boxcar", CarNaming.State.NONE, Map.of("train_boxcar", LOW));
        assertEquals("train_boxcar_2", clash.prefix());
        // The other car leaves or is renamed: the suffix stays while the name does
        assertEquals("train_boxcar_2", name("Boxcar", clash.state(), Map.of()).prefix());
        // A lower id now has the suffixed prefix too: the next one
        assertEquals("train_boxcar_3", name("Boxcar", clash.state(), Map.of("train_boxcar_2", LOW)).prefix());
    }

    @Test
    void lowerIdKeepsTheBareName() {
        assertEquals("train_boxcar", name("Boxcar", CarNaming.State.NONE, Map.of("train_boxcar", HIGH)).prefix());
    }

    @Test
    void theCarNearerTheFrontKeepsTheBareName() {
        final List<CarNaming.Seat> train = List.of(new CarNaming.Seat(HIGH, 0, "Boxcar"), new CarNaming.Seat(SELF, 0, "Boxcar"));
        assertEquals("train_boxcar_2", CarNaming.prefix(SELF, "Boxcar", CarNaming.State.NONE, train,
                Map.of("train_boxcar", HIGH), false, "ship").prefix());
    }

    @Test
    void renamingDropsTheSuffix() {
        final CarNaming.State boxcar2 = new CarNaming.State(0, 2, "train_boxcar");
        assertEquals("train_tanker", name("Tanker", boxcar2, Map.of()).prefix());
    }

    @Test
    void waitsWhileAnotherCarSettles() {
        final CarNaming.Result r = CarNaming.prefix(SELF, "Boxcar", CarNaming.State.NONE, List.of(),
                Map.of("train_boxcar", LOW), true, "train_other");
        assertEquals("train_other", r.prefix());
        assertEquals(CarNaming.State.NONE, r.state());
    }

    @Test
    void doesNotWaitBeforeItHasATrainPrefix() {
        assertEquals("train_boxcar", CarNaming.prefix(SELF, "Boxcar", CarNaming.State.NONE, List.of(), Map.of(), true, "ship").prefix());
    }
}
