package net.md_5.bungee.bossbar;

import com.google.common.base.Preconditions;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.Sets;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import lombok.Getter;
import net.md_5.bungee.UserConnection;
import net.md_5.bungee.api.boss.BarColor;
import net.md_5.bungee.api.boss.BarFlag;
import net.md_5.bungee.api.boss.BarStyle;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.api.connection.ProxiedPlayer;
import net.md_5.bungee.protocol.DefinedPacket;
import net.md_5.bungee.protocol.ProtocolConstants;
import net.md_5.bungee.protocol.packet.BossBar;

/**
 * All fields are guarded by the lock of this object. Packets are handed to the
 * players while holding the lock, so they are sent in the same order as the
 * changes were made.
 */
public final class BungeeBossBar implements net.md_5.bungee.api.boss.BossBar
{

    private static final int ADD = 0;
    private static final int REMOVE = 1;
    private static final int UPDATE_PROGRESS = 2;
    private static final int UPDATE_TITLE = 3;
    private static final int UPDATE_STYLE = 4;
    private static final int UPDATE_FLAGS = 5;

    private final UUID uuid = UUID.randomUUID();
    @Getter
    private final DefinedPacket removePacket = new BossBar( uuid, REMOVE );
    private final Map<UserConnection, BossBarHandle> players = new HashMap<>();
    private BaseComponent title;
    private BarColor color;
    private BarStyle style;
    private float progress = 1;
    private Set<BarFlag> flags = Set.of();

    public BungeeBossBar(BaseComponent title, BarColor color, BarStyle style)
    {
        this.title = Preconditions.checkNotNull( title, "title" ).duplicate();
        this.color = Preconditions.checkNotNull( color, "color" );
        this.style = Preconditions.checkNotNull( style, "style" );
    }

    @Override
    public synchronized boolean addPlayer(ProxiedPlayer player)
    {
        Preconditions.checkNotNull( player, "player" );
        if ( player.getPendingConnection().getVersion() < ProtocolConstants.MINECRAFT_1_9 || !player.isConnected() || players.containsKey( player ) )
        {
            return false;
        }
        UserConnection connection = (UserConnection) player;
        BossBarHandle handle = new BossBarHandle( connection, this );
        players.put( connection, handle );
        handle.add();
        return true;
    }

    @Override
    public synchronized boolean removePlayer(ProxiedPlayer player)
    {
        Preconditions.checkNotNull( player, "player" );
        BossBarHandle handle = players.remove( player );
        if ( handle == null )
        {
            return false;
        }
        handle.remove();
        return true;
    }

    @Override
    public synchronized void removeAllPlayers()
    {
        players.values().forEach( BossBarHandle::remove );
        players.clear();
    }

    /**
     * Removes a disconnected player without sending any packets.
     *
     * @param player the player
     * @param handle the handle of the player
     */
    synchronized void removeDisconnected(UserConnection player, BossBarHandle handle)
    {
        players.remove( player, handle );
    }

    @Override
    public synchronized boolean hasPlayer(ProxiedPlayer player)
    {
        return players.containsKey( player );
    }

    @Override
    public synchronized Collection<ProxiedPlayer> getPlayers()
    {
        return ImmutableList.copyOf( players.keySet() );
    }

    @Override
    public synchronized BaseComponent getTitle()
    {
        return title.duplicate();
    }

    @Override
    public synchronized void setTitle(BaseComponent title)
    {
        this.title = Preconditions.checkNotNull( title, "title" ).duplicate();
        BossBar packet = new BossBar( uuid, UPDATE_TITLE );
        packet.setTitle( this.title );
        sendUpdate( packet );
    }

    @Override
    public synchronized float getProgress()
    {
        return progress;
    }

    @Override
    public synchronized void setProgress(float progress)
    {
        Preconditions.checkArgument( 0 <= progress && progress <= 1, "progress must be between 0 and 1" );
        this.progress = progress;
        BossBar packet = new BossBar( uuid, UPDATE_PROGRESS );
        packet.setHealth( progress );
        sendUpdate( packet );
    }

    @Override
    public synchronized BarColor getColor()
    {
        return color;
    }

    @Override
    public synchronized void setColor(BarColor color)
    {
        this.color = Preconditions.checkNotNull( color, "color" );
        sendStyleUpdate();
    }

    @Override
    public synchronized BarStyle getStyle()
    {
        return style;
    }

    @Override
    public synchronized void setStyle(BarStyle style)
    {
        this.style = Preconditions.checkNotNull( style, "style" );
        sendStyleUpdate();
    }

    @Override
    public synchronized Set<BarFlag> getFlags()
    {
        return flags;
    }

    @Override
    public synchronized void setFlags(Set<BarFlag> flags)
    {
        this.flags = Sets.immutableEnumSet( Preconditions.checkNotNull( flags, "flags" ) );
        BossBar packet = new BossBar( uuid, UPDATE_FLAGS );
        packet.setFlags( serializeFlags() );
        sendUpdate( packet );
    }

    /**
     * Creates the packet which shows the boss bar with its current state.
     *
     * @return the packet
     */
    synchronized DefinedPacket createAddPacket()
    {
        BossBar packet = new BossBar( uuid, ADD );
        packet.setTitle( title );
        packet.setHealth( progress );
        packet.setColor( color.ordinal() );
        packet.setDivision( style.ordinal() );
        packet.setFlags( serializeFlags() );
        return packet;
    }

    private void sendStyleUpdate()
    {
        BossBar packet = new BossBar( uuid, UPDATE_STYLE );
        packet.setColor( color.ordinal() );
        packet.setDivision( style.ordinal() );
        sendUpdate( packet );
    }

    private byte serializeFlags()
    {
        byte mask = 0;
        for ( BarFlag flag : flags )
        {
            mask |= 1 << flag.ordinal();
        }
        return mask;
    }

    private void sendUpdate(DefinedPacket packet)
    {
        players.values().forEach( (handle) -> handle.update( packet ) );
    }
}
