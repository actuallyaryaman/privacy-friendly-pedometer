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
 * Opt-in host for the distance measurement body. Implemented only by variants that
 * provide the Compose view; the baseline layout has no implementation.
 */
public interface DistanceMeasurementHost {
    void bindDistanceMeasurement(Binding binding);

    interface Actions {
        void onStartClicked();

        void onStopClicked();
    }

    final class Binding {
        public final String distanceValue;
        public final String distanceUnit;
        public final boolean measuring;
        public final boolean starting;
        public final boolean detectorConnected;
        public final Actions actions;

        public Binding(String distanceValue, String distanceUnit, boolean measuring,
                       boolean starting, boolean detectorConnected, Actions actions) {
            this.distanceValue = distanceValue;
            this.distanceUnit = distanceUnit;
            this.measuring = measuring;
            this.starting = starting;
            this.detectorConnected = detectorConnected;
            this.actions = actions;
        }
    }
}
