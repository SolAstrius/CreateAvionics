package ink.astrius.create_avionics.mixin.client.create;

import com.llamalad7.mixinextras.sugar.Local;
import com.simibubi.create.content.equipment.goggles.GoggleOverlayRenderer;
import com.simibubi.create.content.equipment.goggles.GogglesItem;
import ink.astrius.create_avionics.content.goggles.GoggleNames;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * Goggles (Create's, or anything that counts as them, such as Aeronautics' aviator's goggles) show
 * the names a computer could use for the block they look at, on top of the overlay: the ship
 * bridge's, each wired modem's next to it, and a computer's side. A block with nothing else to show
 * gets an overlay with just its names. The names come from the server ({@code GoggleNames}). Added once the block's own goggle and hover lines are in,
 * before Create checks whether there is anything to draw.
 */
@Mixin(value = GoggleOverlayRenderer.class, remap = false)
public abstract class GoggleOverlayRendererMixin {

    @Inject(
            method = "renderOverlay",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/multiplayer/ClientLevel;"
                            + "getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;",
                    ordinal = 0
            )
    )
    private static void createAvionics$partName(final GuiGraphics graphics, final DeltaTracker delta, final CallbackInfo ci,
                                                @Local final BlockPos pos, @Local final List<Component> tooltip) {
        final Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !GogglesItem.isWearingGoggles(mc.player)) {
            return;
        }
        final List<Component> lines = GoggleNames.lines(pos);
        if (!lines.isEmpty()) {
            // A section of its own above the block's: Create's sections follow without a gap
            tooltip.addAll(0, lines);
        }
    }
}
