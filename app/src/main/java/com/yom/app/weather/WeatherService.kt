package com.yom.app.weather

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query

 data class WeatherResponse(val current: CurrentWeather?)
 data class CurrentWeather(val temperature_2m: Double, val weather_code: Int)
 interface OpenMeteoApi {
    @GET("v1/forecast") suspend fun current(@Query("latitude") lat: Double, @Query("longitude") lon: Double, @Query("current") current: String = "temperature_2m,weather_code", @Query("temperature_unit") unit: String = "celsius"): WeatherResponse
 }
 object WeatherClient { val api: OpenMeteoApi by lazy { Retrofit.Builder().baseUrl("https://api.open-meteo.com/").addConverterFactory(GsonConverterFactory.create()).build().create(OpenMeteoApi::class.java) } }
 data class WeatherSnapshot(val temperature: Int, val code: Int, val city: String)
