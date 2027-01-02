package net.md_5.bungee.api.chat;

import com.google.common.base.Preconditions;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NonNull;
import lombok.Setter;
import net.md_5.bungee.api.chat.objects.ChatObject;

/**
 * An object component that can be used to display objects.
 * <p>
 * It can either display a player's head or an object by a specific sprite and
 * an atlas.
 * <p>
 * Note: this was added in Minecraft 1.21.9. The {@link #fallback} was added
 * in Minecraft 26.1.
 */
@Getter
@Setter
@EqualsAndHashCode(callSuper = true)
public final class ObjectComponent extends BaseComponent
{

    @ToStrOptions(showIfNull = true)
    private ChatObject object;

    /**
     * The optional fallback component which is displayed if the object cannot
     * be displayed, and which is used when converting the component to text.
     * <p>
     * Note: this was added in Minecraft 26.1.
     */
    @ToStrOptions(showIfNull = true)
    private BaseComponent fallback;

    /**
     * Creates a ObjectComponent from a given ChatObject.
     *
     * See {@link net.md_5.bungee.api.chat.objects.PlayerObject} and
     * {@link net.md_5.bungee.api.chat.objects.SpriteObject}.
     *
     * @param object the ChatObject
     */
    public ObjectComponent(@NonNull ChatObject object)
    {
        this.object = object;
    }

    /**
     * Creates a ObjectComponent from a given ChatObject and a fallback
     * component.
     *
     * See {@link net.md_5.bungee.api.chat.objects.PlayerObject} and
     * {@link net.md_5.bungee.api.chat.objects.SpriteObject}.
     *
     * @param object the ChatObject
     * @param fallback the fallback component, may be null
     */
    public ObjectComponent(@NonNull ChatObject object, BaseComponent fallback)
    {
        this( object );
        setFallback( fallback );
    }

    /**
     * Creates an object component from the original to clone it.
     *
     * @param original the original for the new score component
     */
    public ObjectComponent(ObjectComponent original)
    {
        super( original );
        setObject( original.object );
        setFallback( original.fallback != null ? original.fallback.duplicate() : null );
    }

    /**
     * Sets the fallback component which is displayed if the object cannot be
     * displayed. The fallback inherits the formatting of this component.
     *
     * @param fallback the fallback component, may be null
     */
    public void setFallback(BaseComponent fallback)
    {
        Preconditions.checkArgument( fallback != this, "Component loop" );
        if ( fallback != null )
        {
            fallback.parent = this;
        }
        this.fallback = fallback;
    }

    @Override
    public ObjectComponent duplicate()
    {
        return new ObjectComponent( this );
    }

    @Override
    protected void toPlainText(StringVisitor builder)
    {
        if ( fallback != null )
        {
            fallback.toPlainText( builder );
        }
        super.toPlainText( builder );
    }

    @Override
    protected void toLegacyText(StringVisitor builder)
    {
        if ( fallback != null )
        {
            fallback.toLegacyText( builder );
        } else
        {
            addFormat( builder );
        }
        super.toLegacyText( builder );
    }
}
