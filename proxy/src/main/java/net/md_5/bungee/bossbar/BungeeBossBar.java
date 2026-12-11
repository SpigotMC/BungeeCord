package net.md_5.bungee.bossbar;

import com.google.common.base.Preconditions;
import com.google.common.collect.ImmutableList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.UnaryOperator;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.ToString;
import net.md_5.bungee.UserConnection;
import net.md_5.bungee.api.boss.BarColor;
import net.md_5.bungee.api.boss.BarFlag;
import net.md_5.bungee.api.boss.BarStyle;
import net.md_5.bungee.api.boss.BossBar;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.api.connection.ProxiedPlayer;
import net.md_5.bungee.protocol.ProtocolConstants;

@ToString(onlyExplicitlyIncluded = true)
public final class BungeeBossBar implements BossBar
{

    @Getter
    @ToString.Include
    private final UUID uuid = UUID.randomUUID();
    @Getter(AccessLevel.PACKAGE)
    private final net.md_5.bungee.protocol.packet.BossBar removePacket = new net.md_5.bungee.protocol.packet.BossBar( uuid, 1 );
    private final Map<UserConnection, BossBarHandle> players = new ConcurrentHashMap<>();
    /**
     * The current state, only replaced while holding the lock of this object.
     */
    @Getter(AccessLevel.PACKAGE)
    @ToString.Include
    private volatile BossBarState state;

    public BungeeBossBar(BaseComponent title, BarColor color, BarStyle style, float progress)
    {
        Preconditions.checkNotNull( title, "title" );
        Preconditions.checkNotNull( color, "color" );
        Preconditions.checkNotNull( style, "style" );
        checkProgress( progress );
        this.state = new BossBarState( title.duplicate(), color, style, progress, EnumSet.noneOf( BarFlag.class ), true );
    }

    private static void checkProgress(float progress)
    {
        Preconditions.checkArgument( 0 <= progress && progress <= 1, "Progress may not be lower than 0 or greater than 1" );
    }

    private static Set<BarFlag> toFlagSet(BarFlag... flags)
    {
        Preconditions.checkNotNull( flags, "flags" );
        Set<BarFlag> set = EnumSet.noneOf( BarFlag.class );
        for ( BarFlag flag : flags )
        {
            set.add( Preconditions.checkNotNull( flag, "flag" ) );
        }
        return set;
    }

    private void updateState(UnaryOperator<BossBarState> update)
    {
        synchronized ( this )
        {
            BossBarState newState = update.apply( state );
            if ( newState.equals( state ) )
            {
                return;
            }
            state = newState;
        }
        for ( BossBarHandle handle : players.values() )
        {
            handle.scheduleSync();
        }
    }

    /**
     * Removes the player without sending any packets, used when the player
     * disconnected.
     *
     * @param player the player to remove
     * @param handle the handle of the player
     */
    void forgetPlayer(UserConnection player, BossBarHandle handle)
    {
        players.remove( player, handle );
    }

    @Override
    public boolean canBeAdded(ProxiedPlayer player)
    {
        Preconditions.checkNotNull( player, "player" );
        return player.getPendingConnection().getVersion() >= ProtocolConstants.MINECRAFT_1_9;
    }

    @Override
    public boolean addPlayer(ProxiedPlayer player)
    {
        Preconditions.checkNotNull( player, "player" );
        if ( !canBeAdded( player ) || !player.isConnected() )
        {
            return false;
        }
        UserConnection connection = (UserConnection) player;
        BossBarHandle handle = new BossBarHandle( connection, this );
        if ( players.putIfAbsent( connection, handle ) != null )
        {
            return false;
        }
        handle.attach();
        return true;
    }

    @Override
    public void addPlayers(Iterable<? extends ProxiedPlayer> players)
    {
        Preconditions.checkNotNull( players, "players" );
        for ( ProxiedPlayer player : players )
        {
            addPlayer( player );
        }
    }

    @Override
    public boolean removePlayer(ProxiedPlayer player)
    {
        Preconditions.checkNotNull( player, "player" );
        BossBarHandle handle = players.remove( player );
        if ( handle == null )
        {
            return false;
        }
        handle.detach();
        return true;
    }

    @Override
    public void removePlayers(Iterable<? extends ProxiedPlayer> players)
    {
        Preconditions.checkNotNull( players, "players" );
        for ( ProxiedPlayer player : players )
        {
            removePlayer( player );
        }
    }

    @Override
    public void removeAllPlayers()
    {
        for ( UserConnection player : players.keySet() )
        {
            removePlayer( player );
        }
    }

    @Override
    public boolean hasPlayer(ProxiedPlayer player)
    {
        Preconditions.checkNotNull( player, "player" );
        return players.containsKey( player );
    }

    @Override
    public Collection<ProxiedPlayer> getPlayers()
    {
        return ImmutableList.copyOf( players.keySet() );
    }

    @Override
    public BaseComponent getTitle()
    {
        return state.title().duplicate();
    }

    @Override
    public void setTitle(BaseComponent title)
    {
        Preconditions.checkNotNull( title, "title" );
        BaseComponent copy = title.duplicate();
        updateState( (current) -> current.withTitle( copy ) );
    }

    @Override
    public float getProgress()
    {
        return state.progress();
    }

    @Override
    public void setProgress(float progress)
    {
        checkProgress( progress );
        updateState( (current) -> current.withProgress( progress ) );
    }

    @Override
    public BarColor getColor()
    {
        return state.color();
    }

    @Override
    public void setColor(BarColor color)
    {
        Preconditions.checkNotNull( color, "color" );
        updateState( (current) -> current.withColor( color ) );
    }

    @Override
    public BarStyle getStyle()
    {
        return state.style();
    }

    @Override
    public void setStyle(BarStyle style)
    {
        Preconditions.checkNotNull( style, "style" );
        updateState( (current) -> current.withStyle( style ) );
    }

    @Override
    public boolean isVisible()
    {
        return state.visible();
    }

    @Override
    public void setVisible(boolean visible)
    {
        updateState( (current) -> current.withVisible( visible ) );
    }

    @Override
    public Set<BarFlag> getFlags()
    {
        // already immutable
        return state.flags();
    }

    @Override
    public boolean hasFlag(BarFlag flag)
    {
        Preconditions.checkNotNull( flag, "flag" );
        return state.flags().contains( flag );
    }

    @Override
    public void addFlags(BarFlag... flags)
    {
        Set<BarFlag> add = toFlagSet( flags );
        updateState( (current) ->
        {
            Set<BarFlag> newFlags = EnumSet.noneOf( BarFlag.class );
            newFlags.addAll( current.flags() );
            newFlags.addAll( add );
            return current.withFlags( newFlags );
        } );
    }

    @Override
    public void removeFlag(BarFlag flag)
    {
        Preconditions.checkNotNull( flag, "flag" );
        removeFlags( flag );
    }

    @Override
    public void removeFlags(BarFlag... flags)
    {
        Set<BarFlag> remove = toFlagSet( flags );
        updateState( (current) ->
        {
            Set<BarFlag> newFlags = EnumSet.noneOf( BarFlag.class );
            newFlags.addAll( current.flags() );
            newFlags.removeAll( remove );
            return current.withFlags( newFlags );
        } );
    }
}
