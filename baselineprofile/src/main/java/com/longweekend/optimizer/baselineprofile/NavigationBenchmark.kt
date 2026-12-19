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
class NavigationBenchmark {
    @get:Rule
    val rule = MacrobenchmarkRule()

    @Test
    fun navigationWithoutProfile() = navigation(CompilationMode.None())

    @Test
    fun navigationWithBaselineProfile() = navigation(CompilationMode.Partial(BaselineProfileMode.Require))

    private fun navigation(compilationMode: CompilationMode) = rule.measureRepeated(
        packageName = PACKAGE_NAME,
        metrics = listOf(FrameTimingMetric()),
        compilationMode = compilationMode,
        iterations = 5,
        setupBlock = {
            startActivityAndWait()
            finishOnboardingIfShown()
            waitForResults()
            device.waitForIdle()
        }
    ) {
        browseApp()
    }
}
