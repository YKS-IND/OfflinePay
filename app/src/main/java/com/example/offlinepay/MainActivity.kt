package com.example.offlinepay

import android.Manifest
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Button
import android.widget.EditText
import android.widget.Switch
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private val CALL_PERMISSION_CODE = 101

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val etMobileNumber = findViewById<EditText>(R.id.etMobileNumber)
        val etAmount = findViewById<EditText>(R.id.etAmount)
        val btnPayOffline = findViewById<Button>(R.id.btnPayOffline)
        val switchDemoMode = findViewById<Switch>(R.id.switchDemoMode)

        btnPayOffline.setOnClickListener {
            val mobile = etMobileNumber.text.toString().trim()
            val amount = etAmount.text.toString().trim()

            if (mobile.length != 10) {
                etMobileNumber.error = "Enter a valid 10-digit mobile number"
                return@setOnClickListener
            }
            if (amount.isEmpty() || amount.toDoubleOrNull() == null || amount.toDouble() <= 0) {
                etAmount.error = "Enter a valid amount"
                return@setOnClickListener
            }

            // If Demo Mode is ON, run the simulated *99# flow
            if (switchDemoMode.isChecked) {
                runDemoUssdFlow(mobile, amount)
                return@setOnClickListener
            }

            // Otherwise, run the real *99# flow
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.CALL_PHONE)
                != PackageManager.PERMISSION_GRANTED
            ) {
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.CALL_PHONE),
                    CALL_PERMISSION_CODE
                )
                return@setOnClickListener
            }

            if (!isAccessibilityEnabled()) {
                Toast.makeText(
                    this,
                    "Please turn ON OfflinePay in Accessibility Settings",
                    Toast.LENGTH_LONG
                ).show()
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                return@setOnClickListener
            }

            UssdState.mobileNumber = mobile
            UssdState.amount = amount
            UssdState.step = 0
            UssdState.isRunning = true

            val ussdCode = "*99" + Uri.encode("#")
            val intent = Intent(Intent.ACTION_CALL, Uri.parse("tel:$ussdCode"))
            startActivity(intent)
        }
    }

    private fun runDemoUssdFlow(mobile: String, amount: String) {
        val handler = Handler(Looper.getMainLooper())
        val progressDialog = AlertDialog.Builder(this)
            .setTitle("*99# USSD Session (Simulated)")
            .setMessage("Dialing *99#...")
            .setCancelable(false)
            .show()

        // Step-by-step simulation matching real USSD delays
        handler.postDelayed({
            progressDialog.setMessage("Menu 1: Auto-selecting '1. Send Money'...")
        }, 1200)

        handler.postDelayed({
            progressDialog.setMessage("Menu 2: Auto-selecting '1. Mobile Number'...")
        }, 2400)

        handler.postDelayed({
            progressDialog.setMessage("Menu 3: Injecting recipient $mobile...")
        }, 3600)

        handler.postDelayed({
            progressDialog.setMessage("Menu 4: Injecting amount ₹$amount...")
        }, 4800)

        handler.postDelayed({
            progressDialog.dismiss()
            showPinPrompt(mobile, amount)
        }, 6000)
    }

    private fun showPinPrompt(mobile: String, amount: String) {
        val pinInput = EditText(this).apply {
            hint = "Enter 4 or 6 digit UPI PIN"
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or
                    android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD
        }

        AlertDialog.Builder(this)
            .setTitle("Enter UPI PIN")
            .setMessage("Paying ₹$amount to $mobile\n(Control handed back to user for PIN)")
            .setView(pinInput)
            .setPositiveButton("Submit") { _, _ ->
                AlertDialog.Builder(this)
                    .setTitle("Payment Successful")
                    .setMessage("₹$amount sent offline to $mobile.\nRef ID: USSD${System.currentTimeMillis() % 100000}")
                    .setPositiveButton("Done", null)
                    .show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun isAccessibilityEnabled(): Boolean {
        val enabledServices = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        return enabledServices.contains(packageName)
    }
}