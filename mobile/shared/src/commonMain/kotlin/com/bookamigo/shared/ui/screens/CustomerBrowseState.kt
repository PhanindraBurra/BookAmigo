package com.bookamigo.shared.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.bookamigo.shared.model.AddressDto
import com.bookamigo.shared.model.BookingServiceSpec
import com.bookamigo.shared.model.ServiceCatalogPolicies
import com.bookamigo.shared.model.ServiceCategoryDto
import com.bookamigo.shared.model.ServiceDto
import com.bookamigo.shared.model.ServiceScopePolicy

@Stable
class CustomerBrowseStateHolder {
    val scrollPositions = mutableStateMapOf<String, Pair<Int, Int>>()
    var categories by mutableStateOf<List<ServiceCategoryDto>>(emptyList())
    var defaultAddress by mutableStateOf<AddressDto?>(null)
    var unreadNotifications by mutableStateOf(0)
    var homeLoadedOnce by mutableStateOf(false)

    val servicesByCategory = mutableStateMapOf<String, List<ServiceDto>>()
    val selectedClusterByCategory = mutableStateMapOf<String, String?>()
    val selectedBhkByService = mutableStateMapOf<String, Int>()
    val selectedTankExtraByService = mutableStateMapOf<String, Int>()
    val expandedGroupKeyByCategory = mutableStateMapOf<String, String?>()
    val expandedNestedSubGroups = mutableStateMapOf<String, Boolean>()
    val selectedSubcategoryByGroup = mutableStateMapOf<String, String>()
    val expandedPolicyServiceIds = mutableStateMapOf<String, Boolean>()
    val quantitiesByKey = mutableStateMapOf<String, Int>()
    val homeQuery by mutableStateOf("")
    val categoryQueries = mutableStateMapOf<String, String>()
    val categorySortByPrice = mutableStateMapOf<String, Boolean>()

    fun scrollPositionFor(key: String): Pair<Int, Int> = scrollPositions[key] ?: (0 to 0)

    fun saveScrollPosition(key: String, index: Int, offset: Int) {
        if (scrollPositions[key] != (index to offset)) {
            scrollPositions[key] = index to offset
        }
    }

    fun quantityFor(key: String, defaultQty: Int = 1): Int =
        (quantitiesByKey[key] ?: defaultQty).coerceIn(1, 20)

    fun setQuantity(key: String, qty: Int) {
        quantitiesByKey[key] = qty.coerceIn(1, 20)
    }

    fun bhkFor(serviceId: String, defaultBhk: Int = 1): Int =
        (selectedBhkByService[serviceId] ?: defaultBhk).coerceIn(1, 5)

    fun setBhk(serviceId: String, bhk: Int) {
        selectedBhkByService[serviceId] = bhk.coerceIn(1, 5)
    }

    fun tankExtraFor(serviceId: String, defaultExtra: Int = 0): Int =
        (selectedTankExtraByService[serviceId] ?: defaultExtra).coerceIn(0, 20)

    fun setTankExtra(serviceId: String, extraUnits: Int) {
        selectedTankExtraByService[serviceId] = extraUnits.coerceIn(0, 20)
    }

    fun clearSessionCaches() {
        scrollPositions.clear()
        categories = emptyList()
        defaultAddress = null
        unreadNotifications = 0
        homeLoadedOnce = false
        servicesByCategory.clear()
        selectedClusterByCategory.clear()
        selectedBhkByService.clear()
        selectedTankExtraByService.clear()
        expandedGroupKeyByCategory.clear()
        expandedNestedSubGroups.clear()
        selectedSubcategoryByGroup.clear()
        expandedPolicyServiceIds.clear()
        quantitiesByKey.clear()
        categoryQueries.clear()
        categorySortByPrice.clear()
    }
}

@Composable
fun rememberCustomerBrowseState(): CustomerBrowseStateHolder = remember { CustomerBrowseStateHolder() }

