package net.md_5.bungee.protocol.util;

import lombok.NonNull;
import lombok.ToString;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.chat.VersionedComponentSerializer;
import net.md_5.bungee.nbt.TypedTag;
import net.md_5.bungee.protocol.ChatSerializer;

@ToString
class ChatHolderEitherTag extends ChatHolderEitherCapturing
{
    private final @NonNull VersionedComponentSerializer serializer;

    ChatHolderEitherTag(int protocolVersion, @NonNull TypedTag chatTag)
    {
        this( ChatSerializer.forVersion( protocolVersion ), chatTag );
    }

    ChatHolderEitherTag(@NonNull VersionedComponentSerializer serializer, @NonNull TypedTag chatTag)
    {
        super( Either.right( chatTag ) );
        this.serializer = serializer;
    }

    @NonNull
    @Override
    public BaseComponent deserialize()
    {
        return serializer.deserialize( TagUtil.toJson( original().getRight() ) );
    }
}
