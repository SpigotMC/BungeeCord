package net.md_5.bungee.connection.pack;

import com.google.common.collect.ListMultimap;
import com.google.common.collect.Multimaps;
import io.netty.buffer.ByteBufUtil;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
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

@RequiredArgsConstructor
public final class ModernResourcePackHandler extends ResourcePackHandler
{
    private final UserConnection con;
    private final BungeeCord bungee;
    private final ListMultimap<UUID, ResourcePackInfo> outstanding =
        Multimaps.newListMultimap( new ConcurrentHashMap<>(), LinkedList::new );
    private final Map<UUID, ResourcePackInfo> appliedResourcePacks = new ConcurrentHashMap<>();
    private final Map<UUID, ResourcePackInfo> pendingResourcePacks = new ConcurrentHashMap<>();

    @Override
    public Collection<ResourcePackInfo> getAppliedResourcePacks()
    {
        // copy is enforced in the API
        return appliedResourcePacks.values();
    }

    @Override
    public Collection<ResourcePackInfo> getPendingResourcePacks()
    {
        // copy is enforced in the API
        return pendingResourcePacks.values();
    }

    @Override
    public void queueResourcePack(ResourcePackInfo info)
    {
        List<ResourcePackInfo> list = outstanding.get( info.getId() );
        list.add( info );
        if ( list.size() == 1 )
        {
            tickQueueFor( list.get( 0 ).getId() );
        }
    }

    private void tickQueueFor(UUID id)
    {
        List<ResourcePackInfo> list = outstanding.get( id );
        if ( !list.isEmpty() )
        {
            ResourcePackInfo queued = list.get( 0 );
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
        outstanding.removeAll( id );
        return appliedResourcePacks.remove( id ) != null | pendingResourcePacks.remove( id ) != null;
    }

    @Override
    public void clearAppliedPacks()
    {
        this.outstanding.clear();
        this.pendingResourcePacks.clear();
        this.appliedResourcePacks.clear();
    }

    @Override
    public boolean hasPackAppliedByHash(byte[] hash)
    {
        if ( hash == null )
        {
            return false;
        }
        for ( Map.Entry<UUID, ResourcePackInfo> entry : appliedResourcePacks.entrySet() )
        {
            if ( Arrays.equals( hash, entry.getValue().getHash() ) )
            {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean onResourcePackResponse(ResourcePackResponse response)
    {
        UUID id = response.getId();
        List<ResourcePackInfo> list = outstanding.get( id );
        boolean peek = response.getResult().isIntermediate();
        ResourcePackInfo queued = list.isEmpty() ? null : peek ? list.get( 0 ) : list.remove( 0 );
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

        if ( !peek )
        {
            this.tickQueueFor( id );
        }

        return queued != null && queued.getOriginalOrigin() == ResourcePackInfo.Origin.PROXY_PLUGIN;
    }
}
