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

public interface RestoreRecoveryHost {
    void bindRestoreRecovery(Model model, Actions actions);

    interface Actions {
        void onRetry();

        void onRestore();

        void onDiscard();
    }

    final class Model {
        public final String title;
        public final String message;
        public final boolean progressVisible;
        public final boolean retryVisible;
        public final boolean retryEnabled;
        public final boolean restoreVisible;
        public final boolean restoreEnabled;
        public final boolean discardVisible;
        public final boolean discardEnabled;

        public Model(String title, String message, boolean progressVisible,
                     boolean retryVisible, boolean retryEnabled,
                     boolean restoreVisible, boolean restoreEnabled,
                     boolean discardVisible, boolean discardEnabled) {
            this.title = title;
            this.message = message;
            this.progressVisible = progressVisible;
            this.retryVisible = retryVisible;
            this.retryEnabled = retryEnabled;
            this.restoreVisible = restoreVisible;
            this.restoreEnabled = restoreEnabled;
            this.discardVisible = discardVisible;
            this.discardEnabled = discardEnabled;
        }
    }
}
