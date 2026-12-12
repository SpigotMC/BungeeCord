package net.md_5.bungee.api.event;

import java.util.Collection;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import net.md_5.bungee.api.Callback;
import net.md_5.bungee.api.connection.ProxiedPlayer;
import net.md_5.bungee.api.connection.profile.ProfileProperty;

/**
 * Event, called after a player profile complete (profile fetched from mojang api if
 * online-mode is true, or if offline mode after is created).
 */
@Getter
@Setter
@ToString
@EqualsAndHashCode(callSuper = false)
public class PlayerProfileCompleteEvent extends AsyncEvent<PlayerProfileCompleteEvent>
{

    /**
     * The player for which the profile's being modified.
     */
    private final ProxiedPlayer player;

    /**
     * The properties of the player profile.
     */
    private Collection<ProfileProperty> properties;

    public PlayerProfileCompleteEvent(ProxiedPlayer player, Collection<ProfileProperty> properties, Callback<PlayerProfileCompleteEvent> done)
    {
        super( done );
        this.player = player;
        this.properties = properties;
    }
}
