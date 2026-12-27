package com.longweekend.optimizer.baselineprofile

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DiscoverBenchmark {
    @get:Rule
    val rule = MacrobenchmarkRule()

    @Test
    fun discoverWithoutProfile() = discover(CompilationMode.None())

    @Test
    fun discoverWithBaselineProfile() = discover(CompilationMode.Partial(BaselineProfileMode.Require))

    private fun discover(mode: CompilationMode) = rule.measureRepeated(
        packageName = PACKAGE_NAME,
        metrics = listOf(FrameTimingMetric()),
        compilationMode = mode,
        iterations = 5,
        setupBlock = {
            startActivityAndWait()
            finishOnboardingIfShown()
            waitForResults()
            device.waitForIdle()
        }
    ) {
        browseDiscover()
    }
}
