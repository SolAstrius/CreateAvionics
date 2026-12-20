package ink.astrius.create_avionics.mixin.propulsion;

import ink.astrius.create_avionics.api.create.ExternallyControlled;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Create Propulsion's redstone transmission stops reading redstone whenever a computer is attached,
 * and the ship bridge attaches every computer on the ship. This makes it follow redstone until a
 * script sets its shift level, and again after {@code releaseSignal()}, like Simulated's analog
 * transmission; {@code AbstractComputerBehaviourMixin} applies the flag. Targeted by name, so
 * Propulsion isn't a build dependency; every injection is optional, so a Propulsion that renames
 * them only loses this ({@code PropulsionModule} logs what is missing).
 */
@Pseudo
@Mixin(targets = "dev.propulsionteam.propulsionsimulated.content.redstone_transmission.RedstoneTransmissionBlockEntity",
        remap = false)
public abstract class RedstoneTransmissionBlockEntityMixin implements ExternallyControlled {

    @Unique
    private volatile boolean createAvionics$externallyControlled = false;

    @Override
    public boolean createAvionics$isExternallyControlled() {
        return this.createAvionics$externallyControlled;
    }

    @Override
    public void createAvionics$setExternallyControlled(final boolean controlled) {
        this.createAvionics$externallyControlled = controlled;
    }

    /** {@code setShiftLevel} from a computer: the script takes control. */
    @Inject(method = "setShiftFromPeripheral(I)V", at = @At("HEAD"), require = 0)
    private void createAvionics$takeControl(final int shift, final CallbackInfo ci) {
        this.createAvionics$externallyControlled = true;
    }

    @Inject(method = "write(Lnet/minecraft/nbt/CompoundTag;Lnet/minecraft/core/HolderLookup$Provider;Z)V",
            at = @At("TAIL"), require = 0)
    private void createAvionics$writeExternallyControlled(final CompoundTag tag, final HolderLookup.Provider registries,
                                                          final boolean clientPacket, final CallbackInfo ci) {
        if (!clientPacket) {
            tag.putBoolean("AvionicsExternallyControlled", this.createAvionics$externallyControlled);
        }
    }

    @Inject(method = "read(Lnet/minecraft/nbt/CompoundTag;Lnet/minecraft/core/HolderLookup$Provider;Z)V",
            at = @At("TAIL"), require = 0)
    private void createAvionics$readExternallyControlled(final CompoundTag tag, final HolderLookup.Provider registries,
                                                         final boolean clientPacket, final CallbackInfo ci) {
        if (!clientPacket) {
            this.createAvionics$externallyControlled = tag.getBoolean("AvionicsExternallyControlled");
        }
    }
}
