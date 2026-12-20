package ink.astrius.create_avionics.mixin.cc;

import dan200.computercraft.api.network.wired.WiredNode;
import dan200.computercraft.api.peripheral.IComputerAccess;
import dan200.computercraft.shared.peripheral.modem.wired.WiredModemPeripheral;
import ink.astrius.create_avionics.CreateAvionics;
import ink.astrius.create_avionics.content.controller.ShipBridge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Answers a ship part's 0.7.0 name ({@code ship_Create_SequencedGearshift_7}) with the part under
 * its current one, for scripts written before handles spelled types the new way. Only a name the
 * network doesn't have is looked up, and {@code getNames} lists current names only. Remove with
 * the deprecated names.
 */
@Mixin(value = WiredModemPeripheral.class, remap = false)
public abstract class WiredModemPeripheralMixin {

    /** Old names already reported in the log, once each. */
    @Unique
    private static final Set<String> createAvionics$reported = ConcurrentHashMap.newKeySet();

    @Shadow
    public abstract WiredNode getNode();

    /** The names this computer has on the network; values are CC's private wrapper type. */
    @Shadow
    private native ConcurrentMap<String, Object> getWrappers(IComputerAccess computer);

    @Inject(method = "getWrapper", at = @At("RETURN"), cancellable = true)
    private void createAvionics$oldName(final IComputerAccess computer, final String remoteName,
                                        final CallbackInfoReturnable<Object> cir) {
        if (cir.getReturnValue() != null) {
            return;
        }
        final String now = ShipBridge.currentName(this.getNode(), remoteName);
        if (now == null) {
            return;
        }
        if (createAvionics$reported.add(remoteName)) {
            CreateAvionics.LOGGER.warn("A computer used the old peripheral name {}; it is now {}. "
                    + "Old names work until the next release.", remoteName, now);
        }
        final ConcurrentMap<String, Object> wrappers = this.getWrappers(computer);
        if (wrappers != null) {
            cir.setReturnValue(wrappers.get(now));
        }
    }
}
