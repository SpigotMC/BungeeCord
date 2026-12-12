package net.md_5.bungee.bossbar;

import com.google.common.base.Preconditions;
import com.google.common.collect.ImmutableList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.ToString;
import net.md_5.bungee.UserConnection;
import net.md_5.bungee.api.boss.BarColor;
import net.md_5.bungee.api.boss.BarFlag;
import net.md_5.bungee.api.boss.BarStyle;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.api.connection.ProxiedPlayer;
import net.md_5.bungee.protocol.ProtocolConstants;
import net.md_5.bungee.protocol.packet.BossBar;

@ToString
@EqualsAndHashCode
public class BungeeBossBar implements net.md_5.bungee.api.boss.BossBar
{
    @Getter
    private final UUID uuid = UUID.randomUUID();
    private final Map<UserConnection, BossBarHandle> players = Collections.synchronizedMap( new IdentityHashMap<>() );
    @Getter(AccessLevel.PACKAGE)
    private final BossBarMeta meta;

    @Getter
    @ToString.Exclude
    private final BossBar removePacket = new BossBar( uuid, BossBar.Action.REMOVE );

    public BungeeBossBar(BaseComponent title, BarColor color, BarStyle style, float progress)
    {
        Preconditions.checkArgument( title != null, "title" );
        Preconditions.checkArgument( color != null, "color" );
        Preconditions.checkArgument( style != null, "style" );
        Preconditions.checkArgument( 0 <= progress && progress <= 1, "Progress may not be lower than 0 or greater than 1" );
        this.meta = new BossBarMeta( title, color, style, progress, EnumSet.noneOf( BarFlag.class ), true );
    }

    @Override
    public boolean canBeAdded(ProxiedPlayer player)
    {
        return player.getPendingConnection().getVersion() >= ProtocolConstants.MINECRAFT_1_9 || !player.isConnected();
    }

    @Override
    public boolean addPlayer(ProxiedPlayer player)
    {
        Preconditions.checkArgument( player != null, "player" );
        UserConnection connection = (UserConnection) player;
        if ( !canBeAdded( player ) || this.players.containsKey( connection ) )
        {
            return false;
        }
        BossBarHandle handle = BossBarHandle.forPlayer( connection, this );
        this.players.put( connection, handle );
        connection.getBungeeBossBarHandles().add( handle );
        return true;
    }

    @Override
    public void addPlayers(Iterable<ProxiedPlayer> players)
    {
        Preconditions.checkArgument( players != null, "players" );
        for ( ProxiedPlayer player : players )
        {
            addPlayer( player );
        }
    }

    @Override
    public boolean removePlayer(ProxiedPlayer player)
    {
        Preconditions.checkArgument( player != null, "player" );
        UserConnection connection = (UserConnection) player;
        if ( !this.players.containsKey( player ) )
        {
            return false;
        }
        BossBarHandle handle = this.players.remove( connection );
        connection.getBungeeBossBarHandles().remove( handle );
        handle.tryRemove();
        return true;
    }

    public void disconnectRemove(UserConnection userConnection)
    {
        players.remove( userConnection );
    }

    @Override
    public void removePlayers(Iterable<ProxiedPlayer> players)
    {
        Preconditions.checkArgument( players != null, "players" );
        for ( ProxiedPlayer player : players )
        {
            removePlayer( player );
        }
    }

    @Override
    public void removeAllPlayers()
    {
        this.players.forEach( (player, handle) ->
        {
            player.getBungeeBossBarHandles().remove( handle );
            handle.tryRemove();
        } );
        this.players.clear();
    }

    @Override
    public Collection<ProxiedPlayer> getPlayers()
    {
        return ImmutableList.copyOf( this.players.keySet() );
    }

    @Override
    public boolean hasPlayer(ProxiedPlayer player)
    {
        return this.players.containsKey( ( (UserConnection) player ) );
    }

    @Override
    public BaseComponent getTitle()
    {
        return this.meta.getTitle();
    }

    @Override
    public net.md_5.bungee.api.boss.BossBar setTitle(BaseComponent title)
    {
        this.meta.setTitle( title );
        this.publishUpdate();
        return this;
    }

    @Override
    public BarColor getColor()
    {
        return this.meta.getColor();
    }

    @Override
    public net.md_5.bungee.api.boss.BossBar setColor(BarColor color)
    {
        this.meta.setColor( color );
        this.publishUpdate();
        return this;
    }

    @Override
    public float getProgress()
    {
        return this.meta.getProgress();
    }

    @Override
    public net.md_5.bungee.api.boss.BossBar setProgress(float progress)
    {
        Preconditions.checkArgument( 0 <= progress && progress <= 1, "Progress may not be lower than 0 or greater than 1" );
        this.meta.setProgress( progress );
        this.publishUpdate();
        return this;
    }

    @Override
    public BarStyle getStyle()
    {
        return this.meta.getStyle();
    }

    @Override
    public net.md_5.bungee.api.boss.BossBar setStyle(BarStyle style)
    {
        this.meta.setStyle( style );
        this.publishUpdate();
        return this;
    }

    @Override
    public boolean isVisible()
    {
        return this.meta.isVisible();
    }

    @Override
    public net.md_5.bungee.api.boss.BossBar setVisible(boolean visible)
    {
        this.meta.setVisible( visible );
        this.publishUpdate();
        return this;
    }

    @Override
    public Collection<BarFlag> getFlags()
    {
        return ImmutableList.copyOf( this.meta.getFlags() );
    }

    @Override
    public net.md_5.bungee.api.boss.BossBar addFlags(BarFlag... flags)
    {
        Preconditions.checkArgument( flags != null, "flags" );
        this.meta.addFlags( flags );
        this.publishUpdate();
        return this;
    }

    @Override
    public net.md_5.bungee.api.boss.BossBar removeFlag(BarFlag flag)
    {
        Preconditions.checkArgument( flag != null, "flag" );
        this.meta.removeFlag( flag );
        this.publishUpdate();
        return this;
    }

    @Override
    public net.md_5.bungee.api.boss.BossBar removeFlags(BarFlag... flags)
    {
        Preconditions.checkArgument( flags != null, "flags" );
        this.meta.removeFlags( flags );
        this.publishUpdate();
        return this;
    }

    @Override
    public boolean hasFlag(BarFlag flag)
    {
        return this.meta.hasFlag( flag );
    }

    private void publishUpdate()
    {
        players.values().forEach( BossBarHandle::trySend );
    }
}
