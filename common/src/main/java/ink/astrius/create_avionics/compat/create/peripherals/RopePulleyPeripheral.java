package ink.astrius.create_avionics.compat.create.peripherals;

import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.contraptions.pulley.PulleyBlockEntity;
import com.simibubi.create.infrastructure.config.AllConfigs;
import dan200.computercraft.api.lua.LuaFunction;
import ink.astrius.create_avionics.compat.TickFrame;
import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.NotNull;

/**
 * Create's rope pulley. To move the platform by a set distance, drive the pulley through a
 * {@code Create_SequencedGearshift} ({@code move}, one revolution per block of rope).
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
     * How far the rope can extend, in blocks. Limited by the {@code maxRopeLength} server config
     * and the bottom of the world.
     */
    @LuaFunction
    public final int getMaxLength() {
        return maxLength(this.blockEntity);
    }

    /**
     * The Y coordinate of the end of the rope. Equals the pulley's own Y when retracted, one block
     * above the platform.
     */
    @LuaFunction
    public final int getCurrentY() {
        return TickFrame.read(this.blockEntity, "getCurrentY", () -> this.blockEntity.getCurrentValue());
    }

    // --- Mirroring ---

    /**
     * True if this pulley is passively following another pulley on the same wide platform.
     */
    @LuaFunction
    public final boolean isMirrorChild() {
        return this.blockEntity.getMirrorParent() != null;
    }

    /**
     * The id of the pulley this one follows, or {@code nil} if it runs on its own. Matches
     * {@code getSelfId} on the parent pulley.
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
