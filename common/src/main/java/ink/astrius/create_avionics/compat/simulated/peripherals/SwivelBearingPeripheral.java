package ink.astrius.create_avionics.compat.simulated.peripherals;

import com.simibubi.create.content.contraptions.AssemblyException;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dev.simulated_team.simulated.content.blocks.swivel_bearing.SwivelBearingBlockEntity;
import ink.astrius.create_avionics.api.simulated.SwivelBearingExt;
import ink.astrius.create_avionics.compat.TickFrame;
import ink.astrius.create_avionics.compat.create.peripherals.KineticReadback;
import net.minecraft.core.BlockPos;

import java.util.Locale;
import java.util.UUID;

/**
 * Simulated's bearing for assembling and turning a sub-level. The cog on its rim is what turns it,
 * and {@code turnTo} can tell it where to stop.
 *
 * @cc.module swivel_bearing
 */
public class SwivelBearingPeripheral extends SimKineticPeripheral<SwivelBearingBlockEntity> {

    public SwivelBearingPeripheral(final SwivelBearingBlockEntity blockEntity) {
        super(blockEntity);
    }

    @Override
    public String getType() {
        return "swivel_bearing";
    }

    // --- Assembly ---

    /**
     * True if the bearing has assembled a sub-level.
     */
    @LuaFunction
    public final boolean isAssembled() {
        return this.blockEntity.isAssembled();
    }

    /**
     * Assemble the bearing's contraption into a sub-level. Does nothing if already assembled.
     */
    @LuaFunction(mainThread = true)
    public final void assemble() {
        if (!this.blockEntity.isAssembled()) {
            this.blockEntity.assembleNextTick = true;
        }
    }

    /**
     * Disassemble the sub-level back into world blocks.
     */
    @LuaFunction(mainThread = true)
    public final void disassemble() {
        this.blockEntity.disassemble();
    }

    // --- Angle ---

    /**
     * The angle in degrees where the bearing holds what it carries right now, moved along each tick
     * by the cog. For the goal set with {@link #turnTo}, see {@link #getTurnTarget}. For where the
     * carried part actually sits, see {@link #getAngle}.
     */
    @LuaFunction
    public final double getTargetAngle() {
        return TickFrame.read(this.blockEntity, "getTargetAngle", () -> this.blockEntity.getTargetAngleDegrees());
    }

    /**
     * The bearing's target angle, in radians.
     */
    @LuaFunction
    public final double getTargetAngleRad() {
        return TickFrame.read(this.blockEntity, "getTargetAngleRad", () -> Math.toRadians(this.blockEntity.getTargetAngleDegrees()));
    }

    /**
     * Turn to an angle and hold it. The bearing takes the short way round at the cog's speed,
     * whichever way the cog spins. If the cog stops, it stops too. A cog spinning one way can still
     * drive a flap both ways without a gearshift.
     * <p>
     * It holds the angle only while locked ({@link #isLocked}), which is the default. The target is
     * kept when the bearing reloads.
     *
     * @param angle In degrees, with 0 at the assembled position.
     * @throws LuaException If the angle is not a finite number.
     */
    @LuaFunction(mainThread = true)
    public final void turnTo(final double angle) throws LuaException {
        if (!Double.isFinite(angle)) {
            throw new LuaException("angle must be a finite number");
        }
        this.ext().createAvionics$setTurnTarget(angle);
    }

    /**
     * The angle set with {@link #turnTo} in degrees (-180 to 180), or {@code nil} while the bearing
     * just follows its cog.
     */
    @LuaFunction
    public final Double getTurnTarget() {
        return this.ext().createAvionics$getTurnTarget();
    }

    /**
     * Stop holding a target angle and turn with the cog again.
     */
    @LuaFunction(mainThread = true)
    public final void release() {
        this.ext().createAvionics$setTurnTarget(null);
    }

    /**
     * The actual angle of what the bearing carries in degrees (-180 to 180), or {@code nil} if not
     * assembled. It follows {@link #getTargetAngle} on a stiff spring, so forces like wind on a
     * flap can push it off. While unlocked, it swings freely.
     */
    @LuaFunction(mainThread = true)
    public final Double getAngle() {
        return this.ext().createAvionics$getAngle();
    }

    // --- Topology ---

    /**
     * The id of the paired plate block, or {@code nil} if none is linked. Matches {@code getSelfId}
     * on the plate.
     */
    @LuaFunction
    public final String getPlateId() {
        final BlockPos p = this.blockEntity.getPlatePos();
        return p == null ? null : KineticReadback.idOf(p);
    }

    /**
     * The UUID of the assembled sub-level, or {@code nil} if not assembled.
     */
    @LuaFunction
    public final String getSubLevelId() {
        final UUID id = this.blockEntity.getSubLevelID();
        return id == null ? null : id.toString();
    }

    // --- Locking ---

    private SwivelBearingExt ext() {
        return (SwivelBearingExt) this.blockEntity;
    }

    /**
     * True if the bearing is locked and holding its sub-level in place.
     */
    @LuaFunction
    public final boolean isLocked() {
        return this.ext().createAvionics$isLocking();
    }

    /**
     * How the bearing's lock reacts to redstone:
     * <ul>
     *   <li>{@code "locked_always"}: always locked</li>
     *   <li>{@code "locked_default"}: locked, redstone unlocks it</li>
     *   <li>{@code "unlocked_default"}: unlocked, redstone locks it</li>
     *   <li>{@code "unlocked_always"}: always unlocked</li>
     * </ul>
     */
    @LuaFunction
    public final String getLockingMode() {
        return this.ext().createAvionics$getLockingMode();
    }

    /**
     * Set how the bearing's lock reacts to redstone.
     *
     * @param mode See {@link #getLockingMode} for the values.
     */
    @LuaFunction(mainThread = true)
    public final void setLockingMode(final String mode) throws LuaException {
        final int ordinal = switch (mode.toLowerCase(Locale.ROOT)) {
            case "locked_always" -> 0;
            case "locked_default" -> 1;
            case "unlocked_default" -> 2;
            case "unlocked_always" -> 3;
            default -> throw new LuaException(
                "expected 'locked_always', 'locked_default', 'unlocked_default', or 'unlocked_always'");
        };
        this.ext().createAvionics$setLockingModeOrdinal(ordinal);
    }

    // --- Assembly diagnostics ---

    /**
     * The error message from the last {@link #assemble} call, or {@code nil} if it succeeded or
     * hasn't been called.
     */
    @LuaFunction
    public final String getLastAssemblyException() {
        final AssemblyException e = this.blockEntity.getLastAssemblyException();
        return e == null ? null : e.getMessage();
    }
}
