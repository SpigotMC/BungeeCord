package net.md_5.bungee.connection.pack;

import io.netty.buffer.ByteBufUtil;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Queue;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import net.md_5.bungee.BungeeCord;
import net.md_5.bungee.UserConnection;
import net.md_5.bungee.api.ResourcePackInfo;
import net.md_5.bungee.api.chat.TranslatableComponent;
import net.md_5.bungee.api.event.PlayerResourcePackStatusEvent;
import net.md_5.bungee.protocol.ProtocolConstants;
import net.md_5.bungee.protocol.packet.ResourcePackRequest;
import net.md_5.bungee.protocol.packet.ResourcePackResponse;

@RequiredArgsConstructor
public sealed class LegacyResourcePackHandler extends ResourcePackHandler permits Legacy117ResourcePackHandler
{

    private Boolean previousResourceResponse; // the object as it may be null
    private final UserConnection con;
    private final BungeeCord bungee;
    private ResourcePackInfo pending, applied;
    private final Queue<ResourcePackInfo> packQueue = new ArrayDeque<>();

    @Override
    public Collection<ResourcePackInfo> getAppliedResourcePacks()
    {
        if ( this.applied == null )
        {
            return List.of();
        }
        return List.of( this.applied );
    }

    @Override
    public Collection<ResourcePackInfo> getPendingResourcePacks()
    {
        if ( this.pending == null )
        {
            return List.of();
        }
        return List.of( this.pending );
    }

    @Override
    public void queueResourcePack(ResourcePackInfo info)
    {
        this.packQueue.add( info );
        if ( this.packQueue.size() == 1 )
        {
            this.tickQueue();
        }
    }

    private void tickQueue()
    {
        ResourcePackInfo queued = this.packQueue.peek();
        if ( queued != null )
        {
            if ( previousResourceResponse != null && !previousResourceResponse )
            {
                // the client has declined once a resource pack, flush everything right away
                while ( !this.packQueue.isEmpty() )
                {
                    queued = this.packQueue.peek();
                    if ( queued.isShouldForce() && con.getPendingConnection().getVersion() <= ProtocolConstants.MINECRAFT_1_17 )
                    {
                        break;
                    }
                    this.onResourcePackResponse( new ResourcePackResponse(
                        queued.getId(),
                        queued.getHash() == null ? "" : new String( queued.getHash() ),
                        ResourcePackResponse.Result.DECLINED ) );
                    queued = null;
                }
                if ( queued == null )
                {
                    // the queue is flushed, exit
                    return;
                }
            }
            con.unsafe().sendPacket( new ResourcePackRequest(
                queued.getId(),
                queued.getUrl(),
                queued.getHash() == null ? "" : ByteBufUtil.hexDump( queued.getHash() ),
                queued.isShouldForce(), queued.getPrompt() ) );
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
    }

    @Override
    public boolean hasPackAppliedByHash(byte[] hash)
    {
        if ( hash == null )
        {
            return false;
        }
        return this.applied != null && Arrays.equals( hash, this.applied.getHash() );
    }

    @Override
    public boolean onResourcePackResponse(ResourcePackResponse response)
    {
        boolean peek = response.getResult().isIntermediate();
        ResourcePackInfo queued = peek ? this.packQueue.peek() : this.packQueue.poll();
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

        if ( !peek )
        {
            this.tickQueue();
        }

        return queued != null && queued.getOriginalOrigin() == ResourcePackInfo.Origin.PROXY_PLUGIN;
    }

    protected boolean shouldDisconnectForForcePack(PlayerResourcePackStatusEvent event)
    {
        return event.getStatus() == PlayerResourcePackStatusEvent.Status.DECLINED
            && event.getPackInfo() != null
            && event.getPackInfo().isShouldForce();
    }
}
