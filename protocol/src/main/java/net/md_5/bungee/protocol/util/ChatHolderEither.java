package net.md_5.bungee.protocol.util;

import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.chat.VersionedComponentSerializer;
import net.md_5.bungee.nbt.TypedTag;

public interface ChatHolderEither extends Deserializable<Either<String, TypedTag>, BaseComponent>
{

    static ChatHolderEither from(BaseComponent component)
    {
        return new ChatHolderEitherComponent( component );
    }

    static ChatHolderEither from(String chatJson, int protocolVersion)
    {
        return new ChatHolderEitherJson( chatJson, protocolVersion );
    }

    static ChatHolderEither from(String chatJson, VersionedComponentSerializer serializer)
    {
        return new ChatHolderEitherJson( chatJson, serializer );
    }

    static ChatHolderEither from(TypedTag nbt, int protocolVersion)
    {
        return new ChatHolderEitherTag( protocolVersion, nbt );
    }

    static ChatHolderEither from(TypedTag nbt, VersionedComponentSerializer serializer)
    {
        return new ChatHolderEitherTag( serializer, nbt );
    }
}
