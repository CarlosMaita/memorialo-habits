package com.memorialo.app.core.network

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

// Email + Password Auth DTOs ONLY (Google Sign-In intentionally excluded)

@Serializable
data class RegisterEmailRequestDto(
    val email: String,
    val password: String,
    val displayName: String,
    val preferredLocale: String, // "en" | "es" | "pt"
    val timezone: String,
    val deviceId: String,
    val deviceName: String,
)

@Serializable
data class LoginEmailRequestDto(
    val email: String,
    val password: String,
    val deviceId: String,
    val deviceName: String,
)

@Serializable
data class RefreshTokenRequestDto(
    val refreshToken: String,
    val deviceId: String,
)

@Serializable
data class ForgotPasswordRequestDto(
    val email: String,
)

@Serializable
data class ResetPasswordRequestDto(
    val email: String,
    val code: String,
    val newPassword: String,
)

@Serializable
data class UpdateLocaleRequestDto(
    val preferredLocale: String,
)

@Serializable
data class UserDto(
    val id: String,
    val email: String,
    val displayName: String = "",
    val preferredLocale: String = "en",
    val timezone: String = "UTC",
    val isPro: Boolean = false,
    val proExpiresAt: String? = null,
    val proMonthlyFreezesRemaining: Int = 0,
    val extraHabitCredits: Int = 0,
)

@Serializable
data class AuthResponseDto(
    val user: UserDto,
    val accessToken: String,
    val refreshToken: String,
)

@Serializable
data class RefreshResponseDto(
    val accessToken: String,
    val refreshToken: String,
)

@Serializable
data class OkResponseDto(
    val ok: Boolean = true,
)

@Serializable
data class SyncMutationDto(
    val mutationId: String,
    val entityType: String,
    val entityId: String,
    val operation: String,
    val clientUpdatedAt: String,
    val payload: JsonObject,
)

@Serializable
data class SyncPushRequestDto(
    val deviceId: String,
    val mutations: List<SyncMutationDto>,
)

@Serializable
data class SyncPushResponseDto(
    val ackedMutationIds: List<String>,
    val currentServerVersion: Long,
)

@Serializable
data class RemoteHabitDto(
    val id: String,
    val userId: String,
    val desire: String,
    val title: String,
    val intensityType: String,
    val targetIntensity: Int,
    val intensityUnit: String,
    val frequencyType: String,
    val frequencyValue: Int,
    val startedOn: String,
    val consolidationGoalDays: Int = 21,
    val consolidatedDaysCount: Int = 0,
    val consolidatedAt: String? = null,
    val currentStreak: Int = 0,
    val bestStreak: Int = 0,
    val colorHex: String = "#10B981",
    val isArchived: Boolean = false,
    val clientUpdatedAt: String,
    val serverVersion: Long = 0,
    val deletedAt: String? = null,
)

@Serializable
data class RemoteDailyLogDto(
    val id: String,
    val habitId: String,
    val userId: String,
    val logDate: String,
    val loggedIntensity: Int,
    val manualIntensity: Int,
    val timerIntensitySeconds: Int,
    val targetSnapshot: Int,
    val intensityLevel: Int,
    val status: String,
    val unlockSource: String = "LIVE",
    val notes: String? = null,
    val clientUpdatedAt: String,
    val serverVersion: Long = 0,
)

@Serializable
data class RemoteTimerSessionDto(
    val id: String,
    val habitId: String,
    val userId: String,
    val logDate: String,
    val startedAt: String,
    val endedAt: String,
    val durationSeconds: Int,
    val clientUpdatedAt: String,
    val serverVersion: Long = 0,
)

@Serializable
data class RemoteFreezeDto(
    val id: String,
    val userId: String,
    val habitId: String,
    val frozenDate: String,
    val fundingSource: String,
    val clientUpdatedAt: String,
    val serverVersion: Long = 0,
)

@Serializable
data class SyncChangesDto(
    val habits: List<RemoteHabitDto> = emptyList(),
    val dailyLogs: List<RemoteDailyLogDto> = emptyList(),
    val timerSessions: List<RemoteTimerSessionDto> = emptyList(),
    val streakFreezes: List<RemoteFreezeDto> = emptyList(),
)

@Serializable
data class SyncPullResponseDto(
    val nextVersion: Long,
    val hasMore: Boolean,
    val userProfile: UserDto? = null,
    val changes: SyncChangesDto,
)

@Serializable
data class VerifySubscriptionRequestDto(
    val productId: String = "memorialo_pro",
    val basePlanId: String,
    val purchaseToken: String,
)

@Serializable
data class VerifySubscriptionResponseDto(
    val isPro: Boolean,
    val productId: String,
    val basePlanId: String,
    val priceUsd: Double,
    val discountPercent: Int,
    val proExpiresAt: String,
    val proMonthlyFreezesRemaining: Int,
)
