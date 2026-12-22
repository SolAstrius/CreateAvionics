package ink.astrius.create_avionics.content.controller;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WingsTest {

    private static Wings.Sail sail(final int x, final int y, final int z, final Direction faces, final double lift) {
        return new Wings.Sail(new BlockPos(x, y, z), faces, lift, 0.75, "create:white_sail");
    }

    @Test
    void sailsThatTouchAndFaceTheSameWayAreOneWing() {
        final List<Wings.Sail> sails = new ArrayList<>();
        for (int x = 0; x < 4; x++) {
            for (int z = 0; z < 2; z++) {
                sails.add(sail(x, 0, z, Direction.UP, 0.475));
            }
        }
        final List<Wings.Wing> wings = Wings.group(sails);
        assertEquals(1, wings.size());
        final Wings.Wing w = wings.get(0);
        assertEquals(8, w.area());
        assertEquals(2.0, w.x(), 1e-9);
        assertEquals(1.0, w.z(), 1e-9);
        assertEquals(3.8, w.lift(), 1e-9);
        assertEquals(6.0, w.drag(), 1e-9);
        assertEquals(new BlockPos(0, 0, 0), w.pos());
    }

    @Test
    void aGapAnotherFacingOrAnotherKindMakesAnotherWing() {
        assertEquals(4, Wings.group(List.of(
                sail(0, 0, 0, Direction.UP, 0.475), sail(2, 0, 0, Direction.UP, 0.475),
                sail(0, 1, 0, Direction.NORTH, 0.475), sail(0, 0, 1, Direction.UP, 0))).size());
    }
}
