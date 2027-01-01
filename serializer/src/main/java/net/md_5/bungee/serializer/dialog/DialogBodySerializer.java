package net.md_5.bungee.serializer.dialog;

import com.google.common.base.Preconditions;
import com.google.common.collect.BiMap;
import com.google.common.collect.ImmutableBiMap;
import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonSerializationContext;
import com.google.gson.JsonSerializer;
import java.lang.reflect.Type;
import net.md_5.bungee.api.dialog.body.DialogBody;
import net.md_5.bungee.api.dialog.body.PlainMessageBody;

public class DialogBodySerializer implements JsonDeserializer<DialogBody>, JsonSerializer<DialogBody>
{

    private static final BiMap<String, Class<? extends DialogBody>> DYNAMIC;

    static
    {
        ImmutableBiMap.Builder<String, Class<? extends DialogBody>> builder = ImmutableBiMap.builder();

        builder.put( "minecraft:plain_message", PlainMessageBody.class );

        DYNAMIC = builder.build();
    }

    @Override
    public DialogBody deserialize(JsonElement json, Type typeOfT, JsonDeserializationContext context) throws JsonParseException
    {
        JsonObject object = DialogSerializer.withNamespacedType( json.getAsJsonObject() );
        String type = object.get( "type" ).getAsString();

        Class<? extends DialogBody> realType = DYNAMIC.get( type );
        Preconditions.checkArgument( realType != null, "Unknown type %s", type );

        return context.deserialize( object, realType );
    }

    @Override
    public JsonElement serialize(DialogBody src, Type typeOfSrc, JsonSerializationContext context)
    {
        if ( src == null )
        {
            return JsonNull.INSTANCE;
        }

        Class<? extends DialogBody> realType = src.getClass();
        String type = DYNAMIC.inverse().get( realType );
        Preconditions.checkArgument( type != null, "Unknown type %s", typeOfSrc );

        JsonObject object = (JsonObject) context.serialize( src, realType );
        object.addProperty( "type", type );

        return object;
    }
}
