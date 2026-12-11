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

public interface TrainingSessionHost {
    void bindTrainingSession(Binding binding);

    interface Actions {
        void onFinish();
    }

    final class Binding {
        public final String steps;
        public final String duration;
        public final String distanceValue;
        public final String distanceUnit;
        public final String caloriesValue;
        public final String caloriesUnit;
        public final String velocityValue;
        public final String velocityUnit;
        public final Actions actions;

        public Binding(String steps, String duration,
                       String distanceValue, String distanceUnit,
                       String caloriesValue, String caloriesUnit,
                       String velocityValue, String velocityUnit,
                       Actions actions) {
            this.steps = steps;
            this.duration = duration;
            this.distanceValue = distanceValue;
            this.distanceUnit = distanceUnit;
            this.caloriesValue = caloriesValue;
            this.caloriesUnit = caloriesUnit;
            this.velocityValue = velocityValue;
            this.velocityUnit = velocityUnit;
            this.actions = actions;
        }
    }
}
