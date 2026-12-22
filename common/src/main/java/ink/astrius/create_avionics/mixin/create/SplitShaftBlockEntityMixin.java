package ink.astrius.create_avionics.mixin.create;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.transmission.SplitShaftBlockEntity;
import ink.astrius.create_avionics.api.create.RedstoneHoldExt;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/**
 * Keeps whether a script holds a clutch, gearshift or directional gearshift, across a reload and a
 * ship's assembly; see {@link ink.astrius.create_avionics.compat.create.RedstoneHold}.
 */
@Mixin(value = SplitShaftBlockEntity.class, remap = false)
public abstract class SplitShaftBlockEntityMixin extends KineticBlockEntity implements RedstoneHoldExt {

    @Unique
    private boolean createAvionics$held;

    private SplitShaftBlockEntityMixin() {
        super(null, null, null);
    }

    @Override
    public boolean createAvionics$held() {
        return this.createAvionics$held;
    }

    @Override
    public void createAvionics$setHeld(final boolean held) {
        this.createAvionics$held = held;
        this.setChanged();
    }

    @Override
    protected void write(final CompoundTag compound, final HolderLookup.Provider registries, final boolean clientPacket) {
        super.write(compound, registries, clientPacket);
        if (!clientPacket && this.createAvionics$held) {
            compound.putBoolean("CreateAvionicsHeld", true);
        }
    }

    @Override
    protected void read(final CompoundTag compound, final HolderLookup.Provider registries, final boolean clientPacket) {
        super.read(compound, registries, clientPacket);
        if (!clientPacket) {
            this.createAvionics$held = compound.getBoolean("CreateAvionicsHeld");
        }
    }
}
