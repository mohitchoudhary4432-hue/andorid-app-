package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

class PackageInstallReceiver : BroadcastReceiver() {

    private val TAG = "PackageInstallReceiver"

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        Log.d(TAG, "Broadcast received: $action")

        if (Intent.ACTION_PACKAGE_ADDED == action) {
            val packageName = intent.data?.schemeSpecificPart
            Log.d(TAG, "New installation detected: $packageName")

            if (packageName != null) {
                // Ignore self and standard setup triggers if necessary, but pass other packages
                val serviceIntent = Intent(context, PackageClassificationService::class.java).apply {
                    putExtra("EXTRA_PACKAGE_NAME", packageName)
                }
                try {
                    context.startService(serviceIntent)
                    Log.d(TAG, "Successfully started PackageClassificationService for package: $packageName")
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to start classification service: ${e.message}", e)
                }
            }
        }
    }
}
