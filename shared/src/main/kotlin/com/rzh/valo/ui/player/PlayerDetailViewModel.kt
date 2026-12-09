package com.rzh.valo.ui.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rzh.valo.data.MatchRepository
import com.rzh.valo.data.PlayerAchievement
import com.rzh.valo.data.PlayerBase
import com.rzh.valo.data.PlayerCareer
import com.rzh.valo.data.PlayerCareerStats
import com.rzh.valo.data.PlayerHeroData
import com.rzh.valo.util.logWarn
import com.rzh.valo.util.runCatchingCancellable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PlayerDetailUiState(
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val failed: Boolean = false,
    val base: PlayerBase? = null,
    val careers: List<PlayerCareer> = emptyList(),
    val careerStats: PlayerCareerStats? = null,
    val heroData: PlayerHeroData? = null,
    val achievements: List<PlayerAchievement> = emptyList(),
)

/** 选手详情：基础资料决定成败，成绩与生涯各自独立加载 */
class PlayerDetailViewModel(
    private val repository: MatchRepository,
    private val playerId: String,
) : ViewModel() {

    private val _state = MutableStateFlow(PlayerDetailUiState())
    val state = _state.asStateFlow()
    private var loadJob: Job? = null

    init {
        load(force = false)
    }

    fun retry() = load(force = true)

    fun refresh() = load(force = true)

    private fun load(force: Boolean) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _state.update {
                it.copy(
                    loading = it.base == null,
                    refreshing = force && it.base != null,
                    failed = false,
                )
            }
            try {
                val base = repository.playerBase(playerId, force)
                _state.update { it.copy(base = base, loading = false, failed = false) }
                coroutineScope {
                    val careers = async {
                        runCatchingCancellable { repository.playerCareer(playerId, force) }.getOrNull()
                    }
                    val careerStats = async {
                        runCatchingCancellable { repository.playerCareerStats(playerId, force) }.getOrNull()
                    }
                    val heroData = async {
                        runCatchingCancellable { repository.playerHeroStats(playerId, force) }.getOrNull()
                    }
                    val achievements = async {
                        runCatchingCancellable { repository.playerAchievements(playerId, force) }.getOrNull()
                    }
                    _state.update {
                        it.copy(
                            careers = careers.await() ?: it.careers,
                            careerStats = careerStats.await() ?: it.careerStats,
                            heroData = heroData.await() ?: it.heroData,
                            achievements = achievements.await() ?: it.achievements,
                            refreshing = false,
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logWarn("valo", "选手详情加载失败 playerId=$playerId", e)
                _state.update {
                    it.copy(loading = false, refreshing = false, failed = it.base == null)
                }
            }
        }
    }
}
