package ink.astrius.create_avionics.neoforge;

import ink.astrius.create_avionics.content.instrument.AtmosphereSources;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.HashSet;
import java.util.List;

/** {@code create_avionics-server.toml}, per world. */
public final class AvionicsServerConfig {

    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> DISABLED_SOURCES;

    static {
        final ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        builder.push("instruments");
        DISABLED_SOURCES = builder
                .comment("Weather and season sources the instruments don't ask, by id: \"thermoo\", \"sereneseasons\", \"eclipticseasons\",",
                        "\"cold_sweat\", \"pmweather\", \"projectatmosphere\", \"advancedweather\", \"petrichor\", \"hoarfrost\".",
                        "Without a source for a quantity the instruments estimate it from vanilla.")
                .defineListAllowEmpty("disabledSources", List.of(), () -> "", o -> o instanceof String);
        builder.pop();
        SPEC = builder.build();
    }

    private AvionicsServerConfig() {
    }

    static void apply(final ModConfigEvent event) {
        if (event.getConfig().getSpec() == SPEC) {
            AtmosphereSources.disable(new HashSet<>(DISABLED_SOURCES.get()));
        }
    }
}
