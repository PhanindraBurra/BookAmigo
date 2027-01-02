package com.bookamigo.shared.ui

import com.bookamigo.shared.model.ServiceCatalogPolicies
import com.bookamigo.shared.model.ServiceDto
import com.bookamigo.shared.ui.screens.CustomerBrowseStateHolder
import com.bookamigo.shared.ui.screens.UNIVERSAL_PARENT_GROUP_SPECS
import com.bookamigo.shared.ui.screens.bhkEstimatedDurationLabel
import com.bookamigo.shared.ui.screens.computeBucketLineSubtotalPaise
import com.bookamigo.shared.ui.screens.formatLitresLabel
import com.bookamigo.shared.ui.screens.groupExpandableServices
import com.bookamigo.shared.ui.screens.tankCapacityLitres
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class CustomerBucketAndCatalogTest {
    private val sampleServices = listOf(
        ServiceDto(id = "svc_el_sw_normal", name = "Switch Normal", basePrice = 4900, cluster = "Switch & Sockets"),
        ServiceDto(id = "svc_el_sw_power", name = "Switch Power", basePrice = 5900, cluster = "Switch & Sockets"),
        ServiceDto(id = "svc_el_sw_smart", name = "Switch Smart", basePrice = 9900, cluster = "Switch & Sockets"),
        ServiceDto(id = "svc_el_plug_2pin", name = "Two-Pin Plug", basePrice = 6900, cluster = "Switch & Sockets"),
        ServiceDto(id = "svc_el_plug_3pin", name = "Three-Pin Plug", basePrice = 7900, cluster = "Switch & Sockets"),
        ServiceDto(id = "svc_el_socket", name = "Socket", basePrice = 5900, cluster = "Switch & Sockets"),
        ServiceDto(id = "svc_el_fan_ceiling", name = "Ceiling Fan", basePrice = 6900, cluster = "Fans"),
        ServiceDto(id = "svc_el_fan_smart", name = "Smart Fan", basePrice = 9900, cluster = "Fans"),
        ServiceDto(id = "svc_el_fan_decorative", name = "Decorative Fan", basePrice = 9900, cluster = "Fans"),
        ServiceDto(id = "svc_el_mcb_79", name = "MCB 1", basePrice = 7900, cluster = "MCB & Submeter"),
        ServiceDto(id = "svc_el_mcb_99", name = "MCB 2", basePrice = 9900, cluster = "MCB & Submeter"),
        ServiceDto(id = "svc_el_mcb_119", name = "MCB 3", basePrice = 11900, cluster = "MCB & Submeter"),
        ServiceDto(id = "svc_el_mcb_149", name = "MCB 4", basePrice = 14900, cluster = "MCB & Submeter"),
        ServiceDto(id = "svc_pl_flush_tank", name = "Flush Tank Repair", basePrice = 19900, cluster = "Toilet"),
        ServiceDto(id = "svc_pl_flush_install", name = "Flush Tank Installation", basePrice = 29900, cluster = "Toilet"),
        ServiceDto(id = "svc_pl_flush_replace", name = "Flush Tank Replacement", basePrice = 29900, cluster = "Toilet"),
    )

    @Test
    fun switchBracketFanMcbAndFlushTankConsolidateIntoSingleParentCards() {
        val (grouped, byId) = groupExpandableServices(sampleServices)
        assertEquals(16, byId.size)
        assertEquals(
            listOf(
                "svc_el_sw_normal",
                "svc_el_plug_2pin",
                "svc_el_socket",
                "svc_el_fan_ceiling",
                "svc_el_mcb_79",
                "svc_pl_flush_tank",
            ),
            grouped.map { it.id },
        )
        assertEquals(22, UNIVERSAL_PARENT_GROUP_SPECS.size)
        assertEquals(399, UNIVERSAL_PARENT_GROUP_SPECS["svc_hc_full_kitchen"]?.startingPriceRupeesOverride)
        listOf("svc_pl_flush_tank", "svc_pl_indian_toilet_repair", "svc_pl_western_toilet_repair").forEach { leaderId ->
            val spec = UNIVERSAL_PARENT_GROUP_SPECS[leaderId]!!
            assertEquals(3, spec.children.size)
            assertEquals(null, spec.children[0].nestedSubGroupTitle)
            assertEquals("Installation and Replacement", spec.children[1].nestedSubGroupTitle)
            assertEquals("Installation and Replacement", spec.children[2].nestedSubGroupTitle)
        }
    }

    @Test
    fun bucketLineSubtotalAndTankCapacityMathWorkAccurately() {
        assertEquals(14700, computeBucketLineSubtotalPaise(4900, 3))
        // 2 overhead tanks of 3,000L each = 2 * (499 + 200) = 1,398 INR
        assertEquals(139800, computeBucketLineSubtotalPaise(49900, 2, extraUnits = 2))
        // Single 5,000L overhead concrete tank = 699 + 400 = 1,099 INR
        assertEquals(109900, computeBucketLineSubtotalPaise(69900, 1, extraUnits = 4))
        // Underground sump 7,000L = 799 + 200 = 999 INR
        assertEquals(99900, computeBucketLineSubtotalPaise(79900, 1, extraUnits = 2))
        assertEquals(6900, computeBucketLineSubtotalPaise(6900, 0))

        assertEquals(3000, tankCapacityLitres("svc_hc_tank_1000", 2))
        assertEquals("3,000 L", formatLitresLabel(3000))
        assertEquals(7000, tankCapacityLitres("svc_hc_sump_5000", 2))
        assertEquals("2–2.5 hrs", bhkEstimatedDurationLabel("svc_hc_full_home", 3))
        assertEquals("45–60 min", bhkEstimatedDurationLabel("svc_hc_dust_mop", 1))
    }

    @Test
    fun browseStatePreservesScrollOffsetFilterAndExpandedStateOnBack() {
        val state = CustomerBrowseStateHolder()
        state.saveScrollPosition("CustomerServices:elec", 4, 210)
        state.selectedClusterByCategory["elec"] = "Switch & Sockets"
        state.expandedGroupKeyByCategory["elec"] = "SWITCH_INSTALLATION"
        state.setQuantity("svc_el_sw_power", 3)

        assertEquals(4 to 210, state.scrollPositionFor("CustomerServices:elec"))
        assertEquals("Switch & Sockets", state.selectedClusterByCategory["elec"])
        assertEquals("SWITCH_INSTALLATION", state.expandedGroupKeyByCategory["elec"])
        assertEquals(3, state.quantityFor("svc_el_sw_power"))

        state.clearSessionCaches()
        assertEquals(0 to 0, state.scrollPositionFor("CustomerServices:elec"))
    }

    @Test
    fun everyCatalogServiceHasDomainSpecificWhatsIncludedAndNotIncluded() {
        val allIds = listOf(
            "svc_el_consult", "svc_el_sw_normal", "svc_el_sw_power", "svc_el_sw_smart",
            "svc_el_socket", "svc_el_plug_2pin", "svc_el_plug_3pin", "svc_el_switchboard",
            "svc_el_fan_ceiling", "svc_el_fan_smart", "svc_el_fan_decorative", "svc_el_fan_wall",
            "svc_el_fan_exhaust", "svc_el_fan_reg", "svc_el_fan_repair",
            "svc_el_light_tube", "svc_el_light_ceiling", "svc_el_light_bulb", "svc_el_bulb_only",
            "svc_el_light_hanging_single", "svc_el_light_hanging_cluster", "svc_el_light_hanging_large",
            "svc_el_chandelier_small", "svc_el_chandelier_medium", "svc_el_chandelier_large",
            "svc_el_wire_nocasing", "svc_el_wire_casing", "svc_el_wire_internal",
            "svc_el_doorbell_reg", "svc_el_doorbell_video", "svc_el_cctv",
            "svc_el_mcb_79", "svc_el_mcb_99", "svc_el_mcb_119", "svc_el_mcb_149",
            "svc_el_mainboard", "svc_el_submeter",
            "svc_el_inv_install", "svc_el_inv_repair", "svc_el_inv_service", "svc_el_stabiliser", "svc_el_motor_consult",
            "svc_el_festival",
            "svc_pl_consult", "svc_pl_drain_consult", "svc_pl_gen_consult",
            "svc_pl_seat_cover", "svc_pl_flush_tank", "svc_pl_flush_install", "svc_pl_flush_replace",
            "svc_pl_indian_toilet_repair", "svc_pl_indian_toilet_install", "svc_pl_indian_toilet_replace",
            "svc_pl_western_toilet_repair", "svc_pl_western_toilet_install", "svc_pl_western_toilet_replace",
            "svc_pl_jet_spray", "svc_pl_tap_repair", "svc_pl_tap_replace",
            "svc_pl_shower_repair", "svc_pl_shower_replace", "svc_pl_mixer_repair", "svc_pl_mixer_replace",
            "svc_pl_hand_shower_repair", "svc_pl_hand_shower_replace",
            "svc_pl_bath_accessories", "svc_pl_shelf_install", "svc_pl_towel_rack_install", "svc_pl_geyser_conn",
            "svc_pl_basin_repair", "svc_pl_basin_install", "svc_pl_basin_replace", "svc_pl_basin_leak",
            "svc_pl_sink_install", "svc_pl_sink_leak", "svc_pl_sink_coupling", "svc_pl_waste_coupling", "svc_pl_drain_cover", "svc_pl_pvc_leak",
            "svc_pl_tank_install", "svc_pl_tank_repair", "svc_pl_tank_replace", "svc_pl_motor_install", "svc_pl_motor_replace",
            "svc_hc_full_home", "svc_hc_dust_mop", "svc_hc_window_combo",
            "svc_hc_bathroom", "svc_hc_bath_deep", "svc_hc_bath_complete", "svc_hc_move_in",
            "svc_hc_full_kitchen", "svc_hc_vessels_stove", "svc_hc_kitchen_appl",
            "svc_hc_tank_1000", "svc_hc_conc_tank_1000", "svc_hc_sump_5000",
        )
        allIds.forEach { id ->
            val p = ServiceCatalogPolicies.policyForService(id)
            assertNotNull(p, "Missing policy for $id")
            assertTrue(p.whatsIncluded.isNotEmpty(), "Empty What's Included for $id")
            assertTrue(p.whatsNotIncluded.isNotEmpty(), "Empty What's Not Included for $id")
            if (id.startsWith("svc_hc_")) {
                assertFalse(
                    p.whatsIncluded.any { it.contains("concealed wiring", ignoreCase = true) || it.contains("circuit breaker", ignoreCase = true) },
                    "Electrical-only text leaked into cleaning policy $id",
                )
            }
        }
    }
}
