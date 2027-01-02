package net.md_5.bungee.serializer.dialog;

import com.google.common.base.Preconditions;
import com.google.common.collect.BiMap;
import com.google.common.collect.ImmutableBiMap;
import com.google.gson.JsonArray;
import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonSerializationContext;
import com.google.gson.JsonSerializer;
import java.lang.reflect.Type;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import net.md_5.bungee.api.dialog.ConfirmationDialog;
import net.md_5.bungee.api.dialog.Dialog;
import net.md_5.bungee.api.dialog.DialogBase;
import net.md_5.bungee.api.dialog.DialogListDialog;
import net.md_5.bungee.api.dialog.MultiActionDialog;
import net.md_5.bungee.api.dialog.NoticeDialog;
import net.md_5.bungee.api.dialog.ServerLinksDialog;
import net.md_5.bungee.chat.VersionedComponentSerializer;

@RequiredArgsConstructor
public class DialogSerializer implements JsonDeserializer<Dialog>, JsonSerializer<Dialog>
{

    private static final ThreadLocal<Set<Dialog>> serializedDialogs = new ThreadLocal<>();
    private static final BiMap<String, Class<? extends Dialog>> TYPES;
    private final VersionedComponentSerializer serializer;

    static
    {
        ImmutableBiMap.Builder<String, Class<? extends Dialog>> builder = ImmutableBiMap.builder();

        builder.put( "minecraft:notice", NoticeDialog.class );
        builder.put( "minecraft:confirmation", ConfirmationDialog.class );
        builder.put( "minecraft:multi_action", MultiActionDialog.class );
        builder.put( "minecraft:server_links", ServerLinksDialog.class );
        builder.put( "minecraft:dialog_list", DialogListDialog.class );

        TYPES = builder.build();
    }

    public JsonElement toJson(Dialog dialog)
    {
        return serializer.getGson().toJsonTree( dialog, Dialog.class );
    }

    public String toString(Dialog dialog)
    {
        return serializer.getGson().toJson( dialog, Dialog.class );
    }

    public Dialog deserialize(JsonElement jsonElement)
    {
        return serializer.getGson().fromJson( jsonElement, Dialog.class );
    }

    public Dialog deserialize(String json)
    {
        JsonElement jsonElement = JsonParser.parseString( json );
        return deserialize( jsonElement );
    }

    @Override
    public Dialog deserialize(JsonElement json, Type typeOfT, JsonDeserializationContext context) throws JsonParseException
    {
        JsonObject object = withNamespacedType( json.getAsJsonObject() );

        String type = object.get( "type" ).getAsString();

        if ( object.has( "base" ) )
        {
            throw new JsonParseException( "Cannot explicitly specify base" );
        }

        Type realType = TYPES.get( type );
        if ( realType == null )
        {
            throw new JsonParseException( "Unknown type " + type );
        }

        Dialog dialog = context.deserialize( withList( object, "dialogs" ), realType );

        DialogBase base = context.deserialize( withList( object, "body" ), DialogBase.class );
        dialog.setBase( base );

        return dialog;
    }

    /**
     * Gives the JSON of a dialog, body, input or action with its type as vanilla writes it, with namespace.
     *
     * @param object JSON of the element, vanilla also accepts its type without or with an empty namespace
     * @return the same JSON if the type has a namespace, otherwise a copy with the namespace added
     */
    static JsonObject withNamespacedType(JsonObject object)
    {
        String type = object.get( "type" ).getAsString();
        int separator = type.indexOf( ':' );
        if ( separator > 0 )
        {
            return object;
        }

        // Changed on a copy, the JSON belongs to the caller
        JsonObject copy = new JsonObject();
        copy.asMap().putAll( object.asMap() );
        copy.addProperty( "type", "minecraft:" + type.substring( separator + 1 ) );
        return copy;
    }

    // Vanilla writes a body or dialog list of a single element as that element, without the list around it
    private static JsonObject withList(JsonObject object, String key)
    {
        JsonElement element = object.get( key );
        if ( element == null || !element.isJsonObject() )
        {
            return object;
        }

        JsonArray list = new JsonArray();
        list.add( element );

        // Changed on a copy, the JSON belongs to the caller
        JsonObject copy = new JsonObject();
        copy.asMap().putAll( object.asMap() );
        copy.add( key, list );
        return copy;
    }

    @Override
    public JsonElement serialize(Dialog src, Type typeOfSrc, JsonSerializationContext context)
    {
        if ( src == null )
        {
            return JsonNull.INSTANCE;
        }

        boolean first = serializedDialogs.get() == null;
        if ( first )
        {
            serializedDialogs.set( Collections.newSetFromMap( new IdentityHashMap<>() ) );
        }

        try
        {
            Preconditions.checkArgument( !serializedDialogs.get().contains( src ), "Dialog loop" );
            serializedDialogs.get().add( src );

            Class<? extends Dialog> realType = src.getClass();
            String type = TYPES.inverse().get( realType );
            Preconditions.checkArgument( type != null, "Unknown type %s", typeOfSrc );

            JsonObject object = (JsonObject) context.serialize( src, realType );
            object.addProperty( "type", type );

            JsonObject base = (JsonObject) context.serialize( src.getBase() );
            object.asMap().putAll( base.asMap() );
            object.remove( "base" );

            return object;
        } finally
        {
            serializedDialogs.get().remove( src );
            if ( first )
            {
                serializedDialogs.set( null );
            }
        }
    }
}
