package net.md_5.bungee.api.event;

import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import net.md_5.bungee.api.ResourcePackInfo;
import net.md_5.bungee.api.config.ServerInfo;
import net.md_5.bungee.api.connection.ProxiedPlayer;
import net.md_5.bungee.api.plugin.Cancellable;
import net.md_5.bungee.api.plugin.Event;

/**
 * Called when the server the player is connected to sends a resource pack.
 */
@Getter
@Setter
@ToString
@EqualsAndHashCode(callSuper = false)
public class ServerResourcePackSendEvent extends Event implements Cancellable
{

    /**
     * Cancelled status
     */
    private boolean cancelled;
    /**
     * The resource pack info to send.
     */
    private ResourcePackInfo packInfo;
    /**
     * The player the server sends the resource pack to.
     */
    private final ProxiedPlayer player;
    /**
     * The server sending the resource pack.
     */
    private final ServerInfo server;

    public ServerResourcePackSendEvent(ResourcePackInfo packInfo, ProxiedPlayer player, ServerInfo server)
    {
        this.packInfo = packInfo;
        this.player = player;
        this.server = server;
    }

}
