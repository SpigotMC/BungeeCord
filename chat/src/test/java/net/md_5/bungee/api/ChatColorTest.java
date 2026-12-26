package net.md_5.bungee.api;

import static org.junit.jupiter.api.Assertions.*;
import java.awt.Color;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

public class ChatColorTest
{

    private static final int R_VALUES_PER_TASK = 1;
    private static final int R_BATCH_COUNT = 256 / R_VALUES_PER_TASK;

    /**
     * Find the highest distance at which the distance of a color to a color of {@linkplain ChatColor#COLORS} can be,
     * so that there is no other color closer.
     * <p>
     * When searching for the closest fixed color for any color, if encountering a distance equal or smaller than this value,
     * we can be sure that this is indeed the closest color without having to check all other colors.
     *
     * @return the maximum distance squared, {@code 3697}
     */
    private static int calcMaxClosestColorDistSq()
    {
        // Copy color values to local, I think this is faster + this is just a test method
        int length = ChatColor.COLORS.length;
        int[] red = new int[length];
        int[] green = new int[length];
        int[] blue = new int[length];
        for ( int i = 0; i < length; i++ )
        {
            Color color = ChatColor.COLORS[i].getColor();
            red[ i ] = color.getRed();
            green[ i ] = color.getGreen();
            blue[ i ] = color.getBlue();
        }
        int minDistSq = IntStream.range( 0, R_BATCH_COUNT ).parallel().map( batch ->
        {
            int batchMinDistSq = Integer.MAX_VALUE;
            int firstRed = batch * R_VALUES_PER_TASK;
            for ( int offset = 0; offset < R_VALUES_PER_TASK; offset++ )
            {
                int r = firstRed + offset;
                for ( int g = 0; g < 256; g++ )
                {
                    for ( int b = 0; b < 256; b++ )
                    {
                        int closestDistSq = Integer.MAX_VALUE;
                        int closestIndex = -1;
                        for ( int i = 0; i < length; i++ )
                        {
                            int dr = r - red[i];
                            int dg = g - green[i];
                            int db = b - blue[i];
                            int distSq = dr * dr + dg * dg + db * db;
                            if ( distSq < closestDistSq )
                            {
                                closestDistSq = distSq;
                                closestIndex = i;
                            }
                        }
                        int secondClosestDistSq = Integer.MAX_VALUE;
                        for ( int i = 0; i < length; i++ )
                        {
                            if ( i == closestIndex ) continue;

                            int dr = r - red[ i ];
                            int dg = g - green[ i ];
                            int db = b - blue[ i ];
                            int distSq = dr * dr + dg * dg + db * db;
                            if ( distSq < secondClosestDistSq && distSq > closestDistSq )
                            {
                                secondClosestDistSq = distSq;
                            }
                        }
                        batchMinDistSq = Math.min( batchMinDistSq, secondClosestDistSq );
                    }
                }
            }
            return batchMinDistSq;
        } ).min().orElseThrow();
        // minDistSq is the distance-sq to the second-closest color, so that is
        // the smallest possibly offending distance-sq. So just subtract 1 to
        // get highest non-offending distance-sq
        return minDistSq - 1;
    }

    @Test
    public void testMaxClosestColorDistSq()
    {
        assertEquals( 3697, calcMaxClosestColorDistSq() );
    }

    @Test
    public void testClosestDefaultColor()
    {
        IntStream.range( 0, R_BATCH_COUNT ).parallel().forEach( batch ->
        {
            int firstRed = batch * R_VALUES_PER_TASK;
            for ( int offset = 0; offset < R_VALUES_PER_TASK; offset++ )
            {
                int r = firstRed + offset;
                for ( int g = 0; g < 256; g++ )
                {
                    for ( int b = 0; b < 256; b++ )
                    {
                        Color color = new Color( r, g, b );
                        ChatColor closest = ChatColor.closestDefaultColor( color );
                        Color closestColor = closest.getColor();
                        int dr = r - closestColor.getRed();
                        int dg = g - closestColor.getGreen();
                        int db = b - closestColor.getBlue();
                        int distSq = dr * dr + dg * dg + db * db;

                        // Check result correct, by ensuring that no other color is closer
                        ChatColor closestChk = null;
                        int closestDistSqChk = Integer.MAX_VALUE;
                        for ( ChatColor chatColor : ChatColor.COLORS )
                        {
                            Color c = chatColor.getColor();
                            int drChk = r - c.getRed();
                            int dgChk = g - c.getGreen();
                            int dbChk = b - c.getBlue();
                            int distSqChk = drChk * drChk + dgChk * dgChk + dbChk * dbChk;
                            if ( distSqChk < closestDistSqChk )
                            {
                                closestDistSqChk = distSqChk;
                                closestChk = chatColor;
                            }
                        }
                        // not using assertEquals for performance reasons (string concat)
                        if ( !closest.equals( closestChk ) )
                        {
                            fail( "Color " + color + " has closest color " + closest + " with distance " + distSq
                                    + ", but found " + closestChk + " with distance " + closestDistSqChk + " instead" );
                        }
                    }
                }
            }
        } );
    }
}
