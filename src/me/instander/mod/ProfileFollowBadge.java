package me.instander.mod;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.instagram.common.session.UserSession;
import lxshim._05lX;
import lxshim._0Pc6;

/**
 * Displays a "Follows you" / "Does not follow you" pill badge on other users' profile headers.
 */
public final class ProfileFollowBadge {
    private static final String BADGE_TAG = "instander_follows_you_badge_row";
    private static final int HASH_FOLLOWED_BY = 0x5f7796e6;

    private ProfileFollowBadge() {}

    /**
     * Hooked at entry of LX/0Apy.A0E(...) when binding another user's profile follow bar.
     */
    public static void onBindFollowSection(final UserSession session, final _0Pc6 holder, final _05lX user) {
        if (!ModConfig.isShowFollowBadgeEnabled() || holder == null || user == null) return;
        try {
            final String targetUid = user.A08 != null ? user.A08.A7x : null;
            if (session != null && session.userId != null && session.userId.equals(targetUid)) {
                return;
            }
            Boolean followedBy = resolveFollowedBy(user, targetUid);
            final View container = resolveTargetContainer(holder);
            if (container == null) return;

            if (followedBy != null) {
                final boolean val = followedBy;
                container.post(() -> renderBadge(holder, val));
            } else if (targetUid != null && !targetUid.isEmpty()) {
                UnfollowerTracker.fetchFollowsViewer(targetUid, result -> {
                    if (result != null) {
                        renderBadge(holder, result);
                    }
                });
            }
        } catch (Throwable ignored) {}
    }

    private static Boolean resolveFollowedBy(_05lX user, String targetUid) {
        if (user.A08 != null && user.A08.A2B != null) {
            return user.A08.A2B;
        }
        if (user.A06 != null) {
            try {
                Boolean pando = user.A06.getOptionalBooleanValueByHashCode(HASH_FOLLOWED_BY);
                if (pando != null) return pando;
            } catch (Throwable ignored) {}
        }
        return UnfollowerTracker.getCachedFollowsViewer(targetUid);
    }

    private static View resolveTargetContainer(_0Pc6 holder) {
        if (holder.A0E != null) return holder.A0E;
        return holder.A09;
    }

    private static void renderBadge(_0Pc6 holder, boolean followsYou) {
        try {
            View root = holder.A09 != null ? holder.A09 : holder.A0E;
            if (root == null) return;
            Context ctx = root.getContext();
            if (ctx == null) return;

            TextView badge = findExistingBadge(root);
            if (badge == null) {
                badge = createAndAttachBadge(holder, ctx);
                if (badge == null) return;
            }

            float d = ctx.getResources().getDisplayMetrics().density;
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(Math.round(99 * d));
            if (followsYou) {
                badge.setText("Follows you");
                badge.setTextColor(Color.parseColor("#6EE7B7"));
                bg.setColor(Color.parseColor("#064E3B"));
                bg.setStroke(Math.round(1 * d), Color.parseColor("#10B981"));
            } else {
                badge.setText("Not following you");
                badge.setTextColor(Color.parseColor("#FDA4AF"));
                bg.setColor(Color.parseColor("#3F1D2B"));
                bg.setStroke(Math.round(1 * d), Color.parseColor("#E11D48"));
            }
            badge.setBackground(bg);
            badge.setVisibility(View.VISIBLE);
        } catch (Throwable ignored) {}
    }

    private static TextView findExistingBadge(View root) {
        View found = root.findViewWithTag(BADGE_TAG);
        return (found instanceof TextView) ? (TextView) found : null;
    }

    private static TextView createAndAttachBadge(_0Pc6 holder, Context ctx) {
        float d = ctx.getResources().getDisplayMetrics().density;
        TextView badge = new TextView(ctx);
        badge.setTag(BADGE_TAG);
        badge.setTextSize(11.5f);
        badge.setTypeface(null, Typeface.BOLD);
        int ph = Math.round(10 * d);
        int pv = Math.round(3 * d);
        badge.setPadding(ph, pv, ph, pv);
        badge.setGravity(Gravity.CENTER);

        // Prefer inserting directly above prominent_follow_button_container inside a vertical LinearLayout
        if (holder.A0E != null) {
            ViewParent p = holder.A0E.getParent();
            if (p instanceof LinearLayout && ((LinearLayout) p).getOrientation() == LinearLayout.VERTICAL) {
                LinearLayout parent = (LinearLayout) p;
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                lp.leftMargin = holder.A0E.getPaddingLeft() > 0 ? holder.A0E.getPaddingLeft() : Math.round(16 * d);
                lp.topMargin = Math.round(4 * d);
                lp.bottomMargin = Math.round(4 * d);
                badge.setLayoutParams(lp);
                int idx = parent.indexOfChild(holder.A0E);
                parent.addView(badge, Math.max(0, idx));
                return badge;
            }
        }

        if (holder.A09 instanceof LinearLayout && ((LinearLayout) holder.A09).getOrientation() == LinearLayout.VERTICAL) {
            LinearLayout rootLl = (LinearLayout) holder.A09;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.leftMargin = Math.round(16 * d);
            lp.topMargin = Math.round(4 * d);
            lp.bottomMargin = Math.round(4 * d);
            badge.setLayoutParams(lp);
            rootLl.addView(badge);
            return badge;
        }
        return null;
    }
}
