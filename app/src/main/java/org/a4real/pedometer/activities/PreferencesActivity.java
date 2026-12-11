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


import android.Manifest;
import android.annotation.SuppressLint;
import android.annotation.TargetApi;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.preference.ListPreference;
import android.preference.Preference;
import android.preference.PreferenceActivity;
import android.preference.PreferenceFragment;
import android.preference.PreferenceManager;
import android.preference.SwitchPreference;
import android.provider.OpenableColumns;
import android.text.format.DateFormat;
import android.util.Log;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.ActionBar;
import androidx.core.app.ActivityCompat;

import org.a4real.pedometer.R;
import org.a4real.pedometer.backup.BackupTransfer;
import org.a4real.pedometer.backup.PendingBackupImport;
import org.a4real.pedometer.backup.PendingBackupImporter;
import org.a4real.pedometer.backup.RestoreJournal;
import org.a4real.pedometer.backup.UpstreamBackupExporter;
import org.a4real.pedometer.models.StepCount;
import org.a4real.pedometer.persistence.StepCountPersistenceHelper;
import org.a4real.pedometer.receivers.StepCountPersistenceReceiver;
import org.a4real.pedometer.ui.SettingsLandingHost;
import org.a4real.pedometer.utils.AndroidVersionHelper;
import org.a4real.pedometer.utils.StepDetectionServiceHelper;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A {@link PreferenceActivity} that presents a set of application settings. On
 * handset devices, settings are presented as a single list. On tablets,
 * settings are split by category, with category headers shown to the left of
 * the list of settings.
 * <p/>
 * See <a href="http://developer.android.com/design/patterns/settings.html">
 * Android Design: Settings</a> for design guidelines and the <a
 * href="http://developer.android.com/guide/topics/ui/settings.html">Settings
 * API Guide</a> for more information on developing a Settings UI.
 */
public class PreferencesActivity extends AppCompatPreferenceActivity implements PendingBackupImporter.Callback {
    private static Map<String, String> additionalSummaryTexts;
    static int REQUEST_EXTERNAL_STORAGE = 2;
    static int REQUEST_LOCATION = 1;
    static int REQUEST_ACTIVITY = 3;

    private static final int CREATE_FILE = 4;
    private static final int CREATE_UPSTREAM_BACKUP = 5;
    private static final int OPEN_BACKUP = 6;
    private static final String STATE_PENDING_UPSTREAM_BACKUP = "pending_upstream_backup";

    // private GeneralPreferenceFragment generalPreferenceFragment;
    public static GeneralPreferenceFragment getGeneralPreferenceFragment() {
        return generalPreferenceFragment;
    }

    private static GeneralPreferenceFragment generalPreferenceFragment;
    private long pendingUpstreamBackupTimestamp;
    private UpstreamBackupExporter upstreamBackupExporter;
    private boolean importCloseDialogShowing;
    private SettingsLandingHost landingHost;

    /**
     * A preference value change listener that updates the preference's summary
     * to reflect its new value.
     */
    private static final Preference.OnPreferenceChangeListener sBindPreferenceSummaryToValueListener = new Preference.OnPreferenceChangeListener() {
        @Override
        public boolean onPreferenceChange(Preference preference, Object value) {
            String stringValue = value.toString();

            if (preference instanceof ListPreference) {
                // For list preferences, look up the correct display value in
                // the preference's 'entries' list.
                ListPreference listPreference = (ListPreference) preference;
                int index = listPreference.findIndexOfValue(stringValue);
                String additionalSummaryText = additionalSummaryTexts.get(preference.getKey());
                // Set the summary to reflect the new value.
                preference.setSummary(
                        index >= 0
                                ? (((additionalSummaryText != null) ? additionalSummaryText : "") + listPreference.getEntries()[index])
                                : null);

            } else {
                // For all other preferences, set the summary to the value's
                // simple string representation.
                preference.setSummary(stringValue);
            }
            return true;
        }
    };

    public PreferencesActivity() {
        super();
        additionalSummaryTexts = new HashMap<>();
    }

    /**
     * Helper method to determine if the device has an extra-large screen. For
     * example, 10" tablets are extra-large.
     */
    private static boolean isXLargeTablet(Context context) {
        return (context.getResources().getConfiguration().screenLayout
                & Configuration.SCREENLAYOUT_SIZE_MASK) >= Configuration.SCREENLAYOUT_SIZE_XLARGE;
    }

