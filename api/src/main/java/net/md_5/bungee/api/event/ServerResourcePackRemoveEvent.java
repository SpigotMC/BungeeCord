package net.md_5.bungee.api.event;

import java.util.UUID;
import lombok.Data;
import lombok.EqualsAndHashCode;
import net.md_5.bungee.api.config.ServerInfo;
import net.md_5.bungee.api.connection.ProxiedPlayer;
import net.md_5.bungee.api.plugin.Cancellable;
import net.md_5.bungee.api.plugin.Event;

/**
 * Called when the server the player is connected to tries to remove a resource pack.
 */
@Data
@EqualsAndHashCode(callSuper = false)
public class ServerResourcePackRemoveEvent extends Event implements Cancellable
{

    /**
     * Cancelled status.
     */
    private boolean cancelled;
    /**
     * The player the server sends the removal to.
     */
    private final ProxiedPlayer player;
    /**
     * The server sending the removal.
     */
    private final ServerInfo server;
    /**
     * The resource pack id. May be null if the server is trying to remove all the resource packs.
     */
    private final UUID packId;
}
