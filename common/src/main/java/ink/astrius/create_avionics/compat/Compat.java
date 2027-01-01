package ink.astrius.create_avionics.compat;

import dan200.computercraft.api.peripheral.IPeripheral;
import ink.astrius.create_avionics.CreateAvionics;
import ink.astrius.create_avionics.compat.advancedweather.AdvancedWeatherModule;
import ink.astrius.create_avionics.compat.aeronautics.AeronauticsModule;
import ink.astrius.create_avionics.compat.gng.GadgetsModule;
import ink.astrius.create_avionics.compat.loconautics.LoconauticsModule;
import ink.astrius.create_avionics.compat.propulsion.PropulsionModule;
import ink.astrius.create_avionics.compat.eclipticseasons.EclipticSeasonsModule;
import ink.astrius.create_avionics.compat.sereneseasons.SereneSeasonsModule;
import ink.astrius.create_avionics.compat.coldsweat.ColdSweatModule;
import ink.astrius.create_avionics.compat.hoarfrost.HoarfrostModule;
import ink.astrius.create_avionics.compat.petrichor.PetrichorModule;
import ink.astrius.create_avionics.compat.pmweather.PmWeatherModule;
import ink.astrius.create_avionics.compat.projectatmosphere.ProjectAtmosphereModule;
import ink.astrius.create_avionics.compat.simurail.SimurailModule;
import ink.astrius.create_avionics.compat.thermoo.ThermooModule;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * The other mods Avionics works with, and what each contributes. Every {@link CompatModule} is
 * listed here; the loader registers those whose mod is installed. Core code asks the registries
 * below, never a mod by name.
 */
public final class Compat {

    /** Every module Avionics has. */
    public static final List<CompatModule> MODULES = List.of(
            new AeronauticsModule(),
            new PropulsionModule(),
            new GadgetsModule(),
            new SimurailModule(),
            new LoconauticsModule(),
            new ThermooModule(),
            new SereneSeasonsModule(),
            new EclipticSeasonsModule(),
            new ColdSweatModule(),
            new PmWeatherModule(),
            new ProjectAtmosphereModule(),
            new AdvancedWeatherModule(),
            new PetrichorModule(),
            new HoarfrostModule());

    /**
     * A peripheral Avionics gives another mod's block entity type that has none (or none worth
     * keeping), by block-entity id; the loader registers it and composes other mods' methods onto it.
     */
    public record Peripheral(String blockEntityId, Function<BlockEntity, @Nullable IPeripheral> factory) {
    }

    /**
     * Who knows which sub-levels are rail cars, and what they are coupled to by couplings with no
     * block at an end (screw links, cables, ropes).
     */
    public interface RailCars {
        boolean isCar(UUID subLevel);

        Set<UUID> coupled(ServerLevel level, UUID subLevel);
    }

    private static final List<Peripheral> PERIPHERALS = new CopyOnWriteArrayList<>();
    private static final List<RailCars> RAIL_CARS = new CopyOnWriteArrayList<>();

    private Compat() {
    }

    /** Register every module whose mod is installed and check what it needs. Called once by the loader. */
    public static void start(final Predicate<String> installed) {
        for (final CompatModule module : MODULES) {
            if (!installed.test(module.modId())) {
                continue;
            }
            try {
                module.register();
            } catch (final RuntimeException | LinkageError e) {
                CreateAvionics.LOGGER.warn("Avionics' support for {} failed to start: {}", module.modId(), e.toString());
                continue;
            }
            for (final Reflect.Need need : module.needs()) {
                final List<String> missing = Reflect.missing(need);
                if (!missing.isEmpty()) {
                    CreateAvionics.LOGGER.warn("Avionics' support for {}: this version lacks {} ({})",
                            module.modId(), String.join(", ", missing), need.forWhat());
                }
            }
        }
    }

    public static void peripheral(final String blockEntityId, final Function<BlockEntity, @Nullable IPeripheral> factory) {
        PERIPHERALS.add(new Peripheral(blockEntityId, factory));
    }

    public static List<Peripheral> peripherals() {
        return List.copyOf(PERIPHERALS);
    }

    public static void railCars(final RailCars source) {
        RAIL_CARS.add(source);
    }

    /** Whether any mod runs this sub-level as a rail car. */
    public static boolean isRailCar(final UUID subLevel) {
        for (final RailCars source : RAIL_CARS) {
            if (source.isCar(subLevel)) {
                return true;
            }
        }
        return false;
    }

    /** What every mod counts as coupled to this sub-level, by couplings with no block at an end. */
    public static Set<UUID> coupled(final ServerLevel level, final UUID subLevel) {
        final Set<UUID> out = new LinkedHashSet<>();
        for (final RailCars source : RAIL_CARS) {
            out.addAll(source.coupled(level, subLevel));
        }
        out.remove(subLevel);
        return out;
    }
}
