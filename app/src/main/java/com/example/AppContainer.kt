package com.example

import android.content.Context
import com.example.data.calendar.CalendarSyncManager
import com.example.data.local.DayRouteDatabase
import com.example.data.local.PreferencesRepository
import com.example.data.location.LocationTracker
import com.example.data.remote.GoogleDirectionsApi
import com.example.data.remote.GooglePlacesApi
import com.example.data.remote.NominatimSearchApi
import com.example.data.repository.DayRouteRepository
import com.example.data.routing.PlaceSearchEngine
import com.example.data.routing.RouteEngine
import com.example.reminders.DepartureReminderScheduler
import com.squareup.moshi.Moshi
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    private val moshi: Moshi = Moshi.Builder().build()

    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .apply {
            if (BuildConfig.DEBUG) {
                addInterceptor(HttpLoggingInterceptor().apply {
                    level = HttpLoggingInterceptor.Level.BASIC
                })
            }
        }
        .build()

    private val nominatimOkHttpClient: OkHttpClient = okHttpClient.newBuilder()
        .addInterceptor { chain ->
            val request = chain.request().newBuilder()
                .header("User-Agent", "${appContext.packageName}/1.0 (DayRoute Android)")
                .header("Accept", "application/json")
                .build()
            chain.proceed(request)
        }
        .build()

    private val googleRetrofit: Retrofit = Retrofit.Builder()
        .baseUrl("https://maps.googleapis.com/")
        .client(okHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()

    private val directionsApi: GoogleDirectionsApi = googleRetrofit.create(GoogleDirectionsApi::class.java)
    private val googlePlacesApi: GooglePlacesApi = googleRetrofit.create(GooglePlacesApi::class.java)

    private val nominatimApi: NominatimSearchApi = Retrofit.Builder()
        .baseUrl("https://nominatim.openstreetmap.org/")
        .client(nominatimOkHttpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(NominatimSearchApi::class.java)

    private val database: DayRouteDatabase = DayRouteDatabase.getInstance(appContext)
    val preferencesRepository = PreferencesRepository(appContext)
    val routeEngine = RouteEngine(directionsApi)
    val placeSearchEngine = PlaceSearchEngine(nominatimApi, googlePlacesApi, routeEngine)
    val calendarSyncManager = CalendarSyncManager(appContext)
    val locationTracker = LocationTracker(appContext)
    val reminderScheduler = DepartureReminderScheduler(appContext)

    val repository = DayRouteRepository(
        context = appContext,
        database = database,
        preferencesRepository = preferencesRepository,
        routeEngine = routeEngine,
        placeSearchEngine = placeSearchEngine,
        calendarSyncManager = calendarSyncManager,
        locationTracker = locationTracker,
        reminderScheduler = reminderScheduler
    )
}
