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

/**
 * Opt-in host for a training history card. Implemented only by variants that
 * provide the Compose view; the baseline layout has no implementation.
 */
public interface TrainingCardHost {
    void bindTrainingCard(Binding binding);

    interface Actions {
        void onCardClicked();

        void onMenuClicked();
    }

    final class Binding {
        public final String title;
        public final String description;
        public final String dateText;
        public final String stepsText;
        public final String distanceValue;
        public final String distanceUnit;
        public final String caloriesValue;
        public final String caloriesUnit;
        public final String durationText;
        public final float feeling;
        public final boolean expanded;
        public final Actions actions;

        public Binding(String title, String description, String dateText,
                       String stepsText, String distanceValue, String distanceUnit,
                       String caloriesValue, String caloriesUnit, String durationText,
                       float feeling, boolean expanded, Actions actions) {
            this.title = title;
            this.description = description;
            this.dateText = dateText;
            this.stepsText = stepsText;
            this.distanceValue = distanceValue;
            this.distanceUnit = distanceUnit;
            this.caloriesValue = caloriesValue;
            this.caloriesUnit = caloriesUnit;
            this.durationText = durationText;
            this.feeling = feeling;
            this.expanded = expanded;
            this.actions = actions;
        }
    }
}
