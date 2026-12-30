package ink.astrius.create_avionics.compat.create.peripherals;

import com.simibubi.create.compat.computercraft.implementation.peripherals.SyncedPeripheral;
import com.simibubi.create.content.contraptions.elevator.ElevatorColumn;
import com.simibubi.create.content.contraptions.elevator.ElevatorColumn.ColumnCoords;
import com.simibubi.create.content.contraptions.elevator.ElevatorContactBlock;
import com.simibubi.create.content.contraptions.elevator.ElevatorContactBlockEntity;
import com.simibubi.create.content.decoration.slidingDoor.DoorControl;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.NotNull;

import java.util.Locale;

/**
 * A floor contact in an elevator shaft. It holds the floor's name and door setting, calls the cabin
 * to its level, and powers redstone when the cabin arrives.
 *
 * @cc.module Create_ElevatorContact
 */
public class ElevatorContactPeripheral extends SyncedPeripheral<ElevatorContactBlockEntity> {

    public ElevatorContactPeripheral(final ElevatorContactBlockEntity blockEntity) {
        super(blockEntity);
    }

    @NotNull
    @Override
    public String getType() {
        return "Create_ElevatorContact";
    }

    // --- Identity ---

    /**
     * This contact's id.
     */
    @LuaFunction
    public final String getSelfId() {
        return KineticReadback.idOf(this.blockEntity.getBlockPos());
    }

    /**
     * The ID of this elevator shaft, shared by the pulley and every contact in the column.
     * {@code nil} if the column hasn't initialized yet.
     */
    @LuaFunction
    public final String getColumnId() {
        final ColumnCoords c = this.blockEntity.columnCoords;
        return c == null ? null : KineticReadback.columnIdOf(c);
    }

    /**
     * This contact's Y level.
     */
    @LuaFunction
    public final int getY() {
        return this.blockEntity.getBlockPos().getY();
    }

    // --- Names ---

    /**
     * The short floor name shown on displays and cabin controls, such as {@code "1F"}.
     */
    @LuaFunction
    public final String getShortName() {
        return this.blockEntity.shortName;
    }

    /**
     * The full floor name, such as {@code "Lobby"}.
     */
    @LuaFunction
    public final String getLongName() {
        return this.blockEntity.longName;
    }

    /**
     * Set the short floor name and update displays on the column.
     *
     * @param shortName At most 4 characters.
     * @throws LuaException If {@code shortName} is over 4 characters.
     */
    @LuaFunction(mainThread = true)
    public final void setShortName(final String shortName) throws LuaException {
        limit("short name", shortName, MAX_SHORT);
        this.blockEntity.updateName(shortName, this.blockEntity.longName);
    }

    /**
     * Set the full floor name.
     *
     * @param longName At most 90 characters.
     * @throws LuaException If {@code longName} is over 90 characters.
     */
    @LuaFunction(mainThread = true)
    public final void setLongName(final String longName) throws LuaException {
        limit("long name", longName, MAX_LONG);
        this.blockEntity.updateName(this.blockEntity.shortName, longName);
    }

    // What Create's own screen allows. A name too long for a packet disconnects everyone it is sent to
    private static final int MAX_SHORT = 4;
    private static final int MAX_LONG = 90;

    private static void limit(final String what, final String name, final int most) throws LuaException {
        if (name.length() > most) {
            throw new LuaException(what + " is too long (" + name.length() + " characters, at most " + most + ")");
        }
    }

    // --- Door control ---

    /**
     * Which cabin doors open at this floor: {@code "all"}, {@code "north"}, {@code "east"},
     * {@code "south"}, {@code "west"}, or {@code "none"}.
     */
    @LuaFunction
    public final String getDoorMode() {
        return this.blockEntity.doorControls.mode.name().toLowerCase(Locale.ROOT);
    }

    /**
     * Set which cabin doors open when the elevator arrives at this floor.
     *
     * @param mode {@code "all"}, {@code "north"}, {@code "east"}, {@code "south"}, {@code "west"},
     * or {@code "none"}.
     */
    @LuaFunction(mainThread = true)
    public final void setDoorMode(final String mode) throws LuaException {
        final DoorControl parsed;
        try {
            parsed = DoorControl.valueOf(mode.toUpperCase(Locale.ROOT));
        } catch (final IllegalArgumentException e) {
            throw new LuaException("expected one of 'all', 'north', 'east', 'south', 'west', 'none'");
        }
        this.blockEntity.doorControls.set(parsed);
    }

    // --- State ---

    /**
     * True while receiving redstone power from a neighbor.
     */
    @LuaFunction
    public final boolean isPowered() {
        return this.blockEntity.getBlockState().getValue(ElevatorContactBlock.POWERED);
    }

    /**
     * True while the cabin is on its way to this floor.
     */
    @LuaFunction
    public final boolean isCalling() {
        return this.blockEntity.getBlockState().getValue(ElevatorContactBlock.CALLING);
    }

    /**
     * True while the contact is emitting redstone, which it does briefly when the cabin is at this
     * floor.
     */
    @LuaFunction
    public final boolean isPowering() {
        return this.blockEntity.getBlockState().getValue(ElevatorContactBlock.POWERING);
    }

    /**
     * The short name of the floor the cabin visited most recently.
     */
    @LuaFunction
    public final String getLastReportedFloor() {
        return this.blockEntity.lastReportedCurrentFloor;
    }

    // --- Action ---

    /**
     * Call the cabin to this floor.
     */
    @LuaFunction(mainThread = true)
    public final void call() throws LuaException {
        final ColumnCoords coords = this.blockEntity.columnCoords;
        if (coords == null) throw new LuaException("contact has no column");
        final Level level = this.blockEntity.getLevel();
        if (level == null) throw new LuaException("level not loaded");
        final ElevatorColumn column = ElevatorColumn.get(level, coords);
        if (column == null) throw new LuaException("column not found");

        final BlockPos pos = this.blockEntity.getBlockPos();
        final BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof final ElevatorContactBlock ecb)) {
            throw new LuaException("block is not an elevator contact");
        }
        ecb.callToContactAndUpdate(column, state, level, pos, false);
    }
}
