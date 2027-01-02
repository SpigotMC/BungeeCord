package net.md_5.bungee.nbt;

import static org.junit.jupiter.api.Assertions.*;
import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import net.md_5.bungee.nbt.exception.NBTFormatException;
import net.md_5.bungee.nbt.exception.NBTLimitException;
import net.md_5.bungee.nbt.limit.NBTLimiter;
import net.md_5.bungee.nbt.type.ByteArrayTag;
import net.md_5.bungee.nbt.type.ByteTag;
import net.md_5.bungee.nbt.type.CompoundTag;
import net.md_5.bungee.nbt.type.DoubleTag;
import net.md_5.bungee.nbt.type.EndTag;
import net.md_5.bungee.nbt.type.FloatTag;
import net.md_5.bungee.nbt.type.IntArrayTag;
import net.md_5.bungee.nbt.type.IntTag;
import net.md_5.bungee.nbt.type.ListTag;
import net.md_5.bungee.nbt.type.LongArrayTag;
import net.md_5.bungee.nbt.type.LongTag;
import net.md_5.bungee.nbt.type.ShortTag;
import net.md_5.bungee.nbt.type.StringTag;
import org.junit.jupiter.api.Test;

public class NBTSkipTest
{

    private static void skip(byte[] data, NBTLimiter limiter) throws IOException
    {
        DataInputStream in = new DataInputStream( new ByteArrayInputStream( data ) );
        Tag.skipById( in.readByte(), in, limiter );
    }

    private static void assertSkipsWholeTag(TypedTag tag) throws IOException
    {
        byte[] data = Tag.toByteArray( tag );
        // one trailing byte which the skip must not consume
        DataInputStream in = new DataInputStream( new ByteArrayInputStream( Arrays.copyOf( data, data.length + 1 ) ) );
        Tag.skipById( in.readByte(), in, NBTLimiter.unlimitedSize() );
        assertEquals( 1, in.available() );
    }

    private static CompoundTag allTypes()
    {
        Map<String, TypedTag> map = new LinkedHashMap<>();
        map.put( "byte", new ByteTag( (byte) 1 ) );
        map.put( "short", new ShortTag( (short) 2 ) );
        map.put( "int", new IntTag( 3 ) );
        map.put( "long", new LongTag( 4 ) );
        map.put( "float", new FloatTag( 5 ) );
        map.put( "double", new DoubleTag( 6 ) );
        map.put( "byteArray", new ByteArrayTag( new byte[ 7 ] ) );
        map.put( "string", new StringTag( "äöü" ) );
        map.put( "intList", new ListTag( Arrays.asList( new IntTag( 8 ), new IntTag( 9 ) ), Tag.INT ) );
        map.put( "emptyList", new ListTag( Collections.emptyList(), Tag.END ) );
        map.put( "intArray", new IntArrayTag( new int[ 10 ] ) );
        map.put( "longArray", new LongArrayTag( new long[ 11 ] ) );
        map.put( "compound", new CompoundTag( new LinkedHashMap<>( map ) ) );
        map.put( "compoundList", new ListTag( Collections.singletonList( new CompoundTag( new LinkedHashMap<>( map ) ) ), Tag.COMPOUND ) );
        return new CompoundTag( map );
    }

    @Test
    public void testSkipAllTypes() throws IOException
    {
        CompoundTag root = allTypes();
        for ( TypedTag tag : root.getValue().values() )
        {
            assertSkipsWholeTag( tag );
        }
        assertSkipsWholeTag( root );
        assertSkipsWholeTag( EndTag.INSTANCE );
    }

    @Test
    public void testSkipPlayerData() throws IOException
    {
        try ( DataInputStream in = new DataInputStream( PlayerDataTest.class.getResourceAsStream( "/playerdata.nbt" ) ) )
        {
            assertSkipsWholeTag( Tag.readNamedTag( in, NBTLimiter.unlimitedSize() ).getTag() );
        }
    }

    @Test
    public void testSkipTruncated() throws IOException
    {
        byte[] compound = Tag.toByteArray( allTypes() );
        byte[] byteArray = Tag.toByteArray( new ByteArrayTag( new byte[ 10 ] ) );

        assertThrows( EOFException.class, () -> skip( Arrays.copyOf( compound, compound.length - 1 ), NBTLimiter.unlimitedSize() ) );
        assertThrows( EOFException.class, () -> skip( Arrays.copyOf( byteArray, byteArray.length - 1 ), NBTLimiter.unlimitedSize() ) );
    }

    @Test
    public void testSkipDepth() throws IOException
    {
        ListTag root = new ListTag( new ArrayList<>(), Tag.LIST );
        root.getValue().add( new ListTag( new ArrayList<>(), Tag.LIST ) );
        byte[] data = Tag.toByteArray( root );

        assertThrows( NBTLimitException.class, () -> skip( data, new NBTLimiter( 100, 1 ) ) );
        assertDoesNotThrow( () -> skip( data, new NBTLimiter( 100, 2 ) ) );
    }

    @Test
    public void testSkipInvalid()
    {
        byte[] nonEmptyEndList = new byte[]
        {
            Tag.LIST, Tag.END, 0, 0, 0, 1
        };
        byte[] negativeLengthArray = new byte[]
        {
            Tag.INT_ARRAY, -1, -1, -1, -1
        };
        byte[] invalidId = new byte[]
        {
            Tag.LONG_ARRAY + 1
        };

        assertThrows( NBTFormatException.class, () -> skip( nonEmptyEndList, NBTLimiter.unlimitedSize() ) );
        assertThrows( NBTFormatException.class, () -> skip( negativeLengthArray, NBTLimiter.unlimitedSize() ) );
        assertThrows( NBTFormatException.class, () -> skip( invalidId, NBTLimiter.unlimitedSize() ) );
    }
}
