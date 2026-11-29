package com.keiranhaas.auralarc.utils

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings

object StorageAccess {

    private const val ALL_FILES_PERMISSION =
        "android.permission.MANAGE_EXTERNAL_STORAGE"

    fun isAllFilesAccessAvailable(
        context: Context
    ): Boolean {
        if (
            Build.VERSION.SDK_INT < Build.VERSION_CODES.R
        ) {
            return false
        }

        return try {
            @Suppress("DEPRECATION")
            val requested =
                context.packageManager
                    .getPackageInfo(
                        context.packageName,
                        PackageManager.GET_PERMISSIONS
                    )
                    .requestedPermissions

            requested?.contains(
                ALL_FILES_PERMISSION
            ) == true
        } catch (_: Exception) {
            false
        }
    }

    fun hasAllFilesAccess(): Boolean {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                Environment.isExternalStorageManager()
    }

    fun openAllFilesAccessSettings(
        context: Context
    ) {
        try {
            context.startActivity(
                Intent(
                    Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                    Uri.parse(
                        "package:${context.packageName}"
                    )
                )
            )
        } catch (_: Exception) {
            try {
                context.startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION
                    )
                )
            } catch (_: Exception) {
            }
        }
    }
}