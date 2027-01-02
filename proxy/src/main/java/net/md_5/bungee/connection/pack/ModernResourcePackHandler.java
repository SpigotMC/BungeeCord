package net.md_5.bungee.connection.pack;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Predicate;
import lombok.RequiredArgsConstructor;
import net.md_5.bungee.BungeeCord;
import net.md_5.bungee.ServerConnection;
import net.md_5.bungee.UserConnection;
import net.md_5.bungee.api.ResourcePackInfo;
import net.md_5.bungee.api.chat.TranslatableComponent;
import net.md_5.bungee.api.event.PlayerResourcePackStatusEvent;
import net.md_5.bungee.protocol.packet.ResourcePackResponse;

// EVERYTHING must be called on channel's event loop
@RequiredArgsConstructor
public final class ModernResourcePackHandler extends ResourcePackHandler
{
    private final UserConnection con;
    private final BungeeCord bungee;
    // per pack id, the offers still awaiting a final response; the head is the one sent to the client
    private final Map<UUID, Queue<QueuedPack>> outstanding = new HashMap<>();
    private final Map<UUID, ResourcePackInfo> appliedResourcePacks = new LinkedHashMap<>();
    private final Map<UUID, ResourcePackInfo> pendingResourcePacks = new LinkedHashMap<>();

    private void publishState()
    {
        this.publishState( appliedResourcePacks.values(), pendingResourcePacks.values() );
    }

    @Override
    public CompletableFuture<Void> queueResourcePack(ResourcePackInfo info, ServerConnection source)
    {
        if ( source != null )
        {
            // remembered even if the offer is removed before the client responds
            source.getOfferedPacks().add( info.getId() );
        }
        QueuedPack queued = new QueuedPack( info, source );
        Queue<QueuedPack> queue = outstanding.computeIfAbsent( info.getId(), k -> new ArrayDeque<>() );
        queue.add( queued );
        if ( queue.size() == 1 )
        {
            tickQueueFor( info.getId() );
        }
        return queued.getDone();
    }

    private void tickQueueFor(UUID id)
    {
        Queue<QueuedPack> queue = outstanding.get( id );
        if ( queue == null )
        {
            return;
        }
        QueuedPack queued = queue.peek();
        if ( queued == null )
        {
            outstanding.remove( id );
            return;
        }
        if ( !queued.isSent() )
        {
            sendRequest( con, queued );
        }
    }

    private void dropAll(Queue<QueuedPack> queue)
    {
        if ( queue != null )
        {
            for ( QueuedPack queued : queue )
            {
                markDone( con, queued );
            }
        }
    }

    @Override
    public boolean removeResourcePack(UUID id)
    {
        Queue<QueuedPack> queue = outstanding.remove( id );
        dropAll( queue );
        // an offer already sent may be on the client without any answer yet, so it counts as removed as well
        boolean sentToClient = queue != null && queue.stream().anyMatch( QueuedPack::isSent );
        boolean removed = sentToClient
            | appliedResourcePacks.remove( id ) != null
            | pendingResourcePacks.remove( id ) != null;
        this.publishState();
        return removed;
    }

    @Override
    public void dropUnsentServerPacks(ServerConnection current)
    {
        drop( queued -> queued.isUnsentFromOtherServer( current ) );
    }

    @Override
    public void dropUnansweredPacks()
    {
        drop( queued -> queued.isSent() && !queued.isAccepted() );
    }

    private void drop(Predicate<QueuedPack> filter)
    {
        for ( Iterator<Map.Entry<UUID, Queue<QueuedPack>>> it = outstanding.entrySet().iterator(); it.hasNext(); )
        {
            Map.Entry<UUID, Queue<QueuedPack>> entry = it.next();
            Queue<QueuedPack> queue = entry.getValue();
            queue.removeIf( queued ->
            {
                if ( filter.test( queued ) )
                {
                    markDone( con, queued );
                    return true;
                }
                return false;
            } );
            if ( queue.isEmpty() )
            {
                it.remove();
            } else if ( !queue.peek().isSent() )
            {
                // the head is always the one on the client
                sendRequest( con, queue.peek() );
            }
        }
    }

    @Override
    public void clearAppliedPacks()
    {
        this.outstanding.values().forEach( this::dropAll );
        this.outstanding.clear();
        this.pendingResourcePacks.clear();
        this.appliedResourcePacks.clear();
        this.publishState();
    }

    @Override
    public boolean onResourcePackResponse(ResourcePackResponse response)
    {
        UUID id = response.getId();
        Queue<QueuedPack> queue = outstanding.get( id );
        boolean peek = response.getResult().isIntermediate();
        QueuedPack queuedPack = queue == null ? null : peek ? queue.peek() : queue.poll();
        ResourcePackInfo queued = queuedPack == null ? null : queuedPack.getInfo();
        PlayerResourcePackStatusEvent.Status eventStatus = PlayerResourcePackStatusEvent.Status.values()[response.getResult().ordinal()];

        PlayerResourcePackStatusEvent event = bungee.getPluginManager()
            .callEvent( new PlayerResourcePackStatusEvent( con, response.getId(), eventStatus, queued ) );

        if ( event.getStatus() == PlayerResourcePackStatusEvent.Status.DECLINED
            && event.getPackInfo() != null
            && event.getPackInfo().isShouldForce()
            && !event.isOverwriteKick() )
        {
            con.disconnect( new TranslatableComponent( "multiplayer.requiredTexturePrompt.disconnect" ) );
            if ( queuedPack != null && !peek )
            {
                markDone( con, queuedPack );
            }
            return true;
        }

        switch ( response.getResult() )
        {
            case ACCEPTED ->
            {
                if ( queued != null )
                {
                    queuedPack.setAccepted( true );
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
                    return isNotOffered( id ) || ( appliedInfo != null && appliedInfo.getOriginalOrigin() == ResourcePackInfo.Origin.PROXY_PLUGIN );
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

        if ( queuedPack != null && !peek )
        {
            markDone( con, queuedPack );
        }

        if ( !peek )
        {
            this.tickQueueFor( id );
        }

        return ( queuedPack == null ) ? isNotOffered( id ) : isResponseHandled( con, queuedPack );
    }

    // a server kicks the player for responses to packs which it has never offered
    private boolean isNotOffered(UUID id)
    {
        return !con.getServer().getOfferedPacks().contains( id );
    }
}
