package net.md_5.bungee.connection.pack;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import net.md_5.bungee.BungeeCord;
import net.md_5.bungee.UserConnection;
import net.md_5.bungee.api.ResourcePackInfo;
import net.md_5.bungee.protocol.ProtocolConstants;
import net.md_5.bungee.protocol.packet.ResourcePackResponse;

// EVERYTHING here must be called on the channel's event loop
public abstract sealed class ResourcePackHandler permits LegacyResourcePackHandler, ModernResourcePackHandler
{

    private volatile List<ResourcePackInfo> appliedSnapshot = List.of();
    private volatile List<ResourcePackInfo> pendingSnapshot = List.of();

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

    protected final void publishState(Collection<ResourcePackInfo> applied, Collection<ResourcePackInfo> pending)
    {
        this.appliedSnapshot = List.copyOf( applied );
        this.pendingSnapshot = List.copyOf( pending );
    }

    // thread-safe, immutable
    public final Collection<ResourcePackInfo> getAppliedResourcePacks()
    {
        return appliedSnapshot;
    }

    // thread-safe, immutable
    public final Collection<ResourcePackInfo> getPendingResourcePacks()
    {
        return pendingSnapshot;
    }

    // thread-safe
    public final boolean hasPackAppliedByHash(byte[] hash)
    {
        if ( hash == null )
        {
            return false;
        }
        for ( ResourcePackInfo info : appliedSnapshot )
        {
            if ( Arrays.equals( hash, info.getHash() ) )
            {
                return true;
            }
        }
        return false;
    }

    // event loop only
    public abstract void queueResourcePack(ResourcePackInfo info);

    // event loop only
    public abstract boolean removeResourcePack(UUID id);

    // event loop only
    public abstract void clearAppliedPacks();

    // event loop only; returns whether handled
    public abstract boolean onResourcePackResponse(ResourcePackResponse response);
}
