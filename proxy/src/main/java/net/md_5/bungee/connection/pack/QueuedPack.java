package net.md_5.bungee.connection.pack;

import java.util.concurrent.CompletableFuture;
import lombok.Data;
import net.md_5.bungee.ServerConnection;
import net.md_5.bungee.api.ResourcePackInfo;

@Data
public final class QueuedPack
{

    private final ResourcePackInfo info;
    private final ServerConnection source; // null if it comes from the proxy
    private final CompletableFuture<Void> done = new CompletableFuture<>();
    private boolean sent; // whether the request has been sent to the client, set by sendRequest
    private boolean accepted; // whether the player has answered the prompt, the final response always follows

    // sent by a server other than the current one and not sent to the client yet
    public boolean isUnsentFromOtherServer(ServerConnection current)
    {
        return !sent && source != null && source != current;
    }
}
