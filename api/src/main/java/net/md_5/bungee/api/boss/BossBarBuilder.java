package net.md_5.bungee.api.boss;

import com.google.common.base.Preconditions;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.Set;
import net.md_5.bungee.api.ProxyServer;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.api.connection.ProxiedPlayer;

/**
 * Represents a builder of {@link BossBar}.
 */
public final class BossBarBuilder
{

    private BaseComponent title;
    private BarColor color = BarColor.PINK;
    private BarStyle style = BarStyle.SOLID;
    private float progress = 1.0f;
    private boolean visible = true;
    private final Set<ProxiedPlayer> players = new LinkedHashSet<>();
    private final Set<BarFlag> flags = EnumSet.noneOf( BarFlag.class );

    /**
     * Create a fresh boss bar builder.
     *
     * @param title boss bar title
     */
    public BossBarBuilder(BaseComponent title)
    {
        title( title );
    }

    /**
     * Creates a BossBarBuilder with the given BossBarBuilder to clone it.
     * Changes to the new builder do not affect the original builder.
     *
     * @param builder original builder
     */
    public BossBarBuilder(BossBarBuilder builder)
    {
        Preconditions.checkNotNull( builder, "builder" );
        this.title = builder.title;
        this.color = builder.color;
        this.style = builder.style;
        this.progress = builder.progress;
        this.visible = builder.visible;
        this.players.addAll( builder.players );
        this.flags.addAll( builder.flags );
    }

    /**
     * Set the current boss bar's title.
     *
     * @param title the title you wish to set
     * @return this BossBarBuilder for chaining
     */
    public BossBarBuilder title(BaseComponent title)
    {
        this.title = Preconditions.checkNotNull( title, "title" );
        return this;
    }

    /**
     * Set the current boss bar's color.
     *
     * @param color the color you wish to set
     * @return this BossBarBuilder for chaining
     */
    public BossBarBuilder color(BarColor color)
    {
        this.color = Preconditions.checkNotNull( color, "color" );
        return this;
    }

    /**
     * Set the current boss bar's style.
     *
     * @param style the style you wish to set
     * @return this BossBarBuilder for chaining
     */
    public BossBarBuilder style(BarStyle style)
    {
        this.style = Preconditions.checkNotNull( style, "style" );
        return this;
    }

    /**
     * Set the current boss bar's progress. The number specified should be
     * between 0 and 1 including.
     *
     * @param progress the progress you wish to set.
     * @return this BossBarBuilder for chaining
     */
    public BossBarBuilder progress(float progress)
    {
        Preconditions.checkArgument( 0 <= progress && progress <= 1, "Progress may not be lower than 0 or greater than 1" );
        this.progress = progress;
        return this;
    }

    /**
     * Set whether the boss bar is visible.
     *
     * @param visible the visibility you wish to set
     * @return this BossBarBuilder for chaining
     */
    public BossBarBuilder visible(boolean visible)
    {
        this.visible = visible;
        return this;
    }

    /**
     * Adds a player to the boss bar.
     *
     * @param player the player you wish to add
     * @return this BossBarBuilder for chaining
     */
    public BossBarBuilder player(ProxiedPlayer player)
    {
        players.add( Preconditions.checkNotNull( player, "player" ) );
        return this;
    }

    /**
     * Adds the specified players to the boss bar.
     *
     * @param players the players you wish to add
     * @return this BossBarBuilder for chaining
     */
    public BossBarBuilder players(ProxiedPlayer... players)
    {
        Preconditions.checkNotNull( players, "players" );
        for ( ProxiedPlayer player : players )
        {
            player( player );
        }
        return this;
    }

    /**
     * Adds the specified players to the boss bar.
     *
     * @param players the players you wish to add
     * @return this BossBarBuilder for chaining
     */
    public BossBarBuilder players(Iterable<? extends ProxiedPlayer> players)
    {
        Preconditions.checkNotNull( players, "players" );
        for ( ProxiedPlayer player : players )
        {
            player( player );
        }
        return this;
    }

    /**
     * Adds the specified flag(s) to the boss bar.
     *
     * @param flags the flag(s) you wish to add
     * @return this BossBarBuilder for chaining
     */
    public BossBarBuilder flags(BarFlag... flags)
    {
        Preconditions.checkNotNull( flags, "flags" );
        for ( BarFlag flag : flags )
        {
            this.flags.add( Preconditions.checkNotNull( flag, "flag" ) );
        }
        return this;
    }

    /**
     * Builds every set boss bar component into a {@link BossBar}.
     *
     * @return boss bar
     */
    public BossBar build()
    {
        BossBar bossBar = ProxyServer.getInstance().createBossBar( title, color, style, progress );
        if ( !flags.isEmpty() )
        {
            bossBar.addFlags( flags.toArray( new BarFlag[ 0 ] ) );
        }
        if ( !visible )
        {
            bossBar.setVisible( false );
        }
        if ( !players.isEmpty() )
        {
            bossBar.addPlayers( players );
        }
        return bossBar;
    }
}
