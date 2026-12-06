package com.memorialo.app

import com.memorialo.app.core.i18n.SupportedLocale
import com.memorialo.app.domain.AccessDecision
import com.memorialo.app.domain.LocalAppState
import com.memorialo.app.domain.MonetizationPolicy
import com.memorialo.app.domain.RewardedActionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class MonetizationPolicyTest {

    private fun baseState(
        isPro: Boolean = false,
        extraCredits: Int = 0,
        weekUnlockedUntilMs: Long = 0L,
        proFreezes: Int = 0,
    ) = LocalAppState(
        localDeviceId = "dev-1",
        loggedInUserId = null,
        loggedInEmail = null,
        preferredLocale = SupportedLocale.ES,
        localeConfirmedOnRegister = false,
        lastPullServerVersion = 0L,
        isProCached = isPro,
        proEntitlementUntilMs = if (isPro) 2_000_000L else null,
        proMonthlyFreezesRemaining = proFreezes,
        extraHabitCredits = extraCredits,
        weekEditUnlockedUntilMs = weekUnlockedUntilMs,
    )

    @Test
    fun `enforces 2 free habits, 3 rewarded video gates, and locked $2_99 & $24_99 Pro pricing`() {
        val now = 1_000_000L
        val today = LocalDate.of(2026, 12, 3)

        assertEquals(2.99, MonetizationPolicy.PRO_MONTHLY_USD, 0.001)
        assertEquals(24.99, MonetizationPolicy.PRO_YEARLY_USD, 0.001)
        assertEquals(30, MonetizationPolicy.PRO_YEARLY_DISCOUNT_PCT)

        val free = baseState()
        assertEquals(
            AccessDecision.RequiresRewardedAd(RewardedActionType.CREATE_EXTRA_HABIT),
            MonetizationPolicy.evaluateCreateHabit(0, free, now),
        )
        assertEquals(
            AccessDecision.RequiresRewardedAd(RewardedActionType.CREATE_EXTRA_HABIT),
            MonetizationPolicy.evaluateCreateHabit(2, free, now),
        )
        assertEquals(
            AccessDecision.RequiresRewardedAd(RewardedActionType.VIEW_STATS),
            MonetizationPolicy.evaluateViewStats(free, now),
        )
        assertEquals(
            AccessDecision.RequiresRewardedAd(RewardedActionType.FIRST_DAILY_LOG),
            MonetizationPolicy.evaluateFirstDailyLog(alreadyWatchedToday = false, state = free, nowEpochMs = now),
        )
        assertEquals(
            AccessDecision.AllowedFree,
            MonetizationPolicy.evaluateFirstDailyLog(alreadyWatchedToday = true, state = free, nowEpochMs = now),
        )

        val withCredit = baseState(extraCredits = 1)
        assertEquals(
            AccessDecision.AllowedWithCredit(0),
            MonetizationPolicy.evaluateCreateHabit(2, withCredit, now),
        )

        // Today is free; yesterday requires UNLOCK_WEEK_LOGS video unless unlocked; > 6 days requires Pro
        assertEquals(AccessDecision.AllowedFree, MonetizationPolicy.evaluateEditDateLog(today, today, free, now))
        assertEquals(
            AccessDecision.RequiresRewardedAd(RewardedActionType.UNLOCK_WEEK_LOGS),
            MonetizationPolicy.evaluateEditDateLog(today.minusDays(2), today, free, now),
        )
        assertEquals(
            AccessDecision.AllowedFree,
            MonetizationPolicy.evaluateEditDateLog(today.minusDays(2), today, baseState(weekUnlockedUntilMs = now + 60_000L), now),
        )
        assertEquals(
            AccessDecision.RequiresProSubscription,
            MonetizationPolicy.evaluateEditDateLog(today.minusDays(10), today, free, now),
        )

        assertEquals(
            AccessDecision.RequiresRewardedAd(RewardedActionType.FREEZE_STREAK),
            MonetizationPolicy.evaluateFreezeStreak(free, now),
        )

        // Pro user bypasses all video gates cleanly
        val pro = baseState(isPro = true, proFreezes = 4)
        assertTrue(MonetizationPolicy.isProActive(pro, now))
        assertEquals(AccessDecision.AllowedPro, MonetizationPolicy.evaluateCreateHabit(15, pro, now))
        assertEquals(AccessDecision.AllowedPro, MonetizationPolicy.evaluateEditDateLog(today.minusDays(30), today, pro, now))
        assertEquals(AccessDecision.AllowedPro, MonetizationPolicy.evaluateFreezeStreak(pro, now))
    }
}
