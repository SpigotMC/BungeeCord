package net.md_5.bungee.connection;

import com.google.gson.Gson;
import java.util.Collection;
import lombok.AllArgsConstructor;
import lombok.Data;
import net.md_5.bungee.api.connection.profile.ProfileProperty;
import net.md_5.bungee.protocol.data.Property;

@Data
@AllArgsConstructor
public class LoginResult
{

    public static final Gson GSON = new Gson();
    //
    private String id;
    private String name;
    private Property[] properties;

    public void updateProperties(Collection<ProfileProperty> apiProperties)
    {
        this.properties = new Property[ apiProperties.size() ];
        int idx = 0;
        for ( ProfileProperty property : apiProperties )
        {
            // silently skip nulls as this is used in hot code
            // todo: probably verify elsewhere?
            if ( property.getName() == null || property.getValue() == null )
            {
                continue;
            }
            this.properties[ idx ] = new Property( property.getName(), property.getValue(), property.getSignature() );
            idx++;
        }
    }
}
