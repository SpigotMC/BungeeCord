package net.md_5.bungee.bossbar;

import static org.junit.jupiter.api.Assertions.*;
import java.util.EnumSet;
import java.util.Set;
import net.md_5.bungee.api.boss.BarColor;
import net.md_5.bungee.api.boss.BarFlag;
import net.md_5.bungee.api.boss.BarStyle;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.api.chat.TextComponent;
import org.junit.jupiter.api.Test;

public class BungeeBossBarTest
{

    private static BungeeBossBar createBar()
    {
        return new BungeeBossBar( new TextComponent( "title" ), BarColor.PINK, BarStyle.SOLID, 1 );
    }

    @Test
    public void testFlagsAreUpdated()
    {
        BungeeBossBar bar = createBar();
        assertTrue( bar.getFlags().isEmpty() );

        bar.addFlags( BarFlag.DARKEN_SCREEN, BarFlag.CREATE_WORLD_FOG );
        assertEquals( EnumSet.of( BarFlag.DARKEN_SCREEN, BarFlag.CREATE_WORLD_FOG ), bar.getFlags() );
        assertTrue( bar.hasFlag( BarFlag.DARKEN_SCREEN ) );
        assertFalse( bar.hasFlag( BarFlag.PLAY_BOSS_MUSIC ) );
        assertEquals( 0x05, bar.getState().serializeFlags() );

        bar.removeFlag( BarFlag.DARKEN_SCREEN );
        assertEquals( EnumSet.of( BarFlag.CREATE_WORLD_FOG ), bar.getFlags() );

        bar.removeFlags( BarFlag.CREATE_WORLD_FOG, BarFlag.PLAY_BOSS_MUSIC );
        assertTrue( bar.getFlags().isEmpty() );
        assertEquals( 0, bar.getState().serializeFlags() );
    }

    @Test
    public void testFlagsAreImmutable()
    {
        BungeeBossBar bar = createBar();
        bar.addFlags( BarFlag.PLAY_BOSS_MUSIC );
        Set<BarFlag> flags = bar.getFlags();
        assertThrows( UnsupportedOperationException.class, () -> flags.add( BarFlag.DARKEN_SCREEN ) );
        assertThrows( UnsupportedOperationException.class, () -> flags.clear() );
        assertEquals( EnumSet.of( BarFlag.PLAY_BOSS_MUSIC ), bar.getFlags() );
    }

    @Test
    public void testTitleIsCopied()
    {
        BungeeBossBar bar = createBar();
        BaseComponent title = new TextComponent( "a" );
        bar.setTitle( title );

        title.setBold( true );
        assertNotEquals( title, bar.getTitle() );

        bar.getTitle().setItalic( true );
        assertEquals( new TextComponent( "a" ), bar.getTitle() );
    }

    @Test
    public void testValidation()
    {
        assertThrows( IllegalArgumentException.class, () -> new BungeeBossBar( new TextComponent( "title" ), BarColor.PINK, BarStyle.SOLID, 1.5f ) );
        assertThrows( NullPointerException.class, () -> new BungeeBossBar( null, BarColor.PINK, BarStyle.SOLID, 1 ) );

        BungeeBossBar bar = createBar();
        assertThrows( IllegalArgumentException.class, () -> bar.setProgress( -0.1f ) );
        assertThrows( IllegalArgumentException.class, () -> bar.setProgress( Float.NaN ) );
        assertThrows( NullPointerException.class, () -> bar.setTitle( null ) );
        assertThrows( NullPointerException.class, () -> bar.setColor( null ) );
        assertThrows( NullPointerException.class, () -> bar.setStyle( null ) );
        assertThrows( NullPointerException.class, () -> bar.addFlags( (BarFlag) null ) );

        bar.setProgress( 0 );
        assertEquals( 0, bar.getProgress() );
    }

    @Test
    public void testIdentity()
    {
        BungeeBossBar first = createBar();
        BungeeBossBar second = createBar();
        assertNotEquals( first, second );

        int hashCode = first.hashCode();
        first.setProgress( 0.5f );
        assertEquals( hashCode, first.hashCode() );
    }

    @Test
    public void testProtocolIds()
    {
        BossBarState state = createBar().getState();
        int[] colors = new int[ BarColor.values().length ];
        for ( BarColor color : BarColor.values() )
        {
            colors[color.ordinal()] = state.withColor( color ).colorId();
        }
        assertArrayEquals( new int[]
        {
            0, 1, 2, 3, 4, 5, 6
        }, colors );

        assertEquals( 0, state.withStyle( BarStyle.SOLID ).divisionId() );
        assertEquals( 1, state.withStyle( BarStyle.SEGMENTED_6 ).divisionId() );
        assertEquals( 2, state.withStyle( BarStyle.SEGMENTED_10 ).divisionId() );
        assertEquals( 3, state.withStyle( BarStyle.SEGMENTED_12 ).divisionId() );
        assertEquals( 4, state.withStyle( BarStyle.SEGMENTED_20 ).divisionId() );
    }

    @Test
    public void testNoPlayers()
    {
        BungeeBossBar bar = createBar();
        assertTrue( bar.getPlayers().isEmpty() );
        bar.setVisible( false );
        assertFalse( bar.isVisible() );
        bar.removeAllPlayers();
    }
}
