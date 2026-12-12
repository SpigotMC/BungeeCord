package net.md_5.bungee.bossbar;

import net.md_5.bungee.UserConnection;

public final class LegacyBossBarHandle extends BossBarHandle
{

    public LegacyBossBarHandle(UserConnection player, BungeeBossBar bungeeBossBar)
    {
        super( player, bungeeBossBar );
    }

    @Override
    public void trySend()
    {
        sendPackets();
    }

    @Override
    public void tryRemove()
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
    public void onPlayerDisconnect()
    {
    }

    @Override
    public void onServerSwitch()
    {
    }
}
