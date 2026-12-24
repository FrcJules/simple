package app.simple.launcher.setup

import app.simple.launcher.setup.SetupStep.ACCESS
import app.simple.launcher.setup.SetupStep.HOME
import app.simple.launcher.setup.SetupStep.PEOPLE
import app.simple.launcher.setup.SetupStep.SMS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SetupStepTest {
    @Test
    fun theFirstMissingStepIsAskedNext() {
        assertEquals(HOME, SetupStep.next(SetupStep.entries.associateWith { false }))
        assertEquals(SMS, SetupStep.next(mapOf(HOME to true, SMS to false, PEOPLE to false, ACCESS to false)))
        assertNull(SetupStep.next(SetupStep.entries.associateWith { true }))
    }

    @Test
    fun aRefusedStepLetsTheOthersGoFirst() {
        val states = mapOf(HOME to false, SMS to false, PEOPLE to true, ACCESS to false)
        assertEquals(SMS, SetupStep.next(states, refused = setOf(HOME)))
        assertEquals(HOME, SetupStep.next(states, refused = setOf(HOME, SMS, ACCESS)))
    }
}
