package net.md_5.bungee.protocol.util;

import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.chat.VersionedComponentSerializer;
import net.md_5.bungee.nbt.TypedTag;

public interface ChatHolderNew extends Deserializable<TypedTag, BaseComponent>
{
    static ChatHolderNew from(BaseComponent component)
    {
        return new ChatHolderNewComponent( component );
    }

    static ChatHolderNew from(TypedTag nbt, int protocolVersion)
    {
        return new ChatHolderNewTag( nbt, protocolVersion );
    }

    static ChatHolderNew from(TypedTag nbt, VersionedComponentSerializer serializer)
    {
        return new ChatHolderNewTag( nbt, serializer );
    }
}
