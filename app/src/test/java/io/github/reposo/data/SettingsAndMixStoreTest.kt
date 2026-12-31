package io.github.reposo.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import io.github.reposo.player.MixStore
import io.github.reposo.player.Presets
import io.github.reposo.player.SavedMix
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class SettingsAndMixStoreTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("reposo_preferences", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("mixes", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun `los ajustes nuevos de rutina persisten y acotan horas y minutos`() {
        val store = SettingsStore(context)
        assertTrue(store.sleepSoundEnabled)
        assertFalse(store.bedtimeReminderEnabled)
        assertEquals(22, store.bedtimeHour)
        assertEquals(30, store.bedtimeMinute)
        assertTrue(store.autoMonitor)

        store.sleepSoundEnabled = false
        store.bedtimeReminderEnabled = true
        store.bedtimeHour = 30
        store.bedtimeMinute = -5
        store.autoMonitor = false

        val reloaded = SettingsStore(context)
        assertFalse(reloaded.sleepSoundEnabled)
        assertTrue(reloaded.bedtimeReminderEnabled)
        assertEquals(23, reloaded.bedtimeHour)
        assertEquals(0, reloaded.bedtimeMinute)
        assertFalse(reloaded.autoMonitor)
    }

    @Test
    fun `mixStore soporta guardar renombrar borrar y limpiar todo`() {
        val store = MixStore(context)
        val mix = SavedMix("Lluvia nocturna", mapOf("rain" to 0.7f, "fire" to 0.3f))
        store.saveLast(mix)
        store.saveMix(mix)
        assertEquals("Lluvia nocturna", store.loadLast()?.title)
        assertEquals(1, store.loadMixes().size)

        store.renameMix("Lluvia nocturna", "Tormenta")
        assertEquals("Tormenta", store.loadMixes().single().title)

        store.saveMix(SavedMix("Bosque", mapOf("forest" to 0.5f)))
        store.deleteMix("Tormenta")
        assertEquals("Bosque", store.loadMixes().single().title)

        store.clearAll()
        assertNull(store.loadLast())
        assertTrue(store.loadMixes().isEmpty())
    }

    @Test
    fun `cada objetivo de Presets tiene al menos un preset recomendado`() {
        Presets.goals.forEach { goal ->
            val matching = Presets.all.filter { it.goal == goal }
            assertTrue("El objetivo '$goal' no tiene presets asociados", matching.isNotEmpty())
        }
    }
}
