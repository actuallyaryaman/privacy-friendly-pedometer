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
 * Opt-in host for training overview summary, month headline, empty state and start
 * affordance. Implemented only by variants that provide the Compose view; the
 * baseline layouts have no implementation.
 */
public interface TrainingOverviewHost {
    void bindSummary(SummaryBinding binding);

    void bindMonthHeadline(String headline);

    void bindEmptyState(boolean empty);

    void bindStartAffordance(Actions actions);

    void showTrainingEditor(DialogBinding binding);

    interface Actions {
        void onStartTrainingClicked();

        boolean onSaveTraining(long trainingId, String name, String description, float feeling);
    }

    final class DialogBinding {
        public final long dialogToken;
        public final long trainingId;
        public final String initialName;
        public final String initialDescription;
        public final float initialFeeling;

        public DialogBinding(long dialogToken, long trainingId, String initialName,
                             String initialDescription, float initialFeeling) {
            this.dialogToken = dialogToken;
            this.trainingId = trainingId;
            this.initialName = initialName;
            this.initialDescription = initialDescription;
            this.initialFeeling = initialFeeling;
        }
    }

    final class SummaryBinding {
        public final String stepsText;
        public final String sinceText;
        public final String distanceValue;
        public final String distanceUnit;
        public final String caloriesValue;
        public final String caloriesUnit;
        public final String durationText;

        public SummaryBinding(String stepsText, String sinceText, String distanceValue, String distanceUnit,
                              String caloriesValue, String caloriesUnit, String durationText) {
            this.stepsText = stepsText;
            this.sinceText = sinceText;
            this.distanceValue = distanceValue;
            this.distanceUnit = distanceUnit;
            this.caloriesValue = caloriesValue;
            this.caloriesUnit = caloriesUnit;
            this.durationText = durationText;
        }
    }
}
