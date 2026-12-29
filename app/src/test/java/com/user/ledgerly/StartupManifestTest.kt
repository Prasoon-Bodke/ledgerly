package com.user.ledgerly

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import androidx.work.WorkerParameters
import com.user.ledgerly.capture.SmsReceiver
import com.user.ledgerly.capture.UpiNotificationListener
import com.user.ledgerly.ui.MainActivity
import com.user.ledgerly.worker.TransactionProcessWorker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class StartupManifestTest {

    @Test
    fun applicationAndMainActivityAreTransformedByHilt() {
        val appSuperclass = LedgerlyApplication::class.java.superclass?.name.orEmpty()
        assertTrue(
            "LedgerlyApplication must extend Hilt_LedgerlyApplication (was $appSuperclass)",
            appSuperclass.endsWith("Hilt_LedgerlyApplication")
        )
        val activitySuperclass = MainActivity::class.java.superclass?.name.orEmpty()
        assertTrue(
            "MainActivity must extend Hilt_MainActivity (was $activitySuperclass)",
            activitySuperclass.endsWith("Hilt_MainActivity")
        )
    }

    @Test
    fun captureReceiversAndServicesAreWiredToHilt() {
        assertNotNull(
            "SmsReceiver class must be loadable",
            SmsReceiver::class.java.getDeclaredConstructor()
        )
        val listenerSuperclass = UpiNotificationListener::class.java.superclass?.name.orEmpty()
        assertTrue(
            "UpiNotificationListener must extend Hilt_UpiNotificationListener (was $listenerSuperclass)",
            listenerSuperclass.endsWith("Hilt_UpiNotificationListener")
        )
    }

    @Test
    fun transactionProcessWorkerHasStandardWorkManagerConstructor() {
        val ctor = TransactionProcessWorker::class.java.getConstructor(
            Context::class.java,
            WorkerParameters::class.java
        )
        assertNotNull(
            "TransactionProcessWorker must have a public (Context, WorkerParameters) constructor",
            ctor
        )
    }

    @Test
    fun flavorPermissionsMatchExpectedPolicy() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val packageInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS
        )
        val permissions = packageInfo.requestedPermissions?.toSet().orEmpty()

        val isSideload = BuildConfig.FLAVOR == "sideload"
        assertEquals(
            "READ_SMS permission mismatch for flavor ${BuildConfig.FLAVOR}",
            isSideload,
            permissions.contains(Manifest.permission.READ_SMS)
        )
        assertEquals(
            "RECEIVE_SMS permission mismatch for flavor ${BuildConfig.FLAVOR}",
            isSideload,
            permissions.contains(Manifest.permission.RECEIVE_SMS)
        )
        assertEquals(
            "INTERNET permission mismatch for flavor ${BuildConfig.FLAVOR}",
            isSideload,
            permissions.contains(Manifest.permission.INTERNET)
        )
    }

    @Test
    fun mergedManifestDoesNotContainRemovedWorkManagerInitializerProvider() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val packageInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PROVIDERS
        )
        val providers = packageInfo.providers.orEmpty()

        assertFalse(
            "Removed WorkManager 1.x provider must not be declared in the merged manifest",
            providers.any { it.name == "androidx.work.impl.WorkManagerInitializer" }
        )

        providers.forEach { provider ->
            val clazz = runCatching { Class.forName(provider.name) }.getOrNull()
            assertTrue(
                "Manifest provider class could not be loaded: ${provider.name}",
                clazz != null
            )
        }
    }
}
