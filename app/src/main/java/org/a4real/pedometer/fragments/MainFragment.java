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
package org.a4real.pedometer.fragments;

import android.app.Activity;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.preference.PreferenceManager;

import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentPagerAdapter;
import androidx.viewpager.widget.ViewPager;

import com.google.android.material.tabs.TabLayout;

import org.a4real.pedometer.R;
import org.a4real.pedometer.activities.MainActivity;
import org.a4real.pedometer.activities.PermissionRequestActivity;
import org.a4real.pedometer.ui.MainToolbarHost;
import org.a4real.pedometer.ui.ReportTabsHost;
import org.a4real.pedometer.utils.StepDetectionServiceHelper;

import java.util.ArrayList;
import java.util.List;

import static org.a4real.pedometer.R.id.menu_pause_step_detection;

/**
 * Displays the main app view.
 * In general it's an overview over the users daily, weekly and monthly reports.
 *
 * @author Tobias Neidig
 * @version 20160601
 */
public class MainFragment extends Fragment implements SharedPreferences.OnSharedPreferenceChangeListener{

    private ViewPager viewPager;
    private ReportTabsHost tabsHost;
    private MainToolbarHost mainToolbarHost;
    private ViewGroup mainToolbarContainer;
    private ViewPager.OnPageChangeListener pageChangeListener;

    private final MainToolbarHost.Actions mMainToolbarActions = new MainToolbarHost.Actions() {
        @Override
        public void onPauseClicked() {
            pauseStepDetection();
        }

        @Override
        public void onContinueClicked() {
            continueStepDetection();
        }
    };

    @Override
    public void onCreate(Bundle savedInstanceState){
        super.onCreate(savedInstanceState);
        SharedPreferences sharedPref = PreferenceManager.getDefaultSharedPreferences(getActivity().getApplicationContext());
        sharedPref.registerOnSharedPreferenceChangeListener(this);
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_main, container, false);

        StepDetectionServiceHelper.startAllIfEnabled(true, getActivity().getApplicationContext());

        ActionBar actionBar = ((AppCompatActivity) getActivity()).getSupportActionBar();
        if (actionBar != null) {
            //actionBar.setSubtitle(R.string.action_main);
            actionBar.setDisplayHomeAsUpEnabled(true);
        }
        container.removeAllViews();

        ViewPager viewPager = view.findViewById(R.id.pager);
        this.viewPager = viewPager;
        ViewPagerAdapter pagerAdapter = setupViewPager(viewPager);

        TabLayout tabLayout = view.findViewById(R.id.tabs);
        if (tabLayout != null) {
            tabLayout.setupWithViewPager(viewPager);
        }

        ViewGroup tabsContainer = view.findViewById(R.id.tabsContainer);
        View tabsView = inflater.inflate(R.layout.tabs_controls, tabsContainer, false);
        tabsContainer.addView(tabsView);
        if (tabsView instanceof ReportTabsHost) {
            tabsHost = (ReportTabsHost) tabsView;
            if (tabLayout != null) {
                tabLayout.setVisibility(View.GONE);
            }
            List<String> titles = new ArrayList<>();
            for (int i = 0; i < pagerAdapter.getCount(); i++) {
                titles.add(pagerAdapter.getPageTitle(i).toString());
            }
            tabsHost.bindReportTabs(titles, viewPager.getCurrentItem(), new ReportTabsHost.Actions() {
                @Override
                public void onTabSelected(int index) {
                    if (MainFragment.this.viewPager != null) {
                        MainFragment.this.viewPager.setCurrentItem(index, true);
                    }
                }
            });
            pageChangeListener = new ViewPager.SimpleOnPageChangeListener() {
                @Override
                public void onPageSelected(int position) {
                    if (tabsHost != null) {
                        tabsHost.setSelectedTab(position);
                    }
                }
            };
            viewPager.addOnPageChangeListener(pageChangeListener);
        }

