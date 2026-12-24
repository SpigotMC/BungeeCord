package net.md_5.bungee.protocol.util;

import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.chat.VersionedComponentSerializer;
import net.md_5.bungee.nbt.TypedTag;

public interface ChatEither extends Deserializable<Either<String, TypedTag>, BaseComponent>
{

    static ChatEither from(BaseComponent component)
    {
        return new ChatEitherComponent( component );
    }

    static ChatEither from(String chatJson, int protocolVersion)
    {
        return new ChatEitherJson( chatJson, protocolVersion );
    }

    static ChatEither from(String chatJson, VersionedComponentSerializer serializer)
    {
        return new ChatEitherJson( chatJson, serializer );
    }

    static ChatEither from(TypedTag nbt, int protocolVersion)
    {
        return new ChatEitherTag( protocolVersion, nbt );
    }

    static ChatEither from(TypedTag nbt, VersionedComponentSerializer serializer)
    {
        return new ChatEitherTag( serializer, nbt );
    }
}
