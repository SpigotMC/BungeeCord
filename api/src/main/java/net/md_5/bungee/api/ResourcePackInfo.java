package net.md_5.bungee.api;

import java.util.UUID;
import lombok.Data;
import net.md_5.bungee.api.chat.BaseComponent;

/**
 * Represents the information for a resource pack to apply that can be sent to the client.
 */
@Data
public final class ResourcePackInfo
{

    /**
     * Unique id of the resource pack. 1.20.3+ required
     */
    private final UUID id;
    /**
     * The link the resource pack can be found at.
     */
    private final String url;
    /**
     * The message that is displayed when the client is prompted for a resource pack. 1.17+ only.
     */
    private final BaseComponent prompt;
    /**
     * Whether to force acceptance of this resource pack. 1.17+ only
     */
    private final boolean shouldForce;
    /**
     * The SHA-1 hash of the resource pack. If the hash is not set, the client will always download from the
     * specified url, no matter whether the resource pack is cached.
     */
    private final byte[] hash;
    /**
     * Get the origin of this resource pack.
     */
    private final Origin origin;
    /**
     * Get the original origin of this resource pack. This is needed in order to compute whether to send responses to
     * the downstream server.
     */
    private final Origin originalOrigin;

    public ResourcePackInfo(UUID id, String url, byte[] hash)
    {
        this( id, url, null, false, hash );
    }

    public ResourcePackInfo(UUID id, String url, BaseComponent prompt, boolean shouldForce, byte[] hash)
    {
        this( id, url, prompt, shouldForce, hash, Origin.PROXY_PLUGIN, Origin.PROXY_PLUGIN );
    }

    /**
     * @param id id
     * @param url url
     * @param prompt prompt
     * @param shouldForce should force
     * @param hash hash
     * @param origin origin
     * @param originalOrigin original origin
     * @deprecated internal use only
     */
    @Deprecated
    public ResourcePackInfo(UUID id, String url, BaseComponent prompt, boolean shouldForce, byte[] hash, Origin origin, Origin originalOrigin)
    {
        this.id = id;
        this.url = url;
        this.prompt = prompt;
        this.shouldForce = shouldForce;
        this.hash = hash;
        this.origin = origin;
        this.originalOrigin = originalOrigin;
    }

    /**
     * Represents the origin (from whom this resource pack info came to existence).
     */
    public enum Origin
    {
        PROXY_PLUGIN,
        DOWNSTREAM_SERVER
    }

}
