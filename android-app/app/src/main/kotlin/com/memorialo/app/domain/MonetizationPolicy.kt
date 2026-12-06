package com.memorialo.app.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit

sealed class AccessDecision {
    data object AllowedFree : AccessDecision()
    data object AllowedPro : AccessDecision()
    data class AllowedWithCredit(val remainingAfterUse: Int) : AccessDecision()
    data class RequiresRewardedAd(val actionType: RewardedActionType) : AccessDecision()
    data object RequiresProSubscription : AccessDecision()
}

object MonetizationPolicy {
    const val FREE_ACTIVE_HABITS_LIMIT = 0
    const val WEEK_WINDOW_DAYS = 6L
    const val WEEK_UNLOCK_DURATION_MS = 15L * 60L * 1000L
    const val PRO_MONTHLY_USD = 2.99
    const val PRO_YEARLY_USD = 24.99
    const val PRO_YEARLY_DISCOUNT_PCT = 30

    fun isProActive(state: LocalAppState, nowEpochMs: Long): Boolean {
        if (!state.isProCached) return false
        val expires = state.proEntitlementUntilMs ?: return true
        return expires > nowEpochMs
    }

    fun evaluateCreateHabit(
        activeHabitCount: Int,
        state: LocalAppState,
        nowEpochMs: Long,
    ): AccessDecision {
        if (isProActive(state, nowEpochMs)) return AccessDecision.AllowedPro
        if (activeHabitCount < FREE_ACTIVE_HABITS_LIMIT) return AccessDecision.AllowedFree
        if (state.extraHabitCredits > 0) {
            return AccessDecision.AllowedWithCredit(state.extraHabitCredits - 1)
        }
        return AccessDecision.RequiresRewardedAd(RewardedActionType.CREATE_EXTRA_HABIT)
    }

    fun evaluateViewStats(
        state: LocalAppState,
        nowEpochMs: Long,
    ): AccessDecision {
        if (isProActive(state, nowEpochMs)) return AccessDecision.AllowedPro
        return AccessDecision.RequiresRewardedAd(RewardedActionType.VIEW_STATS)
    }

    fun evaluateFirstDailyLog(
        alreadyWatchedToday: Boolean,
        state: LocalAppState,
        nowEpochMs: Long,
    ): AccessDecision {
        if (isProActive(state, nowEpochMs)) return AccessDecision.AllowedPro
        if (alreadyWatchedToday) return AccessDecision.AllowedFree
        return AccessDecision.RequiresRewardedAd(RewardedActionType.FIRST_DAILY_LOG)
    }

    fun evaluateEditDateLog(
        targetDate: LocalDate,
        today: LocalDate,
        state: LocalAppState,
        nowEpochMs: Long,
    ): AccessDecision {
        if (isProActive(state, nowEpochMs)) return AccessDecision.AllowedPro
        val daysAgo = ChronoUnit.DAYS.between(targetDate, today)
        if (daysAgo <= 0L) return AccessDecision.AllowedFree
        if (daysAgo <= WEEK_WINDOW_DAYS) {
            return if (state.weekEditUnlockedUntilMs > nowEpochMs) {
                AccessDecision.AllowedFree
            } else {
                AccessDecision.RequiresRewardedAd(RewardedActionType.UNLOCK_WEEK_LOGS)
            }
        }
        return AccessDecision.RequiresProSubscription
    }

    fun evaluateFreezeStreak(
        state: LocalAppState,
        nowEpochMs: Long,
    ): AccessDecision {
        if (isProActive(state, nowEpochMs)) {
            if (state.proMonthlyFreezesRemaining > 0) {
                return AccessDecision.AllowedPro
            }
        }
        return AccessDecision.RequiresRewardedAd(RewardedActionType.FREEZE_STREAK)
    }
}