    /**
     * Binds a preference's summary to its value. More specifically, when the
     * preference's value is changed, its summary (line of text below the
     * preference title) is updated to reflect the value. The summary is also
     * immediately updated upon calling this method. The exact display format is
     * dependent on the type of preference.
     *
     * @see #sBindPreferenceSummaryToValueListener
     */
    private static void bindPreferenceSummaryToValue(Preference preference) {
        // Set the listener to watch for value changes.
        preference.setOnPreferenceChangeListener(sBindPreferenceSummaryToValueListener);

        // Trigger the listener immediately with the preference's
        // current value.
        sBindPreferenceSummaryToValueListener.onPreferenceChange(preference,
                PreferenceManager
                        .getDefaultSharedPreferences(preference.getContext())
                        .getString(preference.getKey(), ""));
    }

    private static void bindPreferenceSummaryToLongValue(Preference preference) {
        // Set the listener to watch for value changes.
        preference.setOnPreferenceChangeListener(sBindPreferenceSummaryToValueListener);

        // Trigger the listener immediately with the preference's
        // current value.
        sBindPreferenceSummaryToValueListener.onPreferenceChange(preference,
                PreferenceManager
                        .getDefaultSharedPreferences(preference.getContext())
                        .getLong(preference.getKey(), 0));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        upstreamBackupExporter = new UpstreamBackupExporter(this);
        if (savedInstanceState != null) {
            pendingUpstreamBackupTimestamp = savedInstanceState.getLong(STATE_PENDING_UPSTREAM_BACKUP, 0L);
        }
        setupActionBar();
        setupSettingsLanding(savedInstanceState);
    }

    private void setupSettingsLanding(Bundle savedInstanceState) {
        if (isMultiPane() || getIntent().hasExtra(EXTRA_SHOW_FRAGMENT)) {
            return;
        }
        ViewGroup content = findViewById(android.R.id.content);
        if (content == null) {
            return;
        }
        View landingView = getLayoutInflater().inflate(R.layout.settings_landing, content, false);
        if (!(landingView instanceof SettingsLandingHost)) {
            return;
        }
        SettingsLandingHost host = (SettingsLandingHost) landingView;
        host.hostCreate(savedInstanceState);
        content.addView(landingView);
        for (int i = 0; i < content.getChildCount(); i++) {
            View child = content.getChildAt(i);
            if (child != landingView) {
                child.setVisibility(View.GONE);
            }
        }
        List<SettingsLandingHost.Item> items = new ArrayList<>();
        final List<Header> headers = new ArrayList<>();
        loadHeadersFromResource(R.xml.pref_headers, headers);
        for (Header header : headers) {
            CharSequence title = header.title;
            if (title == null && header.titleRes != 0) {
                title = getString(header.titleRes);
            }
            CharSequence summary = header.summary;
            if (summary == null && header.summaryRes != 0) {
                summary = getString(header.summaryRes);
            }
            items.add(new SettingsLandingHost.Item(
                    title == null ? "" : title.toString(),
                    summary == null ? null : summary.toString(),
                    header.iconRes));
        }
        landingHost = host;
        host.bindSettingsLanding(
                new SettingsLandingHost.Model(items),
                new SettingsLandingHost.Actions() {
                    @Override
                    public void onHeaderSelected(int index) {
                        if (index < 0 || index >= headers.size()) {
                            return;
                        }
                        onHeaderClick(headers.get(index), index);
                    }
                });
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        if (landingHost != null) {
            landingHost.hostSaveInstanceState(outState);
        }
        outState.putLong(STATE_PENDING_UPSTREAM_BACKUP, pendingUpstreamBackupTimestamp);
        super.onSaveInstanceState(outState);
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (landingHost != null) {
            landingHost.hostStart();
        }
    }

    @Override
    protected void onPause() {
        if (landingHost != null) {
            landingHost.hostPause();
        }
        super.onPause();
    }

    @Override
    protected void onStop() {
        if (landingHost != null) {
            landingHost.hostStop();
        }
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        if (landingHost != null) {
            landingHost.hostDestroy();
            landingHost = null;
        }
        if (upstreamBackupExporter != null) {
            upstreamBackupExporter.close();
        }
        super.onDestroy();
    }

