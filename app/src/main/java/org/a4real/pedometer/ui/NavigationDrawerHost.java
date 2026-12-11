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

import android.graphics.Bitmap;

import java.util.List;

/**
 * Opt-in host for the main navigation drawer content. Implemented only by variants
 * that provide the Compose view; the baseline layout has no implementation.
 */
public interface NavigationDrawerHost {
    void bindNavigationDrawer(Binding binding);

    interface Actions {
        void onItemClicked(int itemId);
    }

    final class Entry {
        public final int itemId;
        public final String title;
        public final Bitmap icon;
        public final int groupId;

        public Entry(int itemId, String title, Bitmap icon, int groupId) {
            this.itemId = itemId;
            this.title = title;
            this.icon = icon;
            this.groupId = groupId;
        }
    }

    final class Binding {
        public final List<Entry> entries;
        public final int selectedItemId;
        public final Actions actions;

        public Binding(List<Entry> entries, int selectedItemId, Actions actions) {
            this.entries = entries;
            this.selectedItemId = selectedItemId;
            this.actions = actions;
        }
    }
}
