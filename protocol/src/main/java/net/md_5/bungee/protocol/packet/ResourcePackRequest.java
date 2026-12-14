package net.md_5.bungee.protocol.packet;

import io.netty.buffer.ByteBuf;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.nbt.Tag;
import net.md_5.bungee.nbt.TypedTag;
import net.md_5.bungee.protocol.AbstractPacketHandler;
import net.md_5.bungee.protocol.ChatSerializer;
import net.md_5.bungee.protocol.DefinedPacket;
import net.md_5.bungee.protocol.ProtocolConstants;
import net.md_5.bungee.protocol.util.TagUtil;

@Data
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class ResourcePackRequest extends DefinedPacket
{

    private UUID id; // 1.20.3+
    private String url;
    private String hash;
    private boolean forced;
    private BaseComponent promptMessage;

    @Override
    public void read(ByteBuf buf, ProtocolConstants.Direction direction, int protocolVersion)
    {
        if ( protocolVersion >= ProtocolConstants.MINECRAFT_1_20_3 )
        {
            id = readUUID( buf );
        }
        url = readString( buf );
        hash = ( protocolVersion >= ProtocolConstants.MINECRAFT_1_11 ) ? readString( buf, 40 ) : readString( buf );

        if ( protocolVersion >= ProtocolConstants.MINECRAFT_1_17 )
        {
            forced = buf.readBoolean();
            if ( buf.readBoolean() )
            {
                if ( protocolVersion >= ProtocolConstants.MINECRAFT_1_20_3 )
                {
                    Tag tag = readTag( buf, protocolVersion );
                    promptMessage = ChatSerializer.forVersion( protocolVersion ).deserialize( TagUtil.toJson( (TypedTag) tag ) );
                } else
                {
                    promptMessage = ChatSerializer.forVersion( protocolVersion ).deserialize( readString( buf ) );
                }
            }
        }
    }

    @Override
    public void write(ByteBuf buf, ProtocolConstants.Direction direction, int protocolVersion)
    {
        if ( protocolVersion >= ProtocolConstants.MINECRAFT_1_20_3 )
        {
            writeUUID( id, buf );
        }
        writeString( url, buf );
        writeString( hash, buf );

        if ( protocolVersion >= ProtocolConstants.MINECRAFT_1_17 )
        {
            buf.writeBoolean( forced );
            buf.writeBoolean( promptMessage != null );
            if ( promptMessage != null )
            {
                if ( protocolVersion >= ProtocolConstants.MINECRAFT_1_20_3 )
                {
                    writeTag( TagUtil.fromJson( ChatSerializer.forVersion( protocolVersion ).toJson( promptMessage ) ), buf, protocolVersion );
                } else
                {
                    writeString( ChatSerializer.forVersion( protocolVersion ).toString( promptMessage ), buf );
                }
            }
        }
    }

    @Override
    public void handle(AbstractPacketHandler handler) throws Exception
    {
        handler.handle( this );
    }
}
