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

import android.os.Bundle;

import java.util.List;

public interface SettingsLandingHost {
    void hostCreate(Bundle savedInstanceState);

    void hostStart();

    void hostResume();

    void hostPause();

    void hostStop();

    void hostSaveInstanceState(Bundle outState);

    void hostDestroy();

    void bindSettingsLanding(Model model, Actions actions);

    interface Actions {
        void onHeaderSelected(int index);
    }

    final class Item {
        public final String title;
        public final String summary;
        public final int iconRes;

        public Item(String title, String summary, int iconRes) {
            this.title = title;
            this.summary = summary;
            this.iconRes = iconRes;
        }
    }

    final class Model {
        public final List<Item> items;

        public Model(List<Item> items) {
            this.items = items;
        }
    }
}
