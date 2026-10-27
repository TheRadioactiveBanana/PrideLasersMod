package eradication.pridelasers

import arc.files.Fi
import arc.util.serialization.Jval
import arc.util.serialization.Jval.Jformat
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PrideConfigTest {
    @Test
    fun builtInFlagsMatchTheOriginalFeature() {
        assertEquals(12, PrideFlags.builtIn.size)
        assertEquals(
            listOf("e40303", "ff8c00", "ffed00", "008026", "004dff", "750787"),
            PrideFlags.rainbow.hex
        )

        for(flag in PrideFlags.builtIn) {
            assertTrue(flag.hex.isNotEmpty(), "flag ${flag.id} has no colours")
            assertTrue(flag.colors.all { it.a == 1f }, "flag ${flag.id} has a transparent colour")
        }
    }

    @Test
    fun hexColoursAreNormalised() {
        assertEquals("aabbcc", normalizeHex(" #AABBCC "))
        assertEquals("11223344", normalizeHex("11223344"))
        assertNull(normalizeHex("12345"))
        assertNull(normalizeHex("#12345"))
        assertNull(normalizeHex("ggffee"))
        assertNull(normalizeHex(""))
    }

    @Test
    fun defaultsAreGeneric() {
        val config = PrideConfig.defaults()

        assertNull(config.enabled)
        assertTrue(config.autoEnableInJune)
        assertEquals("random", config.flag)
        assertEquals("rainbow", config.otherBeams)
        assertEquals("selected", config.unitFlags["corvus"])
        assertEquals("selected", config.unitFlags["vela"])
        assertEquals(12, config.flags.size)
    }

    @Test
    fun missingConfigIsCreatedAndOverridesAreLoaded() {
        val directory = Files.createTempDirectory("pride-lasers-config-test").toFile()
        try {
            val file = Fi(directory.resolve("config.json"))
            assertNotNull(PrideConfig.load(file))
            assertTrue(file.exists(), "config file was not created")

            val root = Jval.read(file.readString())
            root.put("otherBeams", "off")
            root.put("flag", "nonBinary")
            root.get("unitFlags").asObject().put("quasar", Jval.valueOf("trans"))

            val custom = Jval.newObject()
            custom.put("id", "custom")
            custom.put("title", "Custom")
            val colours = Jval.newArray()
            colours.add("112233")
            colours.add("#445566")
            custom.put("colors", colours)
            root.get("flags").asArray().add(custom)

            file.writeString(root.toString(Jformat.formatted))

            val loaded = PrideConfig.load(file)
            assertEquals("off", loaded.otherBeams)
            assertEquals("nonBinary", loaded.flag)
            assertEquals("trans", loaded.unitFlags["quasar"])
            assertEquals("Custom", loaded.flags["custom"]?.title)
            assertEquals(listOf("112233", "445566"), loaded.flags["custom"]?.colors)
        }finally {
            directory.deleteRecursively()
        }
    }
}
