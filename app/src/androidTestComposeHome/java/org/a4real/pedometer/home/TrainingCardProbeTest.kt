package org.a4real.pedometer.home

import android.content.Context
import android.graphics.Rect
import android.os.SystemClock
import android.view.MotionEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import org.a4real.pedometer.R
import org.a4real.pedometer.adapters.TrainingOverviewAdapter
import org.a4real.pedometer.utils.UnitHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class TrainingCardProbeTest {

    @Test
    fun summaryAndSessionsArePopulated() {
        ActivityScenario.launch(TrainingCardProbeActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertEquals(5, activity.probeAdapter.itemCount)
                assertEquals(
                    TrainingOverviewAdapter.VIEW_TYPE_SUMMARY,
                    activity.probeAdapter.getItemViewType(0),
                )
                assertEquals(
                    TrainingOverviewAdapter.VIEW_TYPE_MONTH_HEADLINE,
                    activity.probeAdapter.getItemViewType(1),
                )
                assertEquals(
                    TrainingOverviewAdapter.VIEW_TYPE_TRAINING_SESSION,
                    activity.probeAdapter.getItemViewType(2),
                )
            }

            val context = ApplicationProvider.getApplicationContext<Context>()
            val expectedDistance = UnitHelper.formatKilometers(
                UnitHelper.metersToKilometers(6666.0),
                context,
            )
            val expectedCalories = UnitHelper.formatCalories(666.0, context)
            val expectedSince = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
                .format(Date(1_700_000_000_000L))

            waitForVisibleText("6666")
            waitForVisibleText(expectedDistance.value)
            waitForVisibleText(expectedDistance.unit)
            waitForVisibleText(expectedCalories.value)
            waitForVisibleText("03:45")
            waitForVisibleText(expectedSince)
            waitForVisibleText("ProbeMonth 2023")
            waitForVisibleText("ProbeAlphaUnique")
            waitForVisibleText("1111")

            scrollListTo(scenario, 4)
            waitForVisibleText("ProbeGammaUnique")
            waitForVisibleText("3333")
        }
    }

    @Test
    fun expandCollapseAndRecyclingKeepStatePerPosition() {
        ActivityScenario.launch(TrainingCardProbeActivity::class.java).use { scenario ->
            clickNode(waitForVisibleText("ProbeAlphaUnique"))
            waitForVisibleText("ProbeAlphaDescription")

            clickNode(waitForVisibleText("ProbeAlphaUnique"))
            waitForAbsentText("ProbeAlphaDescription")

            clickNode(waitForVisibleText("ProbeAlphaUnique"))
            waitForVisibleText("ProbeAlphaDescription")
            scrollListTo(scenario, 4)
            waitForAbsentText("ProbeGammaDescription")
            waitForVisibleText("ProbeGammaUnique")

            scrollListTo(scenario, 2)
            waitForVisibleText("ProbeAlphaUnique")
        }
    }

    @Test
    fun editAndRemoveRouteToCorrectFixtureRecord() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val menuDescription = context.getString(R.string.training_card_a11y_menu)
        val editLabel = context.getString(R.string.edit)
        val deleteLabel = context.getString(R.string.delete)
        ActivityScenario.launch(TrainingCardProbeActivity::class.java).use { scenario ->
            scrollListTo(scenario, 3)
            clickNode(waitForVisibleText("ProbeBetaUnique"))
            waitForVisibleText("ProbeBetaDescription")

            clickNode(waitForVisibleDescription(menuDescription))
            clickNode(waitForVisibleText(editLabel))
            scenario.onActivity { activity ->
                assertEquals(3, activity.lastEditPosition)
                assertEquals(9102L, activity.lastEditTrainingId)
            }

            clickNode(waitForVisibleDescription(menuDescription))
            clickNode(waitForVisibleText(deleteLabel))
            scenario.onActivity { activity ->
                assertEquals(3, activity.lastRemovePosition)
                assertEquals(9102L, activity.lastRemoveTrainingId)
                assertEquals(5, activity.probeAdapter.itemCount)
            }
            waitForVisibleText("ProbeBetaUnique")
        }
    }

    private fun scrollListTo(scenario: ActivityScenario<TrainingCardProbeActivity>, position: Int) {
        scenario.onActivity { activity ->
            activity.findViewById<RecyclerView>(R.id.training_overview_list).scrollToPosition(position)
        }
    }

    private fun waitForVisibleText(text: String): AccessibilityNodeInfo {
        return waitForNode("text=$text") { node ->
            node.text?.toString() == text || node.contentDescription?.toString() == text
        }
    }

    private fun waitForVisibleDescription(description: String): AccessibilityNodeInfo {
        return waitForNode("contentDescription=$description") { node ->
            node.contentDescription?.toString() == description
        }
    }

    private fun waitForAbsentText(text: String) {
        val deadline = SystemClock.uptimeMillis() + TIMEOUT_MS
        while (SystemClock.uptimeMillis() < deadline) {
            val found = findVisibleNode(matches = { node ->
                node.text?.toString() == text || node.contentDescription?.toString() == text
            })
            if (found == null) {
                return
            }
            Thread.sleep(POLL_MS)
        }
        fail("Text still visible after timeout: $text")
    }

    private fun waitForNode(
        description: String,
        matches: (AccessibilityNodeInfo) -> Boolean,
    ): AccessibilityNodeInfo {
        val deadline = SystemClock.uptimeMillis() + TIMEOUT_MS
        var dump = ""
        while (SystemClock.uptimeMillis() < deadline) {
            val found = findVisibleNode(matches) { texts ->
                dump = texts.joinToString(" | ")
            }
            if (found != null) {
                return found
            }
            Thread.sleep(POLL_MS)
        }
        throw AssertionError("Timed out waiting for $description. Visible nodes: $dump")
    }

    private fun findVisibleNode(
        matches: (AccessibilityNodeInfo) -> Boolean,
        onCollect: ((List<String>) -> Unit)? = null,
    ): AccessibilityNodeInfo? {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val root = instrumentation.uiAutomation.rootInActiveWindow ?: return null
        if (root.packageName?.toString() != instrumentation.targetContext.packageName) {
            return null
        }
        val collected = mutableListOf<String>()
        val found = findNode(root, matches, collected)
        onCollect?.invoke(collected)
        return found
    }

    private fun findNode(
        node: AccessibilityNodeInfo,
        matches: (AccessibilityNodeInfo) -> Boolean,
        collected: MutableList<String>,
    ): AccessibilityNodeInfo? {
        node.text?.toString()?.takeIf { it.isNotEmpty() }?.let { collected.add("text:$it") }
        node.contentDescription?.toString()?.takeIf { it.isNotEmpty() }
            ?.let { collected.add("desc:$it") }
        if (node.isVisibleToUser && matches(node)) {
            return node
        }
        for (index in 0 until node.childCount) {
            val child = node.getChild(index) ?: continue
            val found = findNode(child, matches, collected)
            if (found != null) {
                return found
            }
        }
        return null
    }

    private fun clickNode(node: AccessibilityNodeInfo) {
        var current: AccessibilityNodeInfo? = node
        while (current != null) {
            if (current.isClickable && current.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                return
            }
            current = current.parent
        }
        val bounds = Rect()
        node.getBoundsInScreen(bounds)
        if (bounds.isEmpty) {
            fail("Node has no bounds and no clickable ancestor: $node")
        }
        val centerX = bounds.centerX().toFloat()
        val centerY = bounds.centerY().toFloat()
        val uiAutomation = InstrumentationRegistry.getInstrumentation().uiAutomation
        val downTime = SystemClock.uptimeMillis()
        val down = MotionEvent.obtain(downTime, downTime, MotionEvent.ACTION_DOWN, centerX, centerY, 0)
        val up = MotionEvent.obtain(downTime, SystemClock.uptimeMillis(), MotionEvent.ACTION_UP, centerX, centerY, 0)
        try {
            uiAutomation.injectInputEvent(down, true)
            uiAutomation.injectInputEvent(up, true)
        } finally {
            down.recycle()
            up.recycle()
        }
    }

    private companion object {
        const val TIMEOUT_MS = 10_000L
        const val POLL_MS = 100L
    }
}
