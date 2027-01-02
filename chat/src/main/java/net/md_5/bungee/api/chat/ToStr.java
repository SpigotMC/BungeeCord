package net.md_5.bungee.api.chat;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.Comparator;

/**
 * Reflection-based formatter for objects, optionally configured with {@link ToStrOptions}.
 */
final class ToStr
{
    private ToStr()
    {
        throw new UnsupportedOperationException( "This class cannot be instantiated" );
    }

    /**
     * Creates a string representation using the class name and configured
     * fields of the supplied object.
     *
     * @param object the object to format
     * @return the formatted representation
     */
    static String toString(Object object)
    {
        ToStrOptions toStrOptions = object.getClass().getDeclaredAnnotation( ToStrOptions.class );
        String name = ( toStrOptions == null || toStrOptions.name().isEmpty() ) ? object.getClass().getSimpleName() : toStrOptions.name();
        StringBuilder builder = new StringBuilder( name ).append( "{" );
        appendFields( object, builder, false );
        return builder.append( "}" ).toString();
    }

    /**
     * Appends the configured fields of an object to the builder.
     *
     * @param object the object whose fields are appended
     * @param builder the destination builder
     * @param comma whether a separator is needed before the next field
     * @return whether a field has been appended
     */
    private static boolean appendFields(Object object, StringBuilder builder, boolean comma)
    {
        Class<?> type = object.getClass();
        while ( type != null && type != Object.class )
        {
            Field[] fields = type.getDeclaredFields();
            Arrays.sort( fields, Comparator.comparingInt( (Field field) ->
            {
                ToStrOptions toStrOptions = field.getAnnotation( ToStrOptions.class );
                return ( toStrOptions == null ) ? ToStrOptions.Order.DEFINITION_ORDER : toStrOptions.order();
            } ) );

            for ( Field field : fields )
            {
                ToStrOptions toStrOptions = field.getAnnotation( ToStrOptions.class );
                if ( Modifier.isStatic( field.getModifiers() ) || ( toStrOptions != null && toStrOptions.omit() ) )
                {
                    continue;
                }

                Object value;
                try
                {
                    field.setAccessible( true );
                    value = field.get( object );
                } catch ( IllegalAccessException ex )
                {
                    throw new IllegalStateException( "Unable to access field " + field, ex );
                }

                if ( toStrOptions != null && toStrOptions.flatten() )
                {
                    if ( value != null )
                    {
                        comma = appendFields( value, builder, comma );
                    }
                    continue;
                }

                if ( value == null && ( toStrOptions == null || !toStrOptions.showIfNull() ) )
                {
                    continue;
                }
                //noinspection DataFlowIssue
                if ( field.getType() == boolean.class && !( (Boolean) value ) )
                {
                    continue;
                }

                if ( comma )
                {
                    builder.append( ", " );
                }
                comma = true;
                String name = ( toStrOptions == null || toStrOptions.name().isEmpty() ) ? field.getName() : toStrOptions.name();
                builder.append( name );
                if ( field.getType() != boolean.class )
                {
                    String valueString = String.valueOf( value );
                    if ( value != null )
                    {
                        String className = value.getClass().getSimpleName();
                        if ( name.equalsIgnoreCase( className )
                                && valueString.startsWith( className )
                                && valueString.length() > className.length()
                                && ( valueString.charAt( className.length() ) == '(' || valueString.charAt( className.length() ) == '{' ) )
                        {
                            valueString = valueString.substring( className.length() );
                        }
                    }
                    builder.append( "=" ).append( valueString );
                }
            }
            type = type.getSuperclass();
        }
        return comma;
    }
}
