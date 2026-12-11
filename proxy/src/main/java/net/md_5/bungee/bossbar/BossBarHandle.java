package net.md_5.bungee.bossbar;

import java.util.concurrent.atomic.AtomicBoolean;
import net.md_5.bungee.UserConnection;
import net.md_5.bungee.netty.ChannelWrapper;
import net.md_5.bungee.protocol.Protocol;
import net.md_5.bungee.protocol.ProtocolConstants;
import net.md_5.bungee.protocol.packet.BossBar;

/**
 * Keeps track of what a single player currently sees of a
 * {@link BungeeBossBar}.
 * <p>
 * All packets are sent from the event loop of the player, so that they are
 * ordered correctly with the packets of server switches. Everything except
 * {@link #removed} and {@link #syncScheduled} is only accessed in that event
 * loop.
 */
public final class BossBarHandle
{

    private final UserConnection player;
    private final BungeeBossBar bossBar;
    /**
     * Clients from 1.20.2 onwards remove all boss bars when they enter the
     * configuration phase.
     */
    private final boolean clearedOnReconfiguration;
    private final AtomicBoolean syncScheduled = new AtomicBoolean();
    private volatile boolean removed;
    /**
     * Whether this handle was registered at the player, nothing is sent
     * before.
     */
    private boolean attached;
    /**
     * The state the client currently displays, or null if the client does not
     * display the boss bar.
     */
    private BossBarState sentState;

    BossBarHandle(UserConnection player, BungeeBossBar bossBar)
    {
        this.player = player;
        this.bossBar = bossBar;
        this.clearedOnReconfiguration = player.getPendingConnection().getVersion() >= ProtocolConstants.MINECRAFT_1_20_2;
    }

    /**
     * Registers this handle at the player and shows the boss bar if possible.
     */
    void attach()
    {
        player.getCh().scheduleIfNecessary( () ->
        {
            if ( removed )
            {
                return;
            }
            if ( player.getCh().isClosed() )
            {
                // the player disconnected before we got here
                removed = true;
                bossBar.forgetPlayer( player, this );
                return;
            }
            player.getBossBarHandles().add( this );
            attached = true;
            sync();
        } );
    }

    /**
     * Unregisters this handle from the player and hides the boss bar.
     */
    void detach()
    {
        removed = true;
        player.getCh().scheduleIfNecessary( () ->
        {
            player.getBossBarHandles().remove( this );
            if ( sentState != null && canSend() )
            {
                player.unsafe().sendPacket( bossBar.getRemovePacket() );
            }
            sentState = null;
        } );
    }

    /**
     * Schedules sending the current state of the boss bar to the player.
     * Multiple calls before the task runs are merged into a single update.
     */
    void scheduleSync()
    {
        if ( syncScheduled.compareAndSet( false, true ) )
        {
            player.getCh().scheduleIfNecessary( () ->
            {
                syncScheduled.set( false );
                sync();
            } );
        }
    }

    /**
     * Called in the event loop of the player when they are switching to
     * another server.
     */
    public void onServerSwitch()
    {
        if ( clearedOnReconfiguration )
        {
            // the client entered the configuration phase and removed all boss bars
            sentState = null;
        }
    }

    /**
     * Called in the event loop of the player after they received the login
     * packet of a new server.
     */
    public void onServerConnected()
    {
        if ( removed )
        {
            return;
        }
        if ( !clearedOnReconfiguration && sentState != null && canSend() )
        {
            // recreate the boss bar, so we can be sure the client knows it
            // removing an unknown boss bar is ignored by the client, but updating one is not
            player.unsafe().sendPacket( bossBar.getRemovePacket() );
            sentState = null;
        }
        sync();
    }

    /**
     * Called in the event loop of the player when they disconnected.
     */
    public void onPlayerDisconnect()
    {
        removed = true;
        sentState = null;
        bossBar.forgetPlayer( player, this );
    }

    private boolean canSend()
    {
        ChannelWrapper ch = player.getCh();
        // the client can only handle boss bars in the game phase and after it received its first login packet
        return !ch.isClosed() && ch.getEncodeProtocol() == Protocol.GAME && player.getDimension() != null;
    }

    private void sync()
    {
        if ( removed || !attached || !canSend() )
        {
            return;
        }

        BossBarState state = bossBar.getState();
        if ( !state.visible() )
        {
            if ( sentState != null )
            {
                player.unsafe().sendPacket( bossBar.getRemovePacket() );
                sentState = null;
            }
            return;
        }

        if ( sentState == null )
        {
            BossBar packet = new BossBar( bossBar.getUuid(), 0 );
            packet.setTitle( state.title() );
            packet.setHealth( state.progress() );
            packet.setColor( state.colorId() );
            packet.setDivision( state.divisionId() );
            packet.setFlags( state.serializeFlags() );
            player.unsafe().sendPacket( packet );
            sentState = state;
            return;
        }

        if ( sentState.progress() != state.progress() )
        {
            BossBar packet = new BossBar( bossBar.getUuid(), 2 );
            packet.setHealth( state.progress() );
            player.unsafe().sendPacket( packet );
        }

        if ( !sentState.title().equals( state.title() ) )
        {
            BossBar packet = new BossBar( bossBar.getUuid(), 3 );
            packet.setTitle( state.title() );
            player.unsafe().sendPacket( packet );
        }

        if ( sentState.color() != state.color() || sentState.style() != state.style() )
        {
            BossBar packet = new BossBar( bossBar.getUuid(), 4 );
            packet.setColor( state.colorId() );
            packet.setDivision( state.divisionId() );
            player.unsafe().sendPacket( packet );
        }

        if ( !sentState.flags().equals( state.flags() ) )
        {
            BossBar packet = new BossBar( bossBar.getUuid(), 5 );
            packet.setFlags( state.serializeFlags() );
            player.unsafe().sendPacket( packet );
        }

        sentState = state;
    }
}
