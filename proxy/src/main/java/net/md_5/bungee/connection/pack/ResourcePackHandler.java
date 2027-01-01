package net.md_5.bungee.connection.pack;

import io.netty.buffer.ByteBufUtil;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.md_5.bungee.BungeeCord;
import net.md_5.bungee.ServerConnection;
import net.md_5.bungee.UserConnection;
import net.md_5.bungee.api.ResourcePackInfo;
import net.md_5.bungee.protocol.ProtocolConstants;
import net.md_5.bungee.protocol.packet.ResourcePackRequest;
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

    protected static void sendRequest(UserConnection con, QueuedPack queued)
    {
        queued.setSent( true );
        ResourcePackInfo info = queued.getInfo();
        // queued: there is no resource pack packet in the login phase (1.20.2+ before the configuration starts)
        con.unsafe().sendPacketQueued( new ResourcePackRequest(
            info.getId(),
            info.getUrl(),
            info.getHash() == null ? "" : ByteBufUtil.hexDump( info.getHash() ),
            info.isShouldForce(), info.getPrompt() ) );
    }

    // the offer is done (final response or dropped)
    protected static void markDone(UserConnection con, QueuedPack queued)
    {
        // as a separate task: whoever waits may queue new packs, which must not happen while a queue is being advanced
        con.getCh().getHandle().eventLoop().execute( () -> queued.getDone().complete( null ) );
    }

    // returns whether the response to the offer must not be forwarded to the current server
    protected static boolean isResponseHandled(UserConnection con, QueuedPack queued)
    {
        if ( queued == null )
        {
            return false;
        }
        if ( queued.getInfo().getOriginalOrigin() == ResourcePackInfo.Origin.PROXY_PLUGIN )
        {
            return true;
        }
        // the pack was sent by a server the player has left since, the current server never asked for it
        return queued.getSource() != con.getServer();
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
    public abstract CompletableFuture<Void> queueResourcePack(ResourcePackInfo info, ServerConnection source);

    // event loop only
    public abstract boolean removeResourcePack(UUID id);

    // event loop only
    public abstract void clearAppliedPacks();

    // event loop only; on server switch: drops the offers of servers other than the current one
    // which have not been sent to the client yet, nobody waits for them anymore
    public abstract void dropUnsentServerPacks(ServerConnection current);

    // event loop only; on configuration start: drops the offers whose prompt is still open, the client closes it
    // without a response, and they would block all later offers of the same pack
    public abstract void dropUnansweredPacks();

    // event loop only; returns whether handled
    public abstract boolean onResourcePackResponse(ResourcePackResponse response);
}
