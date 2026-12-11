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
package org.a4real.pedometer.activities;

import android.os.Bundle;
import android.view.View;
import android.widget.ExpandableListView;

import org.a4real.pedometer.R;
import org.a4real.pedometer.helpers.ExpandableListAdapter;
import org.a4real.pedometer.helpers.HelpDataDump;
import org.a4real.pedometer.ui.HelpHost;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * @author Karola Marky
 * @version 20160616
 */

public class HelpActivity extends BaseActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_help);

        HelpDataDump helpDataDump = new HelpDataDump(this);
        LinkedHashMap<String, List<String>> expandableListDetail = helpDataDump.getDataGeneral();

        View helpContainer = findViewById(R.id.helpContentContainer);
        if (helpContainer instanceof HelpHost) {
            List<HelpHost.Entry> entries = new ArrayList<>();
            for (Map.Entry<String, List<String>> entry : expandableListDetail.entrySet()) {
                entries.add(new HelpHost.Entry(entry.getKey(), entry.getValue()));
            }
            ((HelpHost) helpContainer).bindHelp(new HelpHost.Binding(entries));
            overridePendingTransition(0, 0);
            return;
        }

        ExpandableListAdapter expandableListAdapter;
        ExpandableListView generalExpandableListView = (ExpandableListView) findViewById(R.id.generalExpandableListView);

        List<String> expandableListTitleGeneral = new ArrayList<String>(expandableListDetail.keySet());
        expandableListAdapter = new ExpandableListAdapter(this, expandableListTitleGeneral, expandableListDetail);
        generalExpandableListView.setAdapter(expandableListAdapter);

        overridePendingTransition(0, 0);
    }

    @Override
    protected int getNavigationDrawerID() {
        return R.id.menu_help;
    }
}
