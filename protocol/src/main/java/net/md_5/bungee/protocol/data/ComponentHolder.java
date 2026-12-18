package net.md_5.bungee.protocol.data;

import com.google.common.base.Preconditions;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufInputStream;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import java.io.IOException;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.nbt.Tag;
import net.md_5.bungee.nbt.limit.NBTLimiter;
import net.md_5.bungee.protocol.DefinedPacket;
import net.md_5.bungee.protocol.OverflowPacketException;
import net.md_5.bungee.protocol.ProtocolConstants;

/**
 * Holds a component and the bytes it was read from, so it is only
 * (de)serialized when accessed or written for another protocol version.
 */
public final class ComponentHolder
{

    // volatile for the lock-free read in deserialize(), as one packet may be written by several event loops at once
    private volatile BaseComponent component;
    private byte[] serialized;
    private int protocolVersion;

    /**
     * Creates a holder for a component that was not read from the network.
     *
     * @param component the component, not null
     */
    public ComponentHolder(BaseComponent component)
    {
        this.component = Preconditions.checkNotNull( component, "component" );
    }

    private ComponentHolder(byte[] serialized, int protocolVersion)
    {
        this.serialized = serialized;
        this.protocolVersion = protocolVersion;
    }

    /**
     * Reads a component by copying its bytes, without deserializing it.
     *
     * @param buf the buffer to read from
     * @param protocolVersion the protocol version of the buffer
     * @return the holder of the read component
     */
    public static ComponentHolder read(ByteBuf buf, int protocolVersion)
    {
        int start = buf.readerIndex();
        skip( buf, protocolVersion );
        return new ComponentHolder( ByteBufUtil.getBytes( buf, start, buf.readerIndex() - start ), protocolVersion );
    }

    private static void skip(ByteBuf buf, int protocolVersion)
    {
        if ( protocolVersion >= ProtocolConstants.MINECRAFT_1_20_3 )
        {
            ByteBufInputStream in = new ByteBufInputStream( buf );
            try
            {
                Tag.skipById( in.readByte(), in, NBTLimiter.unlimitedSize() );
            } catch ( IOException ex )
            {
                throw new RuntimeException( "Exception skipping tag", ex );
            }
        } else
        {
            int length = DefinedPacket.readVarInt( buf );
            // only the byte limit, the character limit needs decoding and is checked when deserializing
            if ( length > Short.MAX_VALUE * 3 )
            {
                throw new OverflowPacketException( "Cannot receive string longer than " + Short.MAX_VALUE * 3 + " (got " + length + " bytes)" );
            }
            buf.skipBytes( length );
        }
    }

    /**
     * Gets the component, deserializing it on first access. As the component is
     * mutable, the read bytes are discarded, and it is serialized again on write.
     *
     * @return the component, null if the bytes encode null; not to be changed while another thread writes this holder
     */
    public BaseComponent get()
    {
        BaseComponent result = deserialize();
        // a null component leaves nothing to serialize from, so its bytes must stay
        if ( result != null )
        {
            serialized = null;
        }
        return result;
    }

    /**
     * Writes the component, reusing the read bytes if the protocol version is
     * the same and get() has not handed out the component.
     *
     * @param buf the buffer to write to
     * @param protocolVersion the protocol version to write for
     */
    public void write(ByteBuf buf, int protocolVersion)
    {
        // read once, as get() may clear it on another thread in between
        byte[] bytes = serialized;
        if ( bytes != null && this.protocolVersion == protocolVersion )
        {
            buf.writeBytes( bytes );
        } else
        {
            // only via plugins: built from a component, accessed through get(), or written for another protocol version than read
            DefinedPacket.writeBaseComponent( deserialize(), buf, protocolVersion );
        }
    }

    // unlike get() this keeps the read bytes, as the component is not handed out
    private BaseComponent deserialize()
    {
        BaseComponent result = component;
        if ( result == null )
        {
            // locked so every caller gets the same instance, else changes made through get() could be lost
            synchronized ( this )
            {
                result = component;
                if ( result == null )
                {
                    result = DefinedPacket.readBaseComponent( Unpooled.wrappedBuffer( serialized ), protocolVersion );
                    component = result;
                }
            }
        }
        return result;
    }
}
