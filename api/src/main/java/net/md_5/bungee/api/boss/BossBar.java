package net.md_5.bungee.api.boss;

import java.util.Collection;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.api.connection.ProxiedPlayer;

/**
 * Represents a boss bar object
 */
public interface BossBar
{

    /**
     * Returns whether the player can be added to this boss bar. Players will not be able to be added to this boss bar
     * for reasons including if they have an incompatible client version (less than 1.9) or are disconnected.
     *
     * @param player the player you want to check if can be added
     * @return <code>true</code> if can be added, <code>false</code> otherwise
     */
    boolean canBeAdded(ProxiedPlayer player);

    /**
     * Adds a player to view the boss bar if possible.
     *
     * @param player the player to be added to the boss bar.
     * @return if the player was added.
     * @see #canBeAdded(ProxiedPlayer)
     * @see #hasPlayer(ProxiedPlayer)
     */
    boolean addPlayer(ProxiedPlayer player);

    /**
     * Adds all players to view the boss bar.
     *
     * @param players the players to be added to the boss bar.
     * @see #addPlayer(ProxiedPlayer)
     */
    void addPlayers(Iterable<ProxiedPlayer> players);

    /**
     * Removes the specified player from viewing the boss bar.
     *
     * @param player the player to be removed from the boss bar.
     * @return if the player was viewing the boss bar and was successfully removed
     */
    boolean removePlayer(ProxiedPlayer player);

    /**
     * Removes all specified players from viewing the boss bar.
     *
     * @param players the players to be removed from the boss bar.
     * @see #removePlayer(ProxiedPlayer)
     */
    void removePlayers(Iterable<ProxiedPlayer> players);

    /**
     * Removes all players from the boss bar.
     */
    void removeAllPlayers();

    /**
     * Returns a immutable copy of all players, associated with this boss bar.
     *
     * @return immutable list with all added players
     */
    Collection<ProxiedPlayer> getPlayers();

    /**
     * Checks whether the specified player already views this boss bar
     *
     * @param player player to check
     * @return <code>true</code> if views, <code>false</code> otherwise
     */
    boolean hasPlayer(ProxiedPlayer player);

    /**
     * Gets the title (name) of the boss bar.
     *
     * @return title (name)
     */
    BaseComponent getTitle();

    /**
     * Sets a new boss bar title (name).
     *
     * @param title the title to be displayed on the boss bar
     * @return this instance for chaining
     */
    BossBar setTitle(BaseComponent title);

    /**
     * Gets the progress of the boss bar. Represents a float number between
     * 0 and 1 inclusive.
     *
     * @return progress
     */
    float getProgress();

    /**
     * Sets new progress of the boss bar.
     *
     * @param progress new progress. should be a float between 0 and 1 inclusive.
     * @return this instance for chaining.
     */
    BossBar setProgress(float progress);

    /**
     * Gets the color of the boss bar.
     *
     * @return color
     */
    BarColor getColor();

    /**
     * Sets a new boss bar color.
     *
     * @param color the new color of the boss bar.
     * @return this instance for chaining
     */
    BossBar setColor(BarColor color);

    /**
     * Gets the style of the boss bar
     *
     * @return style
     */
    BarStyle getStyle();

    /**
     * Sets a new style of the boss bar.
     *
     * @param style the new style of the boss bar
     * @return this instance for chaining.
     */
    BossBar setStyle(BarStyle style);

    /**
     * Returns whenever the boss bar is visible. By default it will return <code>true</code>
     *
     * @return <code>true</code> if visible, <code>false</code> otherwise
     */
    boolean isVisible();

    /**
     * Sets the boss bar's visibility.
     *
     * @param visible value
     * @return this instance for chaining
     */
    BossBar setVisible(boolean visible);

    /**
     * Returns a immutable copy of all flags being added to the boss bar. By default,
     * the collection returned is empty.
     *
     * @return flags
     */
    Collection<BarFlag> getFlags();

    /**
     * Adds flag(s) to the boss bar.
     *
     * @param flags the flag(s) to be added
     * @return this instance for chaining.
     */
    BossBar addFlags(BarFlag... flags);

    /**
     * Removes flag from the boss bar
     *
     * @param flag the flag you wish to remove
     * @return this instance for chaining.
     */
    BossBar removeFlag(BarFlag flag);

    /**
     * Removes flag(s) from the boss bar
     *
     * @param flags the flag(s) you wish to remove
     * @return this instance for chaining.
     */
    BossBar removeFlags(BarFlag... flags);

    /**
     * Checks whether the given flag is present for this boss bar
     *
     * @param flag the flag to check
     * @return <code>true</code> if present, <code>false</code> otherwise
     */
    boolean hasFlag(BarFlag flag);

}
