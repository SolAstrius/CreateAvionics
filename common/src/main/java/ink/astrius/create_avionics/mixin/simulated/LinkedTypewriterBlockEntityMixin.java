package ink.astrius.create_avionics.mixin.simulated;

import dan200.computercraft.api.peripheral.AttachedComputerSet;
import dev.simulated_team.simulated.content.blocks.redstone.linked_typewriter.LinkedTypewriterBlockEntity;
import dev.simulated_team.simulated.content.blocks.redstone.linked_typewriter.LinkedTypewriterEntries;
import dev.simulated_team.simulated.service.SimPlatformService;
import ink.astrius.create_avionics.api.simulated.LinkedTypewriterExt;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

@Mixin(value = LinkedTypewriterBlockEntity.class, remap = false)
public abstract class LinkedTypewriterBlockEntityMixin implements LinkedTypewriterExt {

    @Shadow private LinkedTypewriterEntries entryMap;
    @Shadow @Final @Mutable private List<Integer> pressedKeys;

    @Unique
    private final AttachedComputerSet computerHandler = new AttachedComputerSet();

    @Override
    public AttachedComputerSet getComputerHandler() {
        return this.computerHandler;
    }

    /** Computers are handed this very list and go through it beside the server, while someone types. */
    @Inject(method = "<init>", at = @At("TAIL"))
    private void createAvionics$shareKeysSafely(final CallbackInfo ci) {
        this.pressedKeys = new CopyOnWriteArrayList<>(this.pressedKeys);
    }

    @Inject(method = "pressKey", at = @At("TAIL"))
    private void createAvionics$queueKeyEvent(final int key, final CallbackInfo ci) {
        if (SimPlatformService.INSTANCE.isLoaded("computercraft")) {
            this.computerHandler.queueEvent("key", key, true);
        }
    }

    @Inject(method = "releaseKey", at = @At("HEAD"))
    private void createAvionics$queueKeyUpEvent(final int key, final CallbackInfo ci) {
        if (SimPlatformService.INSTANCE.isLoaded("computercraft")) {
            this.computerHandler.queueEvent("key_up", key);
        }
    }

    /**
     * Upstream clears every held key at once when the player leaves the typewriter
     * ({@code disconnectUser}) or it is broken ({@code destroy}), without going through
     * {@code releaseKey}, so computers would never see those keys come up and an event-driven
     * program would think them held forever.
     */
    @Inject(method = {"disconnectUser", "destroy"}, at = @At("HEAD"))
    private void createAvionics$releaseHeldKeys(final CallbackInfo ci) {
        final Level level = ((BlockEntity) (Object) this).getLevel();
        if (level == null || level.isClientSide || !SimPlatformService.INSTANCE.isLoaded("computercraft")) {
            return;
        }
        for (final int key : List.copyOf(this.pressedKeys)) {
            this.computerHandler.queueEvent("key_up", key);
        }
    }
}
