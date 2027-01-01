package net.md_5.bungee.connection.pack;

import java.util.ArrayDeque;
import java.util.List;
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
import net.md_5.bungee.protocol.ProtocolConstants;
import net.md_5.bungee.protocol.packet.ResourcePackResponse;

// EVERYTHING must be called on channel's event loop
@RequiredArgsConstructor
public sealed class LegacyResourcePackHandler extends ResourcePackHandler permits Legacy117ResourcePackHandler
{

    private Boolean previousResourceResponse; // the object as it may be null
    private final UserConnection con;
    private final BungeeCord bungee;
    private ResourcePackInfo pending, applied;
    private final Queue<QueuedPack> packQueue = new ArrayDeque<>();

    private void publishState()
    {
        this.publishState(
            this.applied == null ? List.of() : List.of( this.applied ),
            this.pending == null ? List.of() : List.of( this.pending ) );
    }

    @Override
    public CompletableFuture<Void> queueResourcePack(ResourcePackInfo info, ServerConnection source)
    {
        QueuedPack queued = new QueuedPack( info, source );
        this.packQueue.add( queued );
        if ( this.packQueue.size() == 1 )
        {
            this.tickQueue();
        }
        return queued.getDone();
    }

    private void tickQueue()
    {
        QueuedPack queued;
        while ( ( queued = this.packQueue.peek() ) != null )
        {
            ResourcePackInfo info = queued.getInfo();
            boolean declinedBefore = previousResourceResponse != null && !previousResourceResponse;
            // <= 1.17 clients have no notion of a forced pack, so it is always sent to them
            boolean mustSend = info.isShouldForce() && con.getPendingConnection().getVersion() <= ProtocolConstants.MINECRAFT_1_17;
            if ( !declinedBefore || mustSend )
            {
                sendRequest( con, queued );
                return;
            }

            // the client has declined once a resource pack, answer this one as declined right away
            this.packQueue.poll();
            ResourcePackResponse declined = new ResourcePackResponse(
                info.getId(),
                info.getHash() == null ? "" : new String( info.getHash() ),
                ResourcePackResponse.Result.DECLINED );
            boolean disconnected = this.handleResponse( declined, info );
            markDone( con, queued );
            if ( disconnected )
            {
                // nothing left to do
                return;
            }
        }
    }

    @Override
    public boolean removeResourcePack(UUID id)
    {
        throw new UnsupportedOperationException( "Cannot remove resource pack for a <1.20.3 client!" );
    }

    @Override
    public void clearAppliedPacks()
    {
        // only valid for 1.20.2
        this.applied = null;
        this.publishState();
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
        this.packQueue.removeIf( queued ->
        {
            if ( filter.test( queued ) )
            {
                markDone( con, queued );
                return true;
            }
            return false;
        } );
        QueuedPack head = this.packQueue.peek();
        if ( head != null && !head.isSent() )
        {
            this.tickQueue();
        }
    }

    @Override
    public boolean onResourcePackResponse(ResourcePackResponse response)
    {
        boolean peek = response.getResult().isIntermediate();
        QueuedPack queued = peek ? this.packQueue.peek() : this.packQueue.poll();
        if ( queued != null && peek )
        {
            queued.setAccepted( true );
        }

        boolean disconnected = this.handleResponse( response, queued == null ? null : queued.getInfo() );
        if ( queued != null && !peek )
        {
            markDone( con, queued );
        }
        if ( disconnected )
        {
            return true;
        }

        if ( !peek )
        {
            this.tickQueue();
        }

        return isResponseHandled( con, queued );
    }

    // returns whether the player has been disconnected
    private boolean handleResponse(ResourcePackResponse response, ResourcePackInfo queued)
    {
        PlayerResourcePackStatusEvent.Status eventStatus = PlayerResourcePackStatusEvent.Status.values()[response.getResult().ordinal()];

        PlayerResourcePackStatusEvent event = bungee.getPluginManager()
            .callEvent( new PlayerResourcePackStatusEvent( con, response.getId(), eventStatus, queued ) );

        if ( shouldDisconnectForForcePack( event ) )
        {
            con.disconnect( new TranslatableComponent( "multiplayer.requiredTexturePrompt.disconnect" ) );
            return true;
        }

        switch ( response.getResult() )
        {
            case ACCEPTED ->
            {
                pending = queued;
                previousResourceResponse = true;
            }
            case DECLINED -> previousResourceResponse = false;
            case SUCCESSFUL ->
            {
                applied = queued;
                pending = null;
            }
            case FAILED_DOWNLOAD -> pending = null;
            case DISCARDED ->
            {
                if ( queued != null && queued.getId() != null && applied != null && applied.getId().equals( queued.getId() ) )
                {
                    applied = null;
                }
            }
            default ->
            {
            }
        }
        this.publishState();
        return false;
    }

    protected boolean shouldDisconnectForForcePack(PlayerResourcePackStatusEvent event)
    {
        return event.getStatus() == PlayerResourcePackStatusEvent.Status.DECLINED
            && event.getPackInfo() != null
            && event.getPackInfo().isShouldForce();
    }
}