data class ExpandableVariantOption(
    val service: ServiceDto,
    val subcategoryKey: String,
    val displayTitle: String,
    val subtitle: String,
    val nestedSubGroupTitle: String? = null,
)

fun computeBucketLineSubtotalPaise(unitPricePaise: Int, quantity: Int, extraUnits: Int = 0): Int =
    (maxOf(0, unitPricePaise) + (extraUnits.coerceAtLeast(0) * 10000)) * quantity.coerceIn(1, 20)

fun bhkEstimatedDurationLabel(serviceId: String, bhk: Int): String {
    val clamped = bhk.coerceIn(1, 5)
    return when (serviceId) {
        "svc_hc_full_home" -> when (clamped) {
            1 -> "1–1.5 hrs"
            2 -> "1.5–2 hrs"
            3 -> "2–2.5 hrs"
            4 -> "2.5–3 hrs"
            else -> "3+ hrs (est.)"
        }
        "svc_hc_dust_mop", "svc_hc_window_combo" -> when (clamped) {
            1 -> "45–60 min"
            2 -> "1–1.5 hrs"
            3 -> "1.5–2 hrs"
            4 -> "2–2.5 hrs"
            else -> "2.5+ hrs (est.)"
        }
        else -> "60–90 min"
    }
}

fun tankBaseLitres(serviceId: String): Int =
    if (serviceId == "svc_hc_sump_5000") 5000 else 1000

fun tankCapacityLitres(serviceId: String, extraUnits: Int): Int =
    tankBaseLitres(serviceId) + (extraUnits.coerceIn(0, 20) * 1000)

fun formatLitresLabel(litres: Int): String = when {
    litres >= 1000 && litres % 1000 == 0 -> "${litres / 1000},000 L"
    else -> "$litres L"
}

private val PARENT_GROUP_LEADERS: List<Pair<String, List<String>>> = listOf(
    "svc_el_sw_normal" to listOf("svc_el_sw_normal", "svc_el_sw_power", "svc_el_sw_smart"),
    "svc_el_plug_2pin" to listOf("svc_el_plug_2pin", "svc_el_plug_3pin"),
    "svc_el_fan_ceiling" to listOf("svc_el_fan_ceiling", "svc_el_fan_smart", "svc_el_fan_decorative"),
    "svc_el_light_bulb" to listOf("svc_el_light_bulb", "svc_el_bulb_only"),
    "svc_el_mcb_79" to listOf("svc_el_mcb_79", "svc_el_mcb_99", "svc_el_mcb_119", "svc_el_mcb_149"),
    "svc_el_light_hanging_single" to listOf("svc_el_light_hanging_single", "svc_el_light_hanging_cluster", "svc_el_light_hanging_large"),
    "svc_el_chandelier_small" to listOf("svc_el_chandelier_small", "svc_el_chandelier_medium", "svc_el_chandelier_large"),
    "svc_el_doorbell_reg" to listOf("svc_el_doorbell_reg", "svc_el_doorbell_video"),
    "svc_el_inv_install" to listOf("svc_el_inv_install", "svc_el_inv_repair", "svc_el_inv_service"),
    "svc_pl_flush_tank" to listOf("svc_pl_flush_tank", "svc_pl_flush_install", "svc_pl_flush_replace"),
    "svc_pl_indian_toilet_repair" to listOf("svc_pl_indian_toilet_repair", "svc_pl_indian_toilet_install", "svc_pl_indian_toilet_replace"),
    "svc_pl_western_toilet_repair" to listOf("svc_pl_western_toilet_repair", "svc_pl_western_toilet_install", "svc_pl_western_toilet_replace"),
    "svc_pl_tap_repair" to listOf("svc_pl_tap_repair", "svc_pl_tap_replace"),
    "svc_pl_shower_repair" to listOf("svc_pl_shower_repair", "svc_pl_shower_replace"),
    "svc_pl_mixer_repair" to listOf("svc_pl_mixer_repair", "svc_pl_mixer_replace"),
    "svc_pl_hand_shower_repair" to listOf("svc_pl_hand_shower_repair", "svc_pl_hand_shower_replace"),
    "svc_pl_bath_accessories" to listOf("svc_pl_bath_accessories", "svc_pl_shelf_install", "svc_pl_towel_rack_install"),
    "svc_pl_basin_repair" to listOf("svc_pl_basin_repair", "svc_pl_basin_install", "svc_pl_basin_replace"),
    "svc_pl_tank_repair" to listOf("svc_pl_tank_repair", "svc_pl_tank_install", "svc_pl_tank_replace"),
    "svc_pl_motor_install" to listOf("svc_pl_motor_install", "svc_pl_motor_replace"),
    "svc_hc_bathroom" to listOf("svc_hc_bathroom", "svc_hc_bath_deep", "svc_hc_bath_complete"),
    "svc_hc_full_kitchen" to listOf("svc_hc_full_kitchen", "svc_hc_kitchen_appl"),
)

