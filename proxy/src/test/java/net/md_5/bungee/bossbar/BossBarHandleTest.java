package net.md_5.bungee.bossbar;

import static org.junit.jupiter.api.Assertions.*;
import io.netty.channel.ChannelHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelOutboundHandlerAdapter;
import io.netty.channel.ChannelPromise;
import io.netty.channel.embedded.EmbeddedChannel;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import net.md_5.bungee.BungeeCord;
import net.md_5.bungee.UserConnection;
import net.md_5.bungee.api.boss.BarColor;
import net.md_5.bungee.api.boss.BarFlag;
import net.md_5.bungee.api.boss.BarStyle;
import net.md_5.bungee.api.chat.TextComponent;
import net.md_5.bungee.connection.InitialHandler;
import net.md_5.bungee.netty.ChannelWrapper;
import net.md_5.bungee.protocol.MinecraftEncoder;
import net.md_5.bungee.protocol.Protocol;
import net.md_5.bungee.protocol.ProtocolConstants;
import net.md_5.bungee.protocol.packet.BossBar;
import net.md_5.bungee.protocol.packet.Handshake;
import org.junit.jupiter.api.Test;

public class BossBarHandleTest
{

    private static final int ADD = 0;
    private static final int REMOVE = 1;
    private static final int PROGRESS = 2;
    private static final int TITLE = 3;
    private static final int STYLE = 4;
    private static final int FLAGS = 5;

    /**
     * Captures all boss bar packets written to the channel.
     */
    @ChannelHandler.Sharable
    private static final class PacketCapture extends ChannelOutboundHandlerAdapter
    {

        private final List<BossBar> packets = new ArrayList<>();

        @Override
        public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise)
        {
            if ( msg instanceof BossBar packet )
            {
                packets.add( packet );
            }
        }

