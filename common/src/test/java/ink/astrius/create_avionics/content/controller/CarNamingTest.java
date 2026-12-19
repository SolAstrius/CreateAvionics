package ink.astrius.create_avionics.content.controller;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CarNamingTest {

    private static final UUID LOW = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID SELF = UUID.fromString("00000000-0000-0000-0000-000000000005");
    private static final UUID HIGH = UUID.fromString("00000000-0000-0000-0000-000000000009");

    private static CarNaming.Result name(final String name, final CarNaming.State state, final Map<String, UUID> taken) {
        return CarNaming.prefix(SELF, name, state, taken, false, "ship");
    }

    @Test
    void namedCarGoesByTrainAndItsName() {
        assertEquals("train_dining_car", name("Dining Car", CarNaming.State.NONE, Map.of()).prefix());
    }

    @Test
    void unnamedCarTakesTheLowestFreeWagonNumberAndKeepsIt() {
        final CarNaming.Result first = name(null, CarNaming.State.NONE, Map.of("train_wagon_1", HIGH));
        assertEquals("train_wagon_2", first.prefix());
        // Car 1 leaves: the number stays
        assertEquals("train_wagon_2", name(null, first.state(), Map.of()).prefix());
    }

    @Test
    void aLowerIdTakesTheNumberBack() {
        final CarNaming.State had = new CarNaming.State(1, 0, "");
        assertEquals("train_wagon_2", name(null, had, Map.of("train_wagon_1", LOW)).prefix());
        // A higher id holding it doesn't
        assertEquals("train_wagon_1", name(null, had, Map.of("train_wagon_1", HIGH)).prefix());
    }

    @Test
    void wagonNameAsksForThatNumber() {
        assertEquals("train_wagon_3", name("Wagon 3", CarNaming.State.NONE, Map.of()).prefix());
        // Held by a lower id: the lowest free number instead, never a suffix
        assertEquals("train_wagon_1", name("Wagon 3", CarNaming.State.NONE, Map.of("train_wagon_3", LOW)).prefix());
        assertEquals("train_wagon_2", name("Wagon 1", CarNaming.State.NONE, Map.of("train_wagon_1", LOW)).prefix());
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
    void renamingDropsTheSuffix() {
        final CarNaming.State boxcar2 = new CarNaming.State(0, 2, "train_boxcar");
        assertEquals("train_tanker", name("Tanker", boxcar2, Map.of()).prefix());
    }

    @Test
    void waitsWhileAnotherCarSettles() {
        final CarNaming.Result r = CarNaming.prefix(SELF, "Boxcar", CarNaming.State.NONE, Map.of("train_boxcar", LOW),
                true, "train_other");
        assertEquals("train_other", r.prefix());
        assertEquals(CarNaming.State.NONE, r.state());
    }

    @Test
    void doesNotWaitBeforeItHasATrainPrefix() {
        assertEquals("train_boxcar", CarNaming.prefix(SELF, "Boxcar", CarNaming.State.NONE, Map.of(), true, "ship").prefix());
    }
}
