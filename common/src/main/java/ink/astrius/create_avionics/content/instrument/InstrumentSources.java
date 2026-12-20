package ink.astrius.create_avionics.content.instrument;

import net.minecraft.world.level.biome.Biome;

import java.util.function.ToDoubleFunction;

/**
 * What the loader hands the instruments that {@code common} can't reach itself. The climate and
 * season mods are {@link AtmosphereSources}.
 */
public final class InstrumentSources {

    /**
     * A biome's downfall (0 dry .. 1 wet), with the loader's biome modifiers applied. Vanilla keeps
     * the climate settings private, and NeoForge redirects every read of them to its own getter.
     */
    public static ToDoubleFunction<Biome> downfall = biome -> 0.5;

    private InstrumentSources() {
    }
}
