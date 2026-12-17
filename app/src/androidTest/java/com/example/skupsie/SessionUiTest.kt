package com.example.skupsie

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.example.skupsie.data.*
import com.example.skupsie.data.local.FocusDatabase
import com.example.skupsie.session.*
import com.example.skupsie.ui.session.LocalTimer
import com.example.skupsie.ui.quote.QuoteUiState
import com.example.skupsie.ui.theme.SkupSieTheme
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.junit.*
import org.junit.Assert.*
import java.util.concurrent.atomic.AtomicLong

class SessionUiTest {
    @get:Rule val compose = createComposeRule()
    @Test fun savedStateRestoreKeepsSameTimerAndOneResult() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.inMemoryDatabaseBuilder(context, FocusDatabase::class.java).build()
        val auth = object : AuthSource {
            override val account = MutableStateFlow<Account?>(Account("rotation", null))
            override val configured = true
            override suspend fun login(email: String, password: String) = Unit
            override suspend fun register(email: String, password: String) = Unit
            override suspend fun reset(email: String) = Unit
            override fun logout() { account.value = null }
        }
        val deps = AppDependencies(context, auth, db)
        val clock = AtomicLong(10000)
        val controller = SessionController(context, deps, db.dao(), clock::get) { _, _ ->
            object : MotionSource {
                override val available = false
                override val lastSampleMs get() = clock.get()
                override fun start() = false
                override fun stop() = Unit
            }
        }
        try {
            runBlocking { withContext(Dispatchers.Main) { controller.begin("rotation", null, 1, false, false, "ui") } }
            val id = controller.state.value.row!!.id
            val restoration = StateRestorationTester(compose)
            restoration.setContent {
                SkupSieTheme {
                    LocalTimer(controller, "rotation", null, 1, false, false, "ui",
                        QuoteUiState(), {}, {}, {})
                }
            }
            clock.set(25000)
            compose.waitUntil(5000) { compose.onAllNodesWithText("00:45").fetchSemanticsNodes().isNotEmpty() }
            restoration.emulateSavedInstanceStateRestore()
            compose.onNodeWithText("00:45").assertExists()
            assertEquals(id, controller.state.value.row!!.id)
            clock.set(70000)
            compose.waitUntil(5000) { controller.state.value.finished }
            runBlocking {
                val rows = db.dao().observe("rotation").first().sessions
                assertEquals(1, rows.size)
                assertEquals("COMPLETED", rows.single().result)
                assertEquals(60L, rows.single().actualSeconds)
            }
        } finally {
            runBlocking { withContext(Dispatchers.Main) { controller.stop() } }
            db.close()
        }
    }
}
