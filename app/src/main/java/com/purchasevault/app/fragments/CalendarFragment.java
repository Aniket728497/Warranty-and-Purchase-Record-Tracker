package com.purchasevault.app.fragments;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.LinearInterpolator;
import android.view.animation.PathInterpolator;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.ColorUtils;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.color.MaterialColors;
import com.purchasevault.app.R;
import com.purchasevault.app.activities.PurchaseFlowActivity;
import com.purchasevault.app.adapters.CalendarDayAdapter;
import com.purchasevault.app.adapters.CalendarEventAdapter;
import com.purchasevault.app.adapters.CalendarUpcomingDeadlineAdapter;
import com.purchasevault.app.databinding.FragmentCalendarBinding;
import com.purchasevault.app.models.DeadlineEvent;
import com.purchasevault.app.utils.HapticUtils;
import com.purchasevault.app.viewmodels.CalendarViewModel;

/**
 * Calendar screen displaying purchase warranty expirations, return deadlines,
 * cached public holidays, and an interactive Upcoming Deadlines list.
 */
public class CalendarFragment extends Fragment {

    private static final long INDICATOR_ANIM_DURATION_MS = 360L;

    private FragmentCalendarBinding binding;
    private CalendarViewModel viewModel;
    private CalendarDayAdapter dayAdapter;
    private CalendarEventAdapter eventAdapter;
    private CalendarUpcomingDeadlineAdapter upcomingDeadlineAdapter;

