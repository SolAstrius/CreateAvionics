package ink.astrius.create_avionics.compat.create.peripherals;

import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.contraptions.pulley.PulleyBlockEntity;
import com.simibubi.create.infrastructure.config.AllConfigs;
import dan200.computercraft.api.lua.LuaFunction;
import ink.astrius.create_avionics.compat.TickFrame;
import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.NotNull;

/**
 * A rope pulley. Vertical contraption movement: the platform descends as the
 * shaft turns one way, ascends as it turns the other. Like the piston, motion
 * is purely kinetic-driven — no setpoint either in vanilla or here.
 *
 * <p>Drive programmatically via an upstream {@code Create_SequencedGearshift}'s
 * {@code move(distance)} (one revolution = one block of rope extension).</p>
 *
 * <p>Wide platforms span multiple pulleys via Create's "mirror" mechanism: one
 * pulley is the parent (does the assembly), others become passive children
 * inheriting motion. {@link #getMirrorParentId} and {@link #isMirrorChild}
 * surface this for SCADA dashboards.</p>
 *
 * @cc.module Create_RopePulley
 */
public class RopePulleyPeripheral extends FreeActuatorPeripheral<PulleyBlockEntity> {

    public RopePulleyPeripheral(final PulleyBlockEntity blockEntity) {
        super(blockEntity);
    }

    @NotNull
    @Override
    public String getType() {
        return "Create_RopePulley";
    }

    // --- State ---

    /**
     * Get the maximum extension this pulley can reach, in blocks. Bounded by
     * the {@code maxRopeLength} server config and the pulley's height above
     * the world's minimum build Y.
     *
     * @return The maximum extension in blocks.
     */
    @LuaFunction
    public final int getMaxLength() {
        return maxLength(this.blockEntity);
    }

    /**
     * Get the Y coordinate of the end of the rope: the pulley's own Y when
     * retracted. The platform hangs one block below it. Same value a
     * Threshold Switch attached to this pulley would read.
     *
     * @return The Y of the end of the rope.
     */
    @LuaFunction
    public final int getCurrentY() {
        return TickFrame.read(this.blockEntity, "getCurrentY", () -> this.blockEntity.getCurrentValue());
    }

    // --- Mirroring ---

    /**
     * Check whether this pulley is a mirror child (passive follower of
     * another pulley's contraption). Wide platforms sync multiple pulleys
     * via this mechanism — one parent does the assembly, others mirror its
     * motion.
     *
     * @return True if this pulley is mirroring another.
     */
    @LuaFunction
    public final boolean isMirrorChild() {
        return this.blockEntity.getMirrorParent() != null;
    }

    /**
     * Get the id of the pulley this one mirrors, or nil if independent. Same
     * opaque-token flavor as {@code getSelfId} on a peripheral wrapping the
     * parent pulley — matchable for equality.
     *
     * @return The parent pulley's id, or nil.
     */
    @LuaFunction
    public final String getMirrorParentId() {
        final BlockPos p = this.blockEntity.getMirrorParent();
        return p == null ? null : KineticReadback.idOf(p);
    }

    // --- Errors ---

    /**
     * The assembled contraption, or nil while retracted/extended and idle —
     * see {@link ContraptionSurface}. For a mirror child this is the same
     * entity {@link #getMirrorParentId} points at, via
     * {@code PulleyBlockEntity#getAttachedContraption}.
     */
    @Override
    public AbstractContraptionEntity contraptionEntity() {
        return this.blockEntity.getAttachedContraption();
    }

    /** How far any pulley, elevator or not, can lower its rope: the config's limit or the world's bottom. */
    static int maxLength(final PulleyBlockEntity pulley) {
        if (pulley.getLevel() == null) return 0;
        final int below = pulley.getBlockPos().getY() - 1 - pulley.getLevel().getMinBuildHeight();
        return Math.max(0, Math.min(AllConfigs.server().kinetics.maxRopeLength.get(), below));
    }
}
