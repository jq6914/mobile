package com.planb.travel.ui.main

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.planb.travel.data.model.TourPlace
import com.planb.travel.data.repository.TourRepository
import kotlinx.coroutines.launch

class SharedTravelViewModel : ViewModel() {

    private val repository = TourRepository()

    // Default coordinates: Gyeongbokgung, Seoul (37.5796, 126.9770)
    private val _currentLocation = MutableLiveData<Pair<Double, Double>>(Pair(37.5796, 126.9770))
    val currentLocation: LiveData<Pair<Double, Double>> get() = _currentLocation

    private val _nearbyPlaces = MutableLiveData<List<TourPlace>>()
    val nearbyPlaces: LiveData<List<TourPlace>> get() = _nearbyPlaces

    private val _isLoading = MutableLiveData<Boolean>()
    val isLoading: LiveData<Boolean> get() = _isLoading

    fun updateLocation(lat: Double, lng: Double) {
        _currentLocation.value = Pair(lat, lng)
        fetchNearbyPlaces(lat, lng)
    }

    fun fetchNearbyPlaces(lat: Double, lng: Double) {
        _isLoading.value = true
        viewModelScope.launch {
            try {
                val places = repository.getNearbyPlaces(lat, lng)
                _nearbyPlaces.value = places
            } catch (e: Exception) {
                _nearbyPlaces.value = emptyList()
            } finally {
                _isLoading.value = false
            }
        }
    }
}
