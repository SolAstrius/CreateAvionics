package ink.astrius.create_avionics.neoforge;

import ink.astrius.create_avionics.content.instrument.AtmosphereSources;
import net.neoforged.fml.event.config.ModConfigEvent;
import ink.astrius.create_avionics.content.goggles.GoggleNames;
import ink.astrius.create_avionics.content.goggles.PeripheralNamesLookup;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import com.simibubi.create.AllBlockEntityTypes;
import com.simibubi.create.compat.Mods;
import dan200.computercraft.api.network.wired.WiredElementCapability;
import dan200.computercraft.api.peripheral.IPeripheral;
import dan200.computercraft.api.peripheral.PeripheralCapability;
import dan200.computercraft.impl.Peripherals;
import ink.astrius.create_avionics.CreateAvionics;
import ink.astrius.create_avionics.api.create.ElevatorContactExt;
import ink.astrius.create_avionics.api.create.ElevatorPulleyExt;
import ink.astrius.create_avionics.api.create.GantryShaftExt;
import ink.astrius.create_avionics.api.create.LinearActuatorExt;
import ink.astrius.create_avionics.api.create.MechanicalBearingExt;
import ink.astrius.create_avionics.compat.cc.ComposingPeripheral;
import ink.astrius.create_avionics.compat.cc.PeripheralComposition;
import ink.astrius.create_avionics.compat.cc.PeripheralExtensions;
import ink.astrius.create_avionics.compat.gng.GadgetsPeripherals;
import ink.astrius.create_avionics.compat.loconautics.KnucklePeripheral;
import ink.astrius.create_avionics.compat.simurail.CouplerPeripheral;
import ink.astrius.create_avionics.compat.simurail.PhysicsRollerPeripheral;
import ink.astrius.create_avionics.content.controller.Controllers;
import ink.astrius.create_avionics.content.controller.ShipBridge;
import ink.astrius.create_avionics.content.controller.ShipScan;
import ink.astrius.create_avionics.content.instrument.Instrument;
import ink.astrius.create_avionics.content.instrument.InstrumentSources;
import ink.astrius.create_avionics.content.instrument.Instruments;
import ink.astrius.create_avionics.content.radar.Radars;
import ink.astrius.create_avionics.neoforge.client.AvionicsClientConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

