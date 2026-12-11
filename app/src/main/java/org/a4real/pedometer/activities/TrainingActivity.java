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

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.ServiceConnection;
import android.os.Bundle;
import android.os.IBinder;
import android.util.Log;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.localbroadcastmanager.content.LocalBroadcastManager;

import org.a4real.pedometer.Factory;
import org.a4real.pedometer.backup.RestoreStartupRecovery;
import org.a4real.pedometer.backup.RestoreTrackingPause;
import org.a4real.pedometer.R;
import org.a4real.pedometer.models.StepCount;
import org.a4real.pedometer.models.Training;
import org.a4real.pedometer.models.WalkingMode;
import org.a4real.pedometer.persistence.StepCountPersistenceHelper;
import org.a4real.pedometer.persistence.TrainingPersistenceHelper;
import org.a4real.pedometer.persistence.WalkingModePersistenceHelper;
import org.a4real.pedometer.services.AbstractStepDetectorService;
import org.a4real.pedometer.ui.TrainingSessionHost;
import org.a4real.pedometer.utils.StepDetectionServiceHelper;
import org.a4real.pedometer.utils.UnitHelper;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Timer;
import java.util.TimerTask;

/**
 * This activity allows the user to manage the training phases.
 *
 * @author Tobias Neidig
 * @version 20160730
 */

public class TrainingActivity extends AppCompatActivity implements View.OnClickListener {
    /**
     * Broadcast action identifier for messages broadcasted when new steps were detected
     */
    public static final String BROADCAST_ACTION_TRAINING_STOPPED = "org.secuso.privacyfriendlystepcounter.TRAINING_STOPPED";
    public static final String LOG_CLASS = TrainingActivity.class.getName();
    private final BroadcastReceiver broadcastReceiver = new BroadcastReceiver();
    private Map<Integer, WalkingMode> menuWalkingModes;
    private Training training;
    private List<StepCount> stepCounts;
    private Timer mTimer;
    private TrainingSessionHost mTrainingSessionHost;
    private final TrainingSessionHost.Actions mTrainingSessionActions = new TrainingSessionHost.Actions() {
        @Override
        public void onFinish() {
            if (training != null) {
                stopTraining();
            }
        }
    };

    private TextView mTextViewSteps;
    private TextView mTextViewDistance;
    private TextView mTextViewDistanceTitle;
    private TextView mTextViewCalories;
    private TextView mTextViewCaloriesTitle;
    private TextView mTextViewDuration;
    private TextView mTextViewVelocity;
    private TextView mTextViewVelocityTitle;

