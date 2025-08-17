package com.example.ridesharing

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.text.SpannableString
import android.text.style.ForegroundColorSpan
import android.view.Menu
import android.view.MenuItem
import android.widget.Button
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

class RiderMapActivity : AppCompatActivity(), OnMapReadyCallback {

    private lateinit var mMap: GoogleMap
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private lateinit var auth: FirebaseAuth
    private lateinit var rideRequestDb: DatabaseReference
    private lateinit var driverDb: DatabaseReference

    private var pickupLocation: LatLng? = null
    private var destinationLocation: LatLng? = null
    private var currentRequestId: String? = null

    private lateinit var requestRideButton: Button
    private lateinit var driverInfoText: TextView

    companion object {
        private const val LOCATION_REQUEST_CODE = 2000
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_rider_map)

        // Toolbar setup for 3-dot menu
        val toolbar: Toolbar = findViewById(R.id.toolbar)
        setSupportActionBar(toolbar)
        supportActionBar?.title = "Rider Map"

        auth = FirebaseAuth.getInstance()
        rideRequestDb = FirebaseDatabase.getInstance().getReference("RideRequests")
        driverDb = FirebaseDatabase.getInstance().getReference("Drivers")
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)

        requestRideButton = findViewById(R.id.requestRideButton)
        driverInfoText = findViewById(R.id.driverInfoText)

        val mapFragment = supportFragmentManager.findFragmentById(R.id.map) as SupportMapFragment
        mapFragment.getMapAsync(this)

        requestRideButton.setOnClickListener {
            if (pickupLocation != null && destinationLocation != null) {
                createRideRequest()
            } else {
                Toast.makeText(this, "Select pickup & destination first", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onMapReady(googleMap: GoogleMap) {
        mMap = googleMap
        enableLocation()

        mMap.setOnMapClickListener { latLng ->
            when {
                pickupLocation == null -> {
                    pickupLocation = latLng
                    mMap.addMarker(MarkerOptions().position(latLng).title("Pickup Location"))
                }
                destinationLocation == null -> {
                    destinationLocation = latLng
                    mMap.addMarker(MarkerOptions().position(latLng).title("Destination"))
                    Toast.makeText(this, "Now click 'Request Ride'", Toast.LENGTH_SHORT).show()
                }
                else -> {
                    Toast.makeText(this, "Ride points already selected!", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    /** Enable Location **/
    private fun enableLocation() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
            != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION),
                LOCATION_REQUEST_CODE
            )
            return
        }

        mMap.isMyLocationEnabled = true
        fusedLocationClient.lastLocation.addOnSuccessListener { location ->
            location?.let {
                val latLng = LatLng(it.latitude, it.longitude)
                mMap.moveCamera(CameraUpdateFactory.newLatLngZoom(latLng, 15f))
            }
        }
    }

    /** Create Ride Request **/
    private fun createRideRequest() {
        val uid = auth.currentUser?.uid ?: return
        val requestId = rideRequestDb.push().key ?: return

        val requestData = mapOf(
            "riderId" to uid,
            "pickup" to mapOf("lat" to pickupLocation!!.latitude, "lng" to pickupLocation!!.longitude),
            "destination" to mapOf("lat" to destinationLocation!!.latitude, "lng" to destinationLocation!!.longitude),
            "status" to "pending",
            "driverId" to ""
        )

        rideRequestDb.child(requestId).setValue(requestData).addOnSuccessListener {
            Toast.makeText(this, "Ride request sent!", Toast.LENGTH_SHORT).show()
            currentRequestId = requestId
            listenForDriverAssignment(requestId)
        }.addOnFailureListener {
            Toast.makeText(this, "Failed to send request", Toast.LENGTH_SHORT).show()
        }
    }

    /** Listen for driver acceptance **/
    private fun listenForDriverAssignment(requestId: String) {
        rideRequestDb.child(requestId).addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val status = snapshot.child("status").value?.toString()
                val driverId = snapshot.child("driverId").value?.toString()

                if (status == "accepted" && !driverId.isNullOrEmpty()) {
                    fetchDriverInfo(driverId)
                }
            }

            override fun onCancelled(error: DatabaseError) {
                Toast.makeText(this@RiderMapActivity, "Error: ${error.message}", Toast.LENGTH_SHORT).show()
            }
        })
    }

    /** Fetch and display driver info **/
    private fun fetchDriverInfo(driverId: String) {
        driverDb.child(driverId).get().addOnSuccessListener { snapshot ->
            val name = snapshot.child("name").value?.toString()
            val phone = snapshot.child("phone").value?.toString()
            val vehicle = snapshot.child("vehicle_number").value?.toString()

            driverInfoText.text = "Driver Assigned:\n$name\nPhone: $phone\nVehicle: $vehicle"
        }
    }

    /** 3-dot Menu for Logout with visible text **/
    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menuInflater.inflate(R.menu.driver_menu, menu) // reuse driver_menu.xml

        // Determine current mode and set menu text color accordingly
        val isNightMode = (resources.configuration.uiMode
                and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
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

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.menu_logout -> {
                auth.signOut()
                Toast.makeText(this, "Logged out", Toast.LENGTH_SHORT).show()
                val intent = Intent(this, LoginActivity::class.java)
                intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                startActivity(intent)
                finish()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }
}