fun groupExpandableServices(services: List<ServiceDto>): Pair<List<ServiceDto>, Map<String, ServiceDto>> {
    val byId = services.associateBy { it.id }
    val hidden = HashSet<String>()
    for ((leader, members) in PARENT_GROUP_LEADERS) {
        val present = members.filter { byId.containsKey(it) }
        if (present.size >= 2) {
            val chosenLeader = if (byId.containsKey(leader)) leader else present.first()
            present.forEach { if (it != chosenLeader) hidden.add(it) }
        }
    }
    return services.filterNot { it.id in hidden } to byId
}

fun resolveSpecSummary(service: ServiceDto, spec: BookingServiceSpec): String? =
    spec.summaryNote?.takeIf { it.isNotBlank() } ?: if (spec.quantity > 1) "${spec.quantity} unit(s)" else null

data class ExpandableChildMeta(
    val serviceId: String,
    val subcategoryKey: String,
    val displayTitle: String,
    val subtitle: String,
    val nestedSubGroupTitle: String? = null,
)

data class ExpandableParentGroupSpec(
    val leaderServiceId: String,
    val groupKey: String,
    val title: String,
    val description: String,
    val startingPriceRupeesOverride: Int? = null,
    val headerServiceId: String,
    val policy: ServiceScopePolicy,
    val children: List<ExpandableChildMeta>,
)

