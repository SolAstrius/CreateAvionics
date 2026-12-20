package ink.astrius.create_avionics.content.controller;

import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class FramesTest {

    private static final UUID SHIP = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID ARM = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID SHIP_AGAIN = UUID.fromString("00000000-0000-0000-0000-000000000003");
    private static final UUID ARM_AGAIN = UUID.fromString("00000000-0000-0000-0000-000000000004");

    private static CompoundTag saved(final Frames frames, final BlockPos pos) {
        final CompoundTag entry = new CompoundTag();
        frames.write(entry, pos);
        return entry;
    }

    @Test
    void aPartOnTheShipFollowsTheControllerIntoANewPlot() {
        final BlockPos controller = new BlockPos(1000, 64, 2000);
        final Frames before = Frames.own(controller, Direction.NORTH);
        // Two ahead (north is -z), one to the right (east), one up
        final CompoundTag entry = saved(before, controller.offset(1, 1, -2));

        final BlockPos moved = new BlockPos(-5000, 70, 9000);
        assertEquals(moved.offset(1, 1, -2), Frames.own(moved, Direction.NORTH).read(entry));
    }

    @Test
    void aPartOnTheShipTurnsWithTheController() {
        final BlockPos controller = new BlockPos(0, 64, 0);
        final CompoundTag entry = saved(Frames.own(controller, Direction.NORTH), controller.offset(1, 0, -2));

        // Put down a quarter turn clockwise: the controller now faces east, ahead is +x, right is +z
        final BlockPos turned = new BlockPos(300, 64, 300);
        assertEquals(turned.offset(2, 0, 1), Frames.own(turned, Direction.EAST).read(entry));
    }

    @Test
    void entriesSavedBeforeOffsetsAreTakenAtTheirPosition() {
        final CompoundTag legacy = new CompoundTag();
        legacy.putLong("Pos", new BlockPos(7, 8, 9).asLong());
        assertEquals(new BlockPos(7, 8, 9), Frames.own(BlockPos.ZERO, Direction.SOUTH).read(legacy));
    }

    @Test
    void aCarriedPartIsFoundByItsJointAfterBothAreReassembled() {
        final BlockPos controller = new BlockPos(0, 64, 0);
        final BlockPos hinge = controller.offset(0, 0, -3);
        final BlockPos armCentre = new BlockPos(4096, 64, 4096);
        final Frames before = Frames.of(controller, Direction.NORTH, SHIP, List.of(
                new Frames.Carried(ARM, SHIP, "hinge", hinge, armCentre,
                        new BoundingBox3i(4090, 60, 4090, 4100, 70, 4100))));
        final CompoundTag entry = saved(before, armCentre.offset(0, 2, 0));
        assertEquals("/hinge@3,0,0", entry.getString("Body"));

        // Reassembled turned a half turn: new plots, new sub-level ids
        final BlockPos controller2 = new BlockPos(500, 64, 500);
        final BlockPos armCentre2 = new BlockPos(8192, 64, 8192);
        final Frames after = Frames.of(controller2, Direction.SOUTH, SHIP_AGAIN, List.of(
                new Frames.Carried(ARM_AGAIN, SHIP_AGAIN, "hinge", controller2.offset(0, 0, 3), armCentre2,
                        new BoundingBox3i(8186, 60, 8186, 8196, 70, 8196))));
        assertEquals(armCentre2.offset(0, 2, 0), after.read(entry));
    }

    @Test
    void aCarriedPartWaitsUntilItsSubLevelIsScanned() {
        final BlockPos armCentre = new BlockPos(4096, 64, 4096);
        final Frames before = Frames.of(BlockPos.ZERO, Direction.NORTH, SHIP, List.of(
                new Frames.Carried(ARM, SHIP, "hinge", new BlockPos(0, 0, -3), armCentre,
                        new BoundingBox3i(4090, 60, 4090, 4100, 70, 4100))));
        final CompoundTag entry = saved(before, armCentre);
        assertNull(Frames.own(new BlockPos(9, 9, 9), Direction.NORTH).read(entry));
    }

    @Test
    void aCarriedSubLevelThatWasNeverTakenApartKeepsItsPositions() {
        final BlockPos armCentre = new BlockPos(4096, 64, 4096);
        final Frames.Carried arm = new Frames.Carried(ARM, SHIP, "hinge", new BlockPos(0, 0, -3), armCentre,
                new BoundingBox3i(4090, 60, 4090, 4100, 70, 4100));
        final CompoundTag entry = saved(Frames.of(BlockPos.ZERO, Direction.NORTH, SHIP, List.of(arm)), armCentre.offset(1, 0, 0));
        // The controller turned, the arm's plot didn't move
        final Frames after = Frames.of(BlockPos.ZERO, Direction.WEST, SHIP, List.of(arm));
        assertEquals(armCentre.offset(1, 0, 0), after.read(entry));
    }

    @Test
    void turnsRoundTrip() {
        for (final Direction from : Direction.Plane.HORIZONTAL) {
            for (final Direction to : Direction.Plane.HORIZONTAL) {
                assertEquals(to, Frames.turn(from, Frames.turns(from, to)));
            }
        }
        assertEquals(1, Frames.turns(Direction.NORTH, Direction.EAST));
        assertEquals(Direction.WEST, Frames.turn(Direction.SOUTH, 1));
    }
}
