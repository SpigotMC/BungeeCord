package net.md_5.bungee.api.boss;

/**
 * Represents a flag of a {@link BossBar}. The order matches the protocol
 * bits.
 */
public enum BarFlag
{

    /**
     * Darkens the sky, like the wither does.
     */
    DARKEN_SCREEN,
    /**
     * Plays the boss music, like the ender dragon does.
     */
    PLAY_BOSS_MUSIC,
    /**
     * Creates fog around the player, like the ender dragon does.
     */
    CREATE_WORLD_FOG
}
