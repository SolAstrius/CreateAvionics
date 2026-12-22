package ink.astrius.create_avionics.api.create;

/** On clutches and gearshifts: whether a script holds the block, so that it ignores redstone. */
public interface RedstoneHoldExt {

    boolean createAvionics$held();

    void createAvionics$setHeld(boolean held);
}
