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

import java.util.List;

/**
 * Opt-in host for the walking-mode management body. Implemented only by variants that
 * provide the Compose view; the baseline layout has no implementation.
 */
public interface WalkingModesHost {
    void bindWalkingModes(Binding binding);

    void showWalkingModeDialog(DialogBinding binding);

    interface Actions {
        void onAddClicked();

        void onItemClicked(long walkingModeId);

        void onSetActiveClicked(long walkingModeId);

        void onLearnClicked(long walkingModeId);

        void onEditClicked(long walkingModeId);

        void onRemoveClicked(long walkingModeId);

        boolean onSaveWalkingMode(long walkingModeId, String name, String stepLengthText);
    }

    final class DialogBinding {
        public final long dialogToken;
        public final long walkingModeId;
        public final String initialName;
        public final String initialStepLengthText;

        public DialogBinding(long dialogToken, long walkingModeId, String initialName, String initialStepLengthText) {
            this.dialogToken = dialogToken;
            this.walkingModeId = walkingModeId;
            this.initialName = initialName;
            this.initialStepLengthText = initialStepLengthText;
        }
    }

    final class Entry {
        public final long id;
        public final String nameText;
        public final String stepLengthText;
        public final boolean active;

        public Entry(long id, String nameText, String stepLengthText, boolean active) {
            this.id = id;
            this.nameText = nameText;
            this.stepLengthText = stepLengthText;
            this.active = active;
        }
    }

    final class Binding {
        public final List<Entry> entries;
        public final Actions actions;

        public Binding(List<Entry> entries, Actions actions) {
            this.entries = entries;
            this.actions = actions;
        }
    }
}