@Mod(CreateAvionics.MOD_ID)
public class CreateAvionicsNeoForge {

    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, CreateAvionics.MOD_ID);

    /** The mod's own tab, placed after Create's. */
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("base",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup." + CreateAvionics.MOD_ID))
                    .icon(() -> Instruments.BLOCKS_BY_INSTRUMENT.get(Instrument.BAROMETER).toStack())
                    .withTabsBefore(ResourceLocation.fromNamespaceAndPath("create", "palettes"))
                    .displayItems((parameters, output) -> {
                        output.accept(Controllers.BLOCK.get());
                        output.accept(Radars.MK1.get());
                        Instruments.BLOCKS_BY_INSTRUMENT.values().forEach(output::accept);
                    })
                    .build());

    public CreateAvionicsNeoForge(final IEventBus bus, final ModContainer container) {
        CreateAvionics.LOGGER.info("Loaded {}", CreateAvionics.MOD_NAME);
        container.registerConfig(ModConfig.Type.CLIENT, AvionicsClientConfig.SPEC);
        container.registerConfig(ModConfig.Type.SERVER, AvionicsServerConfig.SPEC);
        bus.addListener(ModConfigEvent.Loading.class, AvionicsServerConfig::apply);
        bus.addListener(ModConfigEvent.Reloading.class, AvionicsServerConfig::apply);
        // Weather and season sources, one per installed mod; referenced only when it is loaded
        if (ModList.get().isLoaded("thermoo")) {
            AtmosphereSources.register(new ink.astrius.create_avionics.compat.thermoo.ThermooSource());
        }
        if (ModList.get().isLoaded("sereneseasons")) {
            AtmosphereSources.register(new ink.astrius.create_avionics.compat.sereneseasons.SereneSeasonsSource());
        }
        InstrumentSources.downfall = biome -> biome.getModifiedClimateSettings().downfall();
        Instruments.registers().forEach(register -> register.register(bus));
        Controllers.registers().forEach(register -> register.register(bus));
        Radars.registers().forEach(register -> register.register(bus));
        ShipScan.lookup = CreateAvionicsNeoForge::peripheralAt;
        ShipBridge.elementAt = (level, pos, side) -> level.getCapability(WiredElementCapability.get(), pos, side);
        TABS.register(bus);
        bus.addListener(CreateAvionicsNeoForge::registerCapabilities);
        bus.addListener(CreateAvionicsNeoForge::registerPayloads);
        GoggleNames.sender = PacketDistributor::sendToServer;
    }

    /**
     * What a wired modem would see at a position: the block's own peripheral if it has one, else
     * CC's generic peripheral (inventories, tanks, Create's kinetic blocks), which CC serves through
     * its own lookup rather than the capability.
     */
    private static @Nullable IPeripheral peripheralAt(final Level level, final BlockPos pos) {
        if (!(level instanceof final ServerLevel server)) {
            return null;
        }
        final IPeripheral own = level.getCapability(PeripheralCapability.get(), pos, null);
        final BlockEntity be = level.getBlockEntity(pos);
        if (own != null) {
            // The same composed peripheral a modem gets, so bridged blocks keep their extra methods
            return be == null ? own : ComposingPeripheral.composeIfRegistered(own, be, server, pos, null);
        }
        return be == null ? null : Peripherals.getGenericPeripheral(server, pos, null, be);
    }

    /** A block entity type another mod registers, if that mod is installed. */
    @SuppressWarnings("unchecked")
    private static Optional<BlockEntityType<BlockEntity>> modBlockEntity(final String id) {
        return BuiltInRegistries.BLOCK_ENTITY_TYPE.getOptional(ResourceLocation.parse(id))
                .map(type -> (BlockEntityType<BlockEntity>) type);
    }

    /** When each player last asked for goggle names, so a client can't flood the server. */
    private static final Map<UUID, Long> GOGGLE_ASKED = new ConcurrentHashMap<>();

    /**
     * Goggles ask the server for the names of the block they look at; it answers from CC's modems,
     * computers and the ship bridge. Optional, so a client or server without Avionics still connects.
     */
    private static void registerPayloads(final RegisterPayloadHandlersEvent event) {
        final PayloadRegistrar registrar = event.registrar("1").optional();
        registrar.playToServer(GoggleNames.Query.TYPE, GoggleNames.Query.STREAM_CODEC, (query, context) ->
                context.enqueueWork(() -> {
                    if (!(context.player() instanceof final ServerPlayer player) || !Mods.COMPUTERCRAFT.isLoaded()) {
                        return;
                    }
                    final long now = System.currentTimeMillis();
                    final Long last = GOGGLE_ASKED.put(player.getUUID(), now);
                    if (last != null && now - last < 100) {
                        return;
                    }
                    context.reply(new GoggleNames.Names(query.pos(), PeripheralNamesLookup.at(player.serverLevel(), query.pos())));
                }));
        registrar.playToClient(GoggleNames.Names.TYPE, GoggleNames.Names.STREAM_CODEC, (names, context) ->
                context.enqueueWork(() -> GoggleNames.receive(names)));
    }

    private static void registerCapabilities(final RegisterCapabilitiesEvent event) {
        if (!Mods.COMPUTERCRAFT.isLoaded()) return;

        event.registerBlockEntity(
                PeripheralCapability.get(),
                Radars.BLOCK_ENTITY.get(),
                (be, side) -> be.peripheral()
        );
        // The controller as a computer's modem, with its transponder, parts and drivetrain
        event.registerBlockEntity(
                PeripheralCapability.get(),
                Controllers.BLOCK_ENTITY.get(),
                (be, side) -> be.peripheral()
        );
        // The controller is a wired-network block: cables and modems connect to it
        event.registerBlockEntity(
                WiredElementCapability.get(),
                Controllers.BLOCK_ENTITY.get(),
                (be, side) -> be.bridge()
        );
        event.registerBlockEntity(
                PeripheralCapability.get(),
                Instruments.BLOCK_ENTITY.get(),
                (be, context) -> be.peripheral()
        );
        // Create Simurail's couplers and physics roller have no peripheral of their own; looked up by id, so
        // Simurail isn't a build dependency
        for (final String id : List.of("simurail:coupler", "simurail:copycat_coupler")) {
            modBlockEntity(id).ifPresent(type -> {
                event.registerBlockEntity(PeripheralCapability.get(), type, (be, side) -> CouplerPeripheral.of(be));
                PeripheralComposition.register(type);
            });
        }
        modBlockEntity("simurail:physics_roller").ifPresent(type -> {
            event.registerBlockEntity(PeripheralCapability.get(), type, (be, side) -> PhysicsRollerPeripheral.of(be));
            PeripheralComposition.register(type);
        });
        // Nor has Create: Loconautics' knuckle coupler
        modBlockEntity("loconautics:knuckle").ifPresent(type -> {
            event.registerBlockEntity(PeripheralCapability.get(), type, (be, side) -> KnucklePeripheral.of(be));
            PeripheralComposition.register(type);
        });
        // Gadgets & Gizmos registers whole peripherals on Simulated, Aeronautics and Offroad blocks that
        // Avionics serves; ours come first and win, so theirs are composed onto ours instead
        if (ModList.get().isLoaded("createthrusters")) {
            PeripheralExtensions.register(GadgetsPeripherals::of);
        }

        // Smoke test: compose KineticSource SCADA onto Create's pre-peripheraled
        // sequenced gearshift, which today exposes our subclass's queue surface
        // but no SCADA pack.
        PeripheralComposition.register(AllBlockEntityTypes.SEQUENCED_GEARSHIFT);

        event.registerBlockEntity(
                PeripheralCapability.get(),
                AllBlockEntityTypes.MECHANICAL_BEARING.get(),
                (be, context) -> ((MechanicalBearingExt) be).createAvionics$getComputerBehaviour().getPeripheralCapability()
        );
        event.registerBlockEntity(
                PeripheralCapability.get(),
                AllBlockEntityTypes.MECHANICAL_PISTON.get(),
                (be, context) -> ((LinearActuatorExt) be).createAvionics$getComputerBehaviour().getPeripheralCapability()
        );
        event.registerBlockEntity(
                PeripheralCapability.get(),
                AllBlockEntityTypes.GANTRY_SHAFT.get(),
                (be, context) -> ((GantryShaftExt) be).createAvionics$getComputerBehaviour().getPeripheralCapability()
        );
        event.registerBlockEntity(
                PeripheralCapability.get(),
                AllBlockEntityTypes.ROPE_PULLEY.get(),
                (be, context) -> ((LinearActuatorExt) be).createAvionics$getComputerBehaviour().getPeripheralCapability()
        );
        event.registerBlockEntity(
                PeripheralCapability.get(),
                AllBlockEntityTypes.ELEVATOR_PULLEY.get(),
                (be, context) -> ((ElevatorPulleyExt) be).createAvionics$getComputerBehaviour().getPeripheralCapability()
        );
        event.registerBlockEntity(
                PeripheralCapability.get(),
                AllBlockEntityTypes.ELEVATOR_CONTACT.get(),
                (be, context) -> ((ElevatorContactExt) be).createAvionics$getComputerBehaviour().getPeripheralCapability()
        );
    }
}
