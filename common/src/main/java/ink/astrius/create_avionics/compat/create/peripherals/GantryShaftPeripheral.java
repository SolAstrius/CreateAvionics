package ink.astrius.create_avionics.compat.create.peripherals;

import com.simibubi.create.content.contraptions.gantry.GantryContraptionEntity;
import com.simibubi.create.content.kinetics.gantry.GantryShaftBlock;
import com.simibubi.create.content.kinetics.gantry.GantryShaftBlockEntity;
import dan200.computercraft.api.lua.LuaFunction;
import ink.astrius.create_avionics.compat.TickFrame;
import ink.astrius.create_avionics.compat.create.peripherals.GantryRail.Carriage;
import ink.astrius.create_avionics.compat.create.peripherals.GantryRail.Rail;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Map;

/**
 * A gantry shaft, the rail a gantry carriage slides along. Attach your computer here, since the
 * carriage turns into a contraption when it moves and only the shaft stays a peripheral. To move
 * the carriage a set distance, drive the shaft with a {@code Create_SequencedGearshift} and call
 * {@code move(distance)}.
 * <p>
 * Positions are counted in blocks from the {@code "start"} shaft, whole while parked and fractional
 * while moving.
 * <h2>Events</h2>
 * <ul>
 *   <li>{@code gantry_departed(position)}: the carriage assembled and started moving</li>
 *   <li>{@code gantry_arrived(position)}: the carriage stopped and became a block again</li>
 *   <li>{@code gantry_stalled(position)}: the carriage is stuck</li>
 *   <li>{@code gantry_assembly_failed(error)}: an assembly attempt failed</li>
 * </ul>
 *
 * @cc.module Create_GantryShaft
 */
public class GantryShaftPeripheral extends KineticPeripheral<GantryShaftBlockEntity> implements ContraptionSurface {

    /** Rail state is polled for edges this often; a full rail scan is not free. */
    private static final int EVENT_POLL_TICKS = 5;

    private String lastState;
    private int tickCounter;

    public GantryShaftPeripheral(final GantryShaftBlockEntity blockEntity) {
        super(blockEntity);
    }

    @NotNull
    @Override
    public String getType() {
        return "Create_GantryShaft";
    }

    // --- Per-shaft state ---

    /**
     * Where this shaft sits in the rail: {@code "start"}, {@code "middle"}, {@code "end"} or
     * {@code "single"}.
     */
    @LuaFunction
    public final String getPart() {
        return this.blockEntity.getBlockState().getValue(GantryShaftBlock.PART).getSerializedName();
    }

    /**
     * The axis the rail runs along: {@code "x"}, {@code "y"} or {@code "z"}.
     */
    @LuaFunction
    public final String getAxis() {
        return this.facing().getAxis().getSerializedName();
    }

    /**
     * True if the rail has redstone power. Powering any shaft on the rail powers the whole rail,
     * disassembling any moving carriage in place and sending rotation out through the carriage
     * instead.
     */
    @LuaFunction
    public final boolean isPowered() {
        return this.blockEntity.getBlockState().getValue(GantryShaftBlock.POWERED);
    }

    /**
     * How fast a carriage on this rail moves in blocks per tick, capped at ±0.49. Positive moves
     * along the shaft's facing direction and negative moves the other way. 0 when the shaft is
     * stalled or not turning. This comes from rotation alone and ignores {@link #isPowered}.
     */
    @LuaFunction
    public final double getMovementSpeed() {
        return TickFrame.read(this.blockEntity, "getMovementSpeed", () -> this.blockEntity.getPinionMovementSpeed());
    }

    /**
     * True if a carriage on this specific shaft block can assemble and move right now. Always
     * {@code false} on a {@code "single"} shaft or a powered rail. Otherwise {@code "middle"} needs
     * any non-zero speed, while {@code "start"} needs positive and {@code "end"} needs negative.
     */
    @LuaFunction
    public final boolean canAssembleOn() {
        return this.blockEntity.canAssembleOn();
    }

