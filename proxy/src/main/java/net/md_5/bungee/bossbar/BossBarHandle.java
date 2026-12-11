package net.md_5.bungee.bossbar;

import net.md_5.bungee.UserConnection;
import net.md_5.bungee.netty.ChannelWrapper;
import net.md_5.bungee.protocol.DefinedPacket;
import net.md_5.bungee.protocol.Protocol;
import net.md_5.bungee.protocol.ProtocolConstants;

/**
 * Shows a {@link BungeeBossBar} to a single player. Everything except the
 * package private methods runs in the event loop of the player, so the
 * packets are ordered correctly with the packets of server switches.
 */
public final class BossBarHandle
{

    private final UserConnection player;
    private final BungeeBossBar bossBar;
    /**
     * Clients from 1.20.2 onwards remove all boss bars when they enter the
     * configuration phase.
     */
    private final boolean removedOnReconfiguration;
    /**
     * Whether the client currently displays the boss bar.
     */
    private boolean shown;

    BossBarHandle(UserConnection player, BungeeBossBar bossBar)
    {
        this.player = player;
        this.bossBar = bossBar;
        this.removedOnReconfiguration = player.getPendingConnection().getVersion() >= ProtocolConstants.MINECRAFT_1_20_2;
    }

    void add()
    {
        player.getCh().scheduleIfNecessary( () ->
        {
            if ( player.getCh().isClosed() )
            {
                // the player disconnected before we got here
                bossBar.removeDisconnected( player, this );
                return;
            }
            player.getBossBarHandles().add( this );
            show();
        } );
    }

    void remove()
    {
        player.getCh().scheduleIfNecessary( () ->
        {
            if ( player.getBossBarHandles().remove( this ) )
            {
                hide();
            }
        } );
    }

    void update(DefinedPacket packet)
    {
        player.getCh().scheduleIfNecessary( () ->
        {
            if ( shown && canSend() )
            {
                player.unsafe().sendPacket( packet );
            }
        } );
    }

    public void onServerSwitch()
    {
        if ( removedOnReconfiguration )
        {
            shown = false;
        }
    }

    public void onServerConnected()
    {
        if ( !removedOnReconfiguration )
        {
            // we can't be sure older clients kept the boss bar, so create it again
            hide();
        }
        show();
    }

    public void onPlayerDisconnect()
    {
        bossBar.removeDisconnected( player, this );
    }

    private boolean canSend()
    {
        ChannelWrapper ch = player.getCh();
        // the client can only handle boss bars in the game phase after it received its first login packet
        return !ch.isClosed() && ch.getEncodeProtocol() == Protocol.GAME && player.getDimension() != null;
    }

    private void show()
    {
        if ( !shown && canSend() )
        {
            player.unsafe().sendPacket( bossBar.createAddPacket() );
            shown = true;
        }
    }

    private void hide()
    {
        if ( shown && canSend() )
        {
            player.unsafe().sendPacket( bossBar.getRemovePacket() );
        }
        shown = false;
    }
}
