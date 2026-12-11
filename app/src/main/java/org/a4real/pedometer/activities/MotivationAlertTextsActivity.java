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

import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.preference.PreferenceManager;
import android.util.Log;
import android.view.View;
import android.widget.EditText;
import android.widget.RelativeLayout;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.floatingactionbutton.FloatingActionButton;

import org.a4real.pedometer.R;
import org.a4real.pedometer.adapters.MotivationAlertTextsAdapter;
import org.a4real.pedometer.ui.MotivationAlertTextsHost;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * This activity allows the user to manage the motivation texts.
 *
 * @author Tobias Neidig
 * @version 20160724
 */

public class MotivationAlertTextsActivity extends AppCompatActivity implements MotivationAlertTextsAdapter.OnItemClickListener {
    public static final String LOG_CLASS = MotivationAlertTextsActivity.class.getName();

    private MotivationAlertTextsAdapter mAdapter;
    private RelativeLayout mEmptyView;
    private MotivationAlertTextsHost mMotivationAlertTextsHost;
    private long mMotivationDialogToken;

    private final MotivationAlertTextsHost.Actions mMotivationAlertTextsActions = new MotivationAlertTextsHost.Actions() {
        @Override
        public void onAddClicked() {
            showEditDialog(null);
        }

        @Override
        public void onItemClicked(int position) {
            if (motivationTextAt(position) != null) {
                showEditDialog(position);
            } else {
                showMotivationAlertTexts();
            }
        }

        @Override
        public void onEditClicked(int position) {
            if (motivationTextAt(position) != null) {
                showEditDialog(position);
            } else {
                showMotivationAlertTexts();
            }
        }

        @Override
        public void onRemoveClicked(int position) {
            removeText(position);
        }

        @Override
        public boolean onSaveMotivationText(int initialPosition, String originalText, String text) {
            return saveMotivationText(initialPosition, originalText, text);
        }
    };

