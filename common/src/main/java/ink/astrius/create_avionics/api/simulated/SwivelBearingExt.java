package ink.astrius.create_avionics.api.simulated;

import org.jetbrains.annotations.Nullable;

/**
 * Mixin-supplied accessors for swivel bearing state that's private on the
 * upstream block entity.
 */
public interface SwivelBearingExt {

    /**
     * @return The current {@code LockingSetting} as its lowercase enum name
     * (one of {@code "locked_always"}, {@code "locked_default"},
     * {@code "unlocked_default"}, {@code "unlocked_always"}).
     */
    String createAvionics$getLockingMode();

    /**
     * Set the locking mode by ordinal. 0 = LOCKED_ALWAYS, 1 = LOCKED_DEFAULT,
     * 2 = UNLOCKED_DEFAULT, 3 = UNLOCKED_ALWAYS. Caller is responsible for
     * resolving names to ordinals.
     */
    void createAvionics$setLockingModeOrdinal(int ordinal);

    /**
     * @return True if the bearing's constraint is currently asserting a lock
     * (its block state's POWERED is true).
     */
    boolean createAvionics$isLocking();

    /** @return The angle a script turns the bearing to, in degrees, or null while it just follows its cog. */
    @Nullable Double createAvionics$getTurnTarget();

    /** Turn to an angle at the cog's speed, whichever way the cog turns, and stay there; null to follow the cog. */
    void createAvionics$setTurnTarget(@Nullable Double degrees);

    /**
     * @return The angle between the bearing and what it carries as it really is, in degrees from -180
     * to 180, or null if it carries nothing. Server thread only.
     */
    @Nullable Double createAvionics$getAngle();
}
