package com.nibrascode.mediaconverter

import com.nibrascode.mediaconverter.domain.AspectPreset
import com.nibrascode.mediaconverter.domain.ResolutionOption
import com.nibrascode.mediaconverter.domain.VideoPreset
import com.nibrascode.mediaconverter.video.Dimensions
import com.nibrascode.mediaconverter.video.VideoPlanner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoPlannerTest {
    private val fhd = Dimensions(1920, 1080)
    private val portrait = Dimensions(1080, 1920)

    @Test fun scalesShortSideKeepingAspect() {
        assertEquals(Dimensions(1280, 720), VideoPlanner.scaleToShortSide(fhd, 720))
        assertEquals(Dimensions(720, 1280), VideoPlanner.scaleToShortSide(portrait, 720))
        assertEquals(Dimensions(854, 480), VideoPlanner.scaleToShortSide(fhd, 480))
    }

    @Test fun neverUpscales() {
        assertEquals(Dimensions(1280, 720), VideoPlanner.scaleToShortSide(Dimensions(1280, 720), 1080))
    }

    @Test fun dimensionsAreEven() {
        val d = VideoPlanner.scaleToShortSide(Dimensions(1001, 777), 480)
        assertEquals(0, d.width % 2); assertEquals(0, d.height % 2)
    }

    @Test fun availableResolutionsHideUpscaleAnd4kWhenUnsupported() {
        val opts = VideoPlanner.availableResolutions(Dimensions(1280, 720), supports2160 = true)
        assertFalse(ResolutionOption.P1080 in opts)
        assertFalse(ResolutionOption.P2160 in opts)
        assertTrue(ResolutionOption.P480 in opts)
        val uhd = VideoPlanner.availableResolutions(Dimensions(5120, 2880), supports2160 = false)
        assertFalse(ResolutionOption.P2160 in uhd)
        assertTrue(ResolutionOption.P2160 in VideoPlanner.availableResolutions(Dimensions(5120, 2880), supports2160 = true))
    }

    @Test fun customDimensionsAreValidated() {
        assertNull(VideoPlanner.resolutionTarget(fhd, ResolutionOption.CUSTOM, Dimensions(50, 50)))
        assertNull(VideoPlanner.resolutionTarget(fhd, ResolutionOption.CUSTOM, Dimensions(5000, 1000)))
        assertEquals(Dimensions(642, 360), VideoPlanner.resolutionTarget(fhd, ResolutionOption.CUSTOM, Dimensions(641, 360)))
    }

    @Test fun aspectTargets() {
        assertEquals(Dimensions(720, 720), VideoPlanner.aspectTarget(fhd, AspectPreset.R1_1, 720, null))
        assertEquals(Dimensions(1080, 1920), VideoPlanner.aspectTarget(fhd, AspectPreset.R9_16, 1080, null))
        assertEquals(Dimensions(1280, 720), VideoPlanner.aspectTarget(fhd, AspectPreset.R16_9, 720, null))
        assertEquals(Dimensions(720, 900), VideoPlanner.aspectTarget(fhd, AspectPreset.R4_5, 720, null))
        assertEquals(Dimensions(960, 720), VideoPlanner.aspectTarget(fhd, AspectPreset.R4_3, 720, null))
    }

    @Test fun bitrateIsCappedBelowSource() {
        val br = VideoPlanner.videoBitrate(fhd, 30f, VideoPreset.MAXIMUM, null, sourceVideoBitrate = 2_000_000, capAtSource = true)
        assertTrue(br <= 1_800_000)
        val small = VideoPlanner.videoBitrate(Dimensions(854, 480), 30f, VideoPreset.SMALL, null, 0, capAtSource = true)
        assertTrue(small in VideoPlanner.MIN_VIDEO_BITRATE..1_000_000)
    }

    @Test fun estimateMatchesBitrateTimesDuration() {
        val bytes = VideoPlanner.estimateBytes(1_000_000, 128_000, 10_000)
        assertTrue(bytes in 1_400_000L..1_460_000L)
    }
}
