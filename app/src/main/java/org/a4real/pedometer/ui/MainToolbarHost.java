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
 * Opt-in host for the main activity toolbar title and pause/continue control.
 * Implemented only by variants that provide the Compose view; the baseline
 * layout has no implementation.
 */
public interface MainToolbarHost {
    void bindMainToolbar(Binding binding);

    interface Actions {
        void onPauseClicked();

        void onContinueClicked();
    }

    final class Binding {
        public final String title;
        public final boolean trackingEnabled;
        public final Actions actions;

        public Binding(String title, boolean trackingEnabled, Actions actions) {
            this.title = title;
            this.trackingEnabled = trackingEnabled;
            this.actions = actions;
        }
    }
}
