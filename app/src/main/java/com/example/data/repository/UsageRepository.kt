package com.example.data.repository

import com.example.data.local.db.SessionHistoryDao
import com.example.data.local.db.SessionHistoryEntity
import com.example.data.local.prefs.UserPreferencesRepository
import com.example.domain.model.VpnSessionRecord
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class UsageRepository @Inject constructor(
    private val sessionHistoryDao: SessionHistoryDao,
    private val preferencesRepository: UserPreferencesRepository
) {
    val sessions: Flow<List<VpnSessionRecord>> =
        sessionHistoryDao.getAllSessions().map { list -> list.map { it.toDomain() } }

    val totalBlockedAdsFromSessions: Flow<Long> = sessionHistoryDao.getTotalBlockedAds()

    suspend fun recordSession(record: VpnSessionRecord) {
        sessionHistoryDao.insertSession(
            SessionHistoryEntity(
                serverIp = record.serverIp,
                serverCountry = record.serverCountry,
                countryShort = record.countryShort,
                protocol = record.protocol,
                startedAtMillis = record.startedAtMillis,
                durationSeconds = record.durationSeconds,
                downloadBytes = record.downloadBytes,
                uploadBytes = record.uploadBytes,
                blockedAdsCount = record.blockedAdsCount
            )
        )
        if (record.blockedAdsCount > 0) {
            preferencesRepository.incrementBlockedAds(record.blockedAdsCount)
        }
    }

    suspend fun clearHistory() {
        sessionHistoryDao.clearSessions()
    }
}
