package com.hillbeater.googlemap

import android.Manifest
import android.content.pm.PackageManager
import android.location.Location
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.Marker
import com.google.android.gms.maps.model.MarkerOptions

class MainActivity : AppCompatActivity(), OnMapReadyCallback {

    private lateinit var gMap: GoogleMap
    private lateinit var mapLayerButton: ImageView
    private lateinit var closeButton: ImageView
    private lateinit var myLocationButton: ImageView
    private lateinit var bottomSheet: ConstraintLayout

    private lateinit var mapViews: List<ImageView>
    private lateinit var textViews: List<TextView>
    private lateinit var indicators: List<View>

    private var currentMarker: Marker? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val mapFragment = supportFragmentManager.findFragmentById(R.id.map) as? SupportMapFragment
        mapFragment?.getMapAsync(this)

        initializeViews()
        setupListeners()
    }

    private fun initializeViews() {
        mapLayerButton = findViewById(R.id.layerImageView)
        closeButton = findViewById(R.id.closeBtn)
        myLocationButton = findViewById(R.id.currentLocationImageView)
        bottomSheet = findViewById(R.id.bottomSheet)

        mapViews = listOf(
            findViewById(R.id.default_map),
            findViewById(R.id.satellite_map),
            findViewById(R.id.terrain_map)
        )

        textViews = listOf(
            findViewById(R.id.defaultTv),
            findViewById(R.id.satelliteTv),
            findViewById(R.id.terrainTv)
        )

        indicators = listOf(
            findViewById(R.id.defaultView),
            findViewById(R.id.satelliteView),
            findViewById(R.id.terrainView)
        )
    }

    private fun setupListeners() {
        mapLayerButton.setOnClickListener { showBottomSheet(true) }
        closeButton.setOnClickListener { showBottomSheet(false) }

        myLocationButton.setOnClickListener { checkLocationPermission() }

        mapViews.forEachIndexed { index, imageView ->
            imageView.setOnClickListener { changeMapType(index) }
        }
    }

    private fun showBottomSheet(show: Boolean) {
        bottomSheet.visibility = if (show) View.VISIBLE else View.GONE
    }

    private fun checkLocationPermission() {
        if (ContextCompat.checkSelfPermission(
                this, Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            moveToCurrentLocation()
        } else {
            requestPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

    private val requestPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted: Boolean ->
            if (isGranted) {
                Toast.makeText(this, "Permission granted", Toast.LENGTH_SHORT).show()
                moveToCurrentLocation()
            } else {
                Toast.makeText(this, "Permission denied", Toast.LENGTH_SHORT).show()
            }
        }

    private fun moveToCurrentLocation() {
        if (ContextCompat.checkSelfPermission(
                this, Manifest.permission.ACCESS_FINE_LOCATION
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            // Permission not granted, just return safely
            Toast.makeText(this, "Location permission not granted", Toast.LENGTH_SHORT).show()
            return
        }

        val fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)

        try {
            fusedLocationClient.lastLocation.addOnSuccessListener { location: Location? ->
                if (location != null) {
                    val latLng = LatLng(location.latitude, location.longitude)

                    currentMarker?.remove()
                    currentMarker = gMap.addMarker(
                        MarkerOptions()
                            .position(latLng)
                            .title("My Current Location")
                            .snippet("Lat: ${location.latitude}, Lng: ${location.longitude}")
                    )

                    gMap.animateCamera(CameraUpdateFactory.newLatLngZoom(latLng, 19f))
                } else {
                    Toast.makeText(this, "Unable to fetch location", Toast.LENGTH_SHORT).show()
                }
            }
        } catch (e: SecurityException) {
            e.printStackTrace()
            Toast.makeText(this, "SecurityException: Permission issue", Toast.LENGTH_SHORT).show()
        }
    }


    private fun changeMapType(index: Int) {
        gMap.mapType = when (index) {
            0 -> GoogleMap.MAP_TYPE_NORMAL
            1 -> GoogleMap.MAP_TYPE_SATELLITE
            2 -> GoogleMap.MAP_TYPE_TERRAIN
            else -> GoogleMap.MAP_TYPE_NORMAL
        }

        indicators.forEachIndexed { i, view ->
            view.visibility = if (i == index) View.VISIBLE else View.GONE
        }

        textViews.forEachIndexed { i, textView ->
            val color = if (i == index) R.color.purple_700 else R.color.black
            textView.setTextColor(ContextCompat.getColor(this, color))
        }
    }

    override fun onMapReady(map: GoogleMap) {
        gMap = map
        gMap.mapType = GoogleMap.MAP_TYPE_NORMAL
        gMap.uiSettings.isCompassEnabled = true
        changeMapType(0)
    }
}
