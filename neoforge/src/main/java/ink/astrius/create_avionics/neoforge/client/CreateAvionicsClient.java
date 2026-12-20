package ink.astrius.create_avionics.neoforge.client;

import com.simibubi.create.foundation.item.ItemDescription;
import com.simibubi.create.foundation.item.TooltipModifier;
import ink.astrius.create_avionics.CreateAvionics;
import ink.astrius.create_avionics.content.controller.Controllers;
import ink.astrius.create_avionics.content.instrument.Instruments;
import net.createmod.catnip.lang.FontHelper;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;

@EventBusSubscriber(modid = CreateAvionics.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class CreateAvionicsClient {

    private CreateAvionicsClient() {
    }

    @SubscribeEvent
    public static void registerRenderers(final EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(Instruments.BLOCK_ENTITY.get(), context -> new InstrumentRenderer());
        event.registerBlockEntityRenderer(Controllers.BLOCK_ENTITY.get(), context -> new ControllerRenderer());
    }

    /** Partials aren't referenced by any blockstate, so ask for them to be baked. */
    @SubscribeEvent
    public static void registerPartials(final ModelEvent.RegisterAdditional event) {
        InstrumentRenderer.PARTIALS.forEach(event::register);
        ControllerRenderer.PARTIALS.forEach(event::register);
    }

    /** Create-style tooltips ("Hold [Shift] for Summary"), read from each item's .tooltip.* lang keys. */
    @SubscribeEvent
    public static void registerTooltips(final FMLClientSetupEvent event) {
        event.enqueueWork(() -> BuiltInRegistries.ITEM.entrySet().stream()
                .filter(entry -> CreateAvionics.MOD_ID.equals(entry.getKey().location().getNamespace()))
                .forEach(entry -> TooltipModifier.REGISTRY.register(entry.getValue(),
                        new ItemDescription.Modifier(entry.getValue(), FontHelper.Palette.STANDARD_CREATE))));
    }
}
