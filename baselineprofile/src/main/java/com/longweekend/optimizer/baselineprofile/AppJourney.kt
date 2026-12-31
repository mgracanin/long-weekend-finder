package com.longweekend.optimizer.baselineprofile

import android.os.SystemClock
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.StaleObjectException
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import java.time.Year
import java.util.regex.Pattern

// Only the two performance variants use this ID. Never reset a developer's installed app.
const val PACKAGE_NAME = "com.longweekend.optimizer.performance"

private const val TIMEOUT_MS = 10_000L
private fun label(vararg texts: String): Pattern =
    Pattern.compile(texts.joinToString("|") { Pattern.quote(it) })

private val skip = label("Skip", "Preskoči")
private val start = label("Find my first break", "Pronađi moj prvi odmor")
private val explore = label("Explore all breaks", "Otkrij sve prijedloge", "Continue to Discover", "Nastavi na Otkrij")
private val options = Pattern.compile("""See (?:all )?\d+ options?|Prikaži (?:(?:sva|svih) )?\d+ prijedloga?""")
private val viewPlan = label("View plan", "Pogledaj plan")
private val ready = label(
    "View plan", "Pogledaj plan", "Tips", "Savjeti",
    "Time to plan next year", "Vrijeme je za planiranje sljedeće godine"
)
private val leastLeave = label("Least leave", "Manje dana")
private val holidays = label("Holidays", "Blagdani")
private val settings = label("Settings", "Postavke")
private val saved = label("Saved", "Spremljeno")
private val filters = Pattern.compile("Up to .* of leave.*|Najviše .* godišnjeg odmora.*")
private val applyFilters = label("Apply filters", "Primijeni filtre")
private val nextPick = label("Next recommendation", "Sljedeći prijedlog")
private val bookmarkPick = label("Save plan", "Spremi plan", "Remove from saved", "Ukloni iz spremljenih planova")
private fun position(page: Int) = By.desc(Pattern.compile(
    """(?:Recommendation $page of|Prijedlog $page od) [2-4]\. .+"""
))
private val savePick = label("Save plan", "Spremi plan")
private val removePick = label("Remove from saved", "Ukloni iz spremljenih planova")

private fun UiDevice.requireNode(selector: BySelector): UiObject2 =
    checkNotNull(wait(Until.findObject(selector), TIMEOUT_MS)) { "Missing $selector in $currentPackageName" }

private fun UiDevice.tap(selector: BySelector) {
    requireNode(selector).click()
    waitForIdle(500)
}

// Compose changes the button label midway through a page animation, while
// OnboardingScreen still ignores clicks. Retry only if the same button remains.
private fun UiDevice.advancePage(button: Pattern, destination: Pattern) {
    tap(By.text(button))
    if (!wait(Until.hasObject(By.text(destination)), 2_000L)) {
        findObject(By.text(button))?.click()
        requireNode(By.text(destination))
    }
}

fun MacrobenchmarkScope.finishOnboardingIfShown() {
    device.requireNode(By.text(label("Skip", "Preskoči", "Holidays", "Blagdani")))
    if (device.hasObject(By.text(skip))) {
        device.tap(By.text(skip))
        device.advancePage(start, explore)
        // The recommendation and Discover both have a "View plan" button.
        device.advancePage(explore, holidays)
    }
    device.requireNode(By.text(holidays))
}

fun MacrobenchmarkScope.waitForResults() {
    device.requireNode(By.text(ready))
}

private fun UiDevice.chooseYear(year: Int, target: Int) {
    tap(By.text(year.toString()))
    tap(By.text(target.toString()))
    requireNode(By.text(target.toString()))
    requireNode(By.desc(settings))
    requireNode(By.text(ready))
    waitForIdle()
}

private fun UiDevice.leaveLimit(days: Int) {
    tap(By.desc(filters))
    tapStable(By.text(label("$days days", "$days dana")))
    tap(By.text(applyFilters))
    check(wait(Until.gone(By.text(applyFilters)), TIMEOUT_MS))
    requireNode(By.desc(Pattern.compile("Up to $days days.*|Najviše $days dana.*")))
    requireNode(By.text(ready))
}

// Compose can replace a node between lookup and reading its bounds during navigation.
// A stale read is not a tap. Re-query on the next sample without repeating the action.
private fun UiDevice.visibleTargets(selector: BySelector) = findObjects(selector).mapNotNull {
    try {
        it.visibleBounds.takeUnless { bounds -> bounds.isEmpty }
    } catch (_: StaleObjectException) {
        null
    }
}

// A pager can update its controls before accessibility bounds settle. Locate
// the visible target twice and issue exactly one tap, even for toggles.
private fun UiDevice.tapStable(selector: BySelector) {
    val deadline = SystemClock.uptimeMillis() + TIMEOUT_MS
    while (SystemClock.uptimeMillis() < deadline) {
        val bounds = visibleTargets(selector).maxByOrNull { it.width() }
        SystemClock.sleep(150)
        if (bounds != null && !bounds.isEmpty && bounds in visibleTargets(selector)) {
            click(bounds.centerX(), bounds.centerY())
            waitForIdle(500)
            return
        }
    }
    error("No stationary $selector in $currentPackageName")
}

