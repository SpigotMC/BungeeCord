package net.md_5.bungee.protocol.util;

import lombok.EqualsAndHashCode;
import lombok.NonNull;
import lombok.ToString;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.chat.VersionedComponentSerializer;
import net.md_5.bungee.nbt.TypedTag;
import net.md_5.bungee.protocol.ChatSerializer;
import org.jetbrains.annotations.NotNull;

@ToString
@EqualsAndHashCode(callSuper = true)
class ChatNewTag extends ChatNewCapturing
{
    private final @NonNull VersionedComponentSerializer serializer;

    ChatNewTag(@NonNull TypedTag chatTag, int protocolVersion)
    {
        this( chatTag, ChatSerializer.forVersion( protocolVersion ) );
    }

    ChatNewTag(@NonNull TypedTag chatTag, @NonNull VersionedComponentSerializer serializer)
    {
        super( chatTag );
        this.serializer = serializer;
    }

    @NotNull
    @Override
    public BaseComponent deserialize()
    {
        return serializer.deserialize( TagUtil.toJson( original() ) );
    }
}
