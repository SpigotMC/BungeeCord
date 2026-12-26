package net.md_5.bungee.protocol.packet;

import io.netty.buffer.ByteBuf;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import net.md_5.bungee.protocol.AbstractPacketHandler;
import net.md_5.bungee.protocol.DefinedPacket;
import net.md_5.bungee.protocol.ProtocolConstants;

@Data
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class ResourcePackResponse extends DefinedPacket
{

    private UUID id;
    private String hash;
    private Result result;

    @Override
    public void read(ByteBuf buf, ProtocolConstants.Direction direction, int protocolVersion)
    {
        if ( protocolVersion >= ProtocolConstants.MINECRAFT_1_20_3 )
        {
            id = readUUID( buf );
        }
        if ( protocolVersion < ProtocolConstants.MINECRAFT_1_10 )
        {
            hash = readString( buf );
        }
        result = Result.values()[readVarInt( buf )];
    }

    @Override
    public void write(ByteBuf buf, ProtocolConstants.Direction direction, int protocolVersion)
    {
        if ( protocolVersion >= ProtocolConstants.MINECRAFT_1_20_3 )
        {
            writeUUID( id, buf );
        }
        if ( protocolVersion < ProtocolConstants.MINECRAFT_1_10 )
        {
            writeString( hash, buf );
        }
        writeVarInt( result.ordinal(), buf );
    }

    @Override
    public void handle(AbstractPacketHandler handler) throws Exception
    {
        handler.handle( this );
    }

    public enum Result
    {
        SUCCESSFUL,
        DECLINED,
        FAILED_DOWNLOAD,
        ACCEPTED,
        DOWNLOADED,
        INVALID_URL,
        FAILED_RELOAD,
        DISCARDED;

        public boolean isIntermediate()
        {
            return this == ACCEPTED || this == DOWNLOADED;
        }
    }
}
