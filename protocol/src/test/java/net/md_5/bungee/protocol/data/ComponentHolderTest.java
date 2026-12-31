package net.md_5.bungee.protocol.data;

import static org.junit.jupiter.api.Assertions.*;
import com.google.common.collect.Iterables;
import com.google.gson.JsonParser;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import java.util.Arrays;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import net.md_5.bungee.api.ChatColor;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.HoverEvent;
import net.md_5.bungee.api.chat.TextComponent;
import net.md_5.bungee.api.chat.hover.content.Text;
import net.md_5.bungee.protocol.DefinedPacket;
import net.md_5.bungee.protocol.ProtocolConstants;
import net.md_5.bungee.protocol.packet.TabCompleteResponse;
import net.md_5.bungee.protocol.util.TagUtil;
import org.junit.jupiter.api.Test;

public class ComponentHolderTest
{

    private static final int[] VERSIONS = new int[]
    {
        ProtocolConstants.MINECRAFT_1_8, ProtocolConstants.MINECRAFT_1_20_2, ProtocolConstants.MINECRAFT_1_20_3, ProtocolConstants.MINECRAFT_1_21_5,
        Iterables.getLast( ProtocolConstants.SUPPORTED_VERSION_IDS )
    };

    private static byte[] serialize(BaseComponent component, int version)
    {
        ByteBuf buf = Unpooled.buffer();
        DefinedPacket.writeBaseComponent( component, buf, version );
        return ByteBufUtil.getBytes( buf );
    }

    private static BaseComponent deserialize(byte[] serialized, int version)
    {
        return DefinedPacket.readBaseComponent( Unpooled.wrappedBuffer( serialized ), version );
    }

    private static byte[] serialized(int version)
    {
        TextComponent component = new TextComponent( "Hello " );
        component.setColor( ChatColor.GOLD );
        component.setBold( true );

        TextComponent extra = new TextComponent( "World" );
        extra.setHoverEvent( new HoverEvent( HoverEvent.Action.SHOW_TEXT, new Text( new TextComponent( "hover" ) ) ) );
        extra.setClickEvent( new ClickEvent( ClickEvent.Action.RUN_COMMAND, "/help" ) );
        component.addExtra( extra );

        return serialize( component, version );
    }

    private static ComponentHolder read(byte[] serialized, int version)
    {
        // one trailing byte which the read must not consume
        ByteBuf buf = Unpooled.wrappedBuffer( serialized, new byte[ 1 ] );
        ComponentHolder holder = DefinedPacket.readComponentHolder( buf, version );
        assertEquals( 1, buf.readableBytes() );
        return holder;
    }

    private static byte[] write(ComponentHolder holder, int version)
    {
        ByteBuf buf = Unpooled.buffer();
        DefinedPacket.writeComponentHolder( holder, buf, version );
        return ByteBufUtil.getBytes( buf );
    }

    @Test
    public void testUntouched()
    {
        for ( int version : VERSIONS )
        {
            byte[] serialized = serialized( version );
            ComponentHolder holder = read( serialized, version );

            assertArrayEquals( serialized, write( holder, version ) );
            assertEquals( deserialize( serialized, version ), holder.get() );
        }
    }

    @Test
    public void testChanged()
    {
        for ( int version : VERSIONS )
        {
            byte[] serialized = serialized( version );
            ComponentHolder holder = read( serialized, version );
            holder.get().setColor( ChatColor.RED );

            BaseComponent expected = deserialize( serialized, version );
            expected.setColor( ChatColor.RED );
            assertArrayEquals( serialize( expected, version ), write( holder, version ) );
        }
    }

    @Test
    public void testOtherVersion()
    {
        byte[] serialized = serialized( ProtocolConstants.MINECRAFT_1_21_4 );
        ComponentHolder holder = read( serialized, ProtocolConstants.MINECRAFT_1_21_4 );

        byte[] expected = serialize( deserialize( serialized, ProtocolConstants.MINECRAFT_1_21_4 ), ProtocolConstants.MINECRAFT_1_21_5 );
        assertArrayEquals( expected, write( holder, ProtocolConstants.MINECRAFT_1_21_5 ) );
    }

