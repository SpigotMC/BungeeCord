package net.md_5.bungee.protocol.util;

import lombok.NonNull;
import lombok.ToString;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.chat.VersionedComponentSerializer;
import net.md_5.bungee.nbt.TypedTag;
import net.md_5.bungee.protocol.ChatSerializer;

@ToString
class ChatHolderNewTag extends ChatHolderNewCapturing
{
    private final @NonNull VersionedComponentSerializer serializer;

    ChatHolderNewTag(@NonNull TypedTag chatTag, int protocolVersion)
    {
        this( chatTag, ChatSerializer.forVersion( protocolVersion ) );
    }

    ChatHolderNewTag(@NonNull TypedTag chatTag, @NonNull VersionedComponentSerializer serializer)
    {
        super( chatTag );
        this.serializer = serializer;
    }

    @NonNull
    @Override
    public BaseComponent deserialize()
    {
        return serializer.deserialize( TagUtil.toJson( original() ) );
    }
}
