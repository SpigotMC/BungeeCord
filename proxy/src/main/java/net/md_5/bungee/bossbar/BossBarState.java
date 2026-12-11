package net.md_5.bungee.bossbar;

import com.google.common.collect.Sets;
import java.util.Set;
import net.md_5.bungee.api.boss.BarColor;
import net.md_5.bungee.api.boss.BarFlag;
import net.md_5.bungee.api.boss.BarStyle;
import net.md_5.bungee.api.chat.BaseComponent;

/**
 * Immutable snapshot of the state of a {@link BungeeBossBar}.
 *
 * @param title the title, must not be modified after it was passed to this
 * record
 * @param color the color
 * @param style the style
 * @param progress the progress between 0 and 1
 * @param flags the flags, copied into an immutable set
 * @param visible whether the boss bar is visible
 */
record BossBarState( BaseComponent title, BarColor color, BarStyle style, float progress, Set<BarFlag> flags, boolean visible )
{

    BossBarState
    {
        flags = Sets.immutableEnumSet( flags );
    }

    BossBarState withTitle(BaseComponent title)
    {
        return new BossBarState( title, color, style, progress, flags, visible );
    }

    BossBarState withColor(BarColor color)
    {
        return new BossBarState( title, color, style, progress, flags, visible );
    }

    BossBarState withStyle(BarStyle style)
    {
        return new BossBarState( title, color, style, progress, flags, visible );
    }

    BossBarState withProgress(float progress)
    {
        return new BossBarState( title, color, style, progress, flags, visible );
    }

    BossBarState withFlags(Set<BarFlag> flags)
    {
        return new BossBarState( title, color, style, progress, flags, visible );
    }

    BossBarState withVisible(boolean visible)
    {
        return new BossBarState( title, color, style, progress, flags, visible );
    }

    /**
     * Gets the protocol id of the color.
     *
     * @return the color id used by the boss bar packet
     */
    int colorId()
    {
        return switch ( color )
        {
            case PINK -> 0;
            case BLUE -> 1;
            case RED -> 2;
            case GREEN -> 3;
            case YELLOW -> 4;
            case PURPLE -> 5;
            case WHITE -> 6;
        };
    }

    /**
     * Gets the protocol id of the style.
     *
     * @return the division id used by the boss bar packet
     */
    int divisionId()
    {
        return switch ( style )
        {
            case SOLID -> 0;
            case SEGMENTED_6 -> 1;
            case SEGMENTED_10 -> 2;
            case SEGMENTED_12 -> 3;
            case SEGMENTED_20 -> 4;
        };
    }

    /**
     * Serializes the flags into the bit mask used by the protocol.
     *
     * @return the flag bit mask used by the boss bar packet
     */
    byte serializeFlags()
    {
        byte flagMask = 0;
        for ( BarFlag flag : flags )
        {
            flagMask |= switch ( flag )
            {
                case DARKEN_SCREEN -> 0x01;
                case PLAY_BOSS_MUSIC -> 0x02;
                case CREATE_WORLD_FOG -> 0x04;
            };
        }
        return flagMask;
    }
}
