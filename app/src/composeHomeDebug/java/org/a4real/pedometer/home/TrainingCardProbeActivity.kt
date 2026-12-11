package org.a4real.pedometer.home

import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import org.a4real.pedometer.R
import org.a4real.pedometer.adapters.TrainingOverviewAdapter
import org.a4real.pedometer.models.Training

class TrainingCardProbeActivity : AppCompatActivity(), TrainingOverviewAdapter.OnItemClickListener {

    lateinit var probeAdapter: TrainingOverviewAdapter
        private set

    var lastEditTrainingId: Long = -1L
        private set

    var lastEditPosition: Int = -1
        private set

    var lastRemoveTrainingId: Long = -1L
        private set

    var lastRemovePosition: Int = -1
        private set

    private val probeItems: ArrayList<Training> = createProbeItems()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val recyclerView = RecyclerView(this)
        recyclerView.id = R.id.training_overview_list
        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.setHasFixedSize(true)
        setContentView(recyclerView)

        probeAdapter = TrainingOverviewAdapter(probeItems)
        probeAdapter.setOnItemClickListener(this)
        probeAdapter.setRecyclerView(recyclerView)
        recyclerView.adapter = probeAdapter
    }

    override fun onItemClick(view: View?, position: Int) {
        lastEditPosition = position
        lastEditTrainingId = probeItemId(position)
    }

    override fun onEditClick(view: View?, position: Int) {
        lastEditPosition = position
        lastEditTrainingId = probeItemId(position)
    }

    override fun onRemoveClick(view: View?, position: Int) {
        lastRemovePosition = position
        lastRemoveTrainingId = probeItemId(position)
    }

    private fun probeItemId(position: Int): Long {
        return if (position in probeItems.indices) probeItems[position].id else -1L
    }

    private fun createProbeItems(): ArrayList<Training> {
        val startA = 1_700_000_000_000L
        val sessionA = Training().apply {
            id = 9101L
            name = "ProbeAlphaUnique"
            description = "ProbeAlphaDescription"
            steps = 1111.0
            distance = 1111.0
            calories = 111.0
            feeling = 4f
            start = startA
            end = startA + 3_600_000L
        }
        val startB = startA + 172_800_000L
        val sessionB = Training().apply {
            id = 9102L
            name = "ProbeBetaUnique"
            description = "ProbeBetaDescription"
            steps = 2222.0
            distance = 2222.0
            calories = 222.0
            feeling = 2f
            start = startB
            end = startB + 1_800_000L
        }
        val startC = startA + 345_600_000L
        val sessionC = Training().apply {
            id = 9103L
            name = "ProbeGammaUnique"
            description = "ProbeGammaDescription"
            steps = 3333.0
            distance = 3333.0
            calories = 333.0
            feeling = 5f
            start = startC
            end = startC + 8_100_000L
        }
        val monthHeadline = Training().apply {
            name = "ProbeMonth 2023"
            viewType = TrainingOverviewAdapter.VIEW_TYPE_MONTH_HEADLINE
        }
        val summary = Training().apply {
            steps = 6666.0
            distance = 6666.0
            calories = 666.0
            start = startA
            end = startA + 13_500_000L
            viewType = TrainingOverviewAdapter.VIEW_TYPE_SUMMARY
        }
        return arrayListOf(summary, monthHeadline, sessionA, sessionB, sessionC)
    }
}