    private AbstractStepDetectorService.StepDetectorBinder myBinder;
    private final ServiceConnection mServiceConnection = new ServiceConnection() {

        @Override
        public void onServiceDisconnected(ComponentName name) {
            myBinder = null;
        }

        @Override
        public void onServiceConnected(ComponentName name, IBinder service) {
            myBinder = (AbstractStepDetectorService.StepDetectorBinder) service;
            updateData();
            updateView();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (RestoreStartupRecovery.routeToSplashIfActive(this)) {
            return;
        }
        setContentView(R.layout.activity_training);
        // get current training instance
        training = TrainingPersistenceHelper.getActiveItem(this);
        if (training == null) {
            // if no training is active, start persistence service
            StepDetectionServiceHelper.startPersistenceService(this);
            // Now wait for steps saved broadcast message and than create a new training session.
            // We have to wait to ensure, that only the steps since now are counted.
        }
        mTextViewSteps = findViewById(R.id.training_steps);
        mTextViewDistance = findViewById(R.id.training_distance);
        mTextViewDistanceTitle = findViewById(R.id.training_distance_title);
        mTextViewCalories = findViewById(R.id.training_calories);
        mTextViewCaloriesTitle = (TextView) findViewById(R.id.training_calories_title);
        mTextViewDuration = findViewById(R.id.training_duration);
        mTextViewVelocity = findViewById(R.id.training_velocity);
        mTextViewVelocityTitle = findViewById(R.id.training_velocity_title);
        Button buttonStop = findViewById(R.id.training_stop_button);
        if (buttonStop != null) {
            buttonStop.setOnClickListener(this);
        }
        setupTrainingSessionHost();

        IntentFilter filterRefreshUpdate = new IntentFilter();
        filterRefreshUpdate.addAction(StepCountPersistenceHelper.BROADCAST_ACTION_STEPS_SAVED);
        filterRefreshUpdate.addAction(AbstractStepDetectorService.BROADCAST_ACTION_STEPS_DETECTED);
        LocalBroadcastManager.getInstance(this).registerReceiver(broadcastReceiver, filterRefreshUpdate);
        // Bind to stepDetector
        RestoreTrackingPause.bindDetector(getApplicationContext(), mServiceConnection);
        this.getStepCounts();
        this.updateData();
        this.updateView();
        mTimer = new Timer();
        mTimer.schedule(new TimerTask() {

            @Override
            public void run() {
                // Update the timer - no data update required
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        updateView();
                    }
                });
            }
        }, 0, 1000);
    }

    @Override
    public void onResume() {
        super.onResume();
        if (isFinishing()) {
            return;
        }
        if (RestoreStartupRecovery.routeToSplashIfActive(this)) {
            return;
        }
        RestoreTrackingPause.bindDetector(getApplicationContext(), mServiceConnection);
        // Force refresh of view.
        this.getStepCounts();
        this.updateView();
    }

    @Override
    public void onPause(){
        if(this.mServiceConnection != null){
            if (RestoreTrackingPause.unbindDetector(getApplicationContext(), mServiceConnection)) {
                myBinder = null;
            }
        }
        super.onPause();
    }

    @Override
    public void onDestroy(){
        if(this.mServiceConnection != null){
            if (RestoreTrackingPause.unbindDetector(getApplicationContext(), mServiceConnection)) {
                myBinder = null;
            }
        }
        super.onDestroy();
    }

    /**
     * Gets the step counts which are stored in database
     */
    protected void getStepCounts() {
        if(this.training == null){
            return;
        }
        this.stepCounts = StepCountPersistenceHelper.getStepCountsForInterval(this.training.getStart(), Calendar.getInstance().getTimeInMillis(), this);
    }

    /**
     * Updates the data, gets the current step counts from step detector service.
     * It summaries the step data in stepCount, distance and calories.
     */
    protected void updateData() {
        if(this.training == null){
            return;
        }
        List<StepCount> stepCounts = new ArrayList<>(this.stepCounts);
        // Add the steps which are not in database.
        if (myBinder != null) {
            StepCount s = new StepCount();
            if (stepCounts.size() > 0) {
                s.setStartTime(stepCounts.get(stepCounts.size() - 1).getEndTime());
            } else {
                s.setStartTime(this.training.getStart());
            }
            s.setEndTime(Calendar.getInstance().getTimeInMillis()); // now
            s.setStepCount(myBinder.stepsSinceLastSave());
            s.setWalkingMode(WalkingModePersistenceHelper.getActiveMode(this)); // add current walking mode
            stepCounts.add(s);
        }
        int stepCount = 0;
        double distance = 0;
        double calories = 0;
        for (StepCount s : stepCounts) {
            Calendar end = Calendar.getInstance();
            end.setTimeInMillis(s.getEndTime());

            stepCount += s.getStepCount();
            distance += s.getDistance();
            calories += s.getCalories(getApplicationContext());
        }
        this.training.setSteps(stepCount);
        this.training.setDistance(distance);
        this.training.setCalories(calories);
    }

    /**
     * Updates the users view to current training session.
     */
    protected void updateView() {
        if (training == null) {
            return;
        }
        String stepsText = String.valueOf((int) this.training.getSteps());
        UnitHelper.FormattedUnitPair distance = UnitHelper.formatKilometers(UnitHelper.metersToKilometers(this.training.getDistance()), this);
        UnitHelper.FormattedUnitPair calories = UnitHelper.formatCalories(UnitHelper.metersToKilometers(this.training.getCalories()), this);
        int duration = this.training.getDuration();
        int hours = (duration / 3600);
        int minutes = (duration - hours * 3600) / 60;
        int seconds = (duration - hours * 3600 - minutes * 60);
        String durationText = String.format(getResources().getConfiguration().locale, "%02d:%02d:%02d", hours, minutes, seconds);
        String velocityText = String.format(getResources().getConfiguration().locale, "%.2f",
                UnitHelper.kilometersPerHourToUsersVelocityUnit(
                        UnitHelper.metersPerSecondToKilometersPerHour(this.training.getVelocity()), this));
        String velocityUnit = UnitHelper.usersVelocityDescription(this);
        if (mTrainingSessionHost != null) {
            mTrainingSessionHost.bindTrainingSession(new TrainingSessionHost.Binding(
                    stepsText, durationText, distance.getValue(), distance.getUnit(),
                    calories.getValue(), calories.getUnit(), velocityText, velocityUnit,
                    mTrainingSessionActions));
            return;
        }
        mTextViewSteps.setText(stepsText);
        mTextViewDuration.setText(durationText);
        mTextViewDistance.setText(distance.getValue());
        mTextViewDistanceTitle.setText(distance.getUnit());
        mTextViewCalories.setText(calories.getValue());
        mTextViewCaloriesTitle.setText(calories.getUnit());
        mTextViewVelocity.setText(velocityText);
        mTextViewVelocityTitle.setText(velocityUnit);
    }

    private void setupTrainingSessionHost() {
        ViewGroup container = findViewById(R.id.training_session_container);
        if (container == null) {
            return;
        }
        View sessionView = getLayoutInflater().inflate(R.layout.training_session, container, false);
        container.addView(sessionView);
        if (!(sessionView instanceof TrainingSessionHost)) {
            return;
        }
        mTrainingSessionHost = (TrainingSessionHost) sessionView;
        container.setVisibility(View.VISIBLE);
        View root = findViewById(R.id.training_overview_activity);
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) {
                View child = group.getChildAt(i);
                if (child != container) {
                    child.setVisibility(View.GONE);
                }
            }
        }
    }

    /**
     * Stops the training.
     * Stores the current training session in database.
     * Redirects to TrainingOverviewActivity.
     */
    protected void stopTraining() {
        updateData();
        this.training.setEnd(Calendar.getInstance().getTimeInMillis());
        training = TrainingPersistenceHelper.save(this.training, this);
        if(this.mTimer != null){
            this.mTimer.cancel();
            this.mTimer = null;
        }
        LocalBroadcastManager.getInstance(this).unregisterReceiver(broadcastReceiver);
        // broadcast the end of training mode
        Intent localIntent = new Intent(BROADCAST_ACTION_TRAINING_STOPPED);
        // Broadcasts the Intent to receivers in this app.
        LocalBroadcastManager.getInstance(this).sendBroadcast(localIntent);
        StepDetectionServiceHelper.stopAllIfNotRequired(this);
        Intent intent = new Intent(this, TrainingOverviewActivity.class);
        startActivity(intent);
    }


    @Override
    public boolean onPrepareOptionsMenu(Menu menu) {
        // Add the walking modes to option menu
        menu.clear();
        menuWalkingModes = new HashMap<>();
        List<WalkingMode> walkingModes = WalkingModePersistenceHelper.getAllItems(this);
        int i = 0;
        for (WalkingMode walkingMode : walkingModes) {
            int id = Menu.FIRST + (i++);
            menuWalkingModes.put(id, walkingMode);
            menu.add(0, id, Menu.NONE, walkingMode.getName()).setChecked(walkingMode.isActive());
        }
        menu.setGroupCheckable(0, true, true);
        return super.onPrepareOptionsMenu(menu);
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (!menuWalkingModes.containsKey(item.getItemId())) {
            return false;
        }
        // update active walking mode
        WalkingMode walkingMode = menuWalkingModes.get(item.getItemId());
        WalkingModePersistenceHelper.setActiveMode(walkingMode, this);
        return true;
    }

    @Override
    public void onClick(View v) {
        switch (v.getId()) {
            case R.id.training_stop_button:
                stopTraining();
                break;
        }
    }

    public class BroadcastReceiver extends android.content.BroadcastReceiver {

        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent == null) {
                Log.w(LOG_CLASS, "Received intent which is null.");
                return;
            }
            switch (intent.getAction()) {
                case AbstractStepDetectorService.BROADCAST_ACTION_STEPS_DETECTED:
                    updateData();
                    updateView();
                    break;
                case StepCountPersistenceHelper.BROADCAST_ACTION_STEPS_SAVED:
                    if(training == null){
                        // no training is active so we create a new session now.
                        // steps were saved now. This allows us to get the exact step counts this now.
                        training = new Training();
                        Calendar cal = Calendar.getInstance();
                        training.setStart(cal.getTimeInMillis());
                        training.setName(String.format(getResources().getConfiguration().locale, getString(R.string.training_default_title), WalkingModePersistenceHelper.getActiveMode(TrainingActivity.this).getName(), cal.get(Calendar.YEAR), cal.get(Calendar.MONTH)+1, cal.get(Calendar.DAY_OF_MONTH)));
                        training.setDescription("");
                        training = TrainingPersistenceHelper.save(training, TrainingActivity.this);
                        StepDetectionServiceHelper.startAllIfEnabled(getApplicationContext());
                    }
                    // continue with updating the view
                case WalkingModePersistenceHelper.BROADCAST_ACTION_WALKING_MODE_CHANGED:
                    getStepCounts();
                    updateData();
                    updateView();
                    break;
                default:
            }
        }
    }

}
