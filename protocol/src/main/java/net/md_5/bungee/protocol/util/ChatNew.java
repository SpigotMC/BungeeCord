package net.md_5.bungee.protocol.util;

import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.chat.VersionedComponentSerializer;
import net.md_5.bungee.nbt.TypedTag;

public interface ChatNew extends Deserializable<TypedTag, BaseComponent>
{
    static ChatNew from(BaseComponent component)
    {
        return new ChatNewComponent( component );
    }

    static ChatNew from(TypedTag nbt, int protocolVersion)
    {
        return new ChatNewTag( nbt, protocolVersion );
    }

    static ChatNew from(TypedTag nbt, VersionedComponentSerializer serializer)
    {
        return new ChatNewTag( nbt, serializer );
    }
}
