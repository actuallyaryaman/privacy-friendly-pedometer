/*
    Privacy Friendly Pedometer is licensed under the GPLv3.
    Copyright (C) 2017  Tobias Neidig

    This program is free software: you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation, either version 3 of the License, or
    (at your option) any later version.

    This program is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program. If not, see <http://www.gnu.org/licenses/>.
*/
package org.a4real.pedometer.ui;

import android.view.Menu;

/**
 * Opt-in host for the Day summary content. Implemented only by variants that
 * provide the Compose view; the baseline layout has no implementation.
 */
public interface StepsTrailHost {
    void bindStepsTrail(Binding binding);

    interface Actions {
        void onPreviousClicked();

        void onNextClicked();

        void onDateClicked();

        void inflateWalkingModeMenu(Menu menu);

        void onWalkingModeClicked(int itemId);
    }

    final class Binding {
        public final String title;
        public final int steps;
        public final Integer goal;
        public final double distanceMeters;
        public final int calories;
        public final Float speedMetersPerSecond;
        public final boolean hasPrevious;
        public final boolean hasNext;
        public final Actions actions;

        public Binding(String title, int steps, Integer goal, double distanceMeters,
                       int calories, Float speedMetersPerSecond,
                       boolean hasPrevious, boolean hasNext, Actions actions) {
            this.title = title;
            this.steps = steps;
            this.goal = goal;
            this.distanceMeters = distanceMeters;
            this.calories = calories;
            this.speedMetersPerSecond = speedMetersPerSecond;
            this.hasPrevious = hasPrevious;
            this.hasNext = hasNext;
            this.actions = actions;
        }
    }
}
