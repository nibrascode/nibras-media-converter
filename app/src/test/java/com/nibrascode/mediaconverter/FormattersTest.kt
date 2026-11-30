package com.nibrascode.mediaconverter

import com.nibrascode.mediaconverter.core.Files
import com.nibrascode.mediaconverter.core.Formatters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class FormattersTest {
    @Test fun savedFraction() {
        assertEquals(0.75, Formatters.savedFraction(1000, 250), 1e-9)
        assertEquals(-0.5, Formatters.savedFraction(1000, 1500), 1e-9)
        assertEquals(0.0, Formatters.savedFraction(0, 100), 1e-9)
    }

    @Test fun durationUsesLocaleDigits() {
        assertEquals("1:05", Formatters.duration(Locale.US, 65_000))
        assertEquals("1:01:01", Formatters.duration(Locale.US, 3_661_000))
    }

    @Test fun outputNameIsSafe() {
        val n = Files.outputName("my:video?.mov", "compressed", "mp4")
        assertTrue(n.startsWith("my_video__compressed_"))
        assertTrue(n.endsWith(".mp4"))
    }
}
