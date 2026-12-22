package ink.astrius.create_avionics.compat.create.peripherals;

import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.contraptions.elevator.ElevatorColumn;
import com.simibubi.create.content.contraptions.elevator.ElevatorContactBlock;
import com.simibubi.create.content.contraptions.elevator.ElevatorContactBlockEntity;
import com.simibubi.create.content.contraptions.elevator.ElevatorContraption;
import com.simibubi.create.content.contraptions.elevator.ElevatorPulleyBlockEntity;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import ink.astrius.create_avionics.api.create.ElevatorPulleyExt;
import ink.astrius.create_avionics.compat.TickFrame;
import net.createmod.catnip.data.Couple;
import net.createmod.catnip.data.IntAttached;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * An elevator pulley — Create's smart-floor lift. Drives a cabin between
 * floor contacts placed in a column; motion is target-driven (sqrt-decel
 * convergence to {@code currentTarget}), not gearshift-driven.
 *
 * <p>Lua control mirrors the player's options:</p>
 * <ul>
 *   <li>Right-click empty hand on the pulley → {@link #assemble} /
 *       {@link #disassemble}.</li>
 *   <li>Pulse a floor contact (or click an in-cabin Contraption Controls
 *       widget) → {@link #setTargetFloor}.</li>
 * </ul>
 *
 * <p>Floor identity is owned by the contact peripherals. Use
 * {@link #getFloors} to enumerate them, or pair with
 * {@code Create_ElevatorContact} peripherals on the same column.</p>
 *
 * @cc.module Create_ElevatorPulley
 */
public class ElevatorPulleyPeripheral extends LinearActuatorPeripheral<ElevatorPulleyBlockEntity> {

    public ElevatorPulleyPeripheral(final ElevatorPulleyBlockEntity blockEntity) {
        super(blockEntity);
    }

    @NotNull
    @Override
    public String getType() {
        return "Create_ElevatorPulley";
    }

    // --- Cabin motion ---

    /**
     * Get the maximum extension this pulley can reach, in blocks.
     *
     * @return The maximum extension.
     */
    @LuaFunction
    public final int getMaxLength() {
        return RopePulleyPeripheral.maxLength(this.blockEntity);
    }

    /**
     * Get the cabin's current Y level, to the nearest block: the height of its redstone contact, so
     * parked at a floor it is that floor's {@code y}, whatever the cabin's shape. Unassembled, the
     * height of the end of the cable.
     *
     * @return The cabin's Y.
     */
    @LuaFunction
    public final int getCurrentY() {
        return TickFrame.read(this.blockEntity, "getCurrentY", () -> {
            final ElevatorContraption ec = this.contraption();
            // maxContactY is where the contact is with the cable all the way in
            return ec == null
                    ? this.blockEntity.getCurrentValue()
                    : ec.maxContactY - Math.round(this.blockEntity.offset);
        });
    }

    /**
     * Check whether the cabin has arrived at its current target floor (within
     * the elevator's tolerance, ~0.5 blocks).
     *
     * @return True if arrived.
     */
    @LuaFunction
    public final boolean isArrived() {
        return TickFrame.read(this.blockEntity, "isArrived", () -> {
            final ElevatorContraption ec = this.contraption();
            return ec == null ? !this.blockEntity.running : ec.arrived;
        });
    }

    // --- Column / floors ---

    /**
     * Get the opaque id of this cabin's column, or nil when unassembled.
     * Matches {@code Create_ElevatorContact.getColumnId()} on every contact
     * on the same column — equality-comparable for cross-peripheral grouping.
     * <p>Column resolution touches server-thread-only state.
     *
     * @return The column id, or nil.
     */
    @LuaFunction(mainThread = true)
    public final String getColumnId() {
        final ElevatorContraption ec = this.contraption();
        return ec == null ? null : KineticReadback.columnIdOf(ec.getGlobalColumn());
    }

    /**
     * Get the Y level the cabin is currently heading to, or nil when no
     * target is selected (e.g. just-assembled and idle, or unassembled).
     *
     * @return The target Y, or nil.
     */
    @LuaFunction(mainThread = true)
    public final Integer getCurrentTargetY() {
        final ElevatorContraption ec = this.contraption();
        if (ec == null) return null;
        final Level level = this.blockEntity.getLevel();
        if (level == null) return null;
        return ec.getCurrentTargetY(level);
    }

    /**
     * Get the list of floors on this cabin's column, ordered bottom-to-top.
     * Each entry is a table {@code {y, short_name, long_name}}. Returns nil
     * when unassembled.
     *
     * @return A list of floor tables, or nil.
     */
    @LuaFunction(mainThread = true)
    public final List<Map<String, Object>> getFloors() {
        final ElevatorColumn column = this.column();
        if (column == null) return null;

        final List<IntAttached<Couple<String>>> raw = column.compileNamesList();
        final List<Map<String, Object>> out = new ArrayList<>(raw.size());
        for (final IntAttached<Couple<String>> entry : raw) {
            final Couple<String> names = entry.getSecond();
            final Map<String, Object> e = new HashMap<>();
            e.put("y", entry.getFirst());
            e.put("short_name", names.getFirst());
            e.put("long_name", names.getSecond());
            out.add(e);
        }
        return out;
    }

    /**
     * Get the floor the cabin is currently parked at, or nil if the cabin
     * isn't currently arrived at any known floor (in transit, parked
     * between floors via {@link #setTargetY}, or unassembled).
     * <p>
     * Same shape as one entry of {@link #getFloors}: {@code {y, short_name,
     * long_name}}.
     *
     * @return The current floor table, or nil.
     */
    @LuaFunction(mainThread = true)
    public final Map<String, Object> getCurrentFloor() {
        if (!this.isArrived()) return null;
        final Integer ty = this.getCurrentTargetY();
        if (ty == null) return null;
        final List<Map<String, Object>> floors = this.getFloors();
        if (floors == null) return null;
        for (final Map<String, Object> f : floors) {
            if (((Number) f.get("y")).intValue() == ty) return f;
        }
        return null;
    }

    /**
     * Get every contact on this cabin's column with its current state.
     * <p>
     * Each entry is a table:
     * <ul>
     *   <li>{@code y}: contact's Y</li>
     *   <li>{@code short_name}, {@code long_name}: floor names</li>
     *   <li>{@code calling}: this contact is the column's selected target</li>
     *   <li>{@code powering}: cabin is at this floor right now</li>
     *   <li>{@code door_mode}: contact's door mode (e.g. {@code all},
     *       {@code north}, ...)</li>
     * </ul>
     * Returns nil when unassembled or the column is unavailable.
     *
     * @return A list of contact tables, or nil.
     */
    @LuaFunction(mainThread = true)
    public final List<Map<String, Object>> getColumnContacts() {
        final ElevatorColumn column = this.column();
        if (column == null) return null;
        final Level level = this.blockEntity.getLevel();

        final List<Map<String, Object>> out = new ArrayList<>();
        for (final BlockPos pos : column.getContacts()) {
            final BlockState state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof ElevatorContactBlock)) continue;
            final BlockEntity be = level.getBlockEntity(pos);
            if (!(be instanceof final ElevatorContactBlockEntity ecbe)) continue;

            final Map<String, Object> entry = new HashMap<>();
            entry.put("y", pos.getY());
            entry.put("short_name", ecbe.shortName);
            entry.put("long_name", ecbe.longName);
            entry.put("calling", state.getValue(ElevatorContactBlock.CALLING));
            entry.put("powering", state.getValue(ElevatorContactBlock.POWERING));
            entry.put("door_mode", ecbe.doorControls.mode.name().toLowerCase(Locale.ROOT));
            out.add(entry);
        }
        return out;
    }

    /**
     * Halt the cabin at its current Y (sets the target to the current
     * position). The cabin decelerates smoothly and parks. Equivalent to
     * {@link #setTargetY} with {@link #getCurrentY}; convenience.
     */
    @LuaFunction(mainThread = true)
    public final void stop() throws LuaException {
        this.setTargetY(this.getCurrentY());
    }

    /**
     * Send the cabin to a free-form Y level, regardless of whether a floor
     * contact exists there.
     * <p>
     * The cabin physically moves to that Y using the same target-driven
     * motion the contact system uses. <b>Differences vs. {@link #setTargetFloor}:</b>
     * <ul>
     *   <li>No floor contact gets {@code CALLING} (no button "lights up").</li>
     *   <li>{@code POWERING} on arrival fires only if a contact happens to be
     *       at the destination Y — door logic triggers accordingly.</li>
     * </ul>
     * Bounded to the cabin's reachable range ({@code minContactY ..
     * maxContactY}); throws {@code LuaException} if outside.
     *
     * @param y The destination Y coordinate.
     */
    @LuaFunction(mainThread = true)
    public final void setTargetY(final int y) throws LuaException {
        final ElevatorColumn column = this.requireColumn();
        final ElevatorContraption ec = this.contraption();

        if (ec.isTargetUnreachable(y)) throw new LuaException("Y=" + y + " is out of cable reach");
        column.target(y);
        column.markDirty();
    }

    /**
     * Send the cabin to the floor at the given world Y. Equivalent to a
     * redstone pulse on that floor's contact, or a player using an in-cabin
     * Contraption Controls UI to pick the floor.
     *
     * @param y The destination floor's Y coordinate.
     */
    @LuaFunction(mainThread = true)
    public final void setTargetFloor(final int y) throws LuaException {
        final ElevatorColumn column = this.requireColumn();
        final ElevatorContraption ec = this.contraption();
        final Level level = this.blockEntity.getLevel();

        final boolean exists = column.getContacts().stream().anyMatch(p -> p.getY() == y);
        if (!exists) throw new LuaException("no floor contact at Y=" + y);
        if (ec.isTargetUnreachable(y)) throw new LuaException("Y=" + y + " is out of cable reach");

        final BlockPos contactPos = column.contactAt(y);
        final BlockState contactState = level.getBlockState(contactPos);
        if (!(contactState.getBlock() instanceof final ElevatorContactBlock ecb)) {
            throw new LuaException("expected an elevator contact at Y=" + y);
        }
        ecb.callToContactAndUpdate(column, contactState, level, contactPos, false);
    }

    // --- Helpers ---

    private ElevatorContraption contraption() {
        final AbstractContraptionEntity moved = this.blockEntity.movedContraption;
        return moved != null && moved.getContraption() instanceof final ElevatorContraption ec ? ec : null;
    }

    // Create's getMovementSpeed takes the elevator one step of its acceleration further each time it is
    // asked, and getInterpolatedOffset asks it, so reading them would change how the cabin moves

    @Override
    protected double offsetNow() {
        return Math.max(0, this.blockEntity.offset + 0.5 * this.speedNow());
    }

    @Override
    protected double speedNow() {
        return ((ElevatorPulleyExt) this.blockEntity).createAvionics$getSpeed();
    }

    /** The column this cabin runs in, or null when unassembled or unavailable. Server thread only. */
    private @Nullable ElevatorColumn column() {
        final ElevatorContraption ec = this.contraption();
        final Level level = this.blockEntity.getLevel();
        return ec == null || level == null ? null : ElevatorColumn.get(level, ec.getGlobalColumn());
    }

    /** {@link #column}, or an error saying what is missing. */
    private ElevatorColumn requireColumn() throws LuaException {
        if (this.contraption() == null) throw new LuaException("elevator pulley is not assembled");
        if (this.blockEntity.getLevel() == null) throw new LuaException("level not loaded");
        final ElevatorColumn column = this.column();
        if (column == null) throw new LuaException("column not found");
        return column;
    }
}
