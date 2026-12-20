package ink.astrius.create_avionics.api.create;

/**
 * A block that follows redstone until a script takes control, and again once the script lets go.
 * Mixed into other mods' block entities whose Create computer behaviour would otherwise stop them
 * reading redstone for as long as any computer is attached: through the ship bridge, every
 * computer on the ship is attached, so such a block would never answer to redstone again.
 */
public interface ExternallyControlled {

    boolean createAvionics$isExternallyControlled();

    void createAvionics$setExternallyControlled(boolean controlled);
}
