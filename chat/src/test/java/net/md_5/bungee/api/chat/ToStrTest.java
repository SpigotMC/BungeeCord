package net.md_5.bungee.api.chat;

import static org.junit.jupiter.api.Assertions.*;
import java.awt.Color;
import net.md_5.bungee.api.ChatColor;
import net.md_5.bungee.api.chat.hover.content.Text;
import net.md_5.bungee.api.chat.objects.SpriteObject;
import org.junit.jupiter.api.Test;

public class ToStrTest
{

    @Test
    public void testTextComponentNameAndFlattenedStyle()
    {
        TextComponent component = new TextComponent( "hello" );
        component.setBold( true );

        assertEquals( "Text{t=hello, bold=true}", component.toString() );
    }

    @Test
    public void testComponentStyleIncludesUnannotatedFields()
    {
        ComponentStyle style = new ComponentStyle();
        style.setShadowColor( new Color( 1, 2, 3 ) );

        assertEquals( "ComponentStyle{shadowColor=java.awt.Color[r=1,g=2,b=3]}", style.toString() );
    }

    @Test
    public void testBaseComponentDefinitionOrderAndHiddenParent()
    {
        TextComponent parent = new TextComponent( "parent" );
        parent.setInsertion( "insert" );
        parent.setReset( true );
        parent.addExtra( new TextComponent( "child" ) );
        parent.addExtra( new KeybindComponent( "key.jump" ) );
        parent.addExtra( new SelectorComponent( "@a" ) );

        assertEquals( "Text{t=parent, insertion=insert, reset, extra=[Text{t=child}, Keybind{keybind=key.jump}, Selector{s=@a}]}",
                parent.toString() );
    }

    @Test
    public void testCompleteBaseComponentFieldOrder()
    {
        TextComponent component = new TextComponent( "body" );
        component.setColor( ChatColor.RED );
        component.setBold( true );
        component.setInsertion( "insert" );
        component.setClickEvent( new ClickEvent( ClickEvent.Action.RUN_COMMAND, "/test" ) );
        component.setHoverEvent( new HoverEvent( HoverEvent.Action.SHOW_TEXT, new Text( "hover" ) ) );
        component.setReset( true );
        component.addExtra( new TextComponent( "child" ) );

        assertEquals( "Text{t=body, color=§c, bold=true, insertion=insert, clickEvent=(action=RUN_COMMAND, value=/test), "
                        + "hoverEvent=(action=SHOW_TEXT, contents=[Text(value=hover)], legacy=false), reset, extra=[Text{t=child}]}",
                component.toString() );
    }

    @Test
    public void testOtherComponentFieldsAndDefaultClassNames()
    {
        assertEquals( "Keybind{keybind=null}", new KeybindComponent( (String) null ).toString() );
        assertEquals( "Score{name=null, objective=null, value=}", new ScoreComponent( null, null ).toString() );
        assertEquals( "Selector{s=@a}", new SelectorComponent( "@a" ).toString() );
        assertEquals( "Translatable{translate=example.key}", new TranslatableComponent( "example.key" ).toString() );
        assertEquals( "ObjectComponent{object=SpriteObject(atlas=minecraft:blocks, sprite=item/stone), fallback=null}",
                new ObjectComponent( new SpriteObject( "minecraft:blocks", "item/stone" ) ).toString() );
    }
}
