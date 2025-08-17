
package com.example.ridesharing


import android.content.Intent
import android.os.Bundle
import android.widget.Button
import androidx.appcompat.app.AppCompatActivity

class ChooseRoleActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_choose_role)

        findViewById<Button>(R.id.riderBtn).setOnClickListener {
            startActivity(Intent(this, RiderMapActivity::class.java))
        }

        findViewById<Button>(R.id.driverBtn).setOnClickListener {
            startActivity(Intent(this, DriverMapActivity::class.java))
        }
    }
}
