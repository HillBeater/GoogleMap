package com.hillbeater.googlemap

import android.content.pm.PackageManager
import android.graphics.Color
import android.location.Location
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MarkerOptions
import com.google.android.gms.maps.model.PolylineOptions
import com.google.gson.annotations.SerializedName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query

class MapActivity : AppCompatActivity(), OnMapReadyCallback {

    private lateinit var googleMap: GoogleMap
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private var currentLatLng: LatLng? = null

    // Example: Destination set to New Delhi
    private val destinationLatLng = LatLng(28.7041, 77.1025)

    // Replace with your own Google Maps API key
    private val apiKey = "YOUR_API_KEY_HERE"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_map)

        val mapFragment = supportFragmentManager.findFragmentById(R.id.map) as? SupportMapFragment
        mapFragment?.getMapAsync(this)

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
    }

    override fun onMapReady(map: GoogleMap) {
        googleMap = map
        googleMap.uiSettings.apply {
            isZoomControlsEnabled = true
            isCompassEnabled = true
            isMyLocationButtonEnabled = true
        }
        getCurrentLocation()
    }

    private fun getCurrentLocation() {
        if (ActivityCompat.checkSelfPermission(
                this,
                android.Manifest.permission.ACCESS_FINE_LOCATION
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(android.Manifest.permission.ACCESS_FINE_LOCATION),
                1
            )
            return
        }

        googleMap.isMyLocationEnabled = true

        fusedLocationClient.lastLocation.addOnSuccessListener { location: Location? ->
            if (location != null) {
                currentLatLng = LatLng(location.latitude, location.longitude)
                addMarker(currentLatLng!!, "Current Location")
                googleMap.animateCamera(CameraUpdateFactory.newLatLngZoom(currentLatLng!!, 12f))

                fetchRoute(destinationLatLng)
            } else {
                Toast.makeText(this, "Failed to get current location", Toast.LENGTH_SHORT).show()
            }
        }.addOnFailureListener {
            Log.e("Maps", "Error fetching location", it)
        }
    }

    private fun fetchRoute(destination: LatLng) {
        val origin = "${currentLatLng?.latitude},${currentLatLng?.longitude}"
        val dest = "${destination.latitude},${destination.longitude}"

        val retrofit = Retrofit.Builder()
            .baseUrl("https://maps.googleapis.com/")
            .addConverterFactory(GsonConverterFactory.create())
            .build()

        val service = retrofit.create(GoogleMapsAPI::class.java)

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val response = service.getDirections(origin, dest, apiKey)
                withContext(Dispatchers.Main) {
                    if (response.isSuccessful && response.body() != null) {
                        val route = parseRoute(response.body())
                        drawRoute(route)
                    } else {
                        Log.e("Maps", "API error: ${response.errorBody()?.string()}")
                        Toast.makeText(this@MapActivity, "Failed to fetch route", Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (e: Exception) {
                Log.e("Maps", "Error fetching route", e)
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@MapActivity, "Error fetching route", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun drawRoute(route: List<LatLng>) {
        if (route.isEmpty()) {
            Toast.makeText(this, "No route found", Toast.LENGTH_SHORT).show()
            return
        }

        val polylineOptions = PolylineOptions()
            .addAll(route)
            .width(10f)
            .color(Color.BLUE)
            .geodesic(true)

        googleMap.addPolyline(polylineOptions)
        addMarker(destinationLatLng, "Destination")
        googleMap.animateCamera(CameraUpdateFactory.newLatLngBounds(
            com.google.android.gms.maps.model.LatLngBounds.Builder()
                .include(currentLatLng!!)
                .include(destinationLatLng)
                .build(), 100
        ))
    }

    private fun parseRoute(response: DirectionResponse?): List<LatLng> {
        val path = mutableListOf<LatLng>()
        response?.routes?.firstOrNull()
            ?.legs?.firstOrNull()
            ?.steps?.forEach { step ->
                path.addAll(decodePolyline(step.polyline.points))
            }
        return path
    }

    private fun decodePolyline(encoded: String): List<LatLng> {
        val polyline = mutableListOf<LatLng>()
        var index = 0
        var lat = 0
        var lng = 0

        while (index < encoded.length) {
            var result = 0
            var shift = 0
            var b: Int
            do {
                b = encoded[index++].code - 63
                result = result or (b and 0x1F shl shift)
                shift += 5
            } while (b >= 0x20)
            val dlat = if (result and 1 != 0) (result shr 1).inv() else result shr 1
            lat += dlat

            result = 0
            shift = 0
            do {
                b = encoded[index++].code - 63
                result = result or (b and 0x1F shl shift)
                shift += 5
            } while (b >= 0x20)
            val dlng = if (result and 1 != 0) (result shr 1).inv() else result shr 1
            lng += dlng

            polyline.add(LatLng(lat / 1E5, lng / 1E5))
        }

        return polyline
    }

    private fun addMarker(position: LatLng, title: String) {
        googleMap.addMarker(MarkerOptions().position(position).title(title))
    }
}

/* ---------- Retrofit API + Models in same file ---------- */

interface GoogleMapsAPI {
    @GET("maps/api/directions/json")
    suspend fun getDirections(
        @Query("origin") origin: String,
        @Query("destination") destination: String,
        @Query("key") apiKey: String
    ): Response<DirectionResponse>
}

data class DirectionResponse(@SerializedName("routes") val routes: List<Route>)
data class Route(@SerializedName("legs") val legs: List<Leg>)
data class Leg(@SerializedName("steps") val steps: List<Step>)
data class Step(@SerializedName("polyline") val polyline: Polyline)
data class Polyline(@SerializedName("points") val points: String)
