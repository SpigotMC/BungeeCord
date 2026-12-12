package net.md_5.bungee.connection.pack;

import java.util.Collection;
import java.util.UUID;
import net.md_5.bungee.BungeeCord;
import net.md_5.bungee.UserConnection;
import net.md_5.bungee.api.ResourcePackInfo;
import net.md_5.bungee.protocol.ProtocolConstants;
import net.md_5.bungee.protocol.packet.ResourcePackResponse;

public abstract sealed class ResourcePackHandler permits LegacyResourcePackHandler, ModernResourcePackHandler
{

    public static ResourcePackHandler createFor(UserConnection con, BungeeCord bungee)
    {
        if ( con.getPendingConnection().getVersion() < ProtocolConstants.MINECRAFT_1_17 )
        {
            return new LegacyResourcePackHandler( con, bungee );
        }
        if ( con.getPendingConnection().getVersion() < ProtocolConstants.MINECRAFT_1_20_3 )
        {
            return new Legacy117ResourcePackHandler( con, bungee );
        }
        return new ModernResourcePackHandler( con, bungee );
    }

    public abstract Collection<ResourcePackInfo> getAppliedResourcePacks();

    public abstract Collection<ResourcePackInfo> getPendingResourcePacks();

    public abstract void queueResourcePack(ResourcePackInfo info);

    public abstract boolean removeResourcePack(UUID id);

    public abstract void clearAppliedPacks();

    public abstract boolean hasPackAppliedByHash(byte[] hash);

    // returns whether handled
    public abstract boolean onResourcePackResponse(ResourcePackResponse response);
}
