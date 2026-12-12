package net.md_5.bungee.protocol.packet;

import io.netty.buffer.ByteBuf;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.protocol.AbstractPacketHandler;
import net.md_5.bungee.protocol.DefinedPacket;
import net.md_5.bungee.protocol.ProtocolConstants;

@Data
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = false)
public class BossBar extends DefinedPacket
{

    private UUID uuid;
    private Action action;
    private BaseComponent title;
    private float health;
    private int color;
    private int division;
    private byte flags;

    public BossBar(UUID uuid, Action action)
    {
        this.uuid = uuid;
        this.action = action;
    }

    @Override
    public void read(ByteBuf buf, ProtocolConstants.Direction direction, int protocolVersion)
    {
        uuid = readUUID( buf );
        action = Action.values()[ readVarInt( buf ) ];

        switch ( action )
        {
            // Add
            case ADD:
                title = readBaseComponent( buf, protocolVersion );
                health = buf.readFloat();
                color = readVarInt( buf );
                division = readVarInt( buf );
                flags = buf.readByte();
                break;
            // Health
            case UPDATE_HEALTH:
                health = buf.readFloat();
                break;
            // Title
            case UPDATE_TITLE:
                title = readBaseComponent( buf, protocolVersion );
                break;
            // Style
            case UPDATE_STYLE:
                color = readVarInt( buf );
                division = readVarInt( buf );
                break;
            // Flags
            case UPDATE_FLAGS:
                flags = buf.readByte();
                break;
        }
    }

    @Override
    public void write(ByteBuf buf, ProtocolConstants.Direction direction, int protocolVersion)
    {
        writeUUID( uuid, buf );
        writeVarInt( action.ordinal(), buf );

        switch ( action )
        {
            // Add
            case ADD:
                writeBaseComponent( title, buf, protocolVersion );
                buf.writeFloat( health );
                writeVarInt( color, buf );
                writeVarInt( division, buf );
                buf.writeByte( flags );
                break;
            // Health
            case UPDATE_HEALTH:
                buf.writeFloat( health );
                break;
            // Title
            case UPDATE_TITLE:
                writeBaseComponent( title, buf, protocolVersion );
                break;
            // Style
            case UPDATE_STYLE:
                writeVarInt( color, buf );
                writeVarInt( division, buf );
                break;
            // Flags
            case UPDATE_FLAGS:
                buf.writeByte( flags );
                break;
        }
    }

    @Override
    public void handle(AbstractPacketHandler handler) throws Exception
    {
        handler.handle( this );
    }

    public enum Action
    {
        ADD,
        REMOVE,
        UPDATE_HEALTH,
        UPDATE_TITLE,
        UPDATE_STYLE,
        UPDATE_FLAGS
    }
}
