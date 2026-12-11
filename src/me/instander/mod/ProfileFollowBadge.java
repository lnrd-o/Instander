package me.instander.mod;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.RelativeLayout;
import android.widget.TextView;
import com.instagram.common.session.UserSession;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import lxshim._02ek;
import lxshim._03oU;
import lxshim._05lX;
import lxshim._0Bks;
import lxshim._0Bl5;
import lxshim._0CGj;
import lxshim._0CJ1;
import lxshim._0Pc6;

/**
 * Displays a "Follows you" / "Not following you" pill badge on user profiles.
 * Hooked into LX/0Bl5.bindView (UserDetail profile header) and LX/0Apy.A0E (expanded pfp).
 */
public final class ProfileFollowBadge {
    private static final String TAG = "Instander";
    private static final String BADGE_TAG = "instander_follows_you_badge_row";
    private static final int ID_ACTION_BUTTONS_ROW = 0x7f0b308c;
    private static final int HASH_PK_ID = 0xd1b;
    private static final int HASH_FOLLOWED_BY = 0x5f7796e6;
    private static final int ITEM_TYPE_ACTION_BUTTONS = 3;

    private static final Map<View, String> sBoundUids =
            Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<View, Integer> sOrigTopMargins =
            Collections.synchronizedMap(new WeakHashMap<>());

    private ProfileFollowBadge() {}

    /**
     * Hooked at tail of LX/0Bl5.bindView(int viewType, View convertView, Object model, Object state).
     */
    public static void onBindHeaderView(final _0Bl5 binder, final int viewType, final View convertView, final Object modelObj) {
        if (viewType != ITEM_TYPE_ACTION_BUTTONS || convertView == null) return;
        try {
            if (!ModConfig.isShowFollowBadgeEnabled()) {
                hideBadge(convertView);
                return;
            }
            if (!(modelObj instanceof _0Bks)) {
                hideBadge(convertView);
                return;
            }
            _0Bks model = (_0Bks) modelObj;
            _0CGj userTree = model.A09;
            if (userTree == null || userTree.A01 == null) {
                hideBadge(convertView);
                return;
            }

            final UserSession session = binder != null ? binder.A05 : null;
            final String targetUid = safeExtractUid(userTree);
            if (targetUid == null || targetUid.isEmpty()) {
                hideBadge(convertView);
                return;
            }
            if ((session != null && session.userId != null && session.userId.equals(targetUid))
                    || UnfollowerTracker.isSelfUser(targetUid)) {
                sBoundUids.put(convertView, targetUid);
                hideBadge(convertView);
                return;
            }

            sBoundUids.put(convertView, targetUid);
            Boolean followedBy = resolveFollowedByFromHeader(session, userTree, targetUid);
            Log.d(TAG, "FollowBadge: bind profile actions uid=" + targetUid + " localFollowedBy=" + followedBy);

            if (followedBy != null) {
                final boolean val = followedBy;
                renderOnActionRow(convertView, targetUid, val);
            } else {
                hideBadge(convertView);
                UnfollowerTracker.fetchFollowsViewer(targetUid, result -> {
                    if (result != null && targetUid.equals(sBoundUids.get(convertView))) {
                        renderOnActionRow(convertView, targetUid, result);
                    }
                });
            }
        } catch (Throwable t) {
            Log.w(TAG, "FollowBadge header bind error", t);
        }
    }

    /**
     * Legacy expanded profile picture hook (LX/0Apy.A0E).
     */
    public static void onBindFollowSection(final UserSession session, final _0Pc6 holder, final _05lX user) {
        if (!ModConfig.isShowFollowBadgeEnabled() || holder == null || user == null) return;
        try {
            final String targetUid = user.A08 != null ? user.A08.A7x : null;
            if ((session != null && session.userId != null && session.userId.equals(targetUid))
                    || UnfollowerTracker.isSelfUser(targetUid)) {
                return;
            }
            Boolean followedBy = resolveFollowedByFromUser(user, targetUid);
            final View container = resolveTargetContainer(holder);
            if (container == null) return;
            sBoundUids.put(container, targetUid != null ? targetUid : "");

            if (followedBy != null) {
                final boolean val = followedBy;
                container.post(() -> renderBadge(holder, val));
            } else if (targetUid != null && !targetUid.isEmpty()) {
                UnfollowerTracker.fetchFollowsViewer(targetUid, result -> {
                    if (result != null && targetUid.equals(sBoundUids.get(container))) {
                        renderBadge(holder, result);
                    }
                });
            }
        } catch (Throwable ignored) {}
    }

