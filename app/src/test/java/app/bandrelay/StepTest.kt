package app.bandrelay

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StepTest {
    private fun walk(primary: String) =
        stepOf(MapsFields("Walk to Example Stop", primary, "Departures in 4 min, 5 min", emptyList()))!!

    @Test fun countdownUpdateIsNotANewStep() {
        val gate = StepGate()
        assertTrue(gate.accept(walk("Walk 4 min (350 m)")))
        assertFalse(gate.accept(walk("Walk 1 min (80 m)")))
    }
    @Test fun resetLetsTheSameStepBuzzAgain() {
        val gate = StepGate()
        gate.accept(walk("Walk 4 min (350 m)")); gate.reset()
        assertTrue(gate.accept(walk("Walk 4 min (350 m)")))
    }
    @Test fun blankTitleGivesNothing() =
        assertNull(stepOf(MapsFields(" ", "4 min", "x", emptyList())))
    @Test fun getOffInTheCustomViewWins() {
        val s = stepOf(MapsFields("Ride to Outram Park", null, "3 stops", listOf("Get off soon at Outram Park")))!!
        assertTrue(s.getOff)
        assertEquals("Get off soon at Outram Park", s.title)
    }
    @Test fun busNumberStaysInTheKey() {
        fun ride(n: String) = stepOf(MapsFields("Take bus $n", null, null, emptyList()))!!.key
        assertNotEquals(ride("145"), ride("146"))
        assertNotEquals(ride("961M"), ride("963M"))
    }
    @Test fun distanceOnlyTitleUsesTheText() {
        fun drive(d: String, road: String) = stepOf(MapsFields(d, null, road, emptyList()))!!.key
        assertEquals(drive("450 m", "toward A"), drive("200 m", "toward A"))
        assertNotEquals(drive("450 m", "toward A"), drive("450 m", "toward B"))
    }
    @Test fun quickReturnToAnEarlierStepDoesNotBuzzAgain() {
        val gate = StepGate(now = { 0L })
        val ride = stepOf(MapsFields("Ride to Outram Park", null, "3 stops", emptyList()))!!
        val off = stepOf(MapsFields("Ride to Outram Park", null, "3 stops", listOf("Get off soon at Outram Park")))!!
        assertTrue(gate.accept(ride))
        assertTrue(gate.accept(off))
        assertFalse(gate.accept(ride))
        assertFalse(gate.accept(off))
    }
    @Test fun sameNextStopOnALaterLegBuzzes() {
        val gate = StepGate(now = { 0L })
        fun next(title: String) = stepOf(MapsFields(title, null, null, listOf("Next stop")))!!
        assertTrue(gate.accept(next("Ride to Outram Park")))
        assertTrue(gate.accept(next("Ride to Dhoby Ghaut")))
    }
    @Test fun anOldStepBuzzesAgain() {
        var time = 0L
        val gate = StepGate(now = { time })
        assertTrue(gate.accept(walk("x")))
        assertTrue(gate.accept(stepOf(MapsFields("Ride to Outram Park", null, null, emptyList()))!!))
        time = 200_000
        assertTrue(gate.accept(walk("x")))
    }
    @Test fun longDurationWordsAreStripped() {
        fun key(title: String) = stepOf(MapsFields(title, null, null, emptyList()))!!.key
        assertEquals(key("Departs in 4 minutes"), key("Departs in 3 minutes"))
    }
    @Test fun noBreakSpacesAreStrippedLikeSpaces() {
        fun key(title: String) = stepOf(MapsFields(title, null, null, emptyList()))!!.key
        assertEquals(key("Board bus 145 · Departs 12:57 PM"), key("Board bus 145 · Departs 1:03${Char(0x202F)}PM"))
        assertEquals(key("Walk 350 m"), key("Walk 80${Char(0xA0)}m"))
        assertEquals(key("Walk 5 mins"), key("Walk 4 min"))
    }
}
