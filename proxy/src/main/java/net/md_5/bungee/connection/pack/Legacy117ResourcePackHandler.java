package net.md_5.bungee.connection.pack;

import net.md_5.bungee.BungeeCord;
import net.md_5.bungee.UserConnection;
import net.md_5.bungee.api.event.PlayerResourcePackStatusEvent;

public final class Legacy117ResourcePackHandler extends LegacyResourcePackHandler
{
    public Legacy117ResourcePackHandler(UserConnection con, BungeeCord bungee)
    {
        super( con, bungee );
    }

    @Override
    protected boolean shouldDisconnectForForcePack(PlayerResourcePackStatusEvent event)
    {
        return super.shouldDisconnectForForcePack( event ) && !event.isOverwriteKick();
    }
}