    private static String safeExtractUid(_0CGj userTree) {
        try {
            return userTree.A01.DBn(HASH_PK_ID);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Boolean resolveFollowedByFromHeader(UserSession session, _0CGj userTree, String targetUid) {
        try {
            _0CJ1 fs = userTree.A03();
            if (fs != null && fs.A01 != null) {
                Boolean direct = fs.A01.Clu(HASH_FOLLOWED_BY);
                if (direct != null) return direct;
            }
        } catch (Throwable ignored) {}

        if (session != null && userTree.A01 != null) {
            try {
                _02ek store = _02ek.A00(session);
                if (store != null) {
                    _05lX user = _03oU.A01(userTree.A01, store, false);
                    Boolean fromUser = resolveFollowedByFromUser(user, targetUid);
                    if (fromUser != null) return fromUser;
                }
            } catch (Throwable ignored) {}
        }

        return UnfollowerTracker.getCachedFollowsViewer(targetUid);
    }

    private static Boolean resolveFollowedByFromUser(_05lX user, String targetUid) {
        if (user != null) {
            if (user.A08 != null) {
                if (user.A08.A17 != null) {
                    try {
                        Boolean b = user.A08.A17.Bya();
                        if (b != null) return b;
                    } catch (Throwable ignored) {}
                }
                if (user.A08.A2B != null) {
                    return user.A08.A2B;
                }
            }
            if (user.A06 != null) {
                try {
                    Boolean pando = user.A06.getOptionalBooleanValueByHashCode(HASH_FOLLOWED_BY);
                    if (pando != null) return pando;
                } catch (Throwable ignored) {}
            }
        }
        return UnfollowerTracker.getCachedFollowsViewer(targetUid);
    }

    private static void renderOnActionRow(View convertView, String expectedUid, boolean followsYou) {
        try {
            if (expectedUid != null && !expectedUid.equals(sBoundUids.get(convertView))) return;
            Context ctx = convertView.getContext();
            if (ctx == null) return;

            TextView badge = findExistingBadge(convertView);
            if (badge == null) {
                badge = createAndAttachActionBadge(convertView, ctx);
                if (badge == null) return;
            }
            applyPillStyle(badge, ctx, followsYou);
            badge.setVisibility(View.VISIBLE);
        } catch (Throwable t) {
            Log.w(TAG, "FollowBadge renderOnActionRow error", t);
        }
    }

    private static void hideBadge(View convertView) {
        try {
            TextView existing = findExistingBadge(convertView);
            if (existing != null) {
                existing.setVisibility(View.GONE);
            }
            View anchor = convertView.findViewById(ID_ACTION_BUTTONS_ROW);
            if (anchor != null && sOrigTopMargins.containsKey(anchor)) {
                ViewGroup.LayoutParams lp = anchor.getLayoutParams();
                if (lp instanceof ViewGroup.MarginLayoutParams) {
                    ViewGroup.MarginLayoutParams mlp = (ViewGroup.MarginLayoutParams) lp;
                    mlp.topMargin = sOrigTopMargins.get(anchor);
                    anchor.setLayoutParams(mlp);
                }
            }
        } catch (Throwable ignored) {}
    }

    private static TextView createAndAttachActionBadge(View convertView, Context ctx) {
        float d = ctx.getResources().getDisplayMetrics().density;
        TextView badge = buildBadgeTextView(ctx, d);

        View buttonsRow = convertView.findViewById(ID_ACTION_BUTTONS_ROW);
        ViewGroup host = null;
        if (buttonsRow != null && buttonsRow.getParent() instanceof ViewGroup) {
            host = (ViewGroup) buttonsRow.getParent();
        } else if (convertView instanceof ViewGroup) {
            host = (ViewGroup) convertView;
        }
        if (host == null) return null;

        if (host instanceof LinearLayout && ((LinearLayout) host).getOrientation() == LinearLayout.VERTICAL) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            int sideMargin = buttonsRow != null && buttonsRow.getPaddingLeft() > 0
                    ? Math.max(buttonsRow.getPaddingLeft(), Math.round(11 * d))
                    : Math.round(14 * d);
            lp.leftMargin = sideMargin;
            lp.topMargin = Math.round(2 * d);
            lp.bottomMargin = Math.round(6 * d);
            badge.setLayoutParams(lp);
            int idx = buttonsRow != null ? Math.max(0, host.indexOfChild(buttonsRow)) : 0;
            host.addView(badge, idx);
            return badge;
        }

        // FrameLayout / RelativeLayout / ConstraintLayout fallback: reserve top space on buttonsRow idempotently
        if (buttonsRow != null && buttonsRow.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
            ViewGroup.MarginLayoutParams anchorLp = (ViewGroup.MarginLayoutParams) buttonsRow.getLayoutParams();
            if (!sOrigTopMargins.containsKey(buttonsRow)) {
                sOrigTopMargins.put(buttonsRow, anchorLp.topMargin);
            }
            int baseTop = sOrigTopMargins.get(buttonsRow);
            anchorLp.topMargin = baseTop + Math.round(28 * d);
            buttonsRow.setLayoutParams(anchorLp);
        }

        if (host instanceof FrameLayout) {
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                    Gravity.TOP | Gravity.START);
            lp.leftMargin = Math.round(16 * d);
            lp.topMargin = Math.round(2 * d);
            badge.setLayoutParams(lp);
            host.addView(badge);
            return badge;
        }

        if (host instanceof RelativeLayout) {
            RelativeLayout.LayoutParams lp = new RelativeLayout.LayoutParams(
                    RelativeLayout.LayoutParams.WRAP_CONTENT, RelativeLayout.LayoutParams.WRAP_CONTENT);
            lp.addRule(RelativeLayout.ALIGN_PARENT_TOP);
            lp.addRule(RelativeLayout.ALIGN_PARENT_START);
            lp.leftMargin = Math.round(16 * d);
            lp.topMargin = Math.round(2 * d);
            badge.setLayoutParams(lp);
            host.addView(badge);
            return badge;
        }

        ViewGroup.MarginLayoutParams mlp = new ViewGroup.MarginLayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mlp.leftMargin = Math.round(16 * d);
        mlp.topMargin = Math.round(2 * d);
        badge.setLayoutParams(mlp);
        host.addView(badge, 0);
        return badge;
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
            applyPillStyle(badge, ctx, followsYou);
            badge.setVisibility(View.VISIBLE);
        } catch (Throwable ignored) {}
    }

    private static TextView findExistingBadge(View root) {
        View found = root.findViewWithTag(BADGE_TAG);
        return (found instanceof TextView) ? (TextView) found : null;
    }

    private static TextView buildBadgeTextView(Context ctx, float d) {
        TextView badge = new TextView(ctx);
        badge.setTag(BADGE_TAG);
        badge.setTextSize(11.5f);
        badge.setTypeface(null, Typeface.BOLD);
        int ph = Math.round(10 * d);
        int pv = Math.round(3 * d);
        badge.setPadding(ph, pv, ph, pv);
        badge.setGravity(Gravity.CENTER);
        return badge;
    }

    private static void applyPillStyle(TextView badge, Context ctx, boolean followsYou) {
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
    }

    private static TextView createAndAttachBadge(_0Pc6 holder, Context ctx) {
        float d = ctx.getResources().getDisplayMetrics().density;
        TextView badge = buildBadgeTextView(ctx, d);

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
