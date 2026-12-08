package com.mg.biosecurityguide.desktop;

import org.junit.Test;
import java.util.Properties;
import static org.junit.Assert.*;

/** Checks startup configuration without creating or initialising graphics. */
public class RenderingStartupTest {
    @Test public void linuxDefaultsToTheConfirmedRepaintWorkaround() {
        Properties properties = new Properties();
        properties.setProperty("os.name", "Linux");
        properties.setProperty("sun.java2d.opengl", "true");
        Main.configureRendering(properties);
        assertEquals("false", properties.getProperty("sun.java2d.xrender"));
        assertEquals("true", properties.getProperty("sun.java2d.opengl"));
    }

    @Test public void otherOperatingSystemsKeepTheirRenderingDefaults() {
        for (String os : new String[]{"Windows 11", "Mac OS X", "FreeBSD", ""}) {
            Properties properties = new Properties();
            properties.setProperty("os.name", os);
            Properties original = (Properties) properties.clone();
            Main.configureRendering(properties);
            assertEquals(os, original, properties);
        }
        Properties unspecified = new Properties();
        Main.configureRendering(unspecified);
        assertTrue(unspecified.isEmpty());
    }

    @Test public void explicitRenderingChoicesAreAlwaysPreserved() {
        for (String value : new String[]{"true", "false", "True", "t", "f", ""}) {
            Properties properties = new Properties();
            properties.setProperty("os.name", "Linux");
            properties.setProperty("sun.java2d.xrender", value);
            Properties original = (Properties) properties.clone();
            Main.configureRendering(properties);
            assertEquals(value, original, properties);
        }
    }
}