internal fun MacrobenchmarkScope.prepareCarousel(): CarouselGestures {
    val year = Year.now().value
    waitForResults()
    if (!device.hasObject(By.text((year + 1).toString()))) device.chooseYear(year, year + 1)
    device.requireNode(By.desc(nextPick).enabled(true))
    device.requireNode(position(1))
    // Both pages occupy the same viewport. Read coordinates once, outside the timed gestures.
    val plan = device.requireNode(By.text(viewPlan)).visibleBounds
    val bookmark = device.requireNode(By.desc(bookmarkPick)).visibleBounds
    return CarouselGestures(device, (plan.centerY() + bookmark.centerY()) / 2)
}

internal class CarouselGestures(private val device: UiDevice, private val y: Int) {
    private val left = device.displayWidth / 5
    private val right = device.displayWidth - left

    fun forward() = move(right, left, 2)

    fun roundTrip() {
        forward()
        move(left, right, 1)
    }

    private fun move(from: Int, to: Int, page: Int) {
        check(device.swipe(from, y, to, y, 35))
        device.requireNode(position(page))
        device.waitForIdle(500)
    }
}

/** Exercise horizontal gestures and restore the clean test package's defaults. */
fun MacrobenchmarkScope.browseDiscover() = with(device) {
    val year = Year.now().value
    prepareCarousel().roundTrip()
    requireNode(By.text(label("LONGEST BREAK", "NAJVIŠE SLOBODNIH DANA")))
    tapStable(By.desc(savePick))
    requireNode(By.desc(removePick))
    tapStable(By.text(viewPlan))
    requireNode(By.text(label("Plan details", "Detalji plana")))
    pressBack()
    tapStable(By.desc(removePick))
    requireNode(By.desc(savePick))
    leaveLimit(3)
    leaveLimit(5)
    chooseYear(year + 1, year)
}

/** A short swipe keeps the same gesture usable on small screens and short result lists. */
private fun UiDevice.scrollAndReturn() {
    val x = displayWidth / 2
    val top = displayHeight / 4
    val bottom = displayHeight * 3 / 4
    swipe(x, bottom, x, top, 36)
    waitForIdle(500)
    swipe(x, top, x, bottom, 24)
    waitForIdle(500)
}

// A returning fling can leave the first matching button clipped or still moving.
// Check the target itself before injecting a single tap into the results list.
private fun UiDevice.openPlanAfterScroll() {
    val deadline = SystemClock.uptimeMillis() + TIMEOUT_MS
    val selector = By.text(viewPlan)
    while (SystemClock.uptimeMillis() < deadline) {
        val bounds = visibleTargets(selector).maxByOrNull { it.height() }
        if (bounds != null && !bounds.isEmpty) {
            SystemClock.sleep(250)
            if (bounds in visibleTargets(selector)) {
                click(bounds.centerX(), bounds.centerY())
                requireNode(By.text(label("Plan details", "Detalji plana")))
                return
            }
        } else {
            SystemClock.sleep(100)
        }
    }
    error("No stationary View plan button in $currentPackageName")
}

fun MacrobenchmarkScope.browseApp() = with(device) {
    waitForResults()
    // The current year can run out of future breaks in December.
    if (!hasObject(By.text(viewPlan))) {
        val year = Year.now().value
        tap(By.text(year.toString()))
        tap(By.text((year + 1).toString()))
        requireNode(By.text(viewPlan))
    }
    // On smaller screens the number of options is below the fold.
    for (attempt in 1..4) {
        if (wait(Until.hasObject(By.text(options)), 1_000L) &&
            visibleTargets(By.text(options)).any { it.bottom < displayHeight * 9 / 10 }
        ) break
        swipe(displayWidth / 2, displayHeight * 3 / 4, displayWidth / 2, displayHeight / 2, 36)
        waitForIdle(500)
    }
    tapStable(By.text(options))
    requireNode(By.text(leastLeave))
    scrollAndReturn()
    openPlanAfterScroll()
    scrollAndReturn()
    pressBack()
    requireNode(By.text(leastLeave))
    pressBack()
    requireNode(By.text(options))

    tap(By.text(holidays))
    requireNode(By.text(label("List", "Popis")))
    scrollAndReturn()
    tap(By.text(saved))
    requireNode(By.text(label("No saved plans yet", "Još nema spremljenih planova")))
    tap(By.desc(settings))
    requireNode(By.text(label("Days per plan", "Dana po planu")))
    scrollAndReturn()
    pressBack()
    tap(By.text(label("Discover", "Otkrij")))
    requireNode(By.text(options))
    scrollAndReturn()
    waitForResults()
}
