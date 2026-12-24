package com.xprox.sentinel.ui.screens.settings.cards.configviewer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConfigJsonSectionFilterTest {

    private val sampleConfig = """
        {
          "log": { "loglevel": "warning" },
          "dns": { "servers": ["1.1.1.1"] },
          "inbounds": [
            { "tag": "tun-in", "protocol": "tun" }
          ],
          "outbounds": [
            {
              "tag": "entry-node",
              "protocol": "vless",
              "settings": { "vnext": [] }
            },
            {
              "tag": "exit-node",
              "protocol": "vless",
              "streamSettings": {
                "network": "tcp",
                "sockopt": {
                  "dialerProxy": "entry-node"
                }
              }
            },
            {
              "tag": "direct",
              "protocol": "freedom"
            }
          ],
          "routing": {
            "domainStrategy": "IPIfNonMatch",
            "rules": [
              { "type": "field", "outboundTag": "exit-node" }
            ],
            "balancers": [
              { "tag": "entry-balancer", "selector": ["entry-node"] }
            ]
          },
          "burstObservatory": {
            "subjectSelector": ["entry-node"]
          }
        }
    """.trimIndent()

    @Test
    fun `extractSection isolates only inbounds block`() {
        val result = ConfigJsonSectionFilter.extractSection(sampleConfig, "inbounds")
        assertNotNull(result)
        assertTrue(result!!.contains("\"inbounds\""))
        assertTrue(result.contains("\"tun-in\""))
        assertFalse(result.contains("\"outbounds\""))
        assertFalse(result.contains("\"routing\""))
        assertFalse(result.contains("\"dns\""))
    }

    @Test
    fun `extractSection isolates only outbounds containing dialerProxy`() {
        val result = ConfigJsonSectionFilter.extractSection(sampleConfig, "dialerProxy")
        assertNotNull(result)
        assertTrue(result!!.contains("\"exit-node\""))
        assertTrue(result.contains("\"dialerProxy\""))
        assertFalse(result.contains("\"direct\""))
        assertFalse(result.contains("\"entry-node\",\n"))
        assertFalse(result.contains("\"inbounds\""))
    }

    @Test
    fun `extractSection isolates rules, balancers, observatory, and top-level extra blocks`() {
        val rules = ConfigJsonSectionFilter.extractSection(sampleConfig, "rules")
        assertNotNull(rules)
        assertTrue(rules!!.contains("\"rules\""))
        assertFalse(rules.contains("\"balancers\""))

        val balancers = ConfigJsonSectionFilter.extractSection(sampleConfig, "balancers")
        assertNotNull(balancers)
        assertTrue(balancers!!.contains("\"entry-balancer\""))
        assertFalse(balancers.contains("\"rules\""))

        val obs = ConfigJsonSectionFilter.extractSection(sampleConfig, "observatory")
        assertNotNull(obs)
        assertTrue(obs!!.contains("\"burstObservatory\""))
        assertFalse(obs.contains("\"inbounds\""))

        val logBlock = ConfigJsonSectionFilter.extractSection(sampleConfig, "log")
        assertNotNull(logBlock)
        assertTrue(logBlock!!.contains("\"loglevel\""))
        assertFalse(logBlock.contains("\"outbounds\""))
    }

    @Test
    fun `extractSection returns full json on null and null when block is missing`() {
        assertEquals(sampleConfig, ConfigJsonSectionFilter.extractSection(sampleConfig, null))
        assertNull(ConfigJsonSectionFilter.extractSection("""{"inbounds": []}""", "dialerProxy"))
    }

    @Test
    fun `buildSectionChips includes all curated and dynamic blocks`() {
        val chips = ConfigJsonSectionFilter.buildSectionChips(ConfigHopTab.HOP_2_MAIN, sampleConfig, isRu = true)
        val keys = chips.map { it.key }
        assertEquals(null, keys.first())
        assertTrue("dialerProxy" in keys)
        assertTrue("inbounds" in keys)
        assertTrue("outbounds" in keys)
        assertTrue("routing" in keys)
        assertTrue("rules" in keys)
        assertTrue("dns" in keys)
        assertTrue("log" in keys)
    }
}
