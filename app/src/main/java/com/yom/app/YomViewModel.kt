package com.yom.app

import android.app.Application
import android.location.Geocoder
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.location.LocationServices
import com.yom.app.data.*
import com.yom.app.weather.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Calendar
import java.util.Locale

private fun todayKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

class YomViewModel(app: Application) : AndroidViewModel(app) {
    private val dao = YomDatabase.get(app).dao()
    val tasks = dao.tasks().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val expenses = dao.expenses().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    private val dateKey = MutableStateFlow(todayKey())
    val water = dateKey.flatMapLatest { date -> dao.waterFlow(date).map { it?.count ?: 0 } }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    init {
        viewModelScope.launch {
            while (true) {
                val now = Calendar.getInstance()
                val midnight = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1); set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }
                delay((midnight.timeInMillis - now.timeInMillis).coerceAtLeast(1L))
                dateKey.value = todayKey()
            }
        }
    }
    private val _weather = MutableStateFlow<WeatherSnapshot?>(null)
    val weather = _weather.asStateFlow()
    private val _weatherLoaded = MutableStateFlow(false)
    val weatherLoaded = _weatherLoaded.asStateFlow()

    fun loadWeather() {
        if (_weatherLoaded.value) return
        viewModelScope.launch {
            try {
                val context = getApplication<Application>()
                val client = LocationServices.getFusedLocationProviderClient(context)
                val location = client.lastLocation.await() ?: throw IllegalStateException("No location")
                val result = WeatherClient.api.current(location.latitude, location.longitude)
                val city = withContext(Dispatchers.IO) { try { Geocoder(context, Locale.getDefault()).getFromLocation(location.latitude, location.longitude, 1)?.firstOrNull()?.locality ?: "" } catch (_: Exception) { "" } }
                val temperature = result.current?.temperature_2m?.toInt() ?: 0
                context.getSharedPreferences("yom_preferences", 0).edit().putInt("last_temperature", temperature).apply()
                _weather.value = WeatherSnapshot(temperature, result.current?.weather_code ?: 0, city)
            } catch (_: Exception) { _weather.value = null }
            _weatherLoaded.value = true
        }
    }
    fun retryWeather() { _weatherLoaded.value = false; loadWeather() }
    fun weatherUnavailable() { _weather.value = null; _weatherLoaded.value = true }
    fun addTask(text: String) = viewModelScope.launch { if (text.isNotBlank()) dao.addTask(TaskEntity(text = text.trim().take(50))) }
    fun updateTask(task: TaskEntity) = viewModelScope.launch { dao.updateTask(task) }
    fun deleteTask(id: Long) = viewModelScope.launch { dao.deleteTask(id) }
    fun addExpense(amount: Double, label: String) = viewModelScope.launch { if (amount > 0) dao.addExpense(ExpenseEntity(amount = amount, label = label.trim().take(30))) }
    fun deleteExpense(id: Long) = viewModelScope.launch { dao.deleteExpense(id) }
    fun setWater(count: Int) = viewModelScope.launch { dao.setWater(WaterEntity(dateKey.value, count.coerceIn(0, 16))) }
    fun clearAll() = viewModelScope.launch { dao.clearTasks(); dao.clearExpenses(); dao.clearWater() }
}
