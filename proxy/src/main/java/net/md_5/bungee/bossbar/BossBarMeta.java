package net.md_5.bungee.bossbar;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Value;
import lombok.With;
import net.md_5.bungee.api.boss.BarColor;
import net.md_5.bungee.api.boss.BarFlag;
import net.md_5.bungee.api.boss.BarStyle;
import net.md_5.bungee.api.chat.BaseComponent;

@Value
class BossBarMeta
{
    @With
    BaseComponent title;
    @With
    BarColor color;
    @With
    BarStyle style;
    @With
    float progress;
    @Getter(AccessLevel.NONE)
    EnumSet<BarFlag> flags;
    @With
    boolean visible;

    BossBarMeta(BaseComponent title, BarColor color, BarStyle style, float progress, Collection<BarFlag> flags, boolean visible)
    {
        this.title = title;
        this.color = color;
        this.style = style;
        this.progress = progress;
        this.flags = flags.isEmpty() ? EnumSet.noneOf( BarFlag.class ) : EnumSet.copyOf( flags );
        this.visible = visible;
    }

    Set<BarFlag> getFlags()
    {
        return Collections.unmodifiableSet( this.flags );
    }

    BossBarMeta withFlagsAdded(BarFlag... flags)
    {
        EnumSet<BarFlag> newFlags = EnumSet.copyOf( this.flags );
        newFlags.addAll( Arrays.asList( flags ) );
        return new BossBarMeta( title, color, style, progress, newFlags, visible );
    }

    BossBarMeta withFlagsRemoved(BarFlag... flags)
    {
        EnumSet<BarFlag> newFlags = EnumSet.copyOf( this.flags );
        Arrays.asList( flags ).forEach( newFlags::remove );
        return new BossBarMeta( title, color, style, progress, newFlags, visible );
    }

    byte serializeFlags()
    {
        byte flagMask = 0x00;
        if ( this.flags.contains( BarFlag.DARKEN_SCREEN ) )
        {
            flagMask |= 0x01;
        }
        if ( this.flags.contains( BarFlag.PLAY_BOSS_MUSIC ) )
        {
            flagMask |= 0x02;
        }
        if ( this.flags.contains( BarFlag.CREATE_WORLD_FOG ) )
        {
            flagMask |= 0x04;
        }
        return flagMask;
    }

    boolean hasFlag(BarFlag flag)
    {
        return this.flags.contains( flag );
    }
}
