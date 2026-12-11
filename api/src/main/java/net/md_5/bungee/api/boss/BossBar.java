package net.md_5.bungee.api.boss;

import java.util.Collection;
import java.util.Set;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.api.connection.ProxiedPlayer;

/**
 * Represents a boss bar which is managed by the proxy.
 * <p>
 * The boss bar is kept across server switches and is removed from a player
 * once they disconnect. All methods of this interface are thread safe.
 */
public interface BossBar
{

    /**
     * Returns whether the player is able to see this boss bar by performing a
     * connection version check.
     *
     * @param player the player you want to check if can be added
     * @return <code>true</code> if can be added, <code>false</code> otherwise
     */
    boolean canBeAdded(ProxiedPlayer player);

    /**
     * Adds a player to view the boss bar if possible.
     *
     * @param player the player you wish to see the boss bar
     * @return if the player was added. If the player is disconnected, their
     * version is less than 1.9, or they are already viewing the bar, return
     * false
     */
    boolean addPlayer(ProxiedPlayer player);

    /**
     * Adds all players to view the boss bar.
     *
     * @param players the players you wish to see the boss bar
     * @see #addPlayer(ProxiedPlayer)
     */
    void addPlayers(Iterable<? extends ProxiedPlayer> players);

    /**
     * Removes the specified player from viewing the boss bar.
     *
     * @param player the player you wish to remove from the boss bar
     * @return if the player was viewing the boss bar and was successfully
     * removed
     */
    boolean removePlayer(ProxiedPlayer player);

    /**
     * Removes all specified players from viewing the boss bar.
     *
     * @param players the players you wish to remove from the boss bar
     * @see #removePlayer(ProxiedPlayer)
     */
    void removePlayers(Iterable<? extends ProxiedPlayer> players);

    /**
     * Removes all added players from the boss bar.
     */
    void removeAllPlayers();

    /**
     * Checks whether the specified player is viewing the boss bar.
     *
     * @param player the player to check
     * @return <code>true</code> if the player was added to this boss bar
     */
    boolean hasPlayer(ProxiedPlayer player);

    /**
     * Returns an immutable copy of all added players.
     *
     * @return immutable collection with all added players
     */
    Collection<ProxiedPlayer> getPlayers();

    /**
     * Gets a copy of the title (name) of the boss bar.
     * <p>
     * Modifying the returned component does not change the boss bar, use
     * {@link #setTitle(BaseComponent)} instead.
     *
     * @return title (name)
     */
    BaseComponent getTitle();

    /**
     * Sets a new boss bar title (name).
     *
     * @param title the title you wish to be displayed on the boss bar
     */
    void setTitle(BaseComponent title);

    /**
     * Gets the progress of the boss bar. Represents a float number between
     * 0 and 1 included.
     *
     * @return progress
     */
    float getProgress();

    /**
     * Sets a new progress of the boss bar.
     *
     * @param progress new progress, must be a float between 0 and 1 included
     */
    void setProgress(float progress);

    /**
     * Gets the color of the boss bar.
     *
     * @return color
     */
    BarColor getColor();

    /**
     * Sets a new boss bar color.
     *
     * @param color the color you wish the boss bar to be
     */
    void setColor(BarColor color);

    /**
     * Gets the style of the boss bar.
     *
     * @return style
     */
    BarStyle getStyle();

    /**
     * Sets a new style of the boss bar.
     *
     * @param style the style you wish the boss bar to be
     */
    void setStyle(BarStyle style);

    /**
     * Returns whether the boss bar is visible. By default it will return
     * <code>true</code>.
     *
     * @return <code>true</code> if visible, <code>false</code> otherwise
     */
    boolean isVisible();

    /**
     * Sets the boss bar's visibility. An invisible boss bar keeps all its
     * players, but is not shown to them until it is made visible again.
     *
     * @param visible value
     */
    void setVisible(boolean visible);

    /**
     * Returns an immutable copy of all flags being added to the boss bar. By
     * default, the set returned is empty.
     *
     * @return flags
     */
    Set<BarFlag> getFlags();

    /**
     * Checks whether the specified flag is set on the boss bar.
     *
     * @param flag the flag to check
     * @return <code>true</code> if the flag is set
     */
    boolean hasFlag(BarFlag flag);

    /**
     * Adds flag(s) to the boss bar.
     *
     * @param flags the flag(s) you wish to add
     */
    void addFlags(BarFlag... flags);

    /**
     * Removes flag from the boss bar.
     *
     * @param flag the flag you wish to remove
     */
    void removeFlag(BarFlag flag);

    /**
     * Removes flag(s) from the boss bar.
     *
     * @param flags the flag(s) you wish to remove
     */
    void removeFlags(BarFlag... flags);

}
