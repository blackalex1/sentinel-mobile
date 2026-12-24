package com.xprox.sentinel.ui.components.serverprofile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileSchemaAdapterTest {

    @Test
    fun testSchemaLoadsAndDiffersByEngineForVless() {
        val schema = ProfileSchemaAdapter.loadSchema("ru")
        assertNotNull("Configuration schema must load from Sentinel-Core", schema)

        val vlessCap = ProfileSchemaAdapter.capabilityFor(schema, "VLESS")
        assertNotNull("VLESS outbound capability must exist in schema", vlessCap)

        val xrayNetOpts = ProfileSchemaAdapter.optionsFor(
            cap = vlessCap,
            targetField = "network",
            activeEngine = ProfileSchemaAdapter.activeEngineFor("VLESS", "xray"),
            formValues = mapOf("network" to "tcp", "security" to "reality")
        ).map { it.value }

        val singboxNetOpts = ProfileSchemaAdapter.optionsFor(
            cap = vlessCap,
            targetField = "network",
            activeEngine = ProfileSchemaAdapter.activeEngineFor("VLESS", "singbox"),
            formValues = mapOf("network" to "tcp", "security" to "reality")
        ).map { it.value }

        assertTrue("xray-core VLESS must include xhttp transport", "xhttp" in xrayNetOpts)
        assertFalse("xray-core 26+ removed legacy h2 transport", "h2" in xrayNetOpts)
        assertFalse("sing-box VLESS must exclude xhttp transport", "xhttp" in singboxNetOpts)
        assertTrue("sing-box VLESS must include h2 transport", "h2" in singboxNetOpts)
        assertTrue("sing-box VLESS must include ws transport", "ws" in singboxNetOpts)

        val xrayFlowOpts = ProfileSchemaAdapter.optionsFor(
            cap = vlessCap,
            targetField = "flow",
            activeEngine = "xray-core",
            formValues = mapOf("network" to "tcp", "security" to "reality")
        ).map { it.value }

        val singboxFlowOpts = ProfileSchemaAdapter.optionsFor(
            cap = vlessCap,
            targetField = "flow",
            activeEngine = "sing-box",
            formValues = mapOf("network" to "tcp", "security" to "reality")
        ).map { it.value }

        assertTrue("xray-core VLESS must support xtls-rprx-vision-udp443", "xtls-rprx-vision-udp443" in xrayFlowOpts)
        assertFalse("sing-box VLESS must exclude xtls-rprx-vision-udp443", "xtls-rprx-vision-udp443" in singboxFlowOpts)
        assertTrue("sing-box VLESS must support xtls-rprx-vision", "xtls-rprx-vision" in singboxFlowOpts)
    }

    @Test
    fun testShowIfVisibilityRulesAndEngineSpecificFields() {
        val schema = ProfileSchemaAdapter.loadSchema("en")
        assertNotNull(schema)
        val vlessCap = ProfileSchemaAdapter.capabilityFor(schema, "VLESS")!!

        // flow visible only for TCP + TLS/REALITY
        assertTrue(
            ProfileSchemaAdapter.isFieldVisible(
                vlessCap,
                "flow",
                activeEngine = "xray-core",
                formValues = mapOf("network" to "tcp", "security" to "reality")
            )
        )
        assertFalse(
            ProfileSchemaAdapter.isFieldVisible(
                vlessCap,
                "flow",
                activeEngine = "xray-core",
                formValues = mapOf("network" to "ws", "security" to "tls")
            )
        )

        // Xray-only fields hidden on sing-box
        assertTrue(
            ProfileSchemaAdapter.isFieldVisible(
                vlessCap,
                "xhttpMode",
                activeEngine = "xray-core",
                formValues = mapOf("network" to "xhttp", "security" to "reality")
            )
        )
        assertFalse(
            ProfileSchemaAdapter.isFieldVisible(
                vlessCap,
                "xhttpMode",
                activeEngine = "sing-box",
                formValues = mapOf("network" to "xhttp", "security" to "reality")
            )
        )
        assertTrue(
            ProfileSchemaAdapter.isFieldVisible(
                vlessCap,
                "multiMode",
                activeEngine = "xray-core",
                formValues = mapOf("network" to "grpc", "security" to "tls")
            )
        )
        assertFalse(
            ProfileSchemaAdapter.isFieldVisible(
                vlessCap,
                "multiMode",
                activeEngine = "sing-box",
                formValues = mapOf("network" to "grpc", "security" to "tls")
            )
        )

        // REALITY spiderX only when security=reality and xray-core
        assertTrue(
            ProfileSchemaAdapter.isFieldVisible(
                vlessCap,
                "spiderX",
                activeEngine = "xray-core",
                formValues = mapOf("network" to "tcp", "security" to "reality")
            )
        )
        assertFalse(
            ProfileSchemaAdapter.isFieldVisible(
                vlessCap,
                "spiderX",
                activeEngine = "sing-box",
                formValues = mapOf("network" to "tcp", "security" to "reality")
            )
        )

        // Hysteria2 engine & options
        assertEquals("hysteria2", ProfileSchemaAdapter.activeEngineFor("HYSTERIA2", null))
        assertEquals("hysteria2", ProfileSchemaAdapter.activeEngineFor("HYSTERIA2", "hy2"))
        val hy2Cap = ProfileSchemaAdapter.capabilityFor(schema, "HYSTERIA2")!!
        val hy2Nets = ProfileSchemaAdapter.optionsFor(hy2Cap, "network", activeEngine = "hysteria2").map { it.value }
        assertTrue("hysteria2 fallback/supportedTransports must be quic", "quic" in hy2Cap.supportedTransports && (hy2Nets.isEmpty() || hy2Nets == listOf("quic")))
        val hy2Alpns = ProfileSchemaAdapter.optionsFor(
            cap = hy2Cap,
            targetField = "alpn",
            activeEngine = "hysteria2",
            formValues = mapOf("security" to "tls")
        ).map { it.value }
        assertTrue("h3" in hy2Alpns)

        assertTrue(ProfileSchemaAdapter.isFieldVisible(hy2Cap, "upMbps", activeEngine = "hysteria2"))
        assertTrue(ProfileSchemaAdapter.isFieldVisible(hy2Cap, "upMbps", activeEngine = "sing-box"))
        assertFalse(ProfileSchemaAdapter.isFieldVisible(hy2Cap, "upMbps", activeEngine = "xray-core"))
        assertTrue(ProfileSchemaAdapter.isFieldVisible(hy2Cap, "pinnedPeerCertSha256", activeEngine = "hysteria2"))
        assertTrue(ProfileSchemaAdapter.isFieldVisible(hy2Cap, "pinnedPeerCertSha256", activeEngine = "xray-core"))
        assertFalse(ProfileSchemaAdapter.isFieldVisible(hy2Cap, "pinnedPeerCertSha256", activeEngine = "sing-box"))

        // Shadowsocks method differs between xray-core and sing-box
        val ssCap = ProfileSchemaAdapter.capabilityFor(schema, "SHADOWSOCKS")!!
        val xrayCiphers = ProfileSchemaAdapter.optionsFor(ssCap, "method", activeEngine = "xray-core").map { it.value }
        val singCiphers = ProfileSchemaAdapter.optionsFor(ssCap, "method", activeEngine = "sing-box").map { it.value }
        assertTrue("xchacha20-ietf-poly1305" in xrayCiphers)
        assertFalse("xchacha20-ietf-poly1305" in singCiphers)
    }

    @Test
    fun testAllowInsecureHiddenAndPinVisibleForXrayTlsProtocols() {
        val schema = ProfileSchemaAdapter.loadSchema("en")
        assertNotNull(schema)
        val tlsValues = mapOf("network" to "tcp", "security" to "tls")
        val realityValues = mapOf("network" to "tcp", "security" to "reality")

        for (proto in listOf("VLESS", "VMESS", "TROJAN", "HYSTERIA2")) {
            val cap = ProfileSchemaAdapter.capabilityFor(schema, proto)
            assertNotNull("Capability missing for $proto", cap)

            assertFalse(
                "$proto must hide allowInsecure under xray-core",
                ProfileSchemaAdapter.isFieldVisible(cap, "allowInsecure", "xray-core", tlsValues)
            )
            assertTrue(
                "$proto must show pinnedPeerCertSha256 under xray-core TLS",
                ProfileSchemaAdapter.isFieldVisible(cap, "pinnedPeerCertSha256", "xray-core", tlsValues)
            )
        }

        val vlessCap = ProfileSchemaAdapter.capabilityFor(schema, "VLESS")!!
        assertFalse(
            "VLESS REALITY must not show TLS pinnedPeerCertSha256",
            ProfileSchemaAdapter.isFieldVisible(vlessCap, "pinnedPeerCertSha256", "xray-core", realityValues)
        )
        assertFalse(
            "Unknown field absent from loaded schema must stay hidden",
            ProfileSchemaAdapter.isFieldVisible(vlessCap, "nonExistentLegacyField", "xray-core", tlsValues)
        )
    }
}
