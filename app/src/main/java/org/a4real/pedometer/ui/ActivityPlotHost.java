package org.a4real.pedometer.ui;

import org.a4real.pedometer.models.ActivityChart;
import org.a4real.pedometer.models.ActivityDayChart;

public interface ActivityPlotHost {
    void bindDay(ActivityDayChart chart);
    void bindPeriod(ActivityChart chart);
}