val UNIVERSAL_PARENT_GROUP_SPECS: Map<String, ExpandableParentGroupSpec> = listOf(
    ExpandableParentGroupSpec(
        leaderServiceId = "svc_el_sw_normal",
        groupKey = "SWITCH_INSTALLATION",
        title = "Switch Installation & Replacement",
        description = "Install or replace Normal, Power, or Smart switches on your existing board.",
        startingPriceRupeesOverride = 49,
        headerServiceId = "svc_el_sw_normal",
        policy = ServiceCatalogPolicies.switchInstallationPolicy,
        children = listOf(
            ExpandableChildMeta("svc_el_sw_normal", "NORMAL", "Normal", "Standard 6A/10A modular or regular wall switch."),
            ExpandableChildMeta("svc_el_sw_power", "POWER", "Power", "Heavy-duty 16A/20A power switch with indicator."),
            ExpandableChildMeta("svc_el_sw_smart", "SMART", "Smart", "Smart Wi-Fi or touch modular switch installation."),
        ),
    ),
    ExpandableParentGroupSpec(
        leaderServiceId = "svc_el_plug_2pin",
        groupKey = "BRACKET_PLUG_REPLACEMENT",
        title = "Bracket Replacement (2 Pin or Regular)",
        description = "Safe replacement for 2-pin and regular 3-pin appliance plugs.",
        headerServiceId = "svc_el_plug_3pin",
        policy = ServiceCatalogPolicies.bracketReplacementPolicy,
        children = listOf(
            ExpandableChildMeta("svc_el_plug_2pin", "TWO_PIN", "Two-Pin Plug", "2-pin plug replacement and wiring connection check."),
            ExpandableChildMeta("svc_el_plug_3pin", "THREE_PIN", "Three-Pin Plug", "Regular 3-pin plug replacement and earthing check."),
        ),
    ),
    ExpandableParentGroupSpec(
        leaderServiceId = "svc_el_fan_ceiling",
        groupKey = "CEILING_FAN_GROUP",
        title = "Ceiling Fan Installation & Replacement",
        description = "Choose Standard Ceiling Fan, Smart Fan, or Decorative Fan installation.",
        headerServiceId = "svc_el_fan_ceiling",
        policy = ServiceCatalogPolicies.ceilingFanGroupPolicy,
        children = listOf(
            ExpandableChildMeta("svc_el_fan_ceiling", "STANDARD_FAN", "Ceiling Fan Installation & Replacement", "Standard 3-blade ceiling fan mounting & wiring."),
            ExpandableChildMeta("svc_el_fan_smart", "SMART_FAN", "Smart Fan Installation & Replacement", "Remote / Wi-Fi enabled smart ceiling fan setup."),
            ExpandableChildMeta("svc_el_fan_decorative", "DECORATIVE_FAN", "Decorative Fan Installation & Replacement", "Designer / chandelier-style decorative ceiling fan."),
        ),
    ),
    ExpandableParentGroupSpec(
        leaderServiceId = "svc_el_light_bulb",
        groupKey = "BULB_AND_HOLDER_GROUP",
        title = "Bulb & Holder Installation / Replacement",
        description = "Select Bulb & Holder replacement or Bulb-only installation.",
        headerServiceId = "svc_el_light_bulb",
        policy = ServiceCatalogPolicies.bulbAndHolderGroupPolicy,
        children = listOf(
            ExpandableChildMeta("svc_el_light_bulb", "BULB_HOLDER", "Bulb & Holder Installation / Replacement", "Complete bulb and holder installation on point."),
            ExpandableChildMeta("svc_el_bulb_only", "BULB_ONLY", "Bulb Installation / Replacement Only", "Bulb replacement only (standalone price pending confirmation)."),
        ),
    ),
    ExpandableParentGroupSpec(
        leaderServiceId = "svc_el_mcb_79",
        groupKey = "MCB_FUSE_GROUP",
        title = "MCB / Fuse Replacement",
        description = "Select exact MCB / fuse variation (One, Two, ₹119, or ₹149 tier per document).",
        headerServiceId = "svc_el_mcb_99",
        policy = ServiceCatalogPolicies.mcbFuseGroupPolicy,
        children = listOf(
            ExpandableChildMeta("svc_el_mcb_79", "SINGLE", "Single / One MCB (₹79)", "Document tier: One (Single-pole MCB / fuse replacement)."),
            ExpandableChildMeta("svc_el_mcb_99", "DOUBLE", "Double / Two MCB (₹99)", "Document tier: Two (Double-pole MCB / fuse replacement)."),
            ExpandableChildMeta("svc_el_mcb_119", "TRIPLE", "Triple / ₹119 Tier", "Document tier: ₹119 MCB / fuse option."),
            ExpandableChildMeta("svc_el_mcb_149", "FOUR_POLE", "Four-Pole / ₹149 Tier", "Document tier: ₹149 heavy-duty MCB / fuse option."),
        ),
    ),
    ExpandableParentGroupSpec(
        leaderServiceId = "svc_el_light_hanging_single",
        groupKey = "HANGING_LIGHT_GROUP",
        title = "Hanging Light Installation & Replacement",
        description = "Single lamp, cluster (2–5 lamps), or large (>10 lamps) hanging light installation.",
        headerServiceId = "svc_el_light_hanging_single",
        policy = ServiceCatalogPolicies.hangingLightGroupPolicy,
        children = listOf(
            ExpandableChildMeta("svc_el_light_hanging_single", "SINGLE", "Single Lamp Hanging Light", "1 pendant lamp installation and canopy check."),
            ExpandableChildMeta("svc_el_light_hanging_cluster", "CLUSTER_2_5", "Cluster Hanging Light (2–5 Lamps)", "Multi-lamp cluster installation for 2–5 lamps."),
            ExpandableChildMeta("svc_el_light_hanging_large", "LARGE_10_PLUS", "Large Hanging Light (>10 Lamps)", "Large multi-drop fixture (>10 lamps) installation."),
        ),
    ),
    ExpandableParentGroupSpec(
        leaderServiceId = "svc_el_chandelier_small",
        groupKey = "CHANDELIER_GROUP",
        title = "Chandelier / Candle Light Installation",
        description = "Small chandelier/candle light (₹400), Medium up to 6 lights (₹600), or Large 6+ (₹800).",
        headerServiceId = "svc_el_chandelier_small",
        policy = ServiceCatalogPolicies.chandelierGroupPolicy,
        children = listOf(
            ExpandableChildMeta("svc_el_chandelier_small", "SMALL", "Small Chandelier / Candle Light", "Compact chandelier or small candle-bulb roof light."),
            ExpandableChildMeta("svc_el_chandelier_medium", "MEDIUM_6", "Medium Chandelier (up to 6 Lights)", "Medium decorative chandelier up to 6 lights."),
            ExpandableChildMeta("svc_el_chandelier_large", "LARGE_6_PLUS", "Large Chandelier (6+ Lights)", "Grand chandelier with 6+ lights & ceiling anchor check."),
        ),
    ),
    ExpandableParentGroupSpec(
        leaderServiceId = "svc_el_doorbell_reg",
        groupKey = "DOORBELL_GROUP",
        title = "Doorbell Installation & Replacement",
        description = "Regular Push Doorbell or Smart Video Doorbell mounting & chime setup.",
        headerServiceId = "svc_el_doorbell_video",
        policy = ServiceCatalogPolicies.doorbellGroupPolicy,
        children = listOf(
            ExpandableChildMeta("svc_el_doorbell_reg", "REGULAR", "Regular Doorbell Replace/Install", "Wired or wireless bell push and chime installation."),
            ExpandableChildMeta("svc_el_doorbell_video", "VIDEO", "Video Doorbell Replace/Install", "Smart camera video doorbell mounting & setup."),
        ),
    ),
    ExpandableParentGroupSpec(
        leaderServiceId = "svc_el_inv_install",
        groupKey = "INVERTER_GROUP",
        title = "Inverter Installation, Repair & Servicing",
        description = "Complete inverter & battery installation, fault repair, or preventive servicing.",
        headerServiceId = "svc_el_inv_install",
        policy = ServiceCatalogPolicies.inverterGroupPolicy,
        children = listOf(
            ExpandableChildMeta("svc_el_inv_install", "INSTALL", "Inverter Installation", "New inverter & battery setup and backup connection."),
            ExpandableChildMeta("svc_el_inv_repair", "REPAIR", "Inverter Repair", "Fault diagnosis, trip troubleshooting & repair."),
            ExpandableChildMeta("svc_el_inv_service", "SERVICING", "Inverter Checkup / Servicing", "Battery terminal cleaning & load checkup."),
        ),
    ),
    ExpandableParentGroupSpec(
        leaderServiceId = "svc_pl_flush_tank",
        groupKey = "FLUSH_TANK_GROUP",
        title = "Flush Tank Repair & Replacement",
        description = "Repair (₹199) or open Installation & Replacement (Installation ₹299 / Replacement ₹299).",
        headerServiceId = "svc_pl_flush_tank",
        policy = ServiceCatalogPolicies.flushTankGroupPolicy,
        children = listOf(
            ExpandableChildMeta("svc_pl_flush_tank", "REPAIR", "Flush Tank Repair", "Internal siphon, float valve, flush handle & leak repair."),
            ExpandableChildMeta("svc_pl_flush_install", "INSTALL", "Flush Tank Installation", "New flush tank installation at existing suitable point.", nestedSubGroupTitle = "Installation and Replacement"),
            ExpandableChildMeta("svc_pl_flush_replace", "REPLACE", "Flush Tank Replacement", "Old flush tank removal & compatible tank installation.", nestedSubGroupTitle = "Installation and Replacement"),
        ),
    ),
    ExpandableParentGroupSpec(
        leaderServiceId = "svc_pl_indian_toilet_repair",
        groupKey = "INDIAN_TOILET_GROUP",
        title = "Indian Toilet Repair & Replacement",
        description = "Repair (₹500) or open Installation & Replacement (Installation ₹1,500 / Replacement ₹1,500).",
        headerServiceId = "svc_pl_indian_toilet_repair",
        policy = ServiceCatalogPolicies.toiletGroupPolicy,
        children = listOf(
            ExpandableChildMeta("svc_pl_indian_toilet_repair", "REPAIR", "Indian Toilet Repair", "Leak, minor fitting & pan outlet seal repair."),
            ExpandableChildMeta("svc_pl_indian_toilet_install", "INSTALL", "Indian Toilet Installation", "New Indian toilet setting & drainage connection.", nestedSubGroupTitle = "Installation and Replacement"),
            ExpandableChildMeta("svc_pl_indian_toilet_replace", "REPLACE", "Indian Toilet Replacement", "Old toilet removal & new Indian toilet installation.", nestedSubGroupTitle = "Installation and Replacement"),
        ),
    ),
    ExpandableParentGroupSpec(
        leaderServiceId = "svc_pl_western_toilet_repair",
        groupKey = "WESTERN_TOILET_GROUP",
        title = "Western Toilet Repair & Replacement",
        description = "Repair (₹600) or open Installation & Replacement (Installation ₹1,600 / Replacement ₹1,600).",
        headerServiceId = "svc_pl_western_toilet_repair",
        policy = ServiceCatalogPolicies.toiletGroupPolicy,
        children = listOf(
            ExpandableChildMeta("svc_pl_western_toilet_repair", "REPAIR", "Western Toilet Repair", "Commode flushing issue, loose fitting & leak repair."),
            ExpandableChildMeta("svc_pl_western_toilet_install", "INSTALL", "Western Toilet Installation", "New Western commode installation & pressure test.", nestedSubGroupTitle = "Installation and Replacement"),
            ExpandableChildMeta("svc_pl_western_toilet_replace", "REPLACE", "Western Toilet Replacement", "Old commode removal & new Western commode fitting.", nestedSubGroupTitle = "Installation and Replacement"),
        ),
    ),
    ExpandableParentGroupSpec(
        leaderServiceId = "svc_pl_tap_repair",
        groupKey = "TAP_GROUP",
        title = "Tap Repair & Replacement",
        description = "Dripping tap repair (₹99) or new tap replacement (₹149).",
        headerServiceId = "svc_pl_tap_repair",
        policy = ServiceCatalogPolicies.tapGroupPolicy,
        children = listOf(
            ExpandableChildMeta("svc_pl_tap_repair", "REPAIR", "Tap Repair", "Spindle, washer, or aerator leak repair."),
            ExpandableChildMeta("svc_pl_tap_replace", "REPLACE", "Tap Replacement", "Old tap removal & new tap installation."),
        ),
    ),
    ExpandableParentGroupSpec(
        leaderServiceId = "svc_pl_shower_repair",
        groupKey = "SHOWER_GROUP",
        title = "Shower Repair & Replacement",
        description = "Overhead shower repair (₹99) or shower head replacement (₹149).",
        headerServiceId = "svc_pl_shower_repair",
        policy = ServiceCatalogPolicies.showerGroupPolicy,
        children = listOf(
            ExpandableChildMeta("svc_pl_shower_repair", "REPAIR", "Shower Repair", "Descaling clogged nozzles & arm joint leak repair."),
            ExpandableChildMeta("svc_pl_shower_replace", "REPLACE", "Shower Replacement", "New overhead shower head replacement."),
        ),
    ),
    ExpandableParentGroupSpec(
        leaderServiceId = "svc_pl_mixer_repair",
        groupKey = "MIXER_GROUP",
        title = "Hot & Cold Mixer Repair & Replacement",
        description = "Wall mixer cartridge repair (₹99) or full mixer replacement (₹149).",
        headerServiceId = "svc_pl_mixer_repair",
        policy = ServiceCatalogPolicies.mixerGroupPolicy,
        children = listOf(
            ExpandableChildMeta("svc_pl_mixer_repair", "REPAIR", "Hot & Cold Mixer Repair", "Cartridge, diverter & spindle seal repair."),
            ExpandableChildMeta("svc_pl_mixer_replace", "REPLACE", "Hot & Cold Mixer Replacement", "Wall hot & cold mixer unit replacement."),
        ),
    ),
    ExpandableParentGroupSpec(
        leaderServiceId = "svc_pl_hand_shower_repair",
        groupKey = "HAND_SHOWER_GROUP",
        title = "Hand Shower Repair & Replacement",
        description = "Hand shower repair (₹99) or new hand shower set replacement (₹149).",
        headerServiceId = "svc_pl_hand_shower_repair",
        policy = ServiceCatalogPolicies.handShowerGroupPolicy,
        children = listOf(
            ExpandableChildMeta("svc_pl_hand_shower_repair", "REPAIR", "Hand Shower Repair", "Hose washer & wand leak troubleshooting."),
            ExpandableChildMeta("svc_pl_hand_shower_replace", "REPLACE", "Hand Shower Replacement", "Hand shower kit & wall bracket installation."),
        ),
    ),
    ExpandableParentGroupSpec(
        leaderServiceId = "svc_pl_bath_accessories",
        groupKey = "BATHROOM_ACCESSORIES_GROUP",
        title = "Bathroom Accessories (Soap Holder / Shelf / Towel Rack)",
        description = "Installation or replacement for Soap Holder, Bathroom Shelf, or Towel Rack.",
        headerServiceId = "svc_pl_bath_accessories",
        policy = ServiceCatalogPolicies.bathroomAccessoriesGroupPolicy,
        children = listOf(
            ExpandableChildMeta("svc_pl_bath_accessories", "SOAP_HOLDER", "Soap Holder Replacement / Installation", "Drilling & wall mounting of bathroom soap holder."),
            ExpandableChildMeta("svc_pl_shelf_install", "SHELF", "Shelf Replacement / Installation", "Drilling, alignment & mounting of bathroom shelf."),
            ExpandableChildMeta("svc_pl_towel_rack_install", "TOWEL_RACK", "Towel Rack Replacement / Installation", "Removal & wall fixing of bathroom towel rack."),
        ),
    ),
    ExpandableParentGroupSpec(
        leaderServiceId = "svc_pl_basin_repair",
        groupKey = "WASH_BASIN_GROUP",
        title = "Wash Basin Repair, Installation & Replacement",
        description = "Wash basin repair (₹249), new installation (₹399), or full replacement (₹399).",
        headerServiceId = "svc_pl_basin_repair",
        policy = ServiceCatalogPolicies.basinGroupPolicy,
        children = listOf(
            ExpandableChildMeta("svc_pl_basin_repair", "REPAIR", "Wash Basin Repair", "Bottle trap, drain pipe & bracket repair."),
            ExpandableChildMeta("svc_pl_basin_install", "INSTALL", "Wash Basin Installation", "New wash basin mounting & drainage setup."),
            ExpandableChildMeta("svc_pl_basin_replace", "REPLACE", "Wash Basin Replacement", "Old basin removal & compatible new basin fitting."),
        ),
    ),
    ExpandableParentGroupSpec(
        leaderServiceId = "svc_pl_tank_repair",
        groupKey = "OVERHEAD_TANK_PLUMBING_GROUP",
        title = "Overhead Water Tank Repair, Installation & Replacement",
        description = "Tank repair (₹99), installation (₹299), or tank replacement (Quote).",
        headerServiceId = "svc_pl_tank_repair",
        policy = ServiceCatalogPolicies.waterTankPlumbingGroupPolicy,
        children = listOf(
            ExpandableChildMeta("svc_pl_tank_repair", "REPAIR", "Overhead Water Tank Repair", "Float valve & tank connector leakage repair."),
            ExpandableChildMeta("svc_pl_tank_install", "INSTALL", "Overhead Water Tank Installation", "Tank positioning & inlet/outlet pipe connection."),
            ExpandableChildMeta("svc_pl_tank_replace", "REPLACE", "Overhead Water Tank Replacement", "Quote based on tank capacity, accessibility & lifting requirements."),
        ),
    ),
    ExpandableParentGroupSpec(
        leaderServiceId = "svc_pl_motor_install",
        groupKey = "WATER_MOTOR_GROUP",
        title = "Water Motor Installation & Replacement",
        description = "Water motor pump installation (₹199) or replacement (₹299).",
        headerServiceId = "svc_pl_motor_install",
        policy = ServiceCatalogPolicies.waterMotorGroupPolicy,
        children = listOf(
            ExpandableChildMeta("svc_pl_motor_install", "INSTALL", "Motor Installation", "New water motor pump installation & priming."),
            ExpandableChildMeta("svc_pl_motor_replace", "REPLACE", "Motor Replacement", "Old motor removal & new pump union fitting."),
        ),
    ),
    ExpandableParentGroupSpec(
        leaderServiceId = "svc_hc_bathroom",
        groupKey = "BATHROOM_CLEANING_GROUP",
        title = "Bathroom Cleaning Packages",
        description = "Basic (20–30 min), Deep (40–60 min), or Complete Bathroom Cleaning (60–75 min).",
        headerServiceId = "svc_hc_bathroom",
        policy = ServiceCatalogPolicies.policyForService("svc_hc_bathroom")!!,
        children = listOf(
            ExpandableChildMeta("svc_hc_bathroom", "BASIC", "Basic Bathroom Cleaning (Intense)", "Est. 20–30 min · Everyday grime, tiles & commode wash."),
            ExpandableChildMeta("svc_hc_bath_deep", "DEEP", "Deep Bathroom Cleaning", "Est. 40–60 min · Corners, grout lines & soap scum."),
            ExpandableChildMeta("svc_hc_bath_complete", "COMPLETE", "Complete Bathroom Cleaning", "Est. 60–75 min · Glass partitions, exhaust & cabinets."),
        ),
    ),
    ExpandableParentGroupSpec(
        leaderServiceId = "svc_hc_full_kitchen",
        groupKey = "HOME_APPLIANCES_KITCHEN_GROUP",
        title = "Home Appliances & Kitchen Cleaning",
        description = "Full Kitchen Cleaning (₹399) & Kitchen Appliances Cleaning — Refrigerator, Microwave, Gas Stove (₹299).",
        startingPriceRupeesOverride = 399,
        headerServiceId = "svc_hc_kitchen_appl",
        policy = ServiceCatalogPolicies.policyForService("svc_hc_kitchen_appl")!!,
        children = listOf(
            ExpandableChildMeta("svc_hc_full_kitchen", "FULL_KITCHEN", "Full Kitchen Cleaning", "Est. 60–90 min · Countertop, sink, stove, backsplash & chimney exterior."),
            ExpandableChildMeta("svc_hc_kitchen_appl", "KITCHEN_APPLIANCES", "Kitchen Appliances Cleaning", "Est. 60–90 min · Refrigerator, Microwave & Gas Stove."),
        ),
    ),
).associateBy { it.leaderServiceId }
