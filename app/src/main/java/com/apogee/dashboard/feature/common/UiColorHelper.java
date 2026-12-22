package com.apogee.dashboard.feature.common;

import android.content.Context;
import com.apogee.dashboard.R;
import com.apogee.dashboard.core.domain.Launch;
import com.apogee.dashboard.core.domain.LaunchPrecision;
import com.apogee.dashboard.core.domain.LaunchStatus;

/**
 * API 22-compatible color and status badge presentation helpers.
 */
public final class UiColorHelper {
    public static final class StatusBadge {
        public final int labelRes;
        public final int textColorRes;
        public final int dotDrawableRes;

        public StatusBadge(int labelRes, int textColorRes, int dotDrawableRes) {
            this.labelRes = labelRes;
            this.textColorRes = textColorRes;
            this.dotDrawableRes = dotDrawableRes;
        }
    }

    private UiColorHelper() {
    }

    @SuppressWarnings("deprecation")
    public static int getColor(Context context, int colorResId) {
        return context.getResources().getColor(colorResId);
    }

    public static StatusBadge badgeFor(Launch launch, long nowUtc) {
        if (launch == null) {
            return new StatusBadge(
                    R.string.status_unconfirmed,
                    R.color.apogee_text_secondary,
                    R.drawable.bg_status_dot_neutral);
        }
        LaunchStatus status = launch.getStatus();
        if (status == LaunchStatus.HOLD) {
            return new StatusBadge(
                    R.string.status_hold,
                    R.color.apogee_warning,
                    R.drawable.bg_status_dot_warn);
        }
        if (status == LaunchStatus.IN_FLIGHT) {
            return new StatusBadge(
                    R.string.status_in_flight,
                    R.color.apogee_positive,
                    R.drawable.bg_status_dot);
        }
        if (status.isActive()
                && launch.getPrecision() == LaunchPrecision.EXACT
                && launch.getNetUtc() != null
                && launch.getNetUtc() <= nowUtc) {
            return new StatusBadge(
                    R.string.status_awaiting_update,
                    R.color.apogee_warning,
                    R.drawable.bg_status_dot_warn);
        }
        if (status == LaunchStatus.TENTATIVE) {
            return new StatusBadge(
                    R.string.status_tentative,
                    R.color.apogee_warning,
                    R.drawable.bg_status_dot_warn);
        }
        if (status == LaunchStatus.SCHEDULED) {
            return new StatusBadge(
                    R.string.status_scheduled,
                    R.color.apogee_positive,
                    R.drawable.bg_status_dot);
        }
        return new StatusBadge(
                R.string.status_unconfirmed,
                R.color.apogee_text_secondary,
                R.drawable.bg_status_dot_neutral);
    }
}
