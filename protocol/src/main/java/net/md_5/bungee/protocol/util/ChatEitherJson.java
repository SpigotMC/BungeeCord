package net.md_5.bungee.protocol.util;

import lombok.EqualsAndHashCode;
import lombok.NonNull;
import lombok.ToString;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.chat.VersionedComponentSerializer;
import net.md_5.bungee.protocol.ChatSerializer;
import org.jetbrains.annotations.NotNull;

@ToString
@EqualsAndHashCode(callSuper = true)
class ChatEitherJson extends ChatEitherCapturing
{

    private final @NonNull VersionedComponentSerializer serializer;

    ChatEitherJson(@NonNull String chatJson, int protocolVersion)
    {
        this( chatJson, ChatSerializer.forVersion( protocolVersion ) );
    }

    ChatEitherJson(@NonNull String chatJson, @NonNull VersionedComponentSerializer serializer)
    {
        super( Either.left( chatJson ) );
        this.serializer = serializer;
    }

    @NotNull
    @Override
    public BaseComponent deserialize()
    {
        return serializer.deserialize( original().getLeft() );
    }
}
