package app.bandrelay

import org.junit.Assert.assertEquals
import org.junit.Test

class LtaTest {
    @Test fun disruptionGivesTheLine() = assertEquals(setOf("NEL"), disruptedLines(
        """{"value":{"Status":2,"AffectedSegments":[{"Line":"NEL","Stations":"NE1,NE3"}],"Message":[]}}"""))
    @Test fun normalServiceGivesNothing() = assertEquals(emptySet<String>(),
        disruptedLines("""{"value":{"Status":1,"AffectedSegments":[],"Message":[]}}"""))
    @Test fun errorPageGivesNothing() = assertEquals(emptySet<String>(), disruptedLines("<html>401</html>"))
    @Test fun unknownShapeGivesNothing() = assertEquals(emptySet<String>(), disruptedLines("""{"value":[]}"""))
}