    private String currentMonthKey = "";
    private int lastSelectedPos = RecyclerView.NO_POSITION;
    private boolean pendingAnimate = false;
    @Nullable
    private ValueAnimator indicatorAnimator;
    private final PathInterpolator travelInterpolator = new PathInterpolator(0.20f, 0f, 0f, 1f);

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentCalendarBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        viewModel = new ViewModelProvider(requireActivity()).get(CalendarViewModel.class);
        setupBottomFadeScrim();
        setupRecyclerViews();
        setupListeners();
        observeViewModel();
    }

    private void setupBottomFadeScrim() {
        int bgColor = MaterialColors.getColor(binding.getRoot(), android.R.attr.colorBackground);
        GradientDrawable scrim = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{
                        ColorUtils.setAlphaComponent(bgColor, 0),
                        ColorUtils.setAlphaComponent(bgColor, 165),
                        ColorUtils.setAlphaComponent(bgColor, 245)
                }
        );
        binding.calendarBottomFade.setBackground(scrim);
    }

    private void setupRecyclerViews() {
        dayAdapter = new CalendarDayAdapter(date -> {
            HapticUtils.performLightTap(binding.rvCalendarGrid);
            viewModel.selectDate(date);
        });
        binding.rvCalendarGrid.setLayoutManager(new GridLayoutManager(requireContext(), 7));
        binding.rvCalendarGrid.setItemAnimator(null);
        binding.rvCalendarGrid.setAdapter(dayAdapter);
        binding.rvCalendarGrid.addOnLayoutChangeListener(
                (v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
                    boolean sizeChanged = (right - left) != (oldRight - oldLeft)
                            || (bottom - top) != (oldBottom - oldTop);
                    if (sizeChanged && !pendingAnimate
                            && lastSelectedPos != RecyclerView.NO_POSITION
                            && (indicatorAnimator == null || !indicatorAnimator.isRunning())) {
                        positionSelectionIndicator(lastSelectedPos, false);
                    }
                }
        );

        eventAdapter = new CalendarEventAdapter(this::openPurchaseDetails);
        binding.rvDayEvents.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvDayEvents.setAdapter(eventAdapter);

        upcomingDeadlineAdapter = new CalendarUpcomingDeadlineAdapter(event -> {
            animateMonthSwitch();
            viewModel.jumpToDate(event.getStorageDate());
            binding.calendarScrollView.smoothScrollTo(0, 0);
        });
        binding.rvCalendarUpcomingDeadlines.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvCalendarUpcomingDeadlines.setAdapter(upcomingDeadlineAdapter);
    }

    private void setupListeners() {
        binding.btnPrevMonth.setOnClickListener(v -> {
            animateMonthSwitch();
            viewModel.previousMonth();
        });
        binding.btnNextMonth.setOnClickListener(v -> {
            animateMonthSwitch();
            viewModel.nextMonth();
        });
    }

    private void animateMonthSwitch() {
        binding.rvCalendarGrid.setAlpha(0.4f);
        binding.rvCalendarGrid.animate().alpha(1f).setDuration(180).start();
    }

    private void observeViewModel() {
        viewModel.getMonthYearTitle().observe(getViewLifecycleOwner(),
                title -> binding.tvMonthYear.setText(title));

        viewModel.getDayCells().observe(getViewLifecycleOwner(), cells -> {
            dayAdapter.submitList(cells);
            String nextMonthKey = dayAdapter.getMonthKey();
            int nextSelectedPos = dayAdapter.getSelectedPosition();

            boolean monthChanged = !nextMonthKey.equals(currentMonthKey);
            boolean selectionChanged = nextSelectedPos != lastSelectedPos;
            currentMonthKey = nextMonthKey;
            lastSelectedPos = nextSelectedPos;

            if (nextSelectedPos == RecyclerView.NO_POSITION) {
                if (indicatorAnimator != null) {
                    indicatorAnimator.cancel();
                    indicatorAnimator = null;
                }
                binding.calendarSelectionIndicator.setVisibility(View.INVISIBLE);
                return;
            }

            final boolean animate = !monthChanged && selectionChanged;
            pendingAnimate = animate;
            binding.rvCalendarGrid.post(() -> {
                pendingAnimate = false;
                positionSelectionIndicator(nextSelectedPos, animate);
            });
        });

        viewModel.getSelectedDateLabel().observe(getViewLifecycleOwner(),
                label -> binding.tvSelectedDateLabel.setText(label));

        viewModel.getSelectedStorageDate().observe(getViewLifecycleOwner(),
                storageDate -> upcomingDeadlineAdapter.setSelectedStorageDate(storageDate));

        viewModel.getSelectedDayItems().observe(getViewLifecycleOwner(), items -> {
            eventAdapter.submitList(items);
            boolean empty = items == null || items.isEmpty();
            binding.rvDayEvents.setVisibility(empty ? View.GONE : View.VISIBLE);
            binding.tvNoEvents.setVisibility(empty ? View.VISIBLE : View.GONE);
        });

        viewModel.getUpcomingDeadlines().observe(getViewLifecycleOwner(), deadlines -> {
            upcomingDeadlineAdapter.submitList(deadlines);
            boolean empty = deadlines == null || deadlines.isEmpty();
            binding.rvCalendarUpcomingDeadlines.setVisibility(empty ? View.GONE : View.VISIBLE);
            binding.tvNoUpcomingDeadlines.setVisibility(empty ? View.VISIBLE : View.GONE);
        });
    }

    private void positionSelectionIndicator(int adapterPos, boolean animate) {
        if (binding == null || !isAdded()) {
            return;
        }
        RecyclerView.ViewHolder vh = binding.rvCalendarGrid.findViewHolderForAdapterPosition(adapterPos);
        if (vh == null) {
            return;
        }
        View circleSlot = vh.itemView.findViewById(R.id.day_highlight_circle);
        if (circleSlot == null) {
            return;
        }

        float targetX = vh.itemView.getLeft() + circleSlot.getLeft();
        float targetY = vh.itemView.getTop() + circleSlot.getTop();
        View indicator = binding.calendarSelectionIndicator;

        if (indicatorAnimator != null) {
            indicatorAnimator.cancel();
            indicatorAnimator = null;
        }

        if (!animate
                || indicator.getVisibility() != View.VISIBLE
                || !ValueAnimator.areAnimatorsEnabled()) {
            indicator.setVisibility(View.VISIBLE);
            indicator.setRotation(0f);
            indicator.setScaleX(1f);
            indicator.setScaleY(1f);
            indicator.setTranslationX(targetX);
            indicator.setTranslationY(targetY);
            return;
        }

        float startX = indicator.getTranslationX();
        float startY = indicator.getTranslationY();
        float dx = targetX - startX;
        float dy = targetY - startY;
        if (Math.hypot(dx, dy) < 1.0) {
            indicator.setRotation(0f);
            indicator.setScaleX(1f);
            indicator.setScaleY(1f);
            indicator.setTranslationX(targetX);
            indicator.setTranslationY(targetY);
            return;
        }

        final float angleDeg = (float) Math.toDegrees(Math.atan2(dy, dx));
        indicator.setPivotX(indicator.getWidth() / 2f);
        indicator.setPivotY(indicator.getHeight() / 2f);
        indicator.setRotation(angleDeg);

        indicatorAnimator = ValueAnimator.ofFloat(0f, 1f);
        indicatorAnimator.setDuration(INDICATOR_ANIM_DURATION_MS);
        indicatorAnimator.setInterpolator(new LinearInterpolator());
        indicatorAnimator.addUpdateListener(anim -> {
            if (binding == null) {
                return;
            }
            float t = (float) anim.getAnimatedValue();

            // Phase A (0.00 - 0.14): brief anticipation compression along travel axis
            float anticipation = t < 0.14f
                    ? (float) Math.sin((t / 0.14f) * Math.PI)
                    : 0f;

            // Phase B (0.14 - 0.80): 2D travel + stretch along direction of movement
            float travelU = clamp01((t - 0.14f) / 0.66f);
            float easeTravel = travelInterpolator.getInterpolation(travelU);
            float curX = startX + dx * easeTravel;
            float curY = startY + dy * easeTravel;
            float travelStretch = (float) Math.sin(travelU * Math.PI);

            // Phase C & D (0.76 - 1.00): brief arrival compression & smooth settle
            float arrival = t > 0.76f
                    ? (float) Math.sin(((t - 0.76f) / 0.24f) * Math.PI)
                    : 0f;

            float scaleAlong = 1f - 0.08f * anticipation + 0.18f * travelStretch - 0.09f * arrival;
            float scalePerp = 1f + 0.06f * anticipation - 0.06f * travelStretch + 0.06f * arrival;

            indicator.setTranslationX(curX);
            indicator.setTranslationY(curY);
            indicator.setScaleX(scaleAlong);
            indicator.setScaleY(scalePerp);
        });
        indicatorAnimator.addListener(new AnimatorListenerAdapter() {
            private boolean canceled = false;

            @Override
            public void onAnimationCancel(Animator animation) {
                canceled = true;
            }

            @Override
            public void onAnimationEnd(Animator animation) {
                if (!canceled && binding != null) {
                    indicator.setRotation(0f);
                    indicator.setScaleX(1f);
                    indicator.setScaleY(1f);
                    indicator.setTranslationX(targetX);
                    indicator.setTranslationY(targetY);
                }
            }
        });
        indicatorAnimator.start();
    }

    private static float clamp01(float v) {
        return Math.max(0f, Math.min(1f, v));
    }

    private void openPurchaseDetails(@NonNull DeadlineEvent event) {
        if (getParentFragmentManager().findFragmentByTag(QuickPurchaseOverviewBottomSheet.TAG) != null) {
            return;
        }
        QuickPurchaseOverviewBottomSheet
                .newInstance(event.getPurchaseId(), event.getEventType())
                .show(getParentFragmentManager(), QuickPurchaseOverviewBottomSheet.TAG);
    }

    @Override
    public void onDestroyView() {
        if (indicatorAnimator != null) {
            indicatorAnimator.cancel();
            indicatorAnimator = null;
        }
        super.onDestroyView();
        binding = null;
    }
}
