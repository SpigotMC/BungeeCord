package net.md_5.bungee.protocol.data;

import static org.junit.jupiter.api.Assertions.*;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import java.util.Arrays;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.api.chat.TextComponent;
import net.md_5.bungee.nbt.Tag;
import net.md_5.bungee.nbt.TypedTag;
import net.md_5.bungee.nbt.exception.NBTLimitException;
import net.md_5.bungee.nbt.type.EndTag;
import net.md_5.bungee.nbt.type.StringTag;
import net.md_5.bungee.protocol.DefinedPacket;
import net.md_5.bungee.protocol.OverflowPacketException;
import net.md_5.bungee.protocol.ProtocolConstants;
import org.junit.jupiter.api.Test;

public class ComponentHolderTest
{

    private static final int JSON = ProtocolConstants.MINECRAFT_1_20_2;
    private static final int NBT = ProtocolConstants.MINECRAFT_1_20_3;
    private static final int MAX_BYTES = Short.MAX_VALUE * 3;

    private static byte[] bytes(Consumer<ByteBuf> writer)
    {
        ByteBuf buf = Unpooled.buffer();
        writer.accept( buf );
        return ByteBufUtil.getBytes( buf );
    }

    private static byte[] json(String json)
    {
        return bytes( (buf) -> DefinedPacket.writeString( json, buf, MAX_BYTES + 1 ) );
    }

    private static byte[] nbt(TypedTag tag)
    {
        return bytes( (buf) -> DefinedPacket.writeTag( tag, buf, NBT ) );
    }

    // the serializer writes an object instead of a plain string, so the output shows if the read bytes were reused
    private static byte[] hello(int version)
    {
        return ( version >= NBT ) ? nbt( new StringTag( "Hello" ) ) : json( "\"Hello\"" );
    }

    private static ComponentHolder read(byte[] bytes, int version)
    {
        // surrounded by other bytes which must not end up in the holder
        ByteBuf buf = Unpooled.wrappedBuffer( new byte[ 1 ], bytes, new byte[ 1 ] ).skipBytes( 1 );
        ComponentHolder holder = DefinedPacket.readComponentHolder( buf, version );
        assertEquals( 1, buf.readableBytes() );
        return holder;
    }

    private static void assertWrites(byte[] expected, ComponentHolder holder, int version)
    {
        assertArrayEquals( expected, bytes( (buf) -> DefinedPacket.writeComponentHolder( holder, buf, version ) ) );
    }

    private static void assertWrites(BaseComponent expected, ComponentHolder holder, int version)
    {
        assertWrites( bytes( (buf) -> DefinedPacket.writeBaseComponent( expected, buf, version ) ), holder, version );
    }

    @Test
    public void testRead()
    {
        for ( int version : ProtocolConstants.SUPPORTED_VERSION_IDS )
        {
            ComponentHolder holder = read( hello( version ), version );
            // writing for another version must keep the read bytes
            assertWrites( new TextComponent( "Hello" ), holder, ( version >= NBT ) ? JSON : NBT );
            assertWrites( hello( version ), holder, version );

            assertEquals( new TextComponent( "Hello" ), holder.get() );
            holder.get().setBold( true );
            assertWrites( holder.get(), holder, version );
        }
    }

    @Test
    public void testConcurrent()
    {
        for ( int i = 0; i < 100; i++ )
        {
            ComponentHolder holder = read( hello( NBT ), NBT );
            // a second instance would silently drop the changes made to the first one
            IntStream.range( 0, 16 ).parallel().mapToObj( (n) -> holder.get() ).reduce( (first, second) ->
            {
                assertSame( first, second );
                return first;
            } );
            assertWrites( new TextComponent( "Hello" ), holder, NBT );
        }
    }

    @Test
    public void testComponent()
    {
        ComponentHolder holder = new ComponentHolder( new TextComponent( "Hello" ) );
        assertWrites( new TextComponent( "Hello" ), holder, JSON );
        assertWrites( new TextComponent( "Hello" ), holder, NBT );

        assertThrows( NullPointerException.class, () -> new ComponentHolder( null ) );
        assertThrows( NullPointerException.class, () -> new ComponentHolder( null, NBT ) );
    }

    @Test
    public void testNull()
    {
        for ( ComponentHolder holder : Arrays.asList( read( json( "null" ), JSON ), read( nbt( EndTag.INSTANCE ), NBT ) ) )
        {
            assertNull( holder.get() );
            assertWrites( json( "null" ), holder, JSON );
            assertWrites( nbt( EndTag.INSTANCE ), holder, NBT );
        }
    }

    @Test
    public void testInvalid()
    {
        // the character limit is only checked by get(), so the bytes are still forwarded
        byte[] tooManyChars = json( "a".repeat( MAX_BYTES ) );
        ComponentHolder holder = read( tooManyChars, JSON );
        assertThrows( OverflowPacketException.class, holder::get );
        assertWrites( tooManyChars, holder, JSON );

        byte[] tooDeep = new byte[ 3000 ];
        Arrays.fill( tooDeep, Tag.LIST );
        assertThrows( NBTLimitException.class, () -> read( tooDeep, NBT ) );
        assertThrows( OverflowPacketException.class, () -> read( json( "a".repeat( MAX_BYTES + 1 ) ), JSON ) );
        assertThrows( IllegalArgumentException.class, () -> read( bytes( (buf) -> DefinedPacket.writeVarInt( -1, buf ) ), JSON ) );
        assertThrows( IndexOutOfBoundsException.class, () -> read( Arrays.copyOf( hello( JSON ), 3 ), JSON ) );
        assertThrows( RuntimeException.class, () -> read( Arrays.copyOf( hello( NBT ), 3 ), NBT ) );
    }
}
