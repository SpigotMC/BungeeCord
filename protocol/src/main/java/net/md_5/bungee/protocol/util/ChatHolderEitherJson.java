package net.md_5.bungee.protocol.util;

import lombok.NonNull;
import lombok.ToString;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.chat.VersionedComponentSerializer;
import net.md_5.bungee.protocol.ChatSerializer;

@ToString
class ChatHolderEitherJson extends ChatHolderEitherCapturing
{

    private final @NonNull VersionedComponentSerializer serializer;

    ChatHolderEitherJson(@NonNull String chatJson, int protocolVersion)
    {
        this( chatJson, ChatSerializer.forVersion( protocolVersion ) );
    }

    ChatHolderEitherJson(@NonNull String chatJson, @NonNull VersionedComponentSerializer serializer)
    {
        super( Either.left( chatJson ) );
        this.serializer = serializer;
    }

    @NonNull
    @Override
    public BaseComponent deserialize()
    {
        return serializer.deserialize( original().getLeft() );
    }
}
