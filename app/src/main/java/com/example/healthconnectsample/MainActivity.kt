package com.example.healthconnectsample

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.View
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.StepsRecord
import com.example.healthconnectsample.databinding.ActivityMainBinding
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val viewModel: MainViewModel by viewModels()

    private lateinit var healthConnectClient: HealthConnectClient
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var timeUpdateRunnable: Runnable

    private val requestPermission =
        registerForActivityResult(HealthConnectClient.getHealthConnectPermissionController(this)) { granted ->
            if (granted.containsAll(PERMISSIONS)) {
                viewModel.readStepCount(healthConnectClient)
            } else {
                showError("Permissions not granted.")
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        if (HealthConnectClient.isProviderAvailable(this)) {
            healthConnectClient = HealthConnectClient.getOrCreate(this)
            observeViewModel()
            setupUI()
            viewModel.getHealthConnectClient(healthConnectClient)
        } else {
            showError(getString(R.string.error_health_connect_not_available))
        }
    }

    private fun setupUI() {
        binding.btnSync.setOnClickListener {
            viewModel.readStepCount(healthConnectClient)
        }

        timeUpdateRunnable = Runnable {
            updateDateTime()
            handler.postDelayed(timeUpdateRunnable, 1000)
        }
    }

    private fun observeViewModel() {
        viewModel.stepCount.observe(this) { steps ->
            binding.tvStepCount.text = String.format("%,d", steps)
        }

        viewModel.lastSync.observe(this) { syncTime ->
            binding.tvLastSync.text = syncTime
        }

        viewModel.uiState.observe(this) { state ->
            when (state) {
                is UiState.Loading -> {
                    showLoading(true)
                    hideError()
                }
                is UiState.Success -> {
                    showLoading(false)
                    hideError()
                }
                is UiState.Error -> {
                    showLoading(false)
                    showError(state.message)
                }
                is UiState.RequestPermissions -> {
                    requestPermission.launch(state.permissions)
                }
            }
        }
    }

    private fun updateDateTime() {
        val sdf = SimpleDateFormat("EEE, MMM dd, yyyy HH:mm:ss a", Locale.getDefault())
        binding.tvDateTime.text = sdf.format(Date())
    }



    private fun showLoading(isLoading: Boolean) {
        binding.progressBar.visibility = if (isLoading) View.VISIBLE else View.GONE
    }

    private fun showError(message: String) {
        binding.tvError.text = message
        binding.tvError.visibility = View.VISIBLE
        Log.e("MainActivity", message)
    }

    private fun hideError() {
        binding.tvError.visibility = View.GONE
    }

    override fun onResume() {
        super.onResume()
        handler.post(timeUpdateRunnable)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(timeUpdateRunnable)
    }

    companion object {
        private val PERMISSIONS = setOf(
            HealthPermission.getReadPermission(StepsRecord::class)
        )
    }
}
