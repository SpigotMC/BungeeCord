package net.md_5.bungee.api.event;

import java.util.Collection;
import java.util.Collections;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;
import net.md_5.bungee.api.Callback;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.api.chat.TextComponent;
import net.md_5.bungee.api.connection.PendingConnection;
import net.md_5.bungee.api.connection.profile.ProfileProperty;
import net.md_5.bungee.api.plugin.Cancellable;

/**
 * Event called to represent a player logging in.
 */
@Data
@ToString(callSuper = false)
@EqualsAndHashCode(callSuper = false)
public class LoginEvent extends AsyncEvent<LoginEvent> implements Cancellable
{

    /**
     * Cancelled state.
     */
    private boolean cancelled;
    /**
     * Message to use when kicking if this event is canceled.
     */
    private BaseComponent reason;
    /**
     * Connection attempting to login.
     */
    private final PendingConnection connection;
    /**
     * The profile properties of this connection. Will return the common {@link Collections#emptyList() empty list} if
     * there are none.
     */
    private Collection<ProfileProperty> profileProperties;

    public LoginEvent(PendingConnection connection, Callback<LoginEvent> done)
    {
        this( connection, Collections.emptyList(), done );
    }

    public LoginEvent(PendingConnection connection, Collection<ProfileProperty> profileProperties, Callback<LoginEvent> done)
    {
        super( done );
        this.connection = connection;
        this.profileProperties = profileProperties;
    }

    /**
     * @return reason to be displayed
     * @deprecated use component methods instead
     */
    @Deprecated
    public String getCancelReason()
    {
        return TextComponent.toLegacyText( getReason() );
    }

    /**
     * @param cancelReason reason to be displayed
     * @deprecated use component methods instead
     */
    @Deprecated
    public void setCancelReason(String cancelReason)
    {
        setReason( TextComponent.fromLegacy( cancelReason ) );
    }

    /**
     * @return reason to be displayed
     * @deprecated use single component methods instead
     */
    @Deprecated
    public BaseComponent[] getCancelReasonComponents()
    {
        return new BaseComponent[]
        {
            getReason()
        };
    }

    /**
     * @param cancelReason reason to be displayed
     * @deprecated use single component methods instead
     */
    @Deprecated
    public void setCancelReason(BaseComponent... cancelReason)
    {
        setReason( TextComponent.fromArray( cancelReason ) );
    }
}