    private void requestUpstreamBackupExport() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.KITKAT) {
            Toast.makeText(this, R.string.export_upstream_backup_unsupported, Toast.LENGTH_SHORT).show();
            return;
        }
        if (pendingUpstreamBackupTimestamp != 0L || UpstreamBackupExporter.isExportInFlight()) {
            Toast.makeText(this, R.string.export_upstream_backup_busy, Toast.LENGTH_SHORT).show();
            return;
        }
        new AlertDialog.Builder(this, R.style.AppTheme_Dialog)
                .setTitle(R.string.export_upstream_backup_confirm_title)
                .setMessage(R.string.export_upstream_backup_confirm_message)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.export_upstream_backup_confirm_positive,
                        new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface dialog, int which) {
                                launchUpstreamBackupPicker();
                            }
                        })
                .show();
    }

    private void requestBackupImport() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.KITKAT) {
            Toast.makeText(this, R.string.import_backup_unsupported, Toast.LENGTH_SHORT).show();
            return;
        }
        if (PendingBackupImporter.isImportInFlight()) {
            Toast.makeText(this, R.string.import_backup_busy, Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            if (new RestoreJournal(this).read() != RestoreJournal.State.ABSENT) {
                Toast.makeText(this, R.string.import_backup_journal_active, Toast.LENGTH_SHORT).show();
                return;
            }
            if (new PendingBackupImport(this).hasPending()) {
                Toast.makeText(this, R.string.import_backup_already_queued, Toast.LENGTH_SHORT).show();
                return;
            }
        } catch (IOException e) {
            Toast.makeText(this, R.string.import_backup_error, Toast.LENGTH_SHORT).show();
            return;
        } catch (RuntimeException e) {
            Toast.makeText(this, R.string.import_backup_error, Toast.LENGTH_SHORT).show();
            return;
        }
        new AlertDialog.Builder(this, R.style.AppTheme_Dialog)
                .setTitle(R.string.import_backup_confirm_title)
                .setMessage(R.string.import_backup_confirm_message)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.import_backup_confirm_positive,
                        new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface dialog, int which) {
                                launchBackupImportPicker();
                            }
                        })
                .show();
    }

    private void launchBackupImportPicker() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        try {
            startActivityForResult(intent, OPEN_BACKUP);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, R.string.import_backup_error, Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onImportQueued() {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        showImportCloseDialog();
    }

    @Override
    public void onImportFailed(int messageResId) {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        Toast.makeText(this, messageResId, Toast.LENGTH_SHORT).show();
    }

    private void showImportCloseDialog() {
        if (importCloseDialogShowing || isFinishing() || isDestroyed()) {
            return;
        }
        importCloseDialogShowing = true;
        new AlertDialog.Builder(this, R.style.AppTheme_Dialog)
                .setTitle(R.string.import_backup_queued_title)
                .setMessage(R.string.import_backup_queued_message)
                .setNegativeButton(android.R.string.cancel, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        PendingBackupImporter.clearQueuedAwaitingClose();
                    }
                })
                .setPositiveButton(R.string.import_backup_close, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        PendingBackupImporter.clearQueuedAwaitingClose();
                        finishAffinity();
                    }
                })
                .setOnDismissListener(new DialogInterface.OnDismissListener() {
                    @Override
                    public void onDismiss(DialogInterface dialog) {
                        importCloseDialogShowing = false;
                    }
                })
                .show();
    }

    private void maybeOfferCloseAfterImport() {
        if (importCloseDialogShowing || isFinishing() || isDestroyed()) {
            return;
        }
        if (!PendingBackupImporter.isQueuedAwaitingClose()) {
            return;
        }
        try {
            if (!new PendingBackupImport(this).hasPending()) {
                PendingBackupImporter.clearQueuedAwaitingClose();
                return;
            }
        } catch (IOException e) {
            return;
        } catch (RuntimeException e) {
            return;
        }
        showImportCloseDialog();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (landingHost != null) {
            landingHost.hostResume();
        }
        maybeOfferCloseAfterImport();
    }

    private void launchUpstreamBackupPicker() {
        long timestamp = System.currentTimeMillis();
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_TITLE, BackupTransfer.upstreamFilename(timestamp));
        pendingUpstreamBackupTimestamp = timestamp;
        try {
            startActivityForResult(intent, CREATE_UPSTREAM_BACKUP);
        } catch (ActivityNotFoundException e) {
            pendingUpstreamBackupTimestamp = 0L;
            Toast.makeText(this, R.string.export_upstream_backup_error, Toast.LENGTH_SHORT).show();
        }
    }

    /**
     * Set up the {@link android.app.ActionBar}, if the API is available.
     */
    private void setupActionBar() {
        ActionBar actionBar = getSupportActionBar();
        if (actionBar != null) {
            // Show the Up button in the action bar.
            actionBar.setDisplayHomeAsUpEnabled(true);
        }
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        switch (item.getItemId()) {
            case android.R.id.home:
                this.onBackPressed();
                return true;
            default:
                return super.onOptionsItemSelected(item);
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean onIsMultiPane() {
        return isXLargeTablet(this);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @TargetApi(Build.VERSION_CODES.HONEYCOMB)
    public void onBuildHeaders(List<Header> target) {
        loadHeadersFromResource(R.xml.pref_headers, target);
    }

    @Override
    public void onHeaderClick(Header header, int position) {
        if (landingHost != null && !isMultiPane() && header != null && header.fragment != null
                && NotificationPreferenceFragment.class.getName().equals(header.fragment)) {
            Intent intent = new Intent();
            intent.setClassName(getPackageName(),
                    "org.a4real.pedometer.activities.NotificationSettingsActivity");
            startActivity(intent);
            return;
        }
        super.onHeaderClick(header, position);
    }

    static void handleNotificationScheduleChanged(Context context) {
        SharedPreferences sharedPreferences = PreferenceManager.getDefaultSharedPreferences(context);
        boolean isEnabled = sharedPreferences.getBoolean(
                context.getString(R.string.pref_notification_motivation_alert_enabled), true);
        if (isEnabled) {
            StepDetectionServiceHelper.startAllIfEnabled(context);
        } else {
            StepDetectionServiceHelper.stopAllIfNotRequired(context);
        }
    }

    /**
     * This method stops fragment injection in malicious applications.
     * Make sure to deny any unknown fragments here.
     */
    protected boolean isValidFragment(String fragmentName) {
        return PreferenceFragment.class.getName().equals(fragmentName)
                || GeneralPreferenceFragment.class.getName().equals(fragmentName)
                || NotificationPreferenceFragment.class.getName().equals(fragmentName);
                //|| HelpFragment.class.getName().equals(fragmentName);
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, Intent resultData) {
        if (requestCode == CREATE_FILE && resultCode == Activity.RESULT_OK) {
            if (resultData != null) {
                Uri uri = resultData.getData();
                try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                    GeneralPreferenceFragment.writeStepsToCSVOutputStream(generalPreferenceFragment, out,
                            StepCountPersistenceHelper.getStepCountsForever(getApplicationContext()), generalPreferenceFragment.getDocumentUriDisplayName(uri));
                } catch (FileNotFoundException e) {
                    throw new RuntimeException(e);
                } catch (IOException e) {
                    throw new RuntimeException(e);
                }
            }
        } else if (requestCode == CREATE_UPSTREAM_BACKUP) {
            long timestamp = pendingUpstreamBackupTimestamp;
            pendingUpstreamBackupTimestamp = 0L;
            if (resultCode == Activity.RESULT_OK) {
                Uri uri = resultData == null ? null : resultData.getData();
                if (uri == null || timestamp == 0L) {
                    Toast.makeText(this, R.string.export_upstream_backup_error, Toast.LENGTH_SHORT).show();
                } else if (!upstreamBackupExporter.export(uri, timestamp)) {
                    Toast.makeText(this, R.string.export_upstream_backup_busy, Toast.LENGTH_SHORT).show();
                }
            }
        } else if (requestCode == OPEN_BACKUP && resultCode == Activity.RESULT_OK) {
            Uri uri = resultData == null ? null : resultData.getData();
            if (uri == null) {
                Toast.makeText(this, R.string.import_backup_error, Toast.LENGTH_SHORT).show();
            } else if (!PendingBackupImporter.beginImport(this, uri, this)) {
                Toast.makeText(this, R.string.import_backup_busy, Toast.LENGTH_SHORT).show();
            }
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        if (requestCode == REQUEST_EXTERNAL_STORAGE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                exportCSVafterPermissionGranted();
            } else {
                Toast.makeText(this, getString(R.string.export_csv_permission_needed), Toast.LENGTH_SHORT).show();
            }
        }
        if (requestCode == REQUEST_LOCATION) {
            for (int i = 0; i < permissions.length; i++) {
                String permission = permissions[i];
                int grantResult = grantResults[i];

                if (permission.equals(Manifest.permission.ACCESS_COARSE_LOCATION) || permission.equals(Manifest.permission.ACCESS_FINE_LOCATION)) {
                    if (grantResult != PackageManager.PERMISSION_GRANTED) {
                        // location permission was not granted - disable velocity setting.
                        SharedPreferences sharedPref = PreferenceManager.getDefaultSharedPreferences(getApplicationContext());
                        SharedPreferences.Editor editor = sharedPref.edit();
                        editor.putBoolean(getString(R.string.pref_show_velocity), false);
                        editor.apply();
                    }
                }
            }
        }
        if (requestCode == REQUEST_ACTIVITY){
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                if (generalPreferenceFragment !=null){
                    generalPreferenceFragment.saveStepsAndRestartService();
                    generalPreferenceFragment.checkHardwareStepUse(true);
                }
            } else {
                SharedPreferences sharedPref = PreferenceManager.getDefaultSharedPreferences(getApplicationContext());
                SharedPreferences.Editor editor = sharedPref.edit();
                editor.putBoolean(getString(R.string.pref_use_step_hardware), false);
                editor.apply();
                if (generalPreferenceFragment !=null){
                    generalPreferenceFragment.checkHardwareStepUse(false);
                }
            }
        }

    }
    /**
     * This fragment shows general preferences only. It is used when the
     * activity is showing a two-pane settings UI.
     */
    public static class GeneralPreferenceFragment extends PreferenceFragment implements SharedPreferences.OnSharedPreferenceChangeListener {
        private Preference exportDataPreference;
        private Preference lengthUnitPreference;
        private Preference energyUnitPreference;
        private Preference dailyStepGoalPreference;
        private Preference weightPreference;
        private Preference genderPreference;
        private Preference accelThresholdPreference;
        private Preference useStepHardwarePreference;
        private Preference stepCounterEnabledPreference;
        private static String LOG_TAG = GeneralPreferenceFragment.class.getName();

        @Override
        public void onCreate(Bundle savedInstanceState) {
            super.onCreate(savedInstanceState);
            addPreferencesFromResource(R.xml.pref_general);
            setHasOptionsMenu(true);

            ((PreferencesActivity) getActivity()).generalPreferenceFragment = this;

            // Bind the summaries of EditText/List/Dialog/Ringtone preferences
            // to their values. When their values change, their summaries are
            // updated to reflect the new value, per the Android Design
            // guidelines.
            additionalSummaryTexts.put(getString(R.string.pref_accelerometer_threshold), getString(R.string.pref_summary_accelerometer_threshold));

            lengthUnitPreference = findPreference(getString(R.string.pref_unit_of_length));
            stepCounterEnabledPreference = findPreference(getString(R.string.pref_step_counter_enabled));
            energyUnitPreference = findPreference(getString(R.string.pref_unit_of_energy));
            dailyStepGoalPreference = findPreference(getString(R.string.pref_daily_step_goal));
            weightPreference = findPreference(getString(R.string.pref_weight));
            genderPreference = findPreference(getString(R.string.pref_gender));
            accelThresholdPreference = findPreference(getString(R.string.pref_accelerometer_threshold));
            exportDataPreference = findPreference(getString(R.string.pref_export_data));
            useStepHardwarePreference = findPreference(getString(R.string.pref_use_step_hardware));

            bindPreferenceSummaryToValue(lengthUnitPreference);
            bindPreferenceSummaryToValue(energyUnitPreference);
            bindPreferenceSummaryToValue(dailyStepGoalPreference);
            bindPreferenceSummaryToValue(weightPreference);
            bindPreferenceSummaryToValue(genderPreference);
            bindPreferenceSummaryToValue(accelThresholdPreference);

            SharedPreferences sharedPref = PreferenceManager.getDefaultSharedPreferences(getActivity().getApplicationContext());
            sharedPref.registerOnSharedPreferenceChangeListener(this);

            //correctly set background counting enabled or not
            findPreference(getString(R.string.pref_hw_background_counter_frequency)).setEnabled(sharedPref.getBoolean(getString(R.string.pref_use_step_hardware), true));
            findPreference(getString(R.string.pref_which_step_hardware)).setEnabled(sharedPref.getBoolean(getString(R.string.pref_use_step_hardware), true));


            stepCounterEnabledPreference.setOnPreferenceClickListener(new Preference.OnPreferenceClickListener() {
                @Override
                public boolean onPreferenceClick(Preference preference) {
                    StepCountPersistenceReceiver.unregisterSaveListener();
                    return true;
                }
            });

            useStepHardwarePreference.setOnPreferenceClickListener(new Preference.OnPreferenceClickListener() {
                @Override
                public boolean onPreferenceClick(Preference preference) {
                    SwitchPreference pref = (SwitchPreference) preference;
                    Boolean enable = pref.isChecked();

                    saveStepsAndRestartService();

                    if(enable) {

                        if (AndroidVersionHelper.supportsStepDetector(getActivity().getApplicationContext().getPackageManager())) {

                            if(Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                if(verifyActivityPermissions(getActivity())) {
                                    checkHardwareStepUse(true);
                                }
                            }
                            return true;

                        } else {
                            Toast.makeText(getActivity(), R.string.pref_use_step_hardware_not_available, Toast.LENGTH_SHORT).show();
                            checkHardwareStepUse(false);
                            return false;
                        }
                    }
                    checkHardwareStepUse(false);
                    return false;
                }
            });

            exportDataPreference.setOnPreferenceClickListener(new Preference.OnPreferenceClickListener() {
                @Override
                public boolean onPreferenceClick(Preference preference) {
                    //Check if you have the permission
                    if ( Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT || verifyStoragePermissions(getActivity()) )  {
                        generateCSVToExport();
                    }
                    return true;
                }
            });

            Preference exportUpstreamBackupPreference = findPreference(getString(R.string.pref_export_upstream_backup));
            exportUpstreamBackupPreference.setOnPreferenceClickListener(new Preference.OnPreferenceClickListener() {
                @Override
                public boolean onPreferenceClick(Preference preference) {
                    ((PreferencesActivity) getActivity()).requestUpstreamBackupExport();
                    return true;
                }
            });

            Preference importBackupPreference = findPreference(getString(R.string.pref_import_backup));
            importBackupPreference.setOnPreferenceClickListener(new Preference.OnPreferenceClickListener() {
                @Override
                public boolean onPreferenceClick(Preference preference) {
                    ((PreferencesActivity) getActivity()).requestBackupImport();
                    return true;
                }
            });
        }

        private void checkHardwareStepUse(Boolean checked) {
            final SwitchPreference hardwarePreference = (SwitchPreference) findPreference(getString(R.string.pref_use_step_hardware));
            if (hardwarePreference!=null) hardwarePreference.setChecked(checked);
        }

        private void saveStepsAndRestartService() {
            final Context context = getActivity().getApplicationContext();
/*
            StepCountPersistenceReceiver.registerSaveListener(new StepCountPersistenceReceiver.ISaveListener() {
                @Override
                public void onSaveDone() {
                    //Log.d("save", "save done");
                    StepCountPersistenceReceiver.unregisterSaveListener();

                    if(context != null) {
                        StepDetectionServiceHelper.startAllIfEnabled(true, context);
                    }
                }
            });

            StepDetectionServiceHelper.cancelPersistenceService(true, context);
            StepDetectionServiceHelper.stopAllIfNotRequired(false, context);*/
            StepDetectionServiceHelper.restartStepDetection(context);
        }

        /**
         * Checks if the app has permission to write to device storage
         * <p>
         * If the app does not has permission then the user will be prompted to grant permissions
         *
         * @param activity
         */
        private boolean verifyStoragePermissions(Activity activity) {
            String[] PERMISSIONS_STORAGE = {
                    Manifest.permission.READ_EXTERNAL_STORAGE,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE
            };

            // Check if we have write permission
            int permission = ActivityCompat.checkSelfPermission(activity, Manifest.permission.WRITE_EXTERNAL_STORAGE);

            if (permission != PackageManager.PERMISSION_GRANTED) {
                // We don't have permission so prompt the user
                ActivityCompat.requestPermissions(
                        activity,
                        PERMISSIONS_STORAGE,
                        REQUEST_EXTERNAL_STORAGE
                );
                return false;
            }
            return true;
        }


        /**
         * Checks if the app has permission to access hardware step counter
         * <p>
         * If the app does not has permission then the user will be prompted to grant permission
         *
         * @param activity
         */
        private boolean verifyActivityPermissions(Activity activity) {
            String[] PERMISSION_ACTIVITY = {
                    Manifest.permission.ACTIVITY_RECOGNITION
            };

            // Check if we have permission
            int permission = ActivityCompat.checkSelfPermission(activity, Manifest.permission.ACTIVITY_RECOGNITION);

            if (permission != PackageManager.PERMISSION_GRANTED) {
                // We don't have permission so prompt the user
                ActivityCompat.requestPermissions(
                        activity,
                        PERMISSION_ACTIVITY,
                        REQUEST_ACTIVITY
                );
                return false;
            }
            return true;
        }

         private static void writeStepsToCSVOutputStream(GeneralPreferenceFragment generalPreferenceFragment, OutputStream outputStream, List<StepCount> steps, String fileName) throws IOException {
            //Add the header
            outputStream.write((generalPreferenceFragment.getString(R.string.export_csv_header) + "\r\n").getBytes());
            //Populate the file
            String dateFormat = "yyyy-MM-dd HH:mm:ss";
            for (StepCount s : steps) {
                String startDate = s.getStartTime() == 0 ? generalPreferenceFragment.getString(R.string.export_csv_begin) : DateFormat.format(dateFormat, new Date(s.getStartTime())).toString();
                String endDate = DateFormat.format(dateFormat, new Date(s.getEndTime())).toString();
                outputStream.write((startDate + ";" + endDate + ";" + s.getStepCount() + ";" + s.getWalkingMode().getName() + "\r\n").getBytes());
            }
            outputStream.close();
            Toast.makeText(generalPreferenceFragment.getActivity(), generalPreferenceFragment.getString(R.string.export_csv_success) + " " + fileName, Toast.LENGTH_SHORT).show();
        }

        public String getDocumentUriDisplayName(Uri uri) {
            Cursor cursor = getActivity().getContentResolver()
                    .query(uri, null, null, null, null, null);
            try {
                if (cursor != null && cursor.moveToFirst()) {
                    // Note it's called "Display Name". This is
                    // provider-specific, and might not necessarily be the file name.
                    @SuppressLint("Range") String displayName = cursor.getString(
                            cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME));
                    return displayName;
                }
            } finally {
                cursor.close();
            }
            return null;
        }

        public Object generateCSVToExport() {
            final Context context = getActivity().getApplicationContext();
            SimpleDateFormat fileDateFormat = new SimpleDateFormat("yyyy-MM-dd_HH-mm-ss");
            String csvFileName = "exportStepCount_" + fileDateFormat.format(System.currentTimeMillis());

            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
                    Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                    intent.addCategory(Intent.CATEGORY_OPENABLE);
                    intent.setType("text/csv");
                    intent.putExtra(Intent.EXTRA_TITLE, csvFileName);
                    // Optionally, specify a URI for the directory that should be opened in
                    // the system file picker when your app creates the document.
                    // intent.putExtra(DocumentsContract.EXTRA_INITIAL_URI, pickerInitialUri);
                    getActivity().startActivityForResult(intent, CREATE_FILE);
                    return intent;
                } else {
                    List<StepCount> steps = StepCountPersistenceHelper.getStepCountsForever(getActivity());
                    File csvFile = new File(Environment.getExternalStoragePublicDirectory(context.getResources().getString(R.string.app_name)), csvFileName);
                    csvFile.getParentFile().mkdirs();
                    OutputStream out = new FileOutputStream(csvFile);
                    writeStepsToCSVOutputStream(this, out, steps, csvFileName + ".csv");
                    return csvFile;
                }
            } catch (IOException e) {
                Toast.makeText(getActivity(), getString(R.string.export_csv_error), Toast.LENGTH_SHORT).show();
                e.printStackTrace();
            }
            return null;
        }

        @Override
        public boolean onOptionsItemSelected(MenuItem item) {
            int id = item.getItemId();
            if (id == android.R.id.home) {
                this.getActivity().onBackPressed();
                return true;
            }
            return super.onOptionsItemSelected(item);
        }

        @Override
        public void onDetach() {
            SharedPreferences sharedPref = PreferenceManager.getDefaultSharedPreferences(getActivity().getApplicationContext());
            sharedPref.unregisterOnSharedPreferenceChangeListener(this);
            super.onDetach();
        }

        @Override
        public void onSharedPreferenceChanged(SharedPreferences sharedPreferences, String key) {
            Context context = getActivity().getApplicationContext();
            Log.d("preference check","pref changed: "+key);


            // Detect changes on preferences and update our internal variable
            if (key.equals(getString(R.string.pref_step_counter_enabled))) {
                boolean isEnabled = sharedPreferences.getBoolean(getString(R.string.pref_step_counter_enabled), true);
                if (isEnabled) {
                    StepDetectionServiceHelper.startAllIfEnabled(context);
                } else {
                    StepDetectionServiceHelper.stopAllIfNotRequired(context);
                }
            }

            // check for location permission
            if (key.equals(getString(R.string.pref_show_velocity))) {
                boolean isEnabled = sharedPreferences.getBoolean(getString(R.string.pref_show_velocity), false);
                if (isEnabled) {
                    if (ActivityCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED &&
                            ActivityCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                        ActivityCompat.requestPermissions(getActivity(), new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, REQUEST_LOCATION);
                    }
                } else {
                    final SwitchPreference velocityPreference = (SwitchPreference) findPreference(getString(R.string.pref_show_velocity));
                    if (velocityPreference!=null) velocityPreference.setChecked(false);
                }
            }

            if (key.equals(getString(R.string.pref_use_step_hardware))) {
                boolean isEnabled = sharedPreferences.getBoolean(getString(R.string.pref_use_step_hardware), true);
                findPreference(getString(R.string.pref_hw_background_counter_frequency)).setEnabled(isEnabled);
                findPreference(getString(R.string.pref_which_step_hardware)).setEnabled(isEnabled);
            }

            if (key.equals(getString(R.string.pref_hw_background_counter_frequency)) && sharedPreferences.getString(getString(R.string.pref_which_step_hardware), "0").equals("0")) {
                saveStepsAndRestartService();
            }
            if (key.equals(getString(R.string.pref_which_step_hardware))) {
                saveStepsAndRestartService();
            }
        }
    }

    /**
     * This fragment shows notification preferences only. It is used when the
     * activity is showing a two-pane settings UI.
     */
    public static class NotificationPreferenceFragment extends PreferenceFragment implements SharedPreferences.OnSharedPreferenceChangeListener {
        @Override
        public void onCreate(Bundle savedInstanceState) {
            super.onCreate(savedInstanceState);
            addPreferencesFromResource(R.xml.pref_notification);
            setHasOptionsMenu(true);

            // Bind the summaries of EditText/List/Dialog/Ringtone preferences
            // to their values. When their values change, their summaries are
            // updated to reflect the new value, per the Android Design
            // guidelines.
            bindPreferenceSummaryToLongValue(findPreference(getString(R.string.pref_notification_motivation_alert_time)));
            bindPreferenceSummaryToValue(findPreference(getString(R.string.pref_notification_motivation_alert_criterion)));

            SharedPreferences sharedPref = PreferenceManager.getDefaultSharedPreferences(getActivity().getApplicationContext());
            sharedPref.registerOnSharedPreferenceChangeListener(this);
        }

        @Override
        public boolean onOptionsItemSelected(MenuItem item) {
            int id = item.getItemId();
            if (id == android.R.id.home) {
                this.getActivity().onBackPressed();
                return true;
            }
            return super.onOptionsItemSelected(item);
        }

        @Override
        public void onDetach() {
            SharedPreferences sharedPref = PreferenceManager.getDefaultSharedPreferences(getActivity().getApplicationContext());
            sharedPref.unregisterOnSharedPreferenceChangeListener(this);
            super.onDetach();
        }

        @Override
        public void onSharedPreferenceChanged(SharedPreferences sharedPreferences, String key) {
            if (isDetached()) {
                return;
            }
            // Detect changes on preferences and update our internal variable
            if (key.equals(getString(R.string.pref_notification_motivation_alert_enabled)) || key.equals(getString(R.string.pref_notification_motivation_alert_time))) {
                handleNotificationScheduleChanged(getActivity().getApplicationContext());
            }
        }
    }


    void exportCSVafterPermissionGranted() {
        generalPreferenceFragment.generateCSVToExport();
    }

    /**
     * This fragment shows the help content.
     */
//    @TargetApi(Build.VERSION_CODES.HONEYCOMB)
//    public static class HelpFragment extends PreferenceFragment {
//        @Override
//        public void onCreate(Bundle savedInstanceState) {
//            super.onCreate(savedInstanceState);
//            addPreferencesFromResource(R.xml.help);
//            setHasOptionsMenu(false);
//        }
//
//        @Override
//        public boolean onOptionsItemSelected(MenuItem item) {
//            int id = item.getItemId();
//            if (id == android.R.id.home) {
//                this.getActivity().onBackPressed();
//                return true;
//            }
//            return super.onOptionsItemSelected(item);
//        }
//    }
}
