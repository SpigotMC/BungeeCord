package net.md_5.bungee.log;

import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.config.plugins.Plugin;
import org.apache.logging.log4j.core.lookup.StrLookup;
import org.apache.logging.log4j.jul.LevelTranslator;

/**
 * Makes the log level properties usable in log4j2.xml. They take
 * the level names of java.util.logging, which Log4j does not know.
 */
@Plugin(name = "bungee", category = StrLookup.CATEGORY)
public final class LogLevelLookup implements StrLookup
{

    @Override
    public String lookup(String key)
    {
        Level console = level( "net.md_5.bungee.console-log-level" );
        Level file = level( "net.md_5.bungee.file-log-level" );

        switch ( key )
        {
            case "console-level":
                return console.name();
            case "file-level":
                return file.name();
            case "root-level":
                // Skip messages early which neither of them prints
                return ( console.isLessSpecificThan( file ) ? console : file ).name();
            default:
                return null;
        }
    }

    @Override
    public String lookup(LogEvent event, String key)
    {
        return lookup( key );
    }

    private static Level level(String property)
    {
        String name = System.getProperty( property, "INFO" );
        try
        {
            return LevelTranslator.toLevel( java.util.logging.Level.parse( name ) );
        } catch ( IllegalArgumentException ex )
        {
            return Level.toLevel( name, Level.INFO ); // also allow the names of Log4j
        }
    }
}
