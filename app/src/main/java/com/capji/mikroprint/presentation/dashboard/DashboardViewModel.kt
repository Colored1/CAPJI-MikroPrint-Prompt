package com.capji.mikroprint.presentation.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.capji.mikroprint.data.remote.mikrotik.MikroTikException
import com.capji.mikroprint.domain.model.Router
import com.capji.mikroprint.domain.model.RouterMode
import com.capji.mikroprint.domain.model.RouterStatus
import com.capji.mikroprint.domain.repository.RouterRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

sealed interface Connection {
    data object Idle : Connection
    data object Loading : Connection
    data class Connected(val status: RouterStatus) : Connection
    data class Failed(val message: String) : Connection
}

data class DashboardState(
    val routers: List<Router> = emptyList(),
    val selected: Router? = null,
    val connection: Connection = Connection.Idle,
    val testResult: Connection = Connection.Idle,
)

class DashboardViewModel(private val repository: RouterRepository) : ViewModel() {
    private val _state = MutableStateFlow(DashboardState())
    val state = _state.asStateFlow()

    private var selectedId: Long? = null
    private var refreshJob: Job? = null
    private var testJob: Job? = null

    init {
        viewModelScope.launch {
            repository.routers.collect { list ->
                val current = list.firstOrNull { it.id == selectedId } ?: list.firstOrNull()
                val changed = current != _state.value.selected
                _state.update { it.copy(routers = list, selected = current) }
                if (changed) refresh()
            }
        }
    }

    fun select(router: Router) {
        selectedId = router.id
        _state.update { it.copy(selected = router) }
        refresh()
    }

    fun setMode(mode: RouterMode) {
        val router = _state.value.selected ?: return
        if (router.mode != mode) viewModelScope.launch {
            repository.save(router.copy(mode = mode), null)
        }
    }

    fun refresh() {
        refreshJob?.cancel()
        val router = _state.value.selected
        if (router == null) {
            _state.update { it.copy(connection = Connection.Idle) }
            return
        }
        _state.update { it.copy(connection = Connection.Loading) }
        refreshJob = viewModelScope.launch {
            val result = load(router, null)
            _state.update { it.copy(connection = result) }
        }
    }

    fun test(router: Router, password: String?) {
        testJob?.cancel()
        _state.update { it.copy(testResult = Connection.Loading) }
        testJob = viewModelScope.launch {
            val result = load(router, password)
            _state.update { it.copy(testResult = result) }
        }
    }

    fun clearTest() {
        testJob?.cancel()
        _state.update { it.copy(testResult = Connection.Idle) }
    }

    fun save(router: Router, password: String?) {
        viewModelScope.launch {
            val id = repository.save(router, password)
            selectedId = id
            _state.update { s ->
                s.copy(selected = router.copy(id = id))
            }
            refresh()
        }
    }

    fun delete(router: Router) {
        viewModelScope.launch { repository.delete(router) }
    }

    private suspend fun load(router: Router, password: String?): Connection = try {
        Connection.Connected(repository.fetchStatus(router, password))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Connection.Failed(describe(e))
    }

    private fun describe(e: Exception): String = when (e) {
        is MikroTikException -> "رد الراوتر: ${e.message}"
        is SocketTimeoutException -> "انتهت المهلة. تأكد أنك على نفس الشبكة وأن العنوان صحيح."
        is ConnectException -> "تعذر الاتصال. فعّل خدمة api من IP > Services وتأكد من المنفذ."
        is UnknownHostException -> "عنوان غير صحيح."
        else -> e.message ?: "خطأ غير متوقع"
    }

    companion object {
        fun factory(repository: RouterRepository): ViewModelProvider.Factory = viewModelFactory {
            initializer { DashboardViewModel(repository) }
        }
    }
}
