package net.md_5.bungee.api.dialog.action;

import com.google.common.base.Preconditions;
import lombok.Data;
import lombok.NonNull;
import lombok.ToString;
import lombok.experimental.Accessors;

/**
 * Executes a command. If the command requires a permission higher than 0, a
 * confirmation dialog will be shown by the client.
 */
@Data
@Accessors(fluent = true)
@ToString(callSuper = true)
public class RunCommandAction implements Action
{

    /**
     * The template to be applied, where variables of the form
     * <code>$(key)</code> will be replaced by their
     * {@link net.md_5.bungee.api.dialog.input.DialogInput#key} value. At least
     * one variable is mandatory, a command without any needs a
     * {@link StaticAction}.
     */
    @NonNull
    private String template;

    public RunCommandAction(@NonNull String template)
    {
        template( template );
    }

    public RunCommandAction template(@NonNull String template)
    {
        Preconditions.checkArgument( hasValidVariables( template ), "template must contain at least one $(variable) of letters, digits and underscores" );
        this.template = template;
        return this;
    }

    private static boolean hasValidVariables(String template)
    {
        boolean found = false;
        int start = template.indexOf( "$(" );
        while ( start != -1 )
        {
            int end = template.indexOf( ')', start );
            // Only ASCII is checked, which other characters are letters differs with the Java version of the client
            if ( end == -1 || !template.substring( start + 2, end ).chars().allMatch( c -> c > 127 || Character.isLetterOrDigit( c ) || c == '_' ) )
            {
                return false;
            }

            found = true;
            start = template.indexOf( "$(", end );
        }

        return found;
    }
}
