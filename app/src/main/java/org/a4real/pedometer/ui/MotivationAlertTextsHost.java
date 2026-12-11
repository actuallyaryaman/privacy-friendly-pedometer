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
 * Opt-in host for the motivation alert texts body. Implemented only by variants
 * that provide the Compose view; the baseline layout has no implementation.
 */
public interface MotivationAlertTextsHost {
    void bindMotivationAlertTexts(Binding binding);

    void showMotivationDialog(DialogBinding binding);

    interface Actions {
        void onAddClicked();

        void onItemClicked(int position);

        void onEditClicked(int position);

        void onRemoveClicked(int position);

        boolean onSaveMotivationText(int initialPosition, String originalText, String text);
    }

    final class DialogBinding {
        public final long dialogToken;
        public final int initialPosition;
        public final String initialText;

        public DialogBinding(long dialogToken, int initialPosition, String initialText) {
            this.dialogToken = dialogToken;
            this.initialPosition = initialPosition;
            this.initialText = initialText;
        }
    }

    final class Binding {
        public final List<String> entries;
        public final Actions actions;

        public Binding(List<String> entries, Actions actions) {
            this.entries = entries;
            this.actions = actions;
        }
    }
}
