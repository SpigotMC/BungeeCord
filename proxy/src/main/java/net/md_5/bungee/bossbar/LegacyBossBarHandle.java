package net.md_5.bungee.bossbar;

import net.md_5.bungee.UserConnection;

final class LegacyBossBarHandle extends BossBarHandle
{

    LegacyBossBarHandle(UserConnection player, BungeeBossBar bungeeBossBar)
    {
        super( player, bungeeBossBar );
    }

    @Override
    void trySend()
    {
        sendPackets();
    }

    @Override
    void tryRemove()
    {
        // only remove in game otherwise it is already removed
        if ( lastSendMeta != null && lastSendMeta.isVisible() )
        {
            player.unsafe().sendPacket( bungeeBossBar.getRemovePacket() );
        }
        lastSendMeta = null;
    }

    @Override
    public void onServerConnected()
    {
    }

    @Override
    public void onServerSwitch()
    {
    }
}