        ViewGroup toolbarContainer = getActivity() != null
                ? getActivity().findViewById(R.id.mainToolbarComposeContainer) : null;
        if (toolbarContainer != null) {
            View toolbarView = inflater.inflate(R.layout.main_toolbar_compose, toolbarContainer, false);
            if (toolbarView instanceof MainToolbarHost) {
                toolbarContainer.addView(toolbarView);
                mainToolbarContainer = toolbarContainer;
                mainToolbarHost = (MainToolbarHost) toolbarView;
                if (actionBar != null) {
                    actionBar.setDisplayShowTitleEnabled(false);
                }
                bindMainToolbar();
                getActivity().invalidateOptionsMenu();
            }
        }

        setHasOptionsMenu(true);

        return view;
    }

    @Override
    public void onViewStateRestored(Bundle savedInstanceState) {
        super.onViewStateRestored(savedInstanceState);
        if (tabsHost != null && viewPager != null) {
            tabsHost.setSelectedTab(viewPager.getCurrentItem());
        }
    }

    @Override
    public void onDestroyView() {
        if (viewPager != null && pageChangeListener != null) {
            viewPager.removeOnPageChangeListener(pageChangeListener);
        }
        if (mainToolbarHost != null) {
            mainToolbarHost.bindMainToolbar(null);
            mainToolbarContainer.removeAllViews();
            mainToolbarContainer = null;
            if (getActivity() instanceof AppCompatActivity) {
                ActionBar actionBar = ((AppCompatActivity) getActivity()).getSupportActionBar();
                if (actionBar != null) {
                    actionBar.setDisplayShowTitleEnabled(true);
                }
            }
            mainToolbarHost = null;
        }
        pageChangeListener = null;
        tabsHost = null;
        viewPager = null;
        super.onDestroyView();
    }

    @Override
    public void onDetach(){
        SharedPreferences sharedPref = PreferenceManager.getDefaultSharedPreferences(getActivity().getApplicationContext());
        sharedPref.unregisterOnSharedPreferenceChangeListener(this);
        StepDetectionServiceHelper.stopAllIfNotRequired(getActivity().getApplicationContext());
        super.onDetach();
    }

    @Override
    public void onPause(){
        StepDetectionServiceHelper.stopAllIfNotRequired(getActivity().getApplicationContext());
        super.onPause();
    }

    private ViewPagerAdapter setupViewPager(ViewPager viewPager) {
        new ViewPagerAdapter(null);
        ViewPagerAdapter adapter = new ViewPagerAdapter(getChildFragmentManager());
        adapter.addFragment(DailyReportFragment.newInstance(), getString(R.string.day));
        adapter.addFragment(WeeklyReportFragment.newInstance(), getString(R.string.week));
        adapter.addFragment(MonthlyReportFragment.newInstance(), getString(R.string.month));
        viewPager.setAdapter(adapter);
        return adapter;
    }

    @Override
    public void onResume() {
        super.onResume();

        MainActivity activity = (MainActivity) requireActivity();
        activity.askPermissions();
        ActionBar actionBar = activity.getSupportActionBar();
        if (mainToolbarHost != null && actionBar != null) {
            actionBar.setDisplayShowTitleEnabled(false);
        }
        bindMainToolbar();
    }

    private void bindMainToolbar() {
        if (mainToolbarHost == null || getContext() == null) {
            return;
        }
        SharedPreferences sharedPref = PreferenceManager.getDefaultSharedPreferences(getContext());
        boolean trackingEnabled = sharedPref.getBoolean(getString(R.string.pref_step_counter_enabled), true);
        CharSequence activityTitle = getActivity() != null ? getActivity().getTitle() : null;
        mainToolbarHost.bindMainToolbar(new MainToolbarHost.Binding(
                activityTitle == null ? "" : activityTitle.toString(),
                trackingEnabled,
                mMainToolbarActions));
    }

    private void pauseStepDetection() {
        SharedPreferences sharedPref = PreferenceManager.getDefaultSharedPreferences(getContext());
        SharedPreferences.Editor editor = sharedPref.edit();
        editor.putBoolean(getString(R.string.pref_step_counter_enabled), false);
        editor.apply();
        StepDetectionServiceHelper.stopAllIfNotRequired(getActivity().getApplicationContext());
    }

    private void continueStepDetection() {
        SharedPreferences sharedPref = PreferenceManager.getDefaultSharedPreferences(getContext());
        SharedPreferences.Editor editor = sharedPref.edit();
        editor.putBoolean(getString(R.string.pref_step_counter_enabled), true);
        editor.apply();
        ((PermissionRequestActivity)requireActivity()).askPermissions();
        StepDetectionServiceHelper.startAllIfEnabled(true, getActivity().getApplicationContext());
    }

    @Override
    public void onCreateOptionsMenu(Menu menu, MenuInflater inflater) {
        super.onCreateOptionsMenu(menu, inflater);
        inflater.inflate(R.menu.menu_options_overview, menu);
    }

    @Override
    public void onPrepareOptionsMenu(Menu menu) {
        super.onPrepareOptionsMenu(menu);

        if (mainToolbarHost != null) {
            MenuItem pauseItem = menu.findItem(R.id.menu_pause_step_detection);
            if (pauseItem != null) {
                pauseItem.setVisible(false);
            }
            MenuItem continueItem = menu.findItem(R.id.menu_continue_step_detection);
            if (continueItem != null) {
                continueItem.setVisible(false);
            }
            return;
        }
        setPauseContinueMenuItemVisibility(menu);
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        switch(item.getItemId()){
            case R.id.menu_pause_step_detection:
                pauseStepDetection();
                return true;
            case R.id.menu_continue_step_detection:
                continueStepDetection();
                return true;
            default:
                return false;
        }
    }

    /**
     * Sets the visibility of pause and continue buttons in given menu
     * @param menu
     */
    private void setPauseContinueMenuItemVisibility(Menu menu){
        SharedPreferences sharedPref = PreferenceManager.getDefaultSharedPreferences(this.getContext());
        boolean isStepCounterEnabled = sharedPref.getBoolean(getString(R.string.pref_step_counter_enabled), true);
        MenuItem continueStepDetectionMenuItem = menu.findItem(R.id.menu_continue_step_detection);
        MenuItem pauseStepDetectionMenuItem = menu.findItem(R.id.menu_pause_step_detection);
        if(isStepCounterEnabled){
            continueStepDetectionMenuItem.setVisible(false);
            pauseStepDetectionMenuItem.setVisible(true);
        }else {
            continueStepDetectionMenuItem.setVisible(true);
            pauseStepDetectionMenuItem.setVisible(false);
        }
    }

    @Override
    public void onSharedPreferenceChanged(SharedPreferences sharedPreferences, String key) {
        if(key.equals(getString(R.string.pref_step_counter_enabled)) || key.equals(getString(R.string.pref_use_step_hardware))){
            this.getActivity().invalidateOptionsMenu();
            bindMainToolbar();
        }
    }

    class ViewPagerAdapter extends FragmentPagerAdapter {
        private final List<Fragment> mFragmentList = new ArrayList<>();
        private final List<String> mFragmentTitleList = new ArrayList<>();

        public ViewPagerAdapter(FragmentManager manager) {
            super(manager);
        }

        @Override
        public androidx.fragment.app.Fragment getItem(int position) {
            return mFragmentList.get(position);
        }

        @Override
        public int getCount() {
            return mFragmentList.size();
        }

        public void addFragment(Fragment fragment, String title) {
            mFragmentList.add(fragment);
            mFragmentTitleList.add(title);
        }

        @Override
        public CharSequence getPageTitle(int position) {
            return mFragmentTitleList.get(position);
        }
    }

    @Override
    public void onAttach(@NonNull Activity activity) {
        ((MainActivity)requireActivity()).askPermissions();
        StepDetectionServiceHelper.startAllIfEnabled(true, getActivity().getApplicationContext());
        super.onAttach(activity);
    }
}
