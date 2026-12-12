package net.md_5.bungee.bossbar;

import net.md_5.bungee.UserConnection;
import net.md_5.bungee.protocol.ProtocolConstants;
import net.md_5.bungee.protocol.packet.BossBar;

public abstract sealed class BossBarHandle permits LegacyBossBarHandle, ModernBossBarHandle
{
    protected final UserConnection player;
    protected final BungeeBossBar bungeeBossBar;
    protected BossBarMeta lastSendMeta;

    public BossBarHandle(UserConnection player, BungeeBossBar bungeeBossBar)
    {
        this.player = player;
        this.bungeeBossBar = bungeeBossBar;
        trySend();
    }

    public abstract void onServerSwitch();

    public abstract void onServerConnected();

    public abstract void onPlayerDisconnect();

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

    protected BossBar addPacket()
    {
        return new BossBar(
            bungeeBossBar.getUuid(),
            BossBar.Action.ADD,
            bungeeBossBar.getTitle(),
            bungeeBossBar.getProgress(),
            bungeeBossBar.getColor().ordinal(),
            bungeeBossBar.getStyle().ordinal(),
            bungeeBossBar.getMeta().serializeFlags()
        );
    }

    protected BossBar updateProgressPacket()
    {
        BossBar packet = new BossBar( bungeeBossBar.getUuid(), BossBar.Action.UPDATE_HEALTH );
        packet.setHealth( bungeeBossBar.getProgress() );
        return packet;
    }

    protected BossBar updateTitlePacket()
    {
        BossBar packet = new BossBar( bungeeBossBar.getUuid(), BossBar.Action.UPDATE_TITLE );
        packet.setTitle( bungeeBossBar.getTitle() );
        return packet;
    }

    protected BossBar updateColorAndDivision()
    {
        BossBar packet = new BossBar( bungeeBossBar.getUuid(), BossBar.Action.UPDATE_STYLE );
        packet.setColor( bungeeBossBar.getColor().ordinal() );
        packet.setDivision( bungeeBossBar.getStyle().ordinal() );
        return packet;
    }

    protected BossBar updateFlagsPacket()
    {
        BossBar packet = new BossBar( bungeeBossBar.getUuid(), BossBar.Action.UPDATE_FLAGS );
        packet.setFlags( bungeeBossBar.getMeta().serializeFlags() );
        return packet;
    }

    protected void sendPackets()
    {
        if ( lastSendMeta == null )
        {
            lastSendMeta = bungeeBossBar.getMeta().duplicate();
            player.unsafe().sendPacket( addPacket() );
        } else
        {

            if ( !bungeeBossBar.isVisible() )
            {
                player.unsafe().sendPacket( bungeeBossBar.getRemovePacket() );
                lastSendMeta = null;
                return;
            }

            if ( !lastSendMeta.getFlags().equals( bungeeBossBar.getFlags() ) )
            {
                player.unsafe().sendPacket( updateFlagsPacket() );
            }

            if ( !lastSendMeta.getTitle().equals( bungeeBossBar.getTitle() ) )
            {
                player.unsafe().sendPacket( updateTitlePacket() );
            }

            if ( lastSendMeta.getProgress() != bungeeBossBar.getProgress() )
            {
                player.unsafe().sendPacket( updateProgressPacket() );
            }

            if ( lastSendMeta.getColor() != bungeeBossBar.getColor() || lastSendMeta.getStyle() != bungeeBossBar.getStyle() )
            {
                player.unsafe().sendPacket( updateColorAndDivision() );
            }

            lastSendMeta = bungeeBossBar.getMeta().duplicate();
        }
    }
}
