package com.bettercontent.betterjournalinventory.presentation;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NeutralGuiThemeTest {
    @Test void exactPaletteStops(){
        double[] stops={0,.25,.50,.78,1};int[] colors={0x0e1b18,0x987750,0x263a30,0x182b26,0xf4e6c7};
        for(int i=0;i<stops.length;i++)assertEquals(colors[i],NeutralGuiTheme.lookup(stops[i]));
    }
    @Test void alphaIsExactForEveryByteAndGrey(){
        for(int a=0;a<256;a++)for(int grey=0;grey<256;grey++){
            int input=(a<<24)|(grey<<16)|(grey<<8)|grey;
            assertEquals(a,NeutralGuiTheme.transform(input)>>>24);
            if(a==0)assertEquals(input,NeutralGuiTheme.transform(input));
        }
    }
    @Test void semanticColoursAreUnmodified(){
        for(int pixel:new int[]{0xffff0000,0xff00ff00,0xff0000ff,0x8073acf9,0x00123456})assertEquals(pixel,NeutralGuiTheme.transform(pixel));
    }
    @Test void neutralThresholdIsExact(){
        assertNotEquals(0xff646478,NeutralGuiTheme.transform(0xff646478));
        assertEquals(0xff646479,NeutralGuiTheme.transform(0xff646479));
    }
    @Test void resourceExclusions(){
        assertTrue(NeutralGuiTheme.eligible("textures/gui/container/inventory.png"));
        assertTrue(NeutralGuiTheme.eligible("textures/gui/machine.png"));
        for(String path:new String[]{"textures/atlas/blocks.png","textures/item/iron_ingot.png","textures/font/ascii.png","textures/entity/player.png","textures/gui/animated.gif"})assertFalse(NeutralGuiTheme.eligible(path));
    }
    @Test void interpolationStaysInRgbRange(){
        for(int i=0;i<=10000;i++)assertEquals(0,NeutralGuiTheme.lookup(i/10000.)&0xff000000);
        assertEquals(NeutralGuiTheme.lookup(0),NeutralGuiTheme.lookup(-1));assertEquals(NeutralGuiTheme.lookup(1),NeutralGuiTheme.lookup(2));
    }
}
