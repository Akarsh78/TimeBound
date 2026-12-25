package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.model.AddressEntity
import com.example.data.model.AuditLogEntity
import com.example.data.model.CityEntity
import com.example.data.model.DriverApplicationSummary
import com.example.data.model.FtlAssignmentHistoryEntity
import com.example.data.model.FtlDashboardMetrics
import com.example.data.model.FtlLeadEntity
import com.example.data.model.FtlOwnerMetrics
import com.example.data.model.FtlRateEntryEntity
import com.example.data.model.FtlRateHistoryEntity
import com.example.data.model.FtlSettingsEntity
import com.example.data.model.FtlVendorLeadView
import com.example.data.model.GoodsTypeEntity
import com.example.data.model.NotificationEntity
import com.example.data.model.SellerPerformanceRow
import com.example.data.model.TripEntity
import com.example.data.model.UserEntity
import com.example.data.model.VehicleTypeEntity
import com.example.data.repository.SessionState
import com.example.data.repository.TimeboundRepository
import kotlinx.coroutines.flow.Flow
import com.example.data.security.SavedDocumentFile
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DriverDraftState(
    val mobileNumber: String = "",
    val isMobileVerified: Boolean = false,
    val ownerFullName: String = "",
    val aadhaarLast4: String = "",
    val panMasked: String = "",
    val consentAccepted: Boolean = false,
    val vehicleNumber: String = "",
    val selectedCityId: Long? = null,
    val selectedVehicleTypeId: Long? = null,
    val isSelfDriving: Boolean = true,
    val driverFullName: String = "",
    val driverMobile: String = "",
    val documents: Map<String, SavedDocumentFile> = emptyMap(),
    val existingApplicationId: Long? = null,
    val lastSubmittedRefId: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(val repository: TimeboundRepository) : ViewModel() {

    val session: StateFlow<SessionState> = repository.sessionManager.sessionFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SessionState())

    val currentUser: StateFlow<UserEntity?> = session.flatMapLatest { state ->
        val uid = state.userId
        if (uid == null) flowOf(null) else repository.observeUser(uid)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val allCities: StateFlow<List<CityEntity>> = repository.allCities
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeCities: StateFlow<List<CityEntity>> = repository.activeCities
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allVehicleTypes: StateFlow<List<VehicleTypeEntity>> = repository.allVehicleTypes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeVehicleTypes: StateFlow<List<VehicleTypeEntity>> = repository.activeVehicleTypes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allGoodsTypes: StateFlow<List<GoodsTypeEntity>> = repository.allGoodsTypes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeGoodsTypes: StateFlow<List<GoodsTypeEntity>> = repository.activeGoodsTypes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allDriverApplications: StateFlow<List<DriverApplicationSummary>> = repository.allDriverApplicationSummaries
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val myDriverApplications: StateFlow<List<DriverApplicationSummary>> = session.flatMapLatest { state ->
        val uid = state.userId
        if (uid == null) flowOf(emptyList()) else repository.observeDriverApplicationsForUser(uid)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val myNotifications: StateFlow<List<NotificationEntity>> = session.flatMapLatest { state ->
        val uid = state.userId
        if (uid == null) flowOf(emptyList()) else repository.observeNotifications(uid)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val myTrips: StateFlow<List<TripEntity>> = session.flatMapLatest { state ->
        val uid = state.userId
        if (uid == null) flowOf(emptyList()) else repository.observeTrips(uid)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allTrips: StateFlow<List<TripEntity>> = repository.allTrips
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val myAddresses: StateFlow<List<AddressEntity>> = session.flatMapLatest { state ->
        val uid = state.userId
        if (uid == null) flowOf(emptyList()) else repository.observeAddresses(uid)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val auditLogs: StateFlow<List<AuditLogEntity>> = repository.auditLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // --- Manual FTL Rate Management Streams ---
    val allFtlLeads: StateFlow<List<FtlLeadEntity>> = repository.ftlEngine.allLeads
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val myFtlLeads: StateFlow<List<FtlVendorLeadView>> = session.flatMapLatest { state ->
        val uid = state.userId
        if (uid == null) flowOf(emptyList()) else repository.ftlEngine.observeVendorLeads(uid)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val ftlSettings: StateFlow<FtlSettingsEntity> = repository.ftlEngine.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), FtlSettingsEntity())

    val ftlDashboardMetrics: StateFlow<FtlDashboardMetrics> = repository.ftlEngine.dashboardMetrics
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), FtlDashboardMetrics())

    val ftlOwnerMetrics: StateFlow<FtlOwnerMetrics> = repository.ftlEngine.ownerMetrics
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), FtlOwnerMetrics())

    val activeSellers: StateFlow<List<UserEntity>> = repository.activeSellers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val myAssignedSellerLeads: StateFlow<List<FtlLeadEntity>> = session.flatMapLatest { state ->
        val uid = state.userId
        if (uid == null) flowOf(emptyList()) else repository.ftlEngine.observeLeadsForSeller(uid)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allAssignmentHistory: StateFlow<List<FtlAssignmentHistoryEntity>> =
        repository.ftlEngine.allAssignmentHistory
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val sellerPerformanceRows: StateFlow<List<SellerPerformanceRow>> = combine(
        activeSellers,
        allFtlLeads,
        allAssignmentHistory
    ) { sellers, leads, history ->
        SellerPerformanceRow.compute(sellers, leads, history)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun observeRateEntries(leadId: Long): Flow<List<FtlRateEntryEntity>> =
        repository.ftlEngine.observeRateEntriesForLead(leadId)

    fun observeRateHistory(leadId: Long): Flow<List<FtlRateHistoryEntity>> =
        repository.ftlEngine.observeRateHistoryForLead(leadId)

    fun observeAssignmentHistory(leadId: Long): Flow<List<FtlAssignmentHistoryEntity>> =
        repository.ftlEngine.observeAssignmentHistoryForLead(leadId)

    private val _driverDraft = MutableStateFlow(DriverDraftState())
    val driverDraft: StateFlow<DriverDraftState> = _driverDraft.asStateFlow()

    private val _selectedLoadType = MutableStateFlow("Full Truck")
    val selectedLoadType: StateFlow<String> = _selectedLoadType.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    fun setLoadType(type: String) {
        _selectedLoadType.value = type
    }

    fun showMessage(msg: String) {
        _toastMessage.value = msg
    }

    fun clearMessage() {
        _toastMessage.value = null
    }

    fun updateDriverDraft(transform: (DriverDraftState) -> DriverDraftState) {
        _driverDraft.value = transform(_driverDraft.value)
    }

    fun attachDocument(docType: String, file: SavedDocumentFile) {
        _driverDraft.value = _driverDraft.value.copy(
            documents = _driverDraft.value.documents + (docType to file)
        )
    }

    fun resetDriverDraft() {
        _driverDraft.value = DriverDraftState()
    }

    fun loadApplicationForResubmission(summary: DriverApplicationSummary) {
        _driverDraft.value = DriverDraftState(
            mobileNumber = summary.driver.mobileNumber,
            isMobileVerified = true,
            ownerFullName = summary.owner.fullName,
            aadhaarLast4 = summary.owner.maskedAadhaar.takeLast(4),
            panMasked = summary.owner.maskedPan,
            consentAccepted = true,
            vehicleNumber = summary.vehicle.registrationNumber,
            selectedCityId = summary.application.cityId,
            selectedVehicleTypeId = summary.application.vehicleTypeId,
            isSelfDriving = summary.driver.isSelfDriving,
            driverFullName = summary.driver.fullName,
            driverMobile = summary.driver.mobileNumber,
            existingApplicationId = summary.application.id
        )
    }

    fun calculateEstimate(
        vehicle: VehicleTypeEntity,
        originCityName: String,
        destCity: CityEntity,
        isPartLoad: Boolean = _selectedLoadType.value == "Part Load",
        overrideDistanceKm: Int? = null,
        extraStopsCount: Int = if (!isPartLoad) session.value.totalExtraStops else 0
    ): Pair<Int, Double> {
        val originCity = allCities.value.find { it.name.equals(originCityName, ignoreCase = true) }
        return repository.calculateRouteEstimate(
            vehicle, originCity, destCity, isPartLoad, overrideDistanceKm, extraStopsCount
        )
    }

    fun calculateFareRange(estimatedFare: Double): Pair<Double, Double> =
        repository.calculateFareRange(estimatedFare)

    fun logout() {
        viewModelScope.launch {
            repository.sessionManager.clearSession()
            _driverDraft.value = DriverDraftState()
        }
    }

    fun updateLoadingLocation(
        label: String,
        fullAddress: String,
        cityName: String,
        stateName: String = "",
        saveToRecent: Boolean = false,
        lat: Double? = null,
        lng: Double? = null
    ) {
        viewModelScope.launch {
            repository.sessionManager.updateLoadingLocation(label, fullAddress, cityName, stateName, lat, lng)
            if (saveToRecent) {
                saveRecentAddressIfNew(label, fullAddress, cityName, stateName, "Loading")
            }
        }
    }

    fun updateUnloadingLocation(
        label: String,
        fullAddress: String,
        cityName: String,
        stateName: String = "",
        saveToRecent: Boolean = false,
        lat: Double? = null,
        lng: Double? = null
    ) {
        viewModelScope.launch {
            repository.sessionManager.updateUnloadingLocation(label, fullAddress, cityName, stateName, lat, lng)
            if (saveToRecent) {
                saveRecentAddressIfNew(label, fullAddress, cityName, stateName, "Unloading")
            }
        }
    }

    fun updateRouteMetrics(distanceKm: Double?, durationMinutes: Int?, provider: String?) {
        viewModelScope.launch {
            repository.sessionManager.updateRouteMetrics(distanceKm, durationMinutes, provider)
        }
    }

    fun swapLocations() {
        val current = session.value
        if (!current.hasLoadingLocation && !current.hasUnloadingLocation) return
        viewModelScope.launch {
            repository.sessionManager.swapLocations()
        }
    }

    fun addExtraStop(isLoading: Boolean, address: String) {
        if (address.isBlank()) return
        viewModelScope.launch {
            repository.sessionManager.addExtraStop(isLoading, address)
        }
    }

    fun removeExtraStop(isLoading: Boolean, index: Int) {
        viewModelScope.launch {
            repository.sessionManager.removeExtraStop(isLoading, index)
        }
    }

    fun clearExtraStops() {
        viewModelScope.launch {
            repository.sessionManager.clearExtraStops()
        }
    }

    private suspend fun saveRecentAddressIfNew(
        label: String,
        fullAddress: String,
        cityName: String,
        stateName: String,
        type: String
    ) {
        val uid = session.value.userId ?: return
        val trimmedLabel = label.trim()
        val trimmedFull = fullAddress.trim()
        if (trimmedLabel.isBlank() || trimmedFull.isBlank()) return
        val exists = myAddresses.value.any {
            it.label.equals(trimmedLabel, ignoreCase = true) &&
                it.fullAddress.equals(trimmedFull, ignoreCase = true) &&
                it.addressType.equals(type, ignoreCase = true)
        }
        if (!exists) {
            repository.addAddress(
                userId = uid,
                label = trimmedLabel,
                fullAddress = trimmedFull,
                cityName = cityName.ifBlank { trimmedLabel },
                stateName = stateName.ifBlank { "India" },
                type = type
            )
        }
    }

    fun markNotificationsRead() {
        viewModelScope.launch {
            session.value.userId?.let { repository.markNotificationsRead(it) }
        }
    }

    class Factory(private val repository: TimeboundRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(repository) as T
        }
    }
}
