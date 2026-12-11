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
package org.a4real.pedometer.adapters;

import android.content.Context;
import android.os.Build;
import android.transition.TransitionManager;
import android.view.LayoutInflater;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.RatingBar;
import android.widget.RelativeLayout;
import android.widget.TextView;

import androidx.appcompat.widget.PopupMenu;
import androidx.cardview.widget.CardView;
import androidx.recyclerview.widget.RecyclerView;

import org.a4real.pedometer.R;
import org.a4real.pedometer.models.Training;
import org.a4real.pedometer.ui.TrainingCardHost;
import org.a4real.pedometer.ui.TrainingOverviewHost;
import org.a4real.pedometer.utils.UnitHelper;

import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.List;

/**
 * This adapter is used for walking modes.
 *
 * @author Tobias Neidig
 * @version 20160728
 */

public class TrainingOverviewAdapter extends RecyclerView.Adapter<TrainingOverviewAdapter.ViewHolder> {
    public static final int VIEW_TYPE_TRAINING_SESSION = 0;
    public static final int VIEW_TYPE_MONTH_HEADLINE = 1;
    public static final int VIEW_TYPE_SUMMARY = 2;
    private List<Training> mItems;
    private OnItemClickListener mItemClickListener;
    private int mExpandedPosition = -1;
    private RecyclerView recyclerView;

    /**
     * Creates a new Adapter for RecyclerView
     *
     * @param items The data displayed
     */
    public TrainingOverviewAdapter(List<Training> items) {
        mItems = items;
    }

    // Create new views (invoked by the layout manager)
    @Override
    public TrainingOverviewAdapter.ViewHolder onCreateViewHolder(ViewGroup parent,
                                                                 int viewType) {
        View v;
        ViewHolder vh = null;
        switch (viewType) {
            case VIEW_TYPE_SUMMARY:
                v = LayoutInflater.from(parent.getContext())
                        .inflate(R.layout.card_training_summary, parent, false);
                vh = new TrainingSummaryViewHolder(v);
                break;
            case VIEW_TYPE_TRAINING_SESSION:
                v = LayoutInflater.from(parent.getContext())
                        .inflate(R.layout.card_training_session, parent, false);
                vh = new TrainingSessionViewHolder(v);
                break;
            case VIEW_TYPE_MONTH_HEADLINE:
                v = LayoutInflater.from(parent.getContext())
                        .inflate(R.layout.card_training_month_headline, parent, false);
                vh = new MonthHeadlineViewHolder(v);
                break;
        }

        return vh;
    }

    @Override
    public int getItemViewType(int position) {
        Training training = this.mItems.get(position);
        return training.getViewType();
    }

