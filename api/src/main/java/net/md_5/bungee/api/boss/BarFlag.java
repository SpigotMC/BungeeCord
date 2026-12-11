package net.md_5.bungee.api.boss;

/**
 * Represents a flag of a {@link BossBar}.
 * <p>
 * The names follow the names used by the Minecraft client.
 */
public enum BarFlag
{

    /**
     * Darkens the sky, like the wither does.
     */
    DARKEN_SCREEN,
    /**
     * Plays the boss music, like the ender dragon does. In the protocol this
     * flag is also known as "is dragon bar".
     */
    PLAY_BOSS_MUSIC,
    /**
     * Creates fog around the player, like the ender dragon does.
     */
    CREATE_WORLD_FOG
}
