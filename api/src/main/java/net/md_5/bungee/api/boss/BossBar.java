package net.md_5.bungee.api.boss;

import java.util.Collection;
import java.util.Set;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.api.connection.ProxiedPlayer;

/**
 * Represents a boss bar which is managed by the proxy. It is kept across
 * server switches and all methods are thread safe.
 */
public interface BossBar
{

    /**
     * Shows the boss bar to the player.
     *
     * @param player the player
     * @return false if the player already sees the boss bar, is disconnected
     * or uses a version older than 1.9
     */
    boolean addPlayer(ProxiedPlayer player);

    /**
     * Hides the boss bar from the player.
     *
     * @param player the player
     * @return false if the player did not see the boss bar
     */
    boolean removePlayer(ProxiedPlayer player);

    /**
     * Hides the boss bar from all players.
     */
    void removeAllPlayers();

    /**
     * Checks whether the boss bar is shown to the player.
     *
     * @param player the player
     * @return true if the player was added
     */
    boolean hasPlayer(ProxiedPlayer player);

    /**
     * Gets all players the boss bar is shown to.
     *
     * @return an immutable copy of the players
     */
    Collection<ProxiedPlayer> getPlayers();

    /**
     * Gets a copy of the title.
     *
     * @return the title
     */
    BaseComponent getTitle();

    /**
     * Sets the title.
     *
     * @param title the title
     */
    void setTitle(BaseComponent title);

    /**
     * Gets the progress between 0 and 1. The default is 1.
     *
     * @return the progress
     */
    float getProgress();

    /**
     * Sets the progress.
     *
     * @param progress the progress between 0 and 1
     */
    void setProgress(float progress);

    /**
     * Gets the color.
     *
     * @return the color
     */
    BarColor getColor();

    /**
     * Sets the color.
     *
     * @param color the color
     */
    void setColor(BarColor color);

    /**
     * Gets the style.
     *
     * @return the style
     */
    BarStyle getStyle();

    /**
     * Sets the style.
     *
     * @param style the style
     */
    void setStyle(BarStyle style);

    /**
     * Gets the flags. The default is no flags.
     *
     * @return an immutable set of the flags
     */
    Set<BarFlag> getFlags();

    /**
     * Sets the flags.
     *
     * @param flags the flags
     */
    void setFlags(Set<BarFlag> flags);
}
