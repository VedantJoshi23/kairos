package io.github.vedantjoshi23.kairos.benchmark

import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Cold start of the minified release build, timed to the first frame (STD-PERFORMANCE: cold
 * start to interactive map at most 2.0 s on a mid-range device; UX-BRIEF 2.3: the splash ends by
 * 1000 ms). The numbers land in the run's benchmarkData.json; tools/check_startup_benchmark.py
 * reads them and gates on a generous bound, because emulator timings are not device timings.
 */
@RunWith(AndroidJUnit4::class)
class StartupBenchmark {
    @get:Rule val rule = MacrobenchmarkRule()

    @Test fun coldStart() = rule.measureRepeated(
        packageName = "io.github.vedantjoshi23.kairos",
        metrics = listOf(StartupTimingMetric()),
        compilationMode = CompilationMode.DEFAULT,
        startupMode = StartupMode.COLD,
        iterations = 8,
    ) {
        pressHome()
        startActivityAndWait()
    }
}
