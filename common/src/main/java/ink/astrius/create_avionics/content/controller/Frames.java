package ink.astrius.create_avionics.content.controller;

import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Where a vehicle's blocks sit, in terms that outlast the vehicle being taken apart and put
 * together again. Sable gives every assembly a fresh plot, so a block's position changes each
 * time; its place relative to the controller doesn't. A block on the ship is saved by its offset
 * from the controller, counted ahead, to the right and up from the controller's facing, which
 * turns with the blocks when a ship is put down or assembled turned. A block on a sub-level a
 * joint carries is saved by its offset from that sub-level's plot centre (where Sable puts the
 * block it was assembled from), and the sub-level by the joint that carries it. A carried
 * sub-level that was never taken apart keeps its plot, so its blocks are also found by position.
 */
public final class Frames {

    /** A sub-level a joint carries: the joint's word and position on the sub-level {@code on}. */
    public record Carried(UUID id, UUID on, String word, BlockPos joint, BlockPos centre, BoundingBox3ic bounds) {
    }

    private record Frame(UUID id, String key, BlockPos origin, BoundingBox3ic bounds) {
    }

    private static final String POS = "Pos";
    private static final String BODY = "Body";
    private static final String BODY_ID = "BodyId";

    private final BlockPos own;
    private final Direction facing;
    private final @Nullable UUID main;
    private final List<Carried> carried;
    private final List<Frame> frames = new ArrayList<>();
    private final Map<String, Frame> byKey = new HashMap<>();
    private final Map<UUID, Frame> byId = new HashMap<>();

    private Frames(final BlockPos own, final Direction facing, final @Nullable UUID main, final List<Carried> carried) {
        this.own = own.immutable();
        this.facing = facing.getAxis().isHorizontal() ? facing : Direction.NORTH;
        this.main = main;
        this.carried = List.copyOf(carried);
        // Nearest first, so a joint's sub-level always has its frame before the sub-levels it carries
        for (final Carried c : this.carried) {
            final Frame parent = c.on().equals(main) ? null : this.byId.get(c.on());
            if (parent == null && !c.on().equals(main)) {
                continue;
            }
            final BlockPos parentOrigin = parent == null ? this.own : parent.origin();
            final String parentKey = parent == null ? "" : parent.key();
            final int[] at = this.offset(c.joint(), parentOrigin);
            final String key = parentKey + "/" + c.word() + "@" + at[0] + "," + at[1] + "," + at[2];
            final Frame frame = new Frame(c.id(), key, c.centre().immutable(), c.bounds());
            this.frames.add(frame);
            this.byKey.putIfAbsent(key, frame);
            this.byId.put(c.id(), frame);
        }
    }

    /** The frames of a controller on the ship {@code main} whose joints carry {@code carried}, nearest first. */
    public static Frames of(final BlockPos own, final Direction facing, final UUID main, final List<Carried> carried) {
        return new Frames(own, facing, main, carried);
    }

    /** Only the controller's own frame: on the ground, or before the first scan. */
    public static Frames own(final BlockPos own, final Direction facing) {
        return new Frames(own, facing, null, List.of());
    }

    /** The same sub-levels, measured from another controller on the same ship. */
    public Frames from(final BlockPos own, final Direction facing) {
        return new Frames(own, facing, this.main, this.carried);
    }

    /** Write where {@code pos} is into a saved entry. */
    public void write(final CompoundTag entry, final BlockPos pos) {
        entry.putLong(POS, pos.asLong());
        Frame in = null;
        for (final Frame f : this.frames) {
            if (contains(f.bounds(), pos)) {
                in = f;
                break;
            }
        }
        final int[] at = this.offset(pos, in == null ? this.own : in.origin());
        entry.putInt("F", at[0]);
        entry.putInt("R", at[1]);
        entry.putInt("U", at[2]);
        if (in != null) {
            entry.putString(BODY, in.key());
            entry.putUUID(BODY_ID, in.id());
        }
    }

    /**
     * The position a saved entry is at now, or null when it is on a sub-level these frames don't
     * have (yet). Entries saved before offsets were are taken at their position.
     */
    public @Nullable BlockPos read(final CompoundTag entry) {
        if (!entry.contains("F")) {
            return BlockPos.of(entry.getLong(POS));
        }
        final String key = entry.getString(BODY);
        final BlockPos origin;
        if (key.isEmpty()) {
            origin = this.own;
        } else if (entry.hasUUID(BODY_ID) && this.byId.containsKey(entry.getUUID(BODY_ID))) {
            return BlockPos.of(entry.getLong(POS));
        } else {
            final Frame frame = this.byKey.get(key);
            if (frame == null) {
                return null;
            }
            origin = frame.origin();
        }
        return this.at(entry.getInt("F"), entry.getInt("R"), entry.getInt("U"), origin);
    }

    /** {@code pos} from {@code origin}: ahead, to the right, up. */
    int[] offset(final BlockPos pos, final BlockPos origin) {
        final Direction right = this.facing.getClockWise();
        final int dx = pos.getX() - origin.getX();
        final int dz = pos.getZ() - origin.getZ();
        return new int[]{
                dx * this.facing.getStepX() + dz * this.facing.getStepZ(),
                dx * right.getStepX() + dz * right.getStepZ(),
                pos.getY() - origin.getY()};
    }

    BlockPos at(final int ahead, final int toRight, final int up, final BlockPos origin) {
        final Direction right = this.facing.getClockWise();
        return origin.offset(
                ahead * this.facing.getStepX() + toRight * right.getStepX(),
                up,
                ahead * this.facing.getStepZ() + toRight * right.getStepZ());
    }

    private static boolean contains(final @Nullable BoundingBox3ic box, final BlockPos pos) {
        return box != null
                && pos.getX() >= box.minX() && pos.getX() <= box.maxX()
                && pos.getY() >= box.minY() && pos.getY() <= box.maxY()
                && pos.getZ() >= box.minZ() && pos.getZ() <= box.maxZ();
    }

    /** Quarter turns clockwise from {@code from} to {@code to}, both horizontal. */
    public static int turns(final Direction from, final Direction to) {
        return Math.floorMod(to.get2DDataValue() - from.get2DDataValue(), 4);
    }

    /** {@code from} turned clockwise {@code turns} quarter turns. */
    public static Direction turn(final Direction from, final int turns) {
        return Direction.from2DDataValue(Math.floorMod(from.get2DDataValue() + turns, 4));
    }
}
