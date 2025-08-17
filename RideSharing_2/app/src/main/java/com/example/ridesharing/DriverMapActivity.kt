package com.example.ridesharing

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.location.Location
import android.os.Bundle
import android.text.SpannableString
import android.text.style.ForegroundColorSpan
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.core.app.ActivityCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MarkerOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.*

class DriverMapActivity : AppCompatActivity(), OnMapReadyCallback {

    private lateinit var mMap: GoogleMap
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private lateinit var auth: FirebaseAuth
    private lateinit var driverDatabase: DatabaseReference
    private lateinit var rideRequestDatabase: DatabaseReference

    private var currentLocation: Location? = null
    private var currentRequestId: String? = null

    private lateinit var requestPanel: LinearLayout
    private lateinit var requestInfoText: TextView
    private lateinit var acceptRideButton: Button

    companion object {
        private const val LOCATION_REQUEST_CODE = 1000
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_driver_map)

        // Setup Toolbar
        val toolbar: Toolbar = findViewById(R.id.toolbar)
        setSupportActionBar(toolbar)
        supportActionBar?.title = "Driver Map"

        // Firebase
        auth = FirebaseAuth.getInstance()
        val driverId = auth.currentUser?.uid ?: return
        driverDatabase = FirebaseDatabase.getInstance().getReference("Drivers").child(driverId)
        rideRequestDatabase = FirebaseDatabase.getInstance().getReference("RideRequests")

        // UI elements
        requestPanel = findViewById(R.id.requestPanel)
        requestInfoText = findViewById(R.id.requestInfoText)
        acceptRideButton = findViewById(R.id.acceptRideButton)

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)

        val mapFragment = supportFragmentManager.findFragmentById(R.id.map) as SupportMapFragment
        mapFragment.getMapAsync(this)

        acceptRideButton.setOnClickListener {
            currentRequestId?.let { acceptRideRequest(it) }
        }
    }

    override fun onMapReady(googleMap: GoogleMap) {
        mMap = googleMap
        requestLocationUpdates()
        listenForRideRequests()
    }

    /** Request Location Updates **/
    private fun requestLocationUpdates() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
            != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION),
                LOCATION_REQUEST_CODE
            )
            return
        }

        mMap.isMyLocationEnabled = true

        fusedLocationClient.lastLocation.addOnSuccessListener { location ->
            if (location != null) {
                currentLocation = location
                val latLng = LatLng(location.latitude, location.longitude)
                mMap.moveCamera(CameraUpdateFactory.newLatLngZoom(latLng, 15f))

                // Update driver location in Firebase
                updateDriverLocation(location.latitude, location.longitude)
            }
        }
    }

    /** Update Driver Location in Firebase **/
    private fun updateDriverLocation(lat: Double, lng: Double) {
        driverDatabase.child("location").setValue(
            mapOf(
                "lat" to lat,
                "lng" to lng
            )
        )
    }

    /** Listen for Pending Ride Requests **/
    private fun listenForRideRequests() {
        rideRequestDatabase.orderByChild("status").equalTo("pending")
            .addValueEventListener(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    if (!snapshot.exists()) {
                        requestPanel.visibility = View.GONE
                        return
                    }

                    val requestSnap = snapshot.children.first()
                    val requestId = requestSnap.key ?: return
                    val riderId = requestSnap.child("riderId").value?.toString()
                    val pickupLat =
                        requestSnap.child("pickup/lat").value?.toString()?.toDoubleOrNull()
                    val pickupLng =
                        requestSnap.child("pickup/lng").value?.toString()?.toDoubleOrNull()

                    if (currentRequestId == requestId) return
                    currentRequestId = requestId

                    if (pickupLat != null && pickupLng != null) {
                        val pickupLocation = LatLng(pickupLat, pickupLng)
                        mMap.addMarker(MarkerOptions().position(pickupLocation).title("Pickup Request"))
                        mMap.animateCamera(CameraUpdateFactory.newLatLngZoom(pickupLocation, 15f))

                        requestInfoText.text =
                            "Ride Request from Rider: $riderId\nPickup: $pickupLat,$pickupLng"
                        requestPanel.visibility = View.VISIBLE
                    }
                }

                override fun onCancelled(error: DatabaseError) {
                    Toast.makeText(this@DriverMapActivity, "Error: ${error.message}", Toast.LENGTH_SHORT).show()
                }
            })
    }

    /** Accept Ride Request **/
    private fun acceptRideRequest(requestId: String) {
        val driverId = auth.currentUser?.uid ?: return
        rideRequestDatabase.child(requestId).child("status").setValue("accepted")
        rideRequestDatabase.child(requestId).child("driverId").setValue(driverId)
        Toast.makeText(this, "Ride Accepted!", Toast.LENGTH_SHORT).show()

        requestPanel.visibility = View.GONE
        currentRequestId = null
    }

    /** Inflate 3-dot menu and force visible text **/
    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menuInflater.inflate(R.menu.driver_menu, menu)

        // Detect dark mode
        val isNightMode = (resources.configuration.uiMode and
                android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
                android.content.res.Configuration.UI_MODE_NIGHT_YES

        val textColor = if (isNightMode) Color.WHITE else Color.BLACK

        for (i in 0 until (menu?.size() ?: 0)) {
            val menuItem = menu!!.getItem(i)
            val span = SpannableString(menuItem.title)
            span.setSpan(ForegroundColorSpan(textColor), 0, span.length, 0)
            menuItem.title = span
        }

        return true
    }

    /** Handle Logout **/
    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.menu_logout -> {
                auth.signOut()
                Toast.makeText(this, "Logged out", Toast.LENGTH_SHORT).show()
                startActivity(Intent(this, LoginActivity::class.java))
                finish()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }
}