        private List<Integer> pollActions()
        {
            List<Integer> actions = new ArrayList<>();
            for ( BossBar packet : packets )
            {
                actions.add( packet.getAction() );
            }
            packets.clear();
            return actions;
        }
    }

    private final PacketCapture capture = new PacketCapture();
    private EmbeddedChannel channel;
    private ChannelWrapper wrapper;

    private UserConnection createPlayer(int version) throws ReflectiveOperationException
    {
        channel = new EmbeddedChannel();
        channel.pipeline().addLast( new MinecraftEncoder( Protocol.GAME, false, version ) );
        channel.pipeline().addLast( capture );
        wrapper = new ChannelWrapper( channel.pipeline().context( capture ) );

        // getVersion() only needs the handshake
        InitialHandler initialHandler = allocate( InitialHandler.class );
        Field handshake = InitialHandler.class.getDeclaredField( "handshake" );
        handshake.setAccessible( true );
        handshake.set( initialHandler, new Handshake( version, "localhost", 25565, 2 ) );

        return new UserConnection( allocate( BungeeCord.class ), wrapper, "Test", initialHandler );
    }

    /**
     * Creates an instance without calling its constructor, as the constructors
     * of some classes require a running proxy.
     *
     * @param clazz the class to create an instance of
     * @param <T> the type of the class
     * @return the new instance
     */
    private static <T> T allocate(Class<T> clazz) throws ReflectiveOperationException
    {
        Field unsafeField = Class.forName( "sun.misc.Unsafe" ).getDeclaredField( "theUnsafe" );
        unsafeField.setAccessible( true );
        Object unsafe = unsafeField.get( null );
        return clazz.cast( unsafe.getClass().getMethod( "allocateInstance", Class.class ).invoke( unsafe, clazz ) );
    }

    private static BungeeBossBar createBar()
    {
        return new BungeeBossBar( new TextComponent( "title" ), BarColor.PINK, BarStyle.SOLID, 1 );
    }

    private static List<Integer> actions(Integer... actions)
    {
        return List.of( actions );
    }

    /**
     * Simulates the client receiving the login packet of a server.
     *
     * @param player the player that received the login packet
     */
    private static void serverConnected(UserConnection player)
    {
        player.setDimension( 0 );
        player.getBossBarHandles().forEach( BossBarHandle::onServerConnected );
    }

    @Test
    public void testNothingSentBeforeLogin() throws ReflectiveOperationException
    {
        UserConnection player = createPlayer( ProtocolConstants.MINECRAFT_1_21 );
        BungeeBossBar bar = createBar();

        assertTrue( bar.addPlayer( player ) );
        assertFalse( bar.addPlayer( player ) );
        assertTrue( bar.hasPlayer( player ) );
        bar.setProgress( 0.5f );
        assertEquals( actions(), capture.pollActions() );

        serverConnected( player );
        List<BossBar> packets = new ArrayList<>( capture.packets );
        assertEquals( actions( ADD ), capture.pollActions() );
        assertEquals( 0.5f, packets.get( 0 ).getHealth() );
    }

    @Test
    public void testOnlyChangesAreSent() throws ReflectiveOperationException
    {
        UserConnection player = createPlayer( ProtocolConstants.MINECRAFT_1_21 );
        serverConnected( player );
        BungeeBossBar bar = createBar();
        bar.addPlayer( player );
        assertEquals( actions( ADD ), capture.pollActions() );

        bar.setTitle( new TextComponent( "other" ) );
        assertEquals( actions( TITLE ), capture.pollActions() );

        // the title must not be sent again
        bar.setProgress( 0.25f );
        assertEquals( actions( PROGRESS ), capture.pollActions() );

        bar.setProgress( 0.25f );
        assertEquals( actions(), capture.pollActions() );

        // changing back to the initial title must be sent
        bar.setTitle( new TextComponent( "title" ) );
        assertEquals( actions( TITLE ), capture.pollActions() );

        bar.setColor( BarColor.RED );
        bar.setStyle( BarStyle.SEGMENTED_10 );
        assertEquals( actions( STYLE, STYLE ), capture.pollActions() );

        bar.addFlags( BarFlag.PLAY_BOSS_MUSIC );
        List<BossBar> packets = new ArrayList<>( capture.packets );
        assertEquals( actions( FLAGS ), capture.pollActions() );
        assertEquals( 0x02, packets.get( 0 ).getFlags() );

        bar.removeFlag( BarFlag.PLAY_BOSS_MUSIC );
        assertEquals( actions( FLAGS ), capture.pollActions() );
    }

    @Test
    public void testVisibility() throws ReflectiveOperationException
    {
        UserConnection player = createPlayer( ProtocolConstants.MINECRAFT_1_21 );
        serverConnected( player );
        BungeeBossBar bar = createBar();
        bar.setVisible( false );

        bar.addPlayer( player );
        assertEquals( actions(), capture.pollActions() );

        bar.setVisible( true );
        assertEquals( actions( ADD ), capture.pollActions() );

        bar.setVisible( false );
        assertEquals( actions( REMOVE ), capture.pollActions() );

        // updates of an invisible boss bar must not show it
        bar.setProgress( 0.1f );
        bar.addFlags( BarFlag.DARKEN_SCREEN );
        assertEquals( actions(), capture.pollActions() );

        bar.setVisible( true );
        List<BossBar> packets = new ArrayList<>( capture.packets );
        assertEquals( actions( ADD ), capture.pollActions() );
        assertEquals( 0.1f, packets.get( 0 ).getHealth() );
        assertEquals( 0x01, packets.get( 0 ).getFlags() );
    }

    @Test
    public void testModernServerSwitch() throws ReflectiveOperationException
    {
        UserConnection player = createPlayer( ProtocolConstants.MINECRAFT_1_21 );
        serverConnected( player );
        BungeeBossBar bar = createBar();
        bar.addPlayer( player );
        assertEquals( actions( ADD ), capture.pollActions() );

        // the client enters the configuration phase and removes all boss bars
        wrapper.setEncodeProtocol( Protocol.CONFIGURATION );
        player.getBossBarHandles().forEach( BossBarHandle::onServerSwitch );
        bar.setProgress( 0.5f );
        assertEquals( actions(), capture.pollActions() );

        wrapper.setEncodeProtocol( Protocol.GAME );
        serverConnected( player );
        // the boss bar has to be created again instead of being updated
        assertEquals( actions( ADD ), capture.pollActions() );
    }

    @Test
    public void testLegacyServerSwitch() throws ReflectiveOperationException
    {
        UserConnection player = createPlayer( ProtocolConstants.MINECRAFT_1_20 );
        serverConnected( player );
        BungeeBossBar bar = createBar();
        bar.addPlayer( player );
        assertEquals( actions( ADD ), capture.pollActions() );

        player.getBossBarHandles().forEach( BossBarHandle::onServerSwitch );
        serverConnected( player );
        assertEquals( actions( REMOVE, ADD ), capture.pollActions() );
    }

    @Test
    public void testRemovePlayer() throws ReflectiveOperationException
    {
        UserConnection player = createPlayer( ProtocolConstants.MINECRAFT_1_21 );
        serverConnected( player );
        BungeeBossBar bar = createBar();
        bar.addPlayer( player );
        capture.pollActions();

        assertTrue( bar.removePlayer( player ) );
        assertFalse( bar.removePlayer( player ) );
        assertEquals( actions( REMOVE ), capture.pollActions() );
        assertTrue( player.getBossBarHandles().isEmpty() );
        assertTrue( bar.getPlayers().isEmpty() );

        bar.setProgress( 0.5f );
        assertEquals( actions(), capture.pollActions() );

        assertTrue( bar.addPlayer( player ) );
        bar.removeAllPlayers();
        assertEquals( actions( ADD, REMOVE ), capture.pollActions() );
        assertFalse( bar.hasPlayer( player ) );
    }

    @Test
    public void testDisconnect() throws ReflectiveOperationException
    {
        for ( int version : new int[]
        {
            ProtocolConstants.MINECRAFT_1_9, ProtocolConstants.MINECRAFT_1_21
        } )
        {
            UserConnection player = createPlayer( version );
            serverConnected( player );
            BungeeBossBar bar = createBar();
            bar.addPlayer( player );

            wrapper.markClosed();
            player.getBossBarHandles().forEach( BossBarHandle::onPlayerDisconnect );
            player.getBossBarHandles().clear();

            assertTrue( bar.getPlayers().isEmpty(), "version " + version );
            assertFalse( bar.addPlayer( player ) );
        }
    }
}