    // --- Rail topology ---

    /**
     * Total length of the rail in blocks.
     */
    @LuaFunction(mainThread = true)
    public final int getRailLength() {
        return this.rail().length();
    }

    /**
     * This shaft's position along the rail, from {@code 0} at the {@code "start"} shaft to
     * {@code getRailLength() - 1} at the {@code "end"}.
     */
    @LuaFunction(mainThread = true)
    public final int getRailIndex() {
        return this.rail().index();
    }

    /**
     * Table with {@code x}, {@code y}, {@code z} block coordinates of the rail's {@code "start"}
     * shaft, where index {@code 0} is. Extending the rail at the {@code "start"} end shifts every
     * rail index, so use this to anchor saved waypoints. In world coordinates on the ground, or
     * ship-grid coordinates on a ship.
     */
    @LuaFunction(mainThread = true)
    public final Map<String, Object> getRailStart() {
        final BlockPos start = this.rail().start();
        final Map<String, Object> out = new HashMap<>(3);
        out.put("x", start.getX());
        out.put("y", start.getY());
        out.put("z", start.getZ());
        return out;
    }

    // --- Carriage ---

    /**
     * Full snapshot of the carriage on this rail, or {@code nil} and a reason string if there isn't
     * one:
     * <ul>
     *   <li>{@code position}: rail index, fractional while moving</li>
     *   <li>{@code state}: see {@link #getState}</li>
     *   <li>{@code stalled}: {@code true} if stuck</li>
     *   <li>{@code moving}: {@code true} if moving</li>
     *   <li>{@code id}: carriage block id, while it's a block</li>
     *   <li>{@code error}: last assembly error, if it failed</li>
     *   <li>{@code remaining}: blocks left in a sequenced move, if any</li>
     * </ul>
     */
    @LuaFunction(mainThread = true)
    public final Object[] getCarriage() {
        final Carriage carriage = this.carriage();
        if (carriage == null) return new Object[]{null, "no carriage on this rail"};

        final Map<String, Object> out = new HashMap<>(7);
        out.put("position", carriage.position());
        out.put("state", carriage.state().serialized());
        out.put("moving", carriage.state() == GantryRail.State.MOVING);
        out.put("stalled", carriage.state() == GantryRail.State.STALLED);
        if (carriage.blockPos() != null) out.put("id", KineticReadback.idOf(carriage.blockPos()));
        if (carriage.error() != null) out.put("error", carriage.error());
        if (carriage.remaining() != null) out.put("remaining", carriage.remaining());
        return new Object[]{out};
    }

    /**
     * What the carriage on this rail is doing:
     * <ul>
     *   <li>{@code "empty"}: no carriage on the rail</li>
     *   <li>{@code "parked"}: sitting as a block</li>
     *   <li>{@code "moving"}: assembled and moving</li>
     *   <li>{@code "stalled"}: assembled, but stuck</li>
     *   <li>{@code "failed"}: couldn't assemble (see {@link #getLastAssemblyError})</li>
     * </ul>
     */
    @LuaFunction(mainThread = true)
    public final String getState() {
        return this.state();
    }

    /**
     * The carriage's position along the rail, or {@code nil} if there is no carriage. Counted like
     * {@link #getRailIndex} from {@code 0} at {@code "start"} to {@code getRailLength() - 1} at
     * {@code "end"}, and fractional while moving.
     */
    @LuaFunction(mainThread = true)
    public final Double getCarriagePosition() {
        final Carriage carriage = this.carriage();
        return carriage == null ? null : carriage.position();
    }

    /**
     * True if there is a carriage on this rail, whether parked or moving.
     */
    @LuaFunction(mainThread = true)
    public final boolean hasCarriage() {
        return this.carriage() != null;
    }

