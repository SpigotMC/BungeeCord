package net.md_5.bungee.connection.pack;

import io.netty.buffer.ByteBufUtil;
import java.util.ArrayDeque;
import java.util.Map;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import lombok.RequiredArgsConstructor;
import net.md_5.bungee.BungeeCord;
import net.md_5.bungee.UserConnection;
import net.md_5.bungee.api.ResourcePackInfo;
import net.md_5.bungee.api.chat.TranslatableComponent;
import net.md_5.bungee.api.event.PlayerResourcePackStatusEvent;
import net.md_5.bungee.protocol.packet.ResourcePackRequest;
import net.md_5.bungee.protocol.packet.ResourcePackResponse;

// EVERYTHING must be called on channel's event loop
@RequiredArgsConstructor
public final class ModernResourcePackHandler extends ResourcePackHandler
{
    private final UserConnection con;
    private final BungeeCord bungee;
    // per pack id, the offers still awaiting a final response; the head is the one sent to the client
    private final Map<UUID, Queue<ResourcePackInfo>> outstanding = new ConcurrentHashMap<>();
    private final Map<UUID, ResourcePackInfo> appliedResourcePacks = new ConcurrentHashMap<>();
    private final Map<UUID, ResourcePackInfo> pendingResourcePacks = new ConcurrentHashMap<>();

    private void publishState()
    {
        this.publishState( appliedResourcePacks.values(), pendingResourcePacks.values() );
    }

    @Override
    public void queueResourcePack(ResourcePackInfo info)
    {
        Queue<ResourcePackInfo> queue = outstanding.computeIfAbsent( info.getId(), k -> new ArrayDeque<>() );
        queue.add( info );
        if ( queue.size() == 1 )
        {
            tickQueueFor( info.getId() );
        }
    }

    private void tickQueueFor(UUID id)
    {
        Queue<ResourcePackInfo> queue = outstanding.get( id );
        if ( queue == null )
        {
            return;
        }
        ResourcePackInfo queued = queue.peek();
        if ( queued == null )
        {
            outstanding.remove( id );
            return;
        }
        con.unsafe().sendPacket( new ResourcePackRequest(
            queued.getId(),
            queued.getUrl(),
            queued.getHash() == null ? "" : ByteBufUtil.hexDump( queued.getHash() ),
            queued.isShouldForce(), queued.getPrompt() ) );
    }

    @Override
    public boolean removeResourcePack(UUID id)
    {
        outstanding.remove( id );
        boolean removed = appliedResourcePacks.remove( id ) != null | pendingResourcePacks.remove( id ) != null;
        this.publishState();
        return removed;
    }

    @Override
    public void clearAppliedPacks()
    {
        this.outstanding.clear();
        this.pendingResourcePacks.clear();
        this.appliedResourcePacks.clear();
        this.publishState();
    }

    @Override
    public boolean onResourcePackResponse(ResourcePackResponse response)
    {
        UUID id = response.getId();
        Queue<ResourcePackInfo> queue = outstanding.get( id );
        boolean peek = response.getResult().isIntermediate();
        ResourcePackInfo queued = queue == null ? null : peek ? queue.peek() : queue.poll();
        PlayerResourcePackStatusEvent.Status eventStatus = PlayerResourcePackStatusEvent.Status.values()[response.getResult().ordinal()];

        PlayerResourcePackStatusEvent event = bungee.getPluginManager()
            .callEvent( new PlayerResourcePackStatusEvent( con, response.getId(), eventStatus, queued ) );

        if ( event.getStatus() == PlayerResourcePackStatusEvent.Status.DECLINED
            && event.getPackInfo() != null
            && event.getPackInfo().isShouldForce()
            && !event.isOverwriteKick() )
        {
            con.disconnect( new TranslatableComponent( "multiplayer.requiredTexturePrompt.disconnect" ) );
            return true;
        }

        switch ( response.getResult() )
        {
            case ACCEPTED ->
            {
                if ( queued != null )
                {
                    pendingResourcePacks.put( id, queued );
                }
            }
            case SUCCESSFUL ->
            {
                pendingResourcePacks.remove( id );
                if ( queued != null )
                {
                    appliedResourcePacks.put( id, queued );
                } else
                {
                    this.publishState();
                    // When transitioning to another server that has a resource pack to apply,
                    // if one or more resource packs have already been applied from bungee,
                    // the player sends more than 1 SUCCESSFUL response to the backend server,
                    // which results in the server receiving more resource pack responses
                    // than the server has sent requests to the player
                    ResourcePackInfo appliedInfo = appliedResourcePacks.get( id );
                    return appliedInfo != null && appliedInfo.getOriginalOrigin() == ResourcePackInfo.Origin.PROXY_PLUGIN;
                }
            }
            case DISCARDED, DECLINED, FAILED_RELOAD, FAILED_DOWNLOAD, INVALID_URL ->
            {
                pendingResourcePacks.remove( id );
                appliedResourcePacks.remove( id );
            }
            default ->
            {
            }
        }
        this.publishState();

        if ( !peek )
        {
            this.tickQueueFor( id );
        }

        return queued != null && queued.getOriginalOrigin() == ResourcePackInfo.Origin.PROXY_PLUGIN;
    }
}
