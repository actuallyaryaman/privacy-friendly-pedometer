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
 * Opt-in host for the first-run tutorial body. Implemented only by variants that
 * provide the Compose view; the baseline layout has no implementation.
 */
public interface TutorialHost {
    void bindTutorial(Binding binding);

    void showPage(int page);

    interface Actions {
        void onHomeClicked();

        void onPreferencesClicked();

        void onSensorsSlideShown();
    }

    final class Binding {
        public final int[] slideLayoutRes;
        public final String sensorText;
        public final Actions actions;

        public Binding(int[] slideLayoutRes, String sensorText, Actions actions) {
            this.slideLayoutRes = slideLayoutRes;
            this.sensorText = sensorText;
            this.actions = actions;
        }
    }
}
