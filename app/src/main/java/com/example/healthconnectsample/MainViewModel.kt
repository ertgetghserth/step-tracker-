package com.example.healthconnectsample

import android.os.RemoteException
import android.util.Log
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.mutableStateOf
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.time.TimeRangeFilter
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

class MainViewModel : ViewModel() {

    private val _stepCount = MutableLiveData<Long>()
    val stepCount: LiveData<Long> = _stepCount

    private val _lastSync = MutableLiveData<String>()
    val lastSync: LiveData<String> = _lastSync

    private val _uiState = MutableLiveData<UiState>()
    val uiState: LiveData<UiState> = _uiState

    private val PERMISSIONS = setOf(
        HealthPermission.getReadPermission(StepsRecord::class)
    )

    fun getHealthConnectClient(healthConnectClient: HealthConnectClient) {
        viewModelScope.launch {
            try {
                val granted = healthConnectClient.permissionController.getGrantedPermissions()
                if (granted.containsAll(PERMISSIONS)) {
                    readStepCount(healthConnectClient)
                } else {
                    _uiState.value = UiState.RequestPermissions(PERMISSIONS)
                }
            } catch (e: Exception) {
                _uiState.value = UiState.Error("Failed to check permissions: ${e.message}")
            }
        }
    }

    fun readStepCount(healthConnectClient: HealthConnectClient) {
        viewModelScope.launch {
            _uiState.value = UiState.Loading
            try {
                val today = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date
                val startOfDay = today.atStartOfDayIn(TimeZone.currentSystemDefault())
                val endOfDay = today.atTime(23, 59, 59).toInstant(TimeZone.currentSystemDefault())

                val response = healthConnectClient.aggregate(
                    AggregateRequest(
                        metrics = setOf(StepsRecord.COUNT_TOTAL),
                        timeRangeFilter = TimeRangeFilter.between(startOfDay, endOfDay)
                    )
                )
                val steps = response[StepsRecord.COUNT_TOTAL] ?: 0L
                _stepCount.value = steps
                _uiState.value = UiState.Success
                updateLastSyncTime()
            } catch (e: SecurityException) {
                Log.e("MainViewModel", "SecurityException reading steps", e)
                _uiState.value = UiState.Error("Permissions not granted to read step data.")
            } catch (e: RemoteException) {
                Log.e("MainViewModel", "RemoteException reading steps", e)
                _uiState.value = UiState.Error("Error communicating with Health Connect.")
            } catch (e: Exception) {
                Log.e("MainViewModel", "Exception reading steps", e)
                _uiState.value = UiState.Error("An unexpected error occurred: ${e.message}")
            }
        }
    }

    private fun updateLastSyncTime() {
        val now = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())
        _lastSync.value = String.format("Last synced: %02d:%02d", now.hour, now.minute)
    }
}

sealed class UiState {
    object Loading : UiState()
    object Success : UiState()
    data class Error(val message: String) : UiState()
    data class RequestPermissions(val permissions: Set<String>) : UiState()
}

// Helper extension function for date conversion
fun kotlinx.datetime.LocalDate.atStartOfDayIn(zone: TimeZone) =
    this.atTime(0, 0, 0).toInstant(zone)
