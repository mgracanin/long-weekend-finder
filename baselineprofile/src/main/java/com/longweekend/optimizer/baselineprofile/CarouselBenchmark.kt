package com.longweekend.optimizer.baselineprofile

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Trace gestures only. Resetting gfxinfo just before input can stall the first few frames. */
@RunWith(AndroidJUnit4::class)
class CarouselBenchmark {
    @get:Rule val rule = MacrobenchmarkRule()
    private lateinit var carousel: CarouselGestures

    @Test fun firstSwipe() = measure(warm = false)

    @Test fun subsequentSwipes() = measure(warm = true)

    private fun measure(warm: Boolean) = rule.measureRepeated(
        packageName = PACKAGE_NAME,
        metrics = listOf(FrameTimingMetric()),
        compilationMode = CompilationMode.Partial(BaselineProfileMode.Require),
        iterations = 5,
        setupBlock = {
            killProcess()
            startActivityAndWait()
            finishOnboardingIfShown()
            waitForResults()
            carousel = prepareCarousel()
            if (warm) carousel.roundTrip()
        }
    ) {
        if (warm) {
            repeat(2) { carousel.roundTrip() }
        } else {
            carousel.forward()
        }
    }
}
