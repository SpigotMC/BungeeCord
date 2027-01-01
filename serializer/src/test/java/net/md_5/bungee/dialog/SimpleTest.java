package net.md_5.bungee.dialog;

import static org.junit.jupiter.api.Assertions.*;
import java.util.Arrays;
import net.md_5.bungee.api.ChatColor;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.ComponentBuilder;
import net.md_5.bungee.api.dialog.ConfirmationDialog;
import net.md_5.bungee.api.dialog.Dialog;
import net.md_5.bungee.api.dialog.DialogBase;
import net.md_5.bungee.api.dialog.DialogListDialog;
import net.md_5.bungee.api.dialog.NoticeDialog;
import net.md_5.bungee.api.dialog.ServerLinksDialog;
import net.md_5.bungee.api.dialog.action.ActionButton;
import net.md_5.bungee.api.dialog.action.CustomClickAction;
import net.md_5.bungee.api.dialog.action.RunCommandAction;
import net.md_5.bungee.api.dialog.action.StaticAction;
import net.md_5.bungee.api.dialog.body.PlainMessageBody;
import net.md_5.bungee.api.dialog.input.InputOption;
import net.md_5.bungee.api.dialog.input.SingleOptionInput;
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
    public void testVanillaForms()
    {
        // Types without namespace, a single body object, a namespaced static action and an option that is only its id
        String json = "{type:\"notice\",title:\"Hello\",body:{type:\"plain_message\",contents:\"Body\"},"
                + "inputs:[{type:\"single_option\",key:\"choice\",label:\"Choice\",options:[\"first\",{id:\"second\"}]}],"
                + "action:{label:\"Open\",action:{type:\"minecraft:open_url\",url:\"https://example.com\"}}}";
        NoticeDialog dialog = (NoticeDialog) VersionedComponentSerializer.getDefault().getDialogSerializer().deserialize( json );

        assertEquals( "Body", ( (PlainMessageBody) dialog.getBase().body().get( 0 ) ).contents().toPlainText() );

        SingleOptionInput input = (SingleOptionInput) dialog.getBase().inputs().get( 0 );
        assertEquals( "first", input.options().get( 0 ).id() );
        assertEquals( "second", input.options().get( 1 ).id() );

        ClickEvent click = ( (StaticAction) dialog.action().action() ).clickEvent();
        assertEquals( ClickEvent.Action.OPEN_URL, click.getAction() );
        assertEquals( "https://example.com", click.getValue() );

        // Both spellings of a type give the same dialog, so it still equals itself once written with namespaces and read again
        testDissembleReassemble( dialog );

        // An empty namespace is the minecraft namespace too
        String emptyNamespace = "{type:\":notice\",title:\"Hello\",action:{label:\"Open\",action:{type:\":open_url\",url:\"https://example.com\"}}}";
        NoticeDialog parsed = (NoticeDialog) VersionedComponentSerializer.getDefault().getDialogSerializer().deserialize( emptyNamespace );
        assertEquals( ClickEvent.Action.OPEN_URL, ( (StaticAction) parsed.action().action() ).clickEvent().getAction() );
    }

    @Test
    public void testCompactDialogList()
    {
        // Vanilla writes a list of a single dialog as that dialog, without the list around it
        String json = "{type:\"dialog_list\",title:\"List\",dialogs:{type:\"notice\",title:\"Only\"}}";
        DialogListDialog dialog = (DialogListDialog) VersionedComponentSerializer.getDefault().getDialogSerializer().deserialize( json );

        assertEquals( "Only", dialog.dialogs().get( 0 ).getBase().title().toPlainText() );
        testDissembleReassemble( dialog );
    }

    @Test
    public void testButtonWithoutAction()
    {
        // The action is optional in vanilla, and exit_action is the only button a server links dialog has
        ActionButton back = new ActionButton( new ComponentBuilder( "Back" ).build(), null );
        Dialog dialog = new ServerLinksDialog( new DialogBase( new ComponentBuilder( "Links" ).build() ), back, null, null );

        String json = VersionedComponentSerializer.getDefault().getDialogSerializer().toString( dialog );
        assertTrue( json.contains( "\"exit_action\":" ), json );
        assertFalse( json.contains( "\"action\":" ), json );
        testDissembleReassemble( dialog );
    }

    @Test
    public void testLimits()
    {
        BaseComponent label = new ComponentBuilder( "Label" ).build();

        assertThrows( IllegalArgumentException.class, () -> new TextInput( "key", null, label, null, null, 0 ) );
        assertThrows( IllegalArgumentException.class, () -> new TextInput.Multiline( 0, null ) );
        assertThrows( IllegalArgumentException.class, () -> new SingleOptionInput( "key", label, new InputOption( "a", null, true ), new InputOption( "b", null, true ) ) );
        assertThrows( NullPointerException.class, () -> new ConfirmationDialog( new DialogBase( label ), null, null ) );
        assertThrows( NullPointerException.class, () -> new DialogListDialog( new DialogBase( label ), null, null, null, null ) );
        assertThrows( IllegalArgumentException.class, () -> new RunCommandAction( "say hi" ) );
        assertThrows( IllegalArgumentException.class, () -> new RunCommandAction( "say $(unterminated" ) );

        assertEquals( "say $(message)", new RunCommandAction( "say $(message)" ).template() );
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
