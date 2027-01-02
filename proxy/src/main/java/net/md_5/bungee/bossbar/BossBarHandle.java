package net.md_5.bungee.bossbar;

import java.util.concurrent.atomic.AtomicBoolean;
import lombok.ToString;
import net.md_5.bungee.UserConnection;
import net.md_5.bungee.protocol.ProtocolConstants;
import net.md_5.bungee.protocol.packet.BossBar;

@ToString
public abstract sealed class BossBarHandle permits LegacyBossBarHandle, ModernBossBarHandle
{
    protected final UserConnection player;
    @ToString.Exclude
    protected final BungeeBossBar bungeeBossBar;
    // event loop only
    BossBarMeta lastSendMeta;
    // event loop only; false once removed from the bar or the player disconnected
    private boolean active = true;
    private final AtomicBoolean updateScheduled = new AtomicBoolean();

    BossBarHandle(UserConnection player, BungeeBossBar bungeeBossBar)
    {
        this.player = player;
        this.bungeeBossBar = bungeeBossBar;
    }

    public abstract void onServerSwitch();

    public abstract void onServerConnected();

    public final void onPlayerDisconnect()
    {
        active = false;
        lastSendMeta = null;
        bungeeBossBar.disconnectRemove( player, this );
    }

    abstract void tryRemove();

    abstract void trySend();

    static BossBarHandle forPlayer(UserConnection player, BungeeBossBar bar)
    {
        if ( player.getPendingConnection().getVersion() >= ProtocolConstants.MINECRAFT_1_20_2 )
        {
            return new ModernBossBarHandle( player, bar );
        } else
        {
            return new LegacyBossBarHandle( player, bar );
        }
    }

    private void execute(Runnable task)
    {
        // always enqueue, even when already on the event loop, so that adds and
        // removes are applied in the order they were made
        player.getCh().getHandle().eventLoop().execute( task );
    }

    final void scheduleAdd()
    {
        execute( () ->
        {
            if ( !active )
            {
                return;
            }
            if ( player.getCh().isClosed() )
            {
                // the disconnect callback already ran (or will never see this handle)
                active = false;
                bungeeBossBar.disconnectRemove( player, this );
                return;
            }
            player.getBungeeBossBarHandles().add( this );
            trySend();
        } );
    }

    final void scheduleRemove()
    {
        execute( () ->
        {
            if ( !active )
            {
                return;
            }
            active = false;
            player.getBungeeBossBarHandles().remove( this );
            tryRemove();
        } );
    }

    final void scheduleUpdate()
    {
        // if the client already has the bar, its add was processed and the update can be sent right away
        // otherwise enqueue, so that the bar can't be sent ahead of a pending remove or the login packet
        if ( player.getCh().getHandle().eventLoop().inEventLoop() && lastSendMeta != null )
        {
            trySend();
            return;
        }

        if ( updateScheduled.compareAndSet( false, true ) )
        {
            execute( () ->
            {
                // reset before reading the meta, so a change made after this
                // point schedules a new update
                updateScheduled.set( false );
                if ( active )
                {
                    trySend();
                }
            } );
        }
    }

    private BossBar addPacket(BossBarMeta meta)
    {
        return new BossBar(
            bungeeBossBar.getUuid(),
            BossBar.Action.ADD,
            meta.title(),
            meta.progress(),
            meta.color().ordinal(),
            meta.style().ordinal(),
            meta.serializeFlags()
        );
    }

    private BossBar updateProgressPacket(BossBarMeta meta)
    {
        BossBar packet = new BossBar( bungeeBossBar.getUuid(), BossBar.Action.UPDATE_HEALTH );
        packet.setHealth( meta.progress() );
        return packet;
    }

    private BossBar updateTitlePacket(BossBarMeta meta)
    {
        BossBar packet = new BossBar( bungeeBossBar.getUuid(), BossBar.Action.UPDATE_TITLE );
        packet.setTitle( meta.title() );
        return packet;
    }

    private BossBar updateColorAndDivision(BossBarMeta meta)
    {
        BossBar packet = new BossBar( bungeeBossBar.getUuid(), BossBar.Action.UPDATE_STYLE );
        packet.setColor( meta.color().ordinal() );
        packet.setDivision( meta.style().ordinal() );
        return packet;
    }

    private BossBar updateFlagsPacket(BossBarMeta meta)
    {
        BossBar packet = new BossBar( bungeeBossBar.getUuid(), BossBar.Action.UPDATE_FLAGS );
        packet.setFlags( meta.serializeFlags() );
        return packet;
    }

    /**
     * Diffs one consistent snapshot of the bar against what the client last
     * received and sends the difference. Event loop only.
     */
    protected final void sendPackets()
    {
        if ( !active )
        {
            return;
        }
        BossBarMeta current = bungeeBossBar.getMeta();

        // shall respect isVisible
        if ( !current.visible() )
        {
            if ( lastSendMeta != null )
            {
                player.unsafe().sendPacket( bungeeBossBar.getRemovePacket() );
                lastSendMeta = null;
            }
            return;
        }

        if ( lastSendMeta == null )
        {
            player.unsafe().sendPacket( addPacket( current ) );
            lastSendMeta = current;
            return;
        }

        if ( !lastSendMeta.flags().equals( current.flags() ) )
        {
            player.unsafe().sendPacket( updateFlagsPacket( current ) );
        }

        if ( !lastSendMeta.title().equals( current.title() ) )
        {
            player.unsafe().sendPacket( updateTitlePacket( current ) );
        }

        if ( lastSendMeta.progress() != current.progress() )
        {
            player.unsafe().sendPacket( updateProgressPacket( current ) );
        }

        if ( lastSendMeta.color() != current.color() || lastSendMeta.style() != current.style() )
        {
            player.unsafe().sendPacket( updateColorAndDivision( current ) );
        }

        // snapshots are immutable, no copy needed
        lastSendMeta = current;
    }
}
