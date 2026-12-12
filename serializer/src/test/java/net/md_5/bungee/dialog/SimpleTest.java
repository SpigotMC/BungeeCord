package net.md_5.bungee.dialog;

import static org.junit.jupiter.api.Assertions.*;
import java.util.Arrays;
import net.md_5.bungee.api.ChatColor;
import net.md_5.bungee.api.chat.ComponentBuilder;
import net.md_5.bungee.api.dialog.Dialog;
import net.md_5.bungee.api.dialog.DialogBase;
import net.md_5.bungee.api.dialog.DialogListDialog;
import net.md_5.bungee.api.dialog.NoticeDialog;
import net.md_5.bungee.api.dialog.action.ActionButton;
import net.md_5.bungee.api.dialog.action.CustomClickAction;
import net.md_5.bungee.api.dialog.body.PlainMessageBody;
import net.md_5.bungee.api.dialog.input.TextInput;
import net.md_5.bungee.chat.VersionedComponentSerializer;
import org.junit.jupiter.api.Test;

public class SimpleTest
{

    public static void testDissembleReassemble(Dialog notice)
    {
        String json = VersionedComponentSerializer.getDefault().getDialogSerializer().toString( notice );
        Dialog parsed = VersionedComponentSerializer.getDefault().getDialogSerializer().deserialize( json );
        assertEquals( notice, parsed );
    }

    @Test
    public void testSimple()
    {
        String json = "{type:\"minecraft:notice\",title:\"Hello\"}";
        Dialog deserialized = VersionedComponentSerializer.getDefault().getDialogSerializer().deserialize( json );
        String serialized = VersionedComponentSerializer.getDefault().getDialogSerializer().toString( deserialized );

        assertEquals( "{\"type\":\"minecraft:notice\",\"title\":{\"text\":\"Hello\"}}", serialized );
    }

    @Test
    public void testListBody()
    {
        testDissembleReassemble( new DialogListDialog(
                new DialogBase( new ComponentBuilder( "Title" ).build() ),
                new NoticeDialog( new DialogBase( new ComponentBuilder( "First" ).build() ).body( Arrays.asList( new PlainMessageBody( new ComponentBuilder( "Body" ).build() ) ) ) ),
                new NoticeDialog( new DialogBase( new ComponentBuilder( "Second" ).build() ) )
        ) );
    }

    @Test
    public void testNotice()
    {
        testDissembleReassemble( new NoticeDialog( new DialogBase( new ComponentBuilder( "Hello" ).color( ChatColor.RED ).build() ) ) );
    }

    @Test
    public void testNoticeAdvanced()
    {
        testDissembleReassemble( new NoticeDialog(
                new DialogBase( new ComponentBuilder( "Hello" ).color( ChatColor.RED ).build() )
                        .inputs(
                                Arrays.asList( new TextInput( "first", new ComponentBuilder( "First" ).build() ),
                                        new TextInput( "second", new ComponentBuilder( "Second" ).build() )
                                )
                        ) )
                .action( new ActionButton( new ComponentBuilder( "Submit Button" ).build(), new CustomClickAction( "customform" ) ) )
        );
    }
}
