package net.md_5.bungee.api.event;

import java.util.UUID;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import net.md_5.bungee.api.ResourcePackInfo;
import net.md_5.bungee.api.connection.ProxiedPlayer;
import net.md_5.bungee.api.plugin.Event;

/**
 * Called when the status of a resource pack sent to the player, either by a plugin or a server, is changed. Depending
 * on the result, the player may be kicked from the server.
 */
@Getter
@ToString
@EqualsAndHashCode(callSuper = false)
public class PlayerResourcePackStatusEvent extends Event
{

    /**
     * The player affected by the change.
     */
    private final ProxiedPlayer player;
    /**
     * The resource pack id. Might be null depending on the client version.
     */
    private final UUID resourcePackId;
    /**
     * The new status of the resource pack
     */
    private final Status status;
    /**
     * The {@link ResourcePackInfo pack info} this response is for. Might be null depending on the client version.
     */
    private final ResourcePackInfo packInfo;

    /**
     * Whether to overwrite kick, resulting from {@link ResourcePackInfo#isShouldForce()} being true. Setting it to
     * <code>true</code> will result in the player not being kicked (only for client versions older than 1.17).
     */
    @Setter
    private boolean overwriteKick;

    public PlayerResourcePackStatusEvent(ProxiedPlayer player, UUID resourcePackId, Status status, ResourcePackInfo packInfo)
    {
        this.player = player;
        this.resourcePackId = resourcePackId == null ? ( packInfo != null ? packInfo.getId() : null ) : resourcePackId;
        this.status = status;
        this.packInfo = packInfo;
    }

    /**
     * Represents the possible statuses for the resource pack.
     */
    public enum Status
    {
        /**
         * The resource pack was applied successfully.
         */
        SUCCESSFUL,
        /**
         * The player declined to download the resource pack.
         */
        DECLINED,
        /**
         * The player could not download the resource pack.
         */
        FAILED_DOWNLOAD,
        /**
         * The player has accepted the resource pack and is now downloading it.
         */
        ACCEPTED,
        /**
         * The player has downloaded the resource pack.
         */
        DOWNLOADED,
        /**
         * The URL of the resource pack failed to load.
         */
        INVALID_URL,
        /**
         * The player failed to reload the resource pack.
         */
        FAILED_RELOAD,
        /**
         * The resource pack was discarded.
         */
        DISCARDED;

        /**
         * Check whether the status is intermediate, meaning the player has either accepted or downloaded the
         * resource pack.
         *
         * @return <code>true</code> if intermediate, <code>false</code> otherwise
         */
        public boolean isIntermediate()
        {
            return this == ACCEPTED || this == DOWNLOADED;
        }
    }

}
