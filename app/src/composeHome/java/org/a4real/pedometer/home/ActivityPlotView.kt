package org.a4real.pedometer.home

import android.content.Context
import android.util.AttributeSet
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.AbstractComposeView
import org.a4real.pedometer.models.ActivityChart
import org.a4real.pedometer.models.ActivityDayChart
import org.a4real.pedometer.ui.ActivityPlotHost

class ActivityPlotView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : AbstractComposeView(context, attrs), ActivityPlotHost {
    private val binding = mutableStateOf<Pair<Long, Any>?>(null)
    private var revision = 0L

    override fun bindDay(chart: ActivityDayChart) {
        binding.value = Pair(++revision, chart)
    }

    override fun bindPeriod(chart: ActivityChart) {
        binding.value = Pair(++revision, chart)
    }

    @Composable
    override fun Content() {
        binding.value?.let { current ->
            key(current.first) {
                when (val chart = current.second) {
                    is ActivityDayChart -> DayActivityPlot(chart)
                    is ActivityChart -> PeriodActivityPlot(chart)
                }
            }
        }
    }
}
