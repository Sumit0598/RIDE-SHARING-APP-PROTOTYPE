package com.example.ridesharing

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase

class DriverRegisterActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var database: DatabaseReference

    private lateinit var nameInput: EditText
    private lateinit var phoneInput: EditText
    private lateinit var vehicleNumberInput: EditText
    private lateinit var licenseNumberInput: EditText
    private lateinit var emailInput: EditText
    private lateinit var passwordInput: EditText
    private lateinit var registerButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_driver_register)

        auth = FirebaseAuth.getInstance()
        database = FirebaseDatabase.getInstance().reference

        // Initialize Views
        nameInput = findViewById(R.id.nameInput)
        phoneInput = findViewById(R.id.phoneInput)
        vehicleNumberInput = findViewById(R.id.vehicleNumberInput)
        licenseNumberInput = findViewById(R.id.licenseNumberInput)
        emailInput = findViewById(R.id.emailInput)
        passwordInput = findViewById(R.id.passwordInput)
        registerButton = findViewById(R.id.registerButton)

        // Button Click
        registerButton.setOnClickListener { registerDriver() }
    }

    private fun registerDriver() {
        val name = nameInput.text.toString().trim()
        val phone = phoneInput.text.toString().trim()
        val vehicleNumber = vehicleNumberInput.text.toString().trim()
        val licenseNumber = licenseNumberInput.text.toString().trim()
        val email = emailInput.text.toString().trim()
        val password = passwordInput.text.toString().trim()

        // Validation
        if (name.isEmpty() || phone.isEmpty() || vehicleNumber.isEmpty() ||
            licenseNumber.isEmpty() || email.isEmpty() || password.isEmpty()) {
            Toast.makeText(this, "All fields are required", Toast.LENGTH_SHORT).show()
            return
        }

        // Firebase Registration
        auth.createUserWithEmailAndPassword(email, password).addOnCompleteListener { task ->
            if (task.isSuccessful) {
                val uid = auth.currentUser!!.uid

                // Save basic user info
                val userMap = mapOf(
                    "name" to name,
                    "email" to email,
                    "phone" to phone,
                    "role" to "driver"
                )
                database.child("Users").child(uid).setValue(userMap)

                // Save driver-specific info
                val driverMap = mapOf(
                    "name" to name,
                    "phone" to phone,
                    "vehicle_number" to vehicleNumber,
                    "license_number" to licenseNumber
                )
                database.child("Drivers").child(uid).setValue(driverMap)

                Toast.makeText(this, "Driver Registered Successfully!", Toast.LENGTH_SHORT).show()
                startActivity(Intent(this, LoginActivity::class.java))
                finish()
            } else {
                Toast.makeText(this, task.exception?.message, Toast.LENGTH_SHORT).show()
            }
        }
    }
}
