package ink.astrius.create_avionics.compat.loconautics;

import ink.astrius.create_avionics.compat.Reflect;
import net.minecraft.server.level.ServerLevel;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/**
 * What Create: Loconautics knows about trains, asked by reflection so Loconautics isn't a build
 * dependency. Without Loconautics every answer is empty.
 */
final class LoconauticsTrains implements ink.astrius.create_avionics.compat.Compat.RailCars {

    private static final String REGISTRY = "com.lycoris.loconautics.trainphysics.state.SableTrainRegistry";
    private static final String CONSIST = "com.lycoris.loconautics.trainphysics.TrainConsist";


    /** Whether Loconautics runs this sub-level as a car of one of its trains. */
    @Override
    public boolean isCar(final UUID ship) {
        return Reflect.callStatic(REGISTRY, "bySubLevel", ship) != null;
    }

    /**
     * The sub-levels Loconautics counts as coupled to this one, by anything it knows as a
     * coupling: its knuckles, screw links and steel cables, ropes and springs, and the couplers
     * other mods register with it (Simurail's among them). Docking connectors and stickers are
     * among them too, so callers decide which of these are cars.
     */
    @Override
    public Set<UUID> coupled(final ServerLevel level, final UUID ship) {
        if (!(Reflect.callStatic(CONSIST, "neighbours", level, ship) instanceof final Collection<?> ids)) {
            return Set.of();
        }
        final Set<UUID> set = new LinkedHashSet<>();
        for (final Object id : ids) {
            if (id instanceof final UUID uuid && !uuid.equals(ship)) {
                set.add(uuid);
            }
        }
        return set;
    }
}
