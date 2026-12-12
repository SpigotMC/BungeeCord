package net.md_5.bungee.bossbar;

import net.md_5.bungee.UserConnection;
import net.md_5.bungee.protocol.Protocol;

final class ModernBossBarHandle extends BossBarHandle
{

    ModernBossBarHandle(UserConnection player, BungeeBossBar bungeeBossBar)
    {
        super( player, bungeeBossBar );
    }

    @Override
    void trySend()
    {
        if ( player.getCh().getEncodeProtocol() == Protocol.GAME )
        {
            sendPackets();
        }
    }

    @Override
    void tryRemove()
    {
        // only remove in game otherwise it is already removed
        if ( player.getCh().getEncodeProtocol() == Protocol.GAME )
        {
            if ( lastSendMeta != null && lastSendMeta.isVisible() )
            {
                player.unsafe().sendPacket( bungeeBossBar.getRemovePacket() );
            }
        }
        lastSendMeta = null;
    }

    @Override
    public void onServerSwitch()
    {
        tryRemove();
    }

    @Override
    public void onServerConnected()
    {
        trySend();
    }
}
