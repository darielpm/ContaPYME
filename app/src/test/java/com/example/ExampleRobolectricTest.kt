package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.repository.AccountingRepository
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExampleRobolectricTest {

    private lateinit var database: AppDatabase
    private lateinit var repository: AccountingRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = AccountingRepository(database)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun testAppNameResource() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("ContaPyME", appName)
    }

    @Test
    fun testActivationSecurityGate() = runBlocking {
        // Initially not activated
        assertFalse(repository.isSystemActivated())

        // Wrong password fails
        val wrongAttempt = repository.verifyAndActivate("WrongPass123")
        assertFalse(wrongAttempt)
        assertFalse(repository.isSystemActivated())

        // Master password "Braindj2026**" activates system permanently
        val correctAttempt = repository.verifyAndActivate("Braindj2026**")
        assertTrue(correctAttempt)
        assertTrue(repository.isSystemActivated())
    }
}
