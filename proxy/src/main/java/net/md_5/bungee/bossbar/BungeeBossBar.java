package net.md_5.bungee.bossbar;

import com.google.common.base.Preconditions;
import com.google.common.collect.ImmutableList;
import com.google.common.collect.Sets;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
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
    final DefinedPacket removePacket = new BossBar( uuid, REMOVE );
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

    // removes a disconnected player without sending any packets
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
        Preconditions.checkNotNull( title, "title" );
        if ( !this.title.equals( title ) )
        {
            this.title = title.duplicate();
            sendUpdate( UPDATE_TITLE );
        }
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
        if ( this.progress != progress )
        {
            this.progress = progress;
            sendUpdate( UPDATE_PROGRESS );
        }
    }

    @Override
    public synchronized BarColor getColor()
    {
        return color;
    }

    @Override
    public synchronized void setColor(BarColor color)
    {
        Preconditions.checkNotNull( color, "color" );
        if ( this.color != color )
        {
            this.color = color;
            sendUpdate( UPDATE_STYLE );
        }
    }

    @Override
    public synchronized BarStyle getStyle()
    {
        return style;
    }

    @Override
    public synchronized void setStyle(BarStyle style)
    {
        Preconditions.checkNotNull( style, "style" );
        if ( this.style != style )
        {
            this.style = style;
            sendUpdate( UPDATE_STYLE );
        }
    }

    @Override
    public synchronized Set<BarFlag> getFlags()
    {
        return flags;
    }

    @Override
    public synchronized void setFlags(Set<BarFlag> flags)
    {
        Preconditions.checkNotNull( flags, "flags" );
        if ( !this.flags.equals( flags ) )
        {
            this.flags = Sets.immutableEnumSet( flags );
            sendUpdate( UPDATE_FLAGS );
        }
    }

    synchronized DefinedPacket createAddPacket()
    {
        return createPacket( ADD );
    }

    // the packet only writes the fields used by its action
    private BossBar createPacket(int action)
    {
        byte flagMask = 0;
        for ( BarFlag flag : flags )
        {
            flagMask |= 1 << flag.ordinal();
        }
        BossBar packet = new BossBar( uuid, action );
        packet.setTitle( title );
        packet.setHealth( progress );
        packet.setColor( color.ordinal() );
        packet.setDivision( style.ordinal() );
        packet.setFlags( flagMask );
        return packet;
    }

    private void sendUpdate(int action)
    {
        BossBar packet = createPacket( action );
        players.values().forEach( (handle) -> handle.update( packet ) );
    }
}