    /**
     * The carriage block's id (matching {@code getSelfId}), or {@code nil} if there is no carriage.
     * Also {@code nil} while moving, since the carriage is an entity then.
     */
    @LuaFunction(mainThread = true)
    public final String getCarriageId() {
        final Carriage carriage = this.carriage();
        if (carriage == null || carriage.blockPos() == null) return null;
        return KineticReadback.idOf(carriage.blockPos());
    }

    /**
     * True while the carriage is assembled as a contraption, whether moving or stalled.
     */
    @LuaFunction(mainThread = true)
    public final boolean isAssembled() {
        return GantryRail.movingCarriage(this.level(), this.rail()) != null;
    }

    /**
     * True while the carriage is assembled and stuck on an obstacle.
     */
    @LuaFunction(mainThread = true)
    public final boolean isStalled() {
        final GantryContraptionEntity entity = GantryRail.movingCarriage(this.level(), this.rail());
        return entity != null && entity.isStalled();
    }

    /** The assembled carriage, or nil while parked — see {@link ContraptionSurface}. */
    @Override
    public GantryContraptionEntity contraptionEntity() {
        return GantryRail.movingCarriage(this.level(), this.rail());
    }

    /**
     * Blocks left to travel in the current {@code Create_SequencedGearshift} {@code move(distance)}
     * command, or {@code nil} if the carriage isn't running one.
     */
    @LuaFunction(mainThread = true)
    public final Double getRemainingMovement() {
        final Carriage carriage = this.carriage();
        return carriage == null ? null : carriage.remaining();
    }

    /**
     * Error message from the last assembly attempt, or {@code nil} if it succeeded, none was made,
     * or there is no carriage. Same message the goggles show.
     */
    @LuaFunction(mainThread = true)
    public final String getLastAssemblyError() {
        final Carriage carriage = this.carriage();
        return carriage == null ? null : carriage.error();
    }

    /**
     * Stop the carriage immediately and place its blocks back down where it stands, even mid-rail.
     * Returns {@code true}, or {@code nil} and a reason if nothing was assembled.
     */
    @LuaFunction(mainThread = true)
    public final Object[] disassemble() {
        final GantryContraptionEntity entity = GantryRail.movingCarriage(this.level(), this.rail());
        if (entity == null) return new Object[]{null, "no assembled carriage on this rail"};
        entity.disassemble();
        return new Object[]{true};
    }

    // --- Events ---

    /**
     * Poll the rail for state changes and queue the corresponding events.
     * Called from the block entity's tick; see
     * {@code KineticBlockEntityComputerHookMixin}.
     */
    public void tickComputerEvents() {
        if (++this.tickCounter < EVENT_POLL_TICKS) return;
        this.tickCounter = 0;

        final Carriage carriage = this.carriage();
        final String state = carriage == null ? "empty" : carriage.state().serialized();
        final String previous = this.lastState;
        if (state.equals(previous)) return;
        this.lastState = state;

        // The first observation establishes a baseline; it is not an edge.
        if (previous == null) return;

        switch (state) {
            case "moving" -> queueEvent("gantry_departed", carriage.position());
            case "stalled" -> queueEvent("gantry_stalled", carriage.position());
            case "failed" -> queueEvent("gantry_assembly_failed", carriage.error());
            case "parked" -> {
                if (previous.equals("moving") || previous.equals("stalled")) {
                    queueEvent("gantry_arrived", carriage.position());
                }
            }
            default -> {
            }
        }
    }

    // --- Helpers ---

    private Rail rail() {
        return GantryRail.of(this.blockEntity);
    }

    private Carriage carriage() {
        return GantryRail.carriage(this.level(), this.rail());
    }

    private String state() {
        final Carriage carriage = this.carriage();
        return carriage == null ? "empty" : carriage.state().serialized();
    }

    private Level level() {
        return this.blockEntity.getLevel();
    }

    private Direction facing() {
        return this.blockEntity.getBlockState().getValue(GantryShaftBlock.FACING);
    }
}
