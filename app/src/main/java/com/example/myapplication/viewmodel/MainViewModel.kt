package com.example.myapplication.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.myapplication.data.local.NetworkMetricEntity
import com.example.myapplication.data.local.SystemMetricEntity
import com.example.myapplication.data.repository.NetworkRepository
import com.example.myapplication.data.repository.SystemRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class MainViewModel(
    private val systemRepository: SystemRepository,
    private val networkRepository: NetworkRepository
) : ViewModel() {

    val systemMetrics: StateFlow<List<SystemMetricEntity>> = systemRepository.recentMetrics
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val networkMetrics: StateFlow<List<NetworkMetricEntity>> = networkRepository.recentMetrics
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val latestNetwork: StateFlow<NetworkMetricEntity?> = networkRepository.latestMetric
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    class Factory(
        private val systemRepository: SystemRepository,
        private val networkRepository: NetworkRepository
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(MainViewModel::class.java)) {
                @Suppress("UNCHECKED_CAST")
                return MainViewModel(systemRepository, networkRepository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class")
        }
    }
}
