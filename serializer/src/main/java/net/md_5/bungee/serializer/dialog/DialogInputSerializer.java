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
import net.md_5.bungee.api.dialog.input.BooleanInput;
import net.md_5.bungee.api.dialog.input.DialogInput;
import net.md_5.bungee.api.dialog.input.NumberRangeInput;
import net.md_5.bungee.api.dialog.input.SingleOptionInput;
import net.md_5.bungee.api.dialog.input.TextInput;

public class DialogInputSerializer implements JsonDeserializer<DialogInput>, JsonSerializer<DialogInput>
{

    private static final BiMap<String, Class<? extends DialogInput>> DYNAMIC;

    static
    {
        ImmutableBiMap.Builder<String, Class<? extends DialogInput>> builder = ImmutableBiMap.builder();

        builder.put( "minecraft:boolean", BooleanInput.class );
        builder.put( "minecraft:number_range", NumberRangeInput.class );
        builder.put( "minecraft:single_option", SingleOptionInput.class );
        builder.put( "minecraft:text", TextInput.class );

        DYNAMIC = builder.build();
    }

    @Override
    public DialogInput deserialize(JsonElement json, Type typeOfT, JsonDeserializationContext context) throws JsonParseException
    {
        JsonObject object = json.getAsJsonObject();
        String type = object.get( "type" ).getAsString();

        Class<? extends DialogInput> realType = DYNAMIC.get( type );
        Preconditions.checkArgument( realType != null, "Unknown type %s", type );

        return context.deserialize( json, realType );
    }

    @Override
    public JsonElement serialize(DialogInput src, Type typeOfSrc, JsonSerializationContext context)
    {
        if ( src == null )
        {
            return JsonNull.INSTANCE;
        }

        Class<? extends DialogInput> realType = src.getClass();
        String type = DYNAMIC.inverse().get( realType );
        Preconditions.checkArgument( type != null, "Unknown type %s", typeOfSrc );

        JsonObject object = (JsonObject) context.serialize( src, realType );
        object.addProperty( "type", type );

        return object;
    }
}