    private List<String> motivationTexts;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_motivation_alert_texts);

        View motivationContainer = findViewById(R.id.motivationAlertTextsContainer);
        if (motivationContainer instanceof MotivationAlertTextsHost) {
            mMotivationAlertTextsHost = (MotivationAlertTextsHost) motivationContainer;
            showMotivationAlertTexts();
            return;
        }

        mEmptyView = findViewById(R.id.empty_view);

        // use a linear layout manager
        LinearLayoutManager mLayoutManager = new LinearLayoutManager(this);

        RecyclerView mRecyclerView = findViewById(R.id.motivation_text_list);
        if (mRecyclerView == null) {
            Log.e(LOG_CLASS, "Cannot find recycler view");
            return;
        }
        mRecyclerView.setHasFixedSize(true);
        mRecyclerView.setLayoutManager(mLayoutManager);

        // init fab
        FloatingActionButton mAddMotivationTextButton = findViewById(R.id.add_motivation_text_btn);
        if (mAddMotivationTextButton == null) {
            Log.e(LOG_CLASS, "Cannot find fab.");
            return;
        }
        mAddMotivationTextButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showEditDialog(null);
            }
        });

        // init recycler view
        // specify the adapter
        mAdapter = new MotivationAlertTextsAdapter(new ArrayList<String>());
        mAdapter.setOnItemClickListener(this);
        showMotivationAlertTexts();

        mRecyclerView.setAdapter(mAdapter);

        ItemTouchHelper.SimpleCallback simpleItemTouchCallback = new ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT | ItemTouchHelper.RIGHT) {
            @Override
            public boolean onMove(RecyclerView recyclerView, RecyclerView.ViewHolder viewHolder, RecyclerView.ViewHolder target) {
                return false;
            }

            @Override
            public void onSwiped(RecyclerView.ViewHolder viewHolder, int swipeDir) {
                //Remove swiped item from list and notify the RecyclerView
                int position = viewHolder.getLayoutPosition();
                removeText(position);
            }
        };
        ItemTouchHelper itemTouchHelper = new ItemTouchHelper(simpleItemTouchCallback);
        itemTouchHelper.attachToRecyclerView(mRecyclerView);
    }

    @Override
    public void onResume() {
        super.onResume();
        // Force refresh of motivationTexts.
        showMotivationAlertTexts();
    }

    /**
     * Loads and shows the motivation texts. The motivation texts are loaded from shared preferences.
     * if no preference exists it will be set to the default texts given in the resources.
     * If motivation texts set is empty the view will be set to 'empty view'
     */
    protected void showMotivationAlertTexts() {
        SharedPreferences sharedPref = PreferenceManager.getDefaultSharedPreferences(this);
        Set<String> defaultStringSet = new HashSet<>(Arrays.asList(getResources().getStringArray(R.array.pref_default_notification_motivation_alert_messages)));
        Set<String> stringSet = sharedPref.getStringSet(this.getString(R.string.pref_notification_motivation_alert_texts), defaultStringSet);
        motivationTexts = new ArrayList<>(Arrays.asList(stringSet.toArray(new String[stringSet.size()])));

        if (this.mAdapter != null) {
            this.mAdapter.setItems(motivationTexts);
        }
        if (mEmptyView != null) {
            if (motivationTexts.size() == 0) {
                mEmptyView.setVisibility(View.VISIBLE);
            } else {
                mEmptyView.setVisibility(View.GONE);
            }
        }
        bindMotivationAlertTextsHost();
    }

    private void bindMotivationAlertTextsHost() {
        if (mMotivationAlertTextsHost == null) {
            return;
        }
        List<String> entries = motivationTexts == null ? new ArrayList<>() : new ArrayList<>(motivationTexts);
        mMotivationAlertTextsHost.bindMotivationAlertTexts(new MotivationAlertTextsHost.Binding(entries, mMotivationAlertTextsActions));
    }

    private String motivationTextAt(int position) {
        if (motivationTexts == null || position < 0 || position >= motivationTexts.size()) {
            return null;
        }
        return motivationTexts.get(position);
    }

    /**
     * Stores the motivation texts to shared preferences
     */
    protected void save() {
        SharedPreferences sharedPref = PreferenceManager.getDefaultSharedPreferences(this);
        SharedPreferences.Editor editor = sharedPref.edit();
        editor.putStringSet(this.getString(R.string.pref_notification_motivation_alert_texts), new HashSet<>(motivationTexts));
        editor.apply();
    }

    private boolean saveMotivationText(int initialPosition, String originalText, String text) {
        if (text == null || text.trim().isEmpty()) {
            Toast.makeText(MotivationAlertTextsActivity.this, getString(R.string.motivation_alert_input_empty), Toast.LENGTH_SHORT).show();
            return false;
        }
        int position = -1;
        if (originalText != null) {
            if (initialPosition >= 0 && initialPosition < motivationTexts.size()
                    && originalText.equals(motivationTexts.get(initialPosition))) {
                position = initialPosition;
            } else {
                position = motivationTexts.indexOf(originalText);
            }
        }
        if (originalText != null && position >= 0) {
            motivationTexts.set(position, text);
            if (mAdapter != null) {
                mAdapter.notifyItemChanged(position);
            }
        } else {
            motivationTexts.add(text);
            if (mAdapter != null) {
                mAdapter.setItems(motivationTexts);
                mAdapter.notifyItemInserted(motivationTexts.size() - 1);
            }
        }
        save();
        if (motivationTexts.size() == 1 && originalText == null) {
            // force view update to hide "empty"-message
            showMotivationAlertTexts();
        }
        bindMotivationAlertTextsHost();
        return true;
    }

    /**
     * Shows the edit/creation dialog to user.
     *
     * @param position if it's an update give the position in array of the element which should be updated else null
     */
    protected void showEditDialog(final Integer position) {
        if (mMotivationAlertTextsHost != null) {
            mMotivationAlertTextsHost.showMotivationDialog(new MotivationAlertTextsHost.DialogBinding(
                    ++mMotivationDialogToken,
                    position == null ? -1 : position,
                    position == null ? null : motivationTexts.get(position)));
            return;
        }
        AlertDialog.Builder alert = new AlertDialog.Builder(MotivationAlertTextsActivity.this, R.style.AppTheme_Dialog);
        final EditText edittext = new EditText(MotivationAlertTextsActivity.this);
        final String originalText = position == null ? null : motivationTexts.get(position);
        if (originalText != null) {
            edittext.setText(originalText);
        }
        alert.setMessage(getString(R.string.motivation_alert_input_message));
        alert.setTitle(getString(R.string.motivation_alert_input_title));
        alert.setView(edittext);
        alert.setPositiveButton(R.string.save, new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                        /* Nothing to do here, we will set an on click listener later
                        That allows us to handle the dismiss */
            }
        });
        alert.setNegativeButton(android.R.string.cancel, new DialogInterface.OnClickListener() {
            public void onClick(DialogInterface dialog, int whichButton) {/* nothing to do here */}
        });
        final AlertDialog alertDialog = alert.create();
        alertDialog.show();
        alertDialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (saveMotivationText(
                        position == null ? -1 : position,
                        originalText,
                        edittext.getText().toString())) {
                    alertDialog.dismiss();
                }
            }
        });
    }

    /**
     * Removes the motivation text at given position.
     * Notifies the adapter and updates the view.
     * Saves the texts after deletion.
     *
     * @param position the position in array of the text which should be removed
     */
    protected void removeText(int position) {
        if (mAdapter != null) {
            mAdapter.removeItem(position);
            mAdapter.notifyItemRemoved(position);
            mAdapter.notifyItemRangeChanged(position, motivationTexts.size() - 1);
        } else {
            if (motivationTexts == null || position < 0 || position >= motivationTexts.size()) {
                showMotivationAlertTexts();
                return;
            }
            motivationTexts.remove(position);
        }
        save();
        if (motivationTexts.size() == 0) {
            // if no text exists, show default view.
            showMotivationAlertTexts();
        } else {
            bindMotivationAlertTextsHost();
        }
    }

    @Override
    public void onItemClick(View view, int position) {
        showEditDialog(position);
    }

    @Override
    public void onEditClick(View view, int position) {
        showEditDialog(position);
    }

    @Override
    public void onRemoveClick(View view, int position) {
        removeText(position);
    }
}
