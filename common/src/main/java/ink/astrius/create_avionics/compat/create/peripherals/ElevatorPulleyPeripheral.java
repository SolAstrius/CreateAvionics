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
 * Create's elevator pulley. Moves a cabin between floor contacts in a column and parks at the
 * target height by itself.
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
     * How far down the cable can reach, in blocks.
     */
    @LuaFunction
    public final int getMaxLength() {
        return RopePulleyPeripheral.maxLength(this.blockEntity);
    }

    /**
     * The Y level of the cabin's redstone contact, rounded to the nearest block. When parked at a
     * floor, this matches that floor's {@code y}. When unassembled, it's the end of the cable.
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
     * True if the cabin has reached its target (within about 0.5 blocks).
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
     * The ID of this elevator's column, or {@code nil} when unassembled. Matches
     * {@code getColumnId()} on every {@code Create_ElevatorContact} in the same shaft.
     */
    @LuaFunction(mainThread = true)
    public final String getColumnId() {
        final ElevatorContraption ec = this.contraption();
        return ec == null ? null : KineticReadback.columnIdOf(ec.getGlobalColumn());
    }

    /**
     * The Y level the cabin is heading to, or {@code nil} if it has no target or isn't assembled.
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
     * The floors on this column from bottom to top, each a table with {@code y}, {@code short_name}
     * and {@code long_name}, or {@code nil} when unassembled.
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
     * The floor the cabin is parked at as a table with {@code y}, {@code short_name} and
     * {@code long_name}, or {@code nil} if it's moving, parked between floors, or unassembled.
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
     * Every contact on this column, or {@code nil} when unassembled. Each entry has:
     * <ul>
     *   <li>{@code y}: Y level</li>
     *   <li>{@code short_name}, {@code long_name}: floor names</li>
     *   <li>{@code calling}: {@code true} while the cabin is heading here</li>
     *   <li>{@code powering}: {@code true} while the cabin is at this floor</li>
     *   <li>{@code door_mode}: which doors open here ({@code "all"}, {@code "north"}, etc.)</li>
     * </ul>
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
     * Slow the cabin to a stop at its current Y level.
     */
    @LuaFunction(mainThread = true)
    public final void stop() throws LuaException {
        this.setTargetY(this.getCurrentY());
    }

    /**
     * Send the cabin to any Y level, even between floors. Unlike {@link #setTargetFloor}, no
     * contact lights up as {@code calling} while it moves. If there is a contact at {@code y}, it
     * still powers and opens the doors when the cabin arrives.
     *
     * @param y Target Y level. Must be between the lowest and highest contacts on the column, or it
     * throws.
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
     * Call the cabin to the floor at {@code y}, just like pulsing that floor's contact.
     *
     * @param y The floor's Y level.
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
