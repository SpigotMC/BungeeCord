package net.md_5.bungee.bossbar;

import static org.junit.jupiter.api.Assertions.*;
import io.netty.channel.ChannelHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelOutboundHandlerAdapter;
import io.netty.channel.ChannelPromise;
import io.netty.channel.embedded.EmbeddedChannel;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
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

public class BungeeBossBarTest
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
            List<Integer> actions = packets.stream().map( BossBar::getAction ).toList();
            packets.clear();
            return actions;
        }
    }

    private final PacketCapture capture = new PacketCapture();
    private ChannelWrapper wrapper;

    private UserConnection createPlayer(int version) throws ReflectiveOperationException
    {
        EmbeddedChannel channel = new EmbeddedChannel();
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

    private static BungeeBossBar createBar()
    {
        return new BungeeBossBar( new TextComponent( "title" ), BarColor.PINK, BarStyle.SOLID );
    }

    @Test
    public void testState()
    {
        BungeeBossBar bar = createBar();
        assertEquals( 1, bar.getProgress() );
        assertTrue( bar.getFlags().isEmpty() );

        bar.setFlags( EnumSet.of( BarFlag.DARKEN_SCREEN, BarFlag.CREATE_WORLD_FOG ) );
        Set<BarFlag> flags = bar.getFlags();
        assertEquals( EnumSet.of( BarFlag.DARKEN_SCREEN, BarFlag.CREATE_WORLD_FOG ), flags );
        assertThrows( UnsupportedOperationException.class, () -> flags.add( BarFlag.PLAY_BOSS_MUSIC ) );

        TextComponent title = new TextComponent( "a" );
        bar.setTitle( title );
        title.setBold( true );
        bar.getTitle().setItalic( true );
        assertEquals( new TextComponent( "a" ), bar.getTitle() );

        assertThrows( IllegalArgumentException.class, () -> bar.setProgress( 1.5f ) );
        assertThrows( IllegalArgumentException.class, () -> bar.setProgress( Float.NaN ) );
        assertThrows( NullPointerException.class, () -> bar.setTitle( null ) );
        assertThrows( NullPointerException.class, () -> bar.setColor( null ) );
        assertThrows( NullPointerException.class, () -> bar.setStyle( null ) );
        assertThrows( NullPointerException.class, () -> bar.setFlags( null ) );
    }

    @Test
    public void testAddPacket() throws ReflectiveOperationException
    {
        UserConnection player = createPlayer( ProtocolConstants.MINECRAFT_1_21 );
        serverConnected( player );
        BungeeBossBar bar = createBar();
        bar.setProgress( 0.5f );
        bar.setColor( BarColor.WHITE );
        bar.setStyle( BarStyle.SEGMENTED_10 );
        bar.setFlags( EnumSet.of( BarFlag.PLAY_BOSS_MUSIC, BarFlag.CREATE_WORLD_FOG ) );

        bar.addPlayer( player );
        BossBar packet = capture.packets.get( 0 );
        assertEquals( List.of( ADD ), capture.pollActions() );
        assertEquals( new TextComponent( "title" ), packet.getTitle() );
        assertEquals( 0.5f, packet.getHealth() );
        assertEquals( 6, packet.getColor() );
        assertEquals( 2, packet.getDivision() );
        assertEquals( 0x06, packet.getFlags() );
    }

    @Test
    public void testUpdates() throws ReflectiveOperationException
    {
        UserConnection player = createPlayer( ProtocolConstants.MINECRAFT_1_21 );
        BungeeBossBar bar = createBar();

        assertTrue( bar.addPlayer( player ) );
        assertFalse( bar.addPlayer( player ) );
        assertTrue( bar.hasPlayer( player ) );
        // nothing is sent before the client received its first login packet
        bar.setProgress( 0.5f );
        assertEquals( List.of(), capture.pollActions() );

        serverConnected( player );
        assertEquals( List.of( ADD ), capture.pollActions() );

        bar.setProgress( 0.25f );
        bar.setTitle( new TextComponent( "other" ) );
        bar.setColor( BarColor.RED );
        bar.setStyle( BarStyle.SEGMENTED_6 );
        bar.setFlags( EnumSet.of( BarFlag.DARKEN_SCREEN ) );
        assertEquals( List.of( PROGRESS, TITLE, STYLE, STYLE, FLAGS ), capture.pollActions() );
    }

    @Test
    public void testModernServerSwitch() throws ReflectiveOperationException
    {
        UserConnection player = createPlayer( ProtocolConstants.MINECRAFT_1_21 );
        serverConnected( player );
        BungeeBossBar bar = createBar();
        bar.addPlayer( player );
        assertEquals( List.of( ADD ), capture.pollActions() );

        // the client enters the configuration phase and removes all boss bars
        wrapper.setEncodeProtocol( Protocol.CONFIGURATION );
        player.getBossBarHandles().forEach( BossBarHandle::onServerSwitch );
        bar.setProgress( 0.5f );
        assertEquals( List.of(), capture.pollActions() );

        // updates for a boss bar the client does not know would disconnect it
        wrapper.setEncodeProtocol( Protocol.GAME );
        bar.setProgress( 0.75f );
        assertEquals( List.of(), capture.pollActions() );

        serverConnected( player );
        assertEquals( List.of( ADD ), capture.pollActions() );
    }

    @Test
    public void testLegacyServerSwitch() throws ReflectiveOperationException
    {
        UserConnection player = createPlayer( ProtocolConstants.MINECRAFT_1_20 );
        serverConnected( player );
        BungeeBossBar bar = createBar();
        bar.addPlayer( player );
        assertEquals( List.of( ADD ), capture.pollActions() );

        player.getBossBarHandles().forEach( BossBarHandle::onServerSwitch );
        serverConnected( player );
        assertEquals( List.of( REMOVE, ADD ), capture.pollActions() );
    }

    @Test
    public void testRemovePlayer() throws ReflectiveOperationException
    {
        UserConnection player = createPlayer( ProtocolConstants.MINECRAFT_1_21 );
        serverConnected( player );
        BungeeBossBar bar = createBar();
        bar.addPlayer( player );

        assertTrue( bar.removePlayer( player ) );
        assertFalse( bar.removePlayer( player ) );
        assertTrue( player.getBossBarHandles().isEmpty() );
        assertTrue( bar.getPlayers().isEmpty() );
        bar.setProgress( 0.5f );

        assertTrue( bar.addPlayer( player ) );
        bar.removeAllPlayers();
        assertFalse( bar.hasPlayer( player ) );
        assertEquals( List.of( ADD, REMOVE, ADD, REMOVE ), capture.pollActions() );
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
