package net.md_5.bungee.bossbar;

import com.google.common.base.Preconditions;
import com.google.common.collect.ImmutableList;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.UnaryOperator;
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
public class BungeeBossBar implements net.md_5.bungee.api.boss.BossBar
{
    @Getter
    private final UUID uuid = UUID.randomUUID();
    private final Map<UserConnection, BossBarHandle> players = Collections.synchronizedMap( new IdentityHashMap<>() );
    private final AtomicReference<BossBarMeta> meta;

    @Getter
    @ToString.Exclude
    private final BossBar removePacket = new BossBar( uuid, BossBar.Action.REMOVE );

    public BungeeBossBar(BaseComponent title, BarColor color, BarStyle style, float progress)
    {
        Preconditions.checkArgument( title != null, "title" );
        Preconditions.checkArgument( color != null, "color" );
        Preconditions.checkArgument( style != null, "style" );
        Preconditions.checkArgument( 0 <= progress && progress <= 1, "Progress may not be lower than 0 or greater than 1" );
        this.meta = new AtomicReference<>( new BossBarMeta( title.duplicate(), color, style, progress, EnumSet.noneOf( BarFlag.class ), true ) );
    }

    BossBarMeta getMeta()
    {
        return this.meta.get();
    }

    @Override
    public boolean canBeAdded(ProxiedPlayer player)
    {
        return player.getPendingConnection().getVersion() >= ProtocolConstants.MINECRAFT_1_9 && player.isConnected();
    }

    @Override
    public boolean addPlayer(ProxiedPlayer player)
    {
        Preconditions.checkArgument( player != null, "player" );
        UserConnection connection = (UserConnection) player;
        if ( !canBeAdded( player ) )
        {
            return false;
        }
        BossBarHandle handle = BossBarHandle.forPlayer( connection, this );
        // schedule under the map's lock, so the tasks of concurrent add and
        // remove calls are queued in the same order as the map was changed
        synchronized ( this.players )
        {
            if ( this.players.putIfAbsent( connection, handle ) != null )
            {
                return false;
            }
            handle.scheduleAdd();
        }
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
        // see addPlayer
        synchronized ( this.players )
        {
            BossBarHandle handle = this.players.remove( (UserConnection) player );
            if ( handle == null )
            {
                return false;
            }
            handle.scheduleRemove();
        }
        return true;
    }

    // drops the handle without sending anything, because the player is gone
    void disconnectRemove(UserConnection userConnection, BossBarHandle handle)
    {
        players.remove( userConnection, handle );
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
        // remove one by one, so players added concurrently are either removed
        // properly or kept, never silently dropped
        for ( UserConnection player : new ArrayList<>( this.players.keySet() ) )
        {
            removePlayer( player );
        }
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
        // copy, so callers can't mutate the snapshot that handles diff against
        return this.meta.get().title().duplicate();
    }

    @Override
    public net.md_5.bungee.api.boss.BossBar setTitle(BaseComponent title)
    {
        Preconditions.checkArgument( title != null, "title" );
        BaseComponent copy = title.duplicate();
        this.updateMeta( meta -> meta.withTitle( copy ) );
        return this;
    }

    @Override
    public BarColor getColor()
    {
        return this.meta.get().color();
    }

    @Override
    public net.md_5.bungee.api.boss.BossBar setColor(BarColor color)
    {
        Preconditions.checkArgument( color != null, "color" );
        this.updateMeta( meta -> meta.withColor( color ) );
        return this;
    }

    @Override
    public float getProgress()
    {
        return this.meta.get().progress();
    }

    @Override
    public net.md_5.bungee.api.boss.BossBar setProgress(float progress)
    {
        Preconditions.checkArgument( 0 <= progress && progress <= 1, "Progress may not be lower than 0 or greater than 1" );
        this.updateMeta( meta -> meta.withProgress( progress ) );
        return this;
    }

    @Override
    public BarStyle getStyle()
    {
        return this.meta.get().style();
    }

    @Override
    public net.md_5.bungee.api.boss.BossBar setStyle(BarStyle style)
    {
        Preconditions.checkArgument( style != null, "style" );
        this.updateMeta( meta -> meta.withStyle( style ) );
        return this;
    }

    @Override
    public boolean isVisible()
    {
        return this.meta.get().visible();
    }

    @Override
    public net.md_5.bungee.api.boss.BossBar setVisible(boolean visible)
    {
        this.updateMeta( meta -> meta.withVisible( visible ) );
        return this;
    }

    @Override
    public Collection<BarFlag> getFlags()
    {
        return this.meta.get().getImmutableFlags();
    }

    @Override
    public net.md_5.bungee.api.boss.BossBar addFlags(BarFlag... flags)
    {
        Preconditions.checkArgument( flags != null, "flags" );
        this.updateMeta( meta -> meta.withFlagsAdded( flags ) );
        return this;
    }

    @Override
    public net.md_5.bungee.api.boss.BossBar removeFlag(BarFlag flag)
    {
        Preconditions.checkArgument( flag != null, "flag" );
        this.updateMeta( meta -> meta.withFlagsRemoved( flag ) );
        return this;
    }

    @Override
    public net.md_5.bungee.api.boss.BossBar removeFlags(BarFlag... flags)
    {
        Preconditions.checkArgument( flags != null, "flags" );
        this.updateMeta( meta -> meta.withFlagsRemoved( flags ) );
        return this;
    }

    @Override
    public boolean hasFlag(BarFlag flag)
    {
        return this.meta.get().hasFlag( flag );
    }

    private void updateMeta(UnaryOperator<BossBarMeta> change)
    {
        this.meta.updateAndGet( change );
        // copy first, so no packet work happens while holding the map's lock
        for ( BossBarHandle handle : new ArrayList<>( this.players.values() ) )
        {
            handle.scheduleUpdate();
        }
    }
}
