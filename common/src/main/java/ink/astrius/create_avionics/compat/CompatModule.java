package ink.astrius.create_avionics.compat;

import java.util.List;

/**
 * What Avionics knows about one other mod, in one place: the loader registers a module only when
 * its mod is installed, and checks at startup that what it reaches by name is there.
 */
public interface CompatModule {

    /** The mod this module covers. */
    String modId();

    /** Add what the module knows to {@link Compat}'s registries. Called once, at startup. */
    void register();

    /**
     * Classes and members the module reaches by name. Checked at startup: a missing one is logged
     * once, naming what won't work, instead of the feature quietly doing nothing.
     */
    default List<Reflect.Need> needs() {
        return List.of();
    }
}