    // Replace the contents of a view (invoked by the layout manager)
    @Override
    public void onBindViewHolder(final ViewHolder holder, final int position) {
        Training item = mItems.get(position);
        UnitHelper.FormattedUnitPair distance;
        UnitHelper.FormattedUnitPair calories;
        switch (getItemViewType(position)) {
            case VIEW_TYPE_SUMMARY:
                TrainingSummaryViewHolder trainingSummaryViewHolder = (TrainingSummaryViewHolder) holder;
                distance = UnitHelper.formatKilometers(UnitHelper.metersToKilometers(item.getDistance()), trainingSummaryViewHolder.itemView.getContext());
                calories = UnitHelper.formatCalories(item.getCalories(), trainingSummaryViewHolder.itemView.getContext());
                String summaryDurationText = String.format(trainingSummaryViewHolder.itemView.getResources().getConfiguration().locale, "%02d:%02d", ((item.getDuration() / 3600)), ((item.getDuration() - (item.getDuration() / 3600) * 3600) / 60));
                String sinceText;
                {
                    DateFormat df = new SimpleDateFormat("MMMM yyyy", trainingSummaryViewHolder.itemView.getResources().getConfiguration().locale);
                    Calendar cal = Calendar.getInstance();
                    if (item.getStart() != 0) {
                        cal.setTimeInMillis(item.getStart());
                    }
                    sinceText = df.format(cal.getTime());
                }
                if (trainingSummaryViewHolder.mTrainingOverviewHost != null) {
                    if (trainingSummaryViewHolder.mLegacyLayout != null) {
                        trainingSummaryViewHolder.mLegacyLayout.setVisibility(View.GONE);
                    }
                    if (trainingSummaryViewHolder.mTrainingOverviewContainer != null) {
                        trainingSummaryViewHolder.mTrainingOverviewContainer.setVisibility(View.VISIBLE);
                    }
                    trainingSummaryViewHolder.mTrainingOverviewHost.bindSummary(new TrainingOverviewHost.SummaryBinding(
                            String.valueOf((int) item.getSteps()),
                            sinceText,
                            distance.getValue(),
                            distance.getUnit(),
                            calories.getValue(),
                            calories.getUnit(),
                            summaryDurationText));
                    break;
                }
                if (trainingSummaryViewHolder.mLegacyLayout != null) {
                    trainingSummaryViewHolder.mLegacyLayout.setVisibility(View.VISIBLE);
                }
                if (trainingSummaryViewHolder.mTrainingOverviewContainer != null) {
                    trainingSummaryViewHolder.mTrainingOverviewContainer.setVisibility(View.GONE);
                }
                if (trainingSummaryViewHolder.mTextViewSteps != null) {
                    trainingSummaryViewHolder.mTextViewSteps.setText(String.valueOf((int) item.getSteps()));
                }
                if (trainingSummaryViewHolder.mTextViewDistance != null) {
                    trainingSummaryViewHolder.mTextViewDistance.setText(distance.getValue());
                }
                if (trainingSummaryViewHolder.mTextViewCalories != null) {
                    trainingSummaryViewHolder.mTextViewCalories.setText(calories.getValue());
                }
                if (trainingSummaryViewHolder.mTextViewDuration != null) {
                    trainingSummaryViewHolder.mTextViewDuration.setText(summaryDurationText);
                }
                if (trainingSummaryViewHolder.mTextViewDistanceTitle != null) {
                    trainingSummaryViewHolder.mTextViewDistanceTitle.setText(distance.getUnit());
                }
                if (trainingSummaryViewHolder.mTextViewCaloriesTitle != null) {
                    trainingSummaryViewHolder.mTextViewCaloriesTitle.setText(calories.getUnit());
                }
                if(trainingSummaryViewHolder.mTextViewSince != null){
                    trainingSummaryViewHolder.mTextViewSince.setText(sinceText);
                }
                break;
            case VIEW_TYPE_MONTH_HEADLINE:
                MonthHeadlineViewHolder monthHeadlineViewHolder = (MonthHeadlineViewHolder) holder;
                if (monthHeadlineViewHolder.mTrainingOverviewHost != null) {
                    if (monthHeadlineViewHolder.mLegacyLayout != null) {
                        monthHeadlineViewHolder.mLegacyLayout.setVisibility(View.GONE);
                    }
                    if (monthHeadlineViewHolder.mTrainingOverviewContainer != null) {
                        monthHeadlineViewHolder.mTrainingOverviewContainer.setVisibility(View.VISIBLE);
                    }
                    monthHeadlineViewHolder.mTrainingOverviewHost.bindMonthHeadline(item.getName());
                    break;
                }
                if (monthHeadlineViewHolder.mLegacyLayout != null) {
                    monthHeadlineViewHolder.mLegacyLayout.setVisibility(View.VISIBLE);
                }
                if (monthHeadlineViewHolder.mTrainingOverviewContainer != null) {
                    monthHeadlineViewHolder.mTrainingOverviewContainer.setVisibility(View.GONE);
                }
                if (monthHeadlineViewHolder.mTextViewName != null) {
                    monthHeadlineViewHolder.mTextViewName.setText(item.getName());
                }
                break;
            case VIEW_TYPE_TRAINING_SESSION:
                final TrainingSessionViewHolder trainingSessionViewHolder = (TrainingSessionViewHolder) holder;
                distance = UnitHelper.formatKilometers(UnitHelper.metersToKilometers(item.getDistance()), trainingSessionViewHolder.itemView.getContext());
                calories = UnitHelper.formatCalories(item.getCalories(), trainingSessionViewHolder.itemView.getContext());
                String durationText = String.format(trainingSessionViewHolder.itemView.getResources().getConfiguration().locale, "%02d:%02d", ((item.getDuration() / 3600)), ((item.getDuration() - (item.getDuration() / 3600) * 3600) / 60));

                if (trainingSessionViewHolder.mTrainingCardHost != null) {
                    if (trainingSessionViewHolder.mCardViewLayout != null) {
                        trainingSessionViewHolder.mCardViewLayout.setVisibility(View.GONE);
                    }
                    trainingSessionViewHolder.mTrainingCardContainer.setVisibility(View.VISIBLE);
                    trainingSessionViewHolder.view.setClickable(false);
                    String dateText = "";
                    if (item.getStart() > 0) {
                        DateFormat dateFormat = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT,
                                trainingSessionViewHolder.itemView.getResources().getConfiguration().locale);
                        dateText = dateFormat.format(new Date(item.getStart()));
                    }
                    trainingSessionViewHolder.mTrainingCardHost.bindTrainingCard(new TrainingCardHost.Binding(
                            item.getName(),
                            item.getDescription(),
                            dateText,
                            String.valueOf((int) item.getSteps()),
                            distance.getValue(),
                            distance.getUnit(),
                            calories.getValue(),
                            calories.getUnit(),
                            durationText,
                            item.getFeeling(),
                            position == mExpandedPosition,
                            trainingSessionViewHolder.mTrainingCardActions));
                    break;
                }
                if (trainingSessionViewHolder.mCardViewLayout != null) {
                    trainingSessionViewHolder.mCardViewLayout.setVisibility(View.VISIBLE);
                }
                trainingSessionViewHolder.mTrainingCardContainer.setVisibility(View.GONE);

                if (trainingSessionViewHolder.mTextViewName != null) {
                    trainingSessionViewHolder.mTextViewName.setText(item.getName());
                }
                if (trainingSessionViewHolder.mTextViewDescription != null) {
                    trainingSessionViewHolder.mTextViewDescription.setText(item.getDescription());
                }
                if (trainingSessionViewHolder.mTextViewSteps != null) {
                    trainingSessionViewHolder.mTextViewSteps.setText(String.valueOf((int) item.getSteps()));
                }
                if (trainingSessionViewHolder.mTextViewDistance != null) {
                    trainingSessionViewHolder.mTextViewDistance.setText(distance.getValue());
                }
                if (trainingSessionViewHolder.mTextViewCalories != null) {
                    trainingSessionViewHolder.mTextViewCalories.setText(calories.getValue());
                }
                if (trainingSessionViewHolder.mTextViewDuration != null) {
                    trainingSessionViewHolder.mTextViewDuration.setText(durationText);
                }
                if (trainingSessionViewHolder.mRatingBarFeeling != null) {
                    trainingSessionViewHolder.mRatingBarFeeling.setRating(item.getFeeling());
                }
                if (trainingSessionViewHolder.mTextViewSmallSteps != null) {
                    trainingSessionViewHolder.mTextViewSmallSteps.setText(String.valueOf((int) item.getSteps()));
                }
                if (trainingSessionViewHolder.mTextViewSmallDuration != null) {
                    trainingSessionViewHolder.mTextViewSmallDuration.setText(durationText);
                }
                if (trainingSessionViewHolder.mTextViewSmallDistance != null) {
                    trainingSessionViewHolder.mTextViewSmallDistance.setText(distance.getValue());
                }
                if (trainingSessionViewHolder.mTextViewSmallName != null) {
                    trainingSessionViewHolder.mTextViewSmallName.setText(item.getName());
                }
                if (trainingSessionViewHolder.mTextViewDistanceTitle != null) {
                    trainingSessionViewHolder.mTextViewDistanceTitle.setText(distance.getUnit());
                }
                if (trainingSessionViewHolder.mTextViewSmallDistanceTitle != null) {
                    trainingSessionViewHolder.mTextViewSmallDistanceTitle.setText(distance.getUnit());
                }
                if (trainingSessionViewHolder.mTextViewCaloriesTitle != null) {
                    trainingSessionViewHolder.mTextViewCaloriesTitle.setText(calories.getUnit());
                }
                if (trainingSessionViewHolder.mRatingBarFeeling != null) {
                    final boolean isExpanded = position == mExpandedPosition;
                    trainingSessionViewHolder.mExpandedLayout.setVisibility(isExpanded ? View.VISIBLE : View.GONE);
                    trainingSessionViewHolder.mSmallLayout.setVisibility(isExpanded ? View.GONE : View.VISIBLE);
                    LinearLayout.LayoutParams layoutParams = (LinearLayout.LayoutParams) trainingSessionViewHolder.mCardViewLayout.getLayoutParams();
                    layoutParams.setMargins((isExpanded ? 0 : 8), (isExpanded ? 8 : 0), (isExpanded ? 0 : 8), (isExpanded ? 8 : 0));
                    trainingSessionViewHolder.view.setLayoutParams(layoutParams);
                    trainingSessionViewHolder.mCardViewLayout.setRadius((isExpanded) ? 4 : 0);
                    trainingSessionViewHolder.view.setActivated(isExpanded);
                    trainingSessionViewHolder.view.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            mExpandedPosition = isExpanded ? -1 : trainingSessionViewHolder.getAdapterPosition();
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
                                TransitionManager.beginDelayedTransition(recyclerView);
                            }
                            notifyDataSetChanged();
                        }
                    });
                }
                break;
        }
    }

    // Return the size of your data set (invoked by the layout manager)
    @Override
    public int getItemCount() {
        return (mItems != null) ? mItems.size() : 0;
    }

    public void setItems(List<Training> items) {
        this.mItems = items;
        this.notifyDataSetChanged();
    }

    public void removeItem(int position) {
        this.mItems.remove(position);
    }

    public void setOnItemClickListener(final OnItemClickListener mItemClickListener) {
        this.mItemClickListener = mItemClickListener;
    }

    public void setRecyclerView(RecyclerView recyclerView) {
        this.recyclerView = recyclerView;
    }

    public interface OnItemClickListener {
        void onItemClick(View view, int position);

        void onEditClick(View view, int position);

        void onRemoveClick(View view, int position);
    }

    public abstract class ViewHolder extends RecyclerView.ViewHolder {

        public ViewHolder(View itemView) {
            super(itemView);
        }
    }

    // Provide a reference to the views for each data item
    // Complex data items may need more than one view per item, and
    // you provide access to all the views for a data item in a view holder
    public class TrainingSessionViewHolder extends ViewHolder implements View.OnClickListener, PopupMenu.OnMenuItemClickListener {
        public TextView mTextViewName;
        public TextView mTextViewDescription;
        public TextView mTextViewSteps;
        public TextView mTextViewDistance;
        public TextView mTextViewCalories;
        public TextView mTextViewDuration;
        public ImageButton mImageButton;
        public RatingBar mRatingBarFeeling;
        public TextView mTextViewSmallSteps;
        public TextView mTextViewSmallDuration;
        public TextView mTextViewSmallDistance;
        public TextView mTextViewSmallName;

        public TextView mTextViewDistanceTitle;
        public TextView mTextViewSmallDistanceTitle;
        public TextView mTextViewCaloriesTitle;

        public RelativeLayout mSmallLayout;
        public LinearLayout mExpandedLayout;
        public View view;
        public CardView mCardViewLayout;
        public ViewGroup mTrainingCardContainer;
        public View mTrainingCardHostView;
        public TrainingCardHost mTrainingCardHost;

        public final TrainingCardHost.Actions mTrainingCardActions = new TrainingCardHost.Actions() {
            @Override
            public void onCardClicked() {
                int position = getAdapterPosition();
                if (position == RecyclerView.NO_POSITION) {
                    return;
                }
                boolean isExpanded = position == mExpandedPosition;
                mExpandedPosition = isExpanded ? -1 : position;
                if (recyclerView != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
                    TransitionManager.beginDelayedTransition(recyclerView);
                }
                notifyDataSetChanged();
            }

            @Override
            public void onMenuClicked() {
                View anchor = mTrainingCardHostView != null ? mTrainingCardHostView : itemView;
                showPopup(anchor, anchor.getContext());
            }
        };

        public TrainingSessionViewHolder(View v) {
            super(v);
            view = v;
            mCardViewLayout = v.findViewById(R.id.card_training_session);
            mSmallLayout = v.findViewById(R.id.card_training_session_small);
            mExpandedLayout = v.findViewById(R.id.card_training_session_expanded);
            mTextViewName = v.findViewById(R.id.training_card_title);
            mTextViewDescription = v.findViewById(R.id.training_card_description);
            mTextViewSteps = v.findViewById(R.id.training_card_steps);
            mTextViewDistance = v.findViewById(R.id.training_card_distance);
            mTextViewCalories = v.findViewById(R.id.training_card_calories);
            mTextViewDuration = v.findViewById(R.id.training_card_duration);
            mTextViewSmallSteps = v.findViewById(R.id.training_small_card_steps);
            mTextViewSmallDuration = v.findViewById(R.id.training_small_card_duration);
            mTextViewSmallDistance = v.findViewById(R.id.training_small_card_distance);
            mTextViewSmallName = v.findViewById(R.id.training_small_card_name);
            mTextViewDistanceTitle = v.findViewById(R.id.distanceTitle);
            mTextViewSmallDistanceTitle = v.findViewById(R.id.distance_title_small);
            mTextViewCaloriesTitle = (TextView) v.findViewById(R.id.calorieTitle);
            mRatingBarFeeling = v.findViewById(R.id.training_card_feeling);
            mImageButton = v.findViewById(R.id.training_card_menu);
            mTrainingCardContainer = v.findViewById(R.id.training_card_container);
            if (mTrainingCardContainer != null) {
                View trainingCard = LayoutInflater.from(v.getContext())
                        .inflate(R.layout.training_card, mTrainingCardContainer, false);
                mTrainingCardContainer.addView(trainingCard);
                if (trainingCard instanceof TrainingCardHost) {
                    mTrainingCardHost = (TrainingCardHost) trainingCard;
                    mTrainingCardHostView = trainingCard;
                }
            }
            if (mImageButton != null) {
                mImageButton.setOnClickListener(this);
            }
            view.setOnClickListener(this);
        }

        public void showPopup(View v, Context c) {
            PopupMenu popup = new PopupMenu(c, v);
            MenuInflater inflater = popup.getMenuInflater();
            inflater.inflate(R.menu.menu_card_training_session, popup.getMenu());
            popup.setOnMenuItemClickListener(this);
            popup.show();
        }

        @Override
        public void onClick(View view) {
            switch (view.getId()) {
                case R.id.card_training_session:
                    if (mItemClickListener != null) {
                        mItemClickListener.onItemClick(view, getLayoutPosition());
                    }
                    break;
                case R.id.training_card_menu:
                    showPopup(view, view.getContext());
                    break;
            }

        }

        @Override
        public boolean onMenuItemClick(MenuItem item) {
            int position = getLayoutPosition();
            if (position == RecyclerView.NO_POSITION) {
                return false;
            }
            switch (item.getItemId()) {
                case R.id.menu_edit:
                    if (mItemClickListener != null) {
                        mItemClickListener.onEditClick(view, position);
                        return true;
                    }
                    break;
                case R.id.menu_remove:
                    if (mItemClickListener != null) {
                        mItemClickListener.onRemoveClick(view, position);
                        return true;
                    }
                    break;
            }
            return false;
        }
    }

    public class MonthHeadlineViewHolder extends ViewHolder {
        public TextView mTextViewName;
        public View mLegacyLayout;
        public ViewGroup mTrainingOverviewContainer;
        public View mTrainingOverviewHostView;
        public TrainingOverviewHost mTrainingOverviewHost;

        public MonthHeadlineViewHolder(View v) {
            super(v);
            mTextViewName = v.findViewById(R.id.training_month_headline);
            mLegacyLayout = v.findViewById(R.id.training_overview_month_legacy);
            mTrainingOverviewContainer = v.findViewById(R.id.training_overview_month_container);
            if (mTrainingOverviewContainer != null) {
                View trainingOverview = LayoutInflater.from(v.getContext())
                        .inflate(R.layout.training_overview_month_headline, mTrainingOverviewContainer, false);
                mTrainingOverviewContainer.addView(trainingOverview);
                if (trainingOverview instanceof TrainingOverviewHost) {
                    mTrainingOverviewHost = (TrainingOverviewHost) trainingOverview;
                    mTrainingOverviewHostView = trainingOverview;
                }
            }
        }
    }

    public class TrainingSummaryViewHolder extends ViewHolder{
        public TextView mTextViewSteps;
        public TextView mTextViewDistance;
        public TextView mTextViewCalories;
        public TextView mTextViewDuration;
        public TextView mTextViewDistanceTitle;
        public TextView mTextViewCaloriesTitle;
        public TextView mTextViewSince;
        public View mLegacyLayout;
        public ViewGroup mTrainingOverviewContainer;
        public View mTrainingOverviewHostView;
        public TrainingOverviewHost mTrainingOverviewHost;

        public TrainingSummaryViewHolder(View v) {
            super(v);
            mTextViewSteps = v.findViewById(R.id.training_card_steps);
            mTextViewDistance = v.findViewById(R.id.training_card_distance);
            mTextViewCalories = v.findViewById(R.id.training_card_calories);
            mTextViewDuration = v.findViewById(R.id.training_card_duration);
            mTextViewDistanceTitle = v.findViewById(R.id.training_distance_title);
            mTextViewCaloriesTitle = (TextView) v.findViewById(R.id.calorieTitle);
            mTextViewSince = v.findViewById(R.id.training_card_since);
            mLegacyLayout = v.findViewById(R.id.training_overview_summary_legacy);
            mTrainingOverviewContainer = v.findViewById(R.id.training_overview_summary_container);
            if (mTrainingOverviewContainer != null) {
                View trainingOverview = LayoutInflater.from(v.getContext())
                        .inflate(R.layout.training_overview_summary, mTrainingOverviewContainer, false);
                mTrainingOverviewContainer.addView(trainingOverview);
                if (trainingOverview instanceof TrainingOverviewHost) {
                    mTrainingOverviewHost = (TrainingOverviewHost) trainingOverview;
                    mTrainingOverviewHostView = trainingOverview;
                }
            }

        }
    }
}