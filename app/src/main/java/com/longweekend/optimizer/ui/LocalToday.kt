package com.longweekend.optimizer.ui

import androidx.compose.runtime.compositionLocalOf
import java.time.LocalDate

/** The same local day used to calculate available breaks, including after an overnight resume. */
internal val LocalToday = compositionLocalOf { LocalDate.now() }
