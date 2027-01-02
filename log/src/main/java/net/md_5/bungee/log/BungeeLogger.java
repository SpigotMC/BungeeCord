package net.md_5.bungee.log;

import java.io.PrintStream;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.jul.Log4jBridgeHandler;
import org.jline.reader.LineReader;

/**
 * Passes everything on to Log4j, which is configured in log4j2.xml.
 */
public class BungeeLogger extends Logger
{

    // Kept, because they are redirected to the logger later
    private static final PrintStream STDOUT = System.out;
    private static final PrintStream STDERR = System.err;

    public BungeeLogger(String loggerName, LineReader reader)
    {
        super( loggerName, null );
        setLevel( Level.ALL );
        setUseParentHandlers( false );

        ColouredWriter.setConsole( reader );
        addHandler( new Log4jBridgeHandler( false, null, false ) );
    }

    /**
     * Writes all queued messages, stops Log4j and restores System.out and
     * System.err, so that later output is not lost. Gives up after a while, as a
     * frozen console would otherwise keep the proxy from stopping.
     */
    public static void shutdown()
    {
        Thread thread = new Thread( LogManager::shutdown, "Log4j Shutdown" );
        thread.setDaemon( true );
        thread.start();
        try
        {
            thread.join( TimeUnit.SECONDS.toMillis( 10 ) );
        } catch ( InterruptedException ex )
        {
            Thread.currentThread().interrupt();
        }

        System.setOut( STDOUT );
        System.setErr( STDERR );
    }
}