    @Test
    public void testReadBytesReused()
    {
        // the serializer would not write this whitespace, so getting it back proves the read bytes were reused
        ByteBuf buf = Unpooled.buffer();
        DefinedPacket.writeString( "{\"text\": \"hi\"}", buf );
        byte[] serialized = ByteBufUtil.getBytes( buf );
        ComponentHolder holder = read( serialized, ProtocolConstants.MINECRAFT_1_20_2 );

        write( holder, ProtocolConstants.MINECRAFT_1_20_3 );
        assertArrayEquals( serialized, write( holder, ProtocolConstants.MINECRAFT_1_20_2 ) );

        holder.get();
        assertFalse( Arrays.equals( serialized, write( holder, ProtocolConstants.MINECRAFT_1_20_2 ) ) );
    }

    @Test
    public void testConcurrentGet() throws Exception
    {
        byte[] serialized = serialized( ProtocolConstants.MINECRAFT_1_21_5 );
        ExecutorService executor = Executors.newFixedThreadPool( 2 );
        try
        {
            for ( int i = 0; i < 100; i++ )
            {
                ComponentHolder holder = read( serialized, ProtocolConstants.MINECRAFT_1_21_5 );
                CyclicBarrier barrier = new CyclicBarrier( 2 );
                Callable<BaseComponent> get = () ->
                {
                    barrier.await( 5, TimeUnit.SECONDS );
                    return holder.get();
                };
                Future<BaseComponent> first = executor.submit( get );
                Future<BaseComponent> second = executor.submit( get );
                // a second instance would silently drop the changes made to the first one
                assertSame( first.get( 5, TimeUnit.SECONDS ), second.get( 5, TimeUnit.SECONDS ) );
            }
        } finally
        {
            executor.shutdownNow();
        }
    }

    @Test
    public void testNullComponent()
    {
        // an NBT end tag, which deserializes to null
        byte[] serialized = new byte[ 1 ];
        ComponentHolder holder = read( serialized, ProtocolConstants.MINECRAFT_1_21_5 );

        assertNull( holder.get() );
        assertNull( holder.get() );
        assertArrayEquals( serialized, write( holder, ProtocolConstants.MINECRAFT_1_21_5 ) );
        assertArrayEquals( serialize( null, ProtocolConstants.MINECRAFT_1_20_2 ), write( holder, ProtocolConstants.MINECRAFT_1_20_2 ) );
    }

    private static void writeUnknownKeyComponent(ByteBuf buf, int version)
    {
        // the serializer would drop the unknown key, so getting it back proves the read bytes were reused
        DefinedPacket.writeTag( TagUtil.fromJson( JsonParser.parseString( "{\"text\":\"hi\",\"unknown\":\"key\"}" ) ), buf, version );
    }

    @Test
    public void testTabCompleteTooltip()
    {
        int version = ProtocolConstants.MINECRAFT_1_21_5;
        ByteBuf buf = Unpooled.buffer();
        DefinedPacket.writeVarInt( 1, buf ); // transaction id
        DefinedPacket.writeVarInt( 0, buf ); // start
        DefinedPacket.writeVarInt( 4, buf ); // length
        DefinedPacket.writeVarInt( 2, buf ); // count
        DefinedPacket.writeString( "with", buf );
        buf.writeBoolean( true );
        writeUnknownKeyComponent( buf, version );
        DefinedPacket.writeString( "without", buf );
        buf.writeBoolean( false );
        byte[] serialized = ByteBufUtil.getBytes( buf );

        TabCompleteResponse packet = new TabCompleteResponse();
        packet.read( buf, ProtocolConstants.Direction.TO_CLIENT, version );
        assertFalse( buf.isReadable() );

        ByteBuf out = Unpooled.buffer();
        packet.write( out, ProtocolConstants.Direction.TO_CLIENT, version );
        assertArrayEquals( serialized, ByteBufUtil.getBytes( out ) );
        assertEquals( "hi", packet.getSuggestions().getList().get( 0 ).getTooltip().getString() );
        assertNull( packet.getSuggestions().getList().get( 1 ).getTooltip() );
    }

    @Test
    public void testFixedNumberFormat()
    {
        int version = ProtocolConstants.MINECRAFT_1_21_5;
        ByteBuf buf = Unpooled.buffer();
        DefinedPacket.writeVarInt( NumberFormat.Type.FIXED.ordinal(), buf );
        writeUnknownKeyComponent( buf, version );
        byte[] serialized = ByteBufUtil.getBytes( buf );

        NumberFormat format = DefinedPacket.readNumberFormat( buf, version );
        assertFalse( buf.isReadable() );

        ByteBuf out = Unpooled.buffer();
        DefinedPacket.writeNumberFormat( format, out, version );
        assertArrayEquals( serialized, ByteBufUtil.getBytes( out ) );
        assertEquals( new TextComponent( "hi" ), ( (ComponentHolder) format.getValue() ).get() );
    }
}
