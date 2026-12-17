package com.example.skupsie

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.example.skupsie.data.*
import com.example.skupsie.data.local.FocusDatabase
import com.example.skupsie.ui.SkupSieApp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import org.junit.*
import java.util.UUID

class AccountUiTest {
    @get:Rule val compose = createComposeRule()
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var db: FocusDatabase
    private lateinit var auth: FakeAuth
    private lateinit var dependencies: AppDependencies
    class FakeAuth : AuthSource {
        override val configured = true
        override val account = MutableStateFlow<Account?>(Account(UUID.randomUUID().toString(), "a@example.com"))
        override suspend fun login(email: String, password: String) { error("Test changes account explicitly") }
        override suspend fun register(email: String, password: String) { error("Not used") }
        override suspend fun reset(email: String) {}
        override fun logout() { account.value = null }
    }
    @Before fun setup() {
        db = Room.inMemoryDatabaseBuilder(context, FocusDatabase::class.java).build()
        auth = FakeAuth()
        dependencies = AppDependencies(context, auth, db)
    }
    @After fun cleanup() { db.close() }
    private fun waitFor(text: String) {
        compose.waitUntil(10_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    }
    private fun tap(text: String) = compose.onNodeWithText(text).performClick()
    private fun save() = compose.onNodeWithText("Zapisz").performScrollTo().performClick()
    @Test fun taskValidationCreateEditAndDeleteAcrossScreens() {
        compose.setContent { SkupSieApp(dependencies) }
        waitFor("Czas na skupienie.")
        tap("Zadania"); tap("+  Dodaj zadanie")
        save()
        compose.onNodeWithText("Wpisz nazwę zadania.").assertExists()
        compose.onNodeWithText("Nazwa").performScrollTo().performTextInput("Test nauki")
        save(); waitFor("Test nauki")
        tap("Szczegóły")
        compose.onNodeWithText("Test nauki").assertExists()
        tap("Edytuj zadanie")
        compose.onNodeWithText("Nazwa").performTextReplacement("Po edycji")
        save(); waitFor("Po edycji")
        tap("Sesja")
        compose.onNodeWithText("Bez zadania").performScrollTo().performClick()
        tap("Po edycji")
        tap("Zadania")
        compose.onNodeWithContentDescription("Usuń: Po edycji").performClick()
        tap("Anuluj"); compose.onNodeWithText("Po edycji").assertExists()
        compose.onNodeWithContentDescription("Usuń: Po edycji").performClick()
        tap("Usuń")
        waitFor("Nie masz jeszcze zadań. Dodaj pierwsze zadanie.")
        tap("Sesja")
        compose.onNodeWithText("Bez zadania").performScrollTo().assertIsDisplayed()
    }
    @Test fun settingsAutoSaveValidValuesAndSound() {
        compose.setContent { SkupSieApp(dependencies) }
        waitFor("Czas na skupienie.")
        tap("Ustawienia")
        compose.onNodeWithText("Zapisz ustawienia").assertDoesNotExist()
        compose.onNodeWithText("Tryb rygorystyczny").assertDoesNotExist()
        val study = compose.onNodeWithText("Domyślny czas nauki (min)")
        study.performScrollTo().performTextReplacement("35")
        study.performTextReplacement("1441")
        compose.onNodeWithText("Podaj od 1 do 1440 minut.").assertExists()
        compose.onNodeWithText("Domyślny czas przerwy (min)").performScrollTo().performTextReplacement("0")
        compose.onNodeWithContentDescription("Dźwięk ostrzeżenia i zakończenia").performScrollTo().performClick()
        kotlinx.coroutines.runBlocking {
            kotlinx.coroutines.withTimeout(5000) {
                dependencies.settings.observe(auth.account.value!!.uid).first {
                    it.studyMinutes == 35 && it.breakMinutes == 0 && !it.sound
                }
            }
        }
        tap("Wstecz")
        tap("Ustawienia")
        compose.onNodeWithText("35").assertExists()
        compose.onNodeWithContentDescription("Dźwięk ostrzeżenia i zakończenia").assertIsOff()
    }
    @Test fun formStateRestoresWithoutDuplicateSave() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent { SkupSieApp(dependencies) }
        waitFor("Czas na skupienie.")
        tap("Zadania"); tap("+  Dodaj zadanie")
        compose.onNodeWithText("Nazwa").performTextInput("Po obrocie")
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("Po obrocie").assertExists()
        save(); waitFor("Twoje zadania")
        compose.onAllNodesWithText("Po obrocie").assertCountEquals(1)
    }
    @Test fun logoutAndAccountSwitchRemoveOldDataAndBackStack() {
        compose.setContent { SkupSieApp(dependencies) }
        waitFor("Czas na skupienie.")
        tap("Zadania"); tap("+  Dodaj zadanie")
        compose.onNodeWithText("Nazwa").performTextInput("Prywatne A")
        save(); waitFor("Prywatne A")
        val a = auth.account.value!!
        tap("Sesja"); tap("Ustawienia")
        compose.onNodeWithText("Wyloguj się").performScrollTo().performClick()
        waitFor("Witaj ponownie")
        compose.onNodeWithText("Prywatne A").assertDoesNotExist()
        compose.onNodeWithText("Wstecz").assertDoesNotExist()
        compose.runOnIdle { auth.account.value = Account(UUID.randomUUID().toString(), "b@example.com") }
        waitFor("Czas na skupienie.")
        compose.onNodeWithText("Wstecz").assertIsNotEnabled()
        tap("Zadania")
        compose.onNodeWithText("Prywatne A").assertDoesNotExist()
        compose.runOnIdle { auth.account.value = a }
        waitFor("Czas na skupienie.")
        tap("Zadania"); waitFor("Prywatne A")
    }
}
