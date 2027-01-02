package com.bookamigo.shared.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import bookamigo.shared.generated.resources.Res
import bookamigo.shared.generated.resources.service_category_babysitters
import bookamigo.shared.generated.resources.service_category_bridal_makeup
import bookamigo.shared.generated.resources.service_category_cleaning
import bookamigo.shared.generated.resources.service_category_drivers
import bookamigo.shared.generated.resources.service_category_elder_care
import bookamigo.shared.generated.resources.service_category_electrical
import bookamigo.shared.generated.resources.service_category_flower_decorations
import bookamigo.shared.generated.resources.service_category_gardening
import bookamigo.shared.generated.resources.service_category_handymen
import bookamigo.shared.generated.resources.service_category_home_cooks
import bookamigo.shared.generated.resources.service_category_laundry
import bookamigo.shared.generated.resources.service_category_packers_movers
import bookamigo.shared.generated.resources.service_category_personal_trainers
import bookamigo.shared.generated.resources.service_category_plumbing
import bookamigo.shared.generated.resources.service_category_rent_a_car
import bookamigo.shared.generated.resources.service_category_saree_draping
import bookamigo.shared.generated.resources.service_category_tech_support
import bookamigo.shared.generated.resources.service_category_tutors
import bookamigo.shared.generated.resources.subcat_consult_photo
import bookamigo.shared.generated.resources.subcat_el_bulb_holder
import bookamigo.shared.generated.resources.subcat_el_bulb_only_photo
import bookamigo.shared.generated.resources.subcat_el_cctv_photo
import bookamigo.shared.generated.resources.subcat_el_ceiling_light
import bookamigo.shared.generated.resources.subcat_el_chandelier_photo
import bookamigo.shared.generated.resources.subcat_el_decorative_fan_photo
import bookamigo.shared.generated.resources.subcat_el_doorbell_clean
import bookamigo.shared.generated.resources.subcat_el_exhaust_fan_photo
import bookamigo.shared.generated.resources.subcat_el_fan_clean
import bookamigo.shared.generated.resources.subcat_el_fan_photo
import bookamigo.shared.generated.resources.subcat_el_fan_regulator_photo
import bookamigo.shared.generated.resources.subcat_el_fan_repair_photo
import bookamigo.shared.generated.resources.subcat_el_festival_lights_photo
import bookamigo.shared.generated.resources.subcat_el_inverter_stabiliser
import bookamigo.shared.generated.resources.subcat_el_light_hanging_clean
import bookamigo.shared.generated.resources.subcat_el_lights_photo
import bookamigo.shared.generated.resources.subcat_el_mainboard_photo
import bookamigo.shared.generated.resources.subcat_el_mcb_1pole_photo
import bookamigo.shared.generated.resources.subcat_el_mcb_2pole_photo
import bookamigo.shared.generated.resources.subcat_el_mcb_3pole_photo
import bookamigo.shared.generated.resources.subcat_el_mcb_4pole_photo
import bookamigo.shared.generated.resources.subcat_el_mcb_clean
import bookamigo.shared.generated.resources.subcat_el_plug_2pin
import bookamigo.shared.generated.resources.subcat_el_plug_3pin
import bookamigo.shared.generated.resources.subcat_el_smart_fan_photo
import bookamigo.shared.generated.resources.subcat_el_submeter_photo
import bookamigo.shared.generated.resources.subcat_el_sw_normal_photo
import bookamigo.shared.generated.resources.subcat_el_sw_power_photo
import bookamigo.shared.generated.resources.subcat_el_sw_smart_photo
import bookamigo.shared.generated.resources.subcat_el_switch_socket_clean
import bookamigo.shared.generated.resources.subcat_el_switch_socket_photo
import bookamigo.shared.generated.resources.subcat_el_switchboard_photo
import bookamigo.shared.generated.resources.subcat_el_tube_light
import bookamigo.shared.generated.resources.subcat_el_video_doorbell_photo
import bookamigo.shared.generated.resources.subcat_el_wiring_clean
import bookamigo.shared.generated.resources.subcat_hc_bath_complete_photo
import bookamigo.shared.generated.resources.subcat_hc_bath_deep_photo
import bookamigo.shared.generated.resources.subcat_hc_bath_glass_photo
import bookamigo.shared.generated.resources.subcat_hc_bathroom_clean_photo
import bookamigo.shared.generated.resources.subcat_hc_dusting_photo
import bookamigo.shared.generated.resources.subcat_hc_fridge_photo
import bookamigo.shared.generated.resources.subcat_hc_full_house_photo
import bookamigo.shared.generated.resources.subcat_hc_gas_stove_photo
import bookamigo.shared.generated.resources.subcat_hc_microwave_photo
import bookamigo.shared.generated.resources.subcat_hc_mop_bucket_photo
import bookamigo.shared.generated.resources.subcat_hc_vessels_photo
import bookamigo.shared.generated.resources.subcat_hc_window_balcony_photo
import bookamigo.shared.generated.resources.subcat_pl_accessories_photo
import bookamigo.shared.generated.resources.subcat_pl_basin_sink_photo
import bookamigo.shared.generated.resources.subcat_pl_bath_shower_photo
import bookamigo.shared.generated.resources.subcat_pl_drain_cover_photo
import bookamigo.shared.generated.resources.subcat_pl_flush_tank_photo
import bookamigo.shared.generated.resources.subcat_pl_geyser_photo
import bookamigo.shared.generated.resources.subcat_pl_hand_shower_photo
import bookamigo.shared.generated.resources.subcat_pl_jet_spray_photo
import bookamigo.shared.generated.resources.subcat_pl_mixer_photo
import bookamigo.shared.generated.resources.subcat_pl_pvc_pipe_photo
import bookamigo.shared.generated.resources.subcat_pl_seat_cover_photo
import bookamigo.shared.generated.resources.subcat_pl_tap_mixer_photo
import bookamigo.shared.generated.resources.subcat_pl_toilet_photo
import bookamigo.shared.generated.resources.subcat_pl_water_motor_photo
import bookamigo.shared.generated.resources.subcat_pl_water_tank_photo
import com.bookamigo.shared.theme.BookAmigoBrandColors
import com.bookamigo.shared.theme.BookAmigoColors
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

fun serviceCategoryDrawable(nameOrSlug: String?): DrawableResource {
    val norm = nameOrSlug.orEmpty().lowercase()
    return when {
        "electric" in norm || "66fa0ddc" in norm -> Res.drawable.service_category_electrical
        "plumb" in norm || "62a9c16f" in norm -> Res.drawable.service_category_plumbing
        "clean" in norm || "cmxd44spo" in norm -> Res.drawable.service_category_cleaning
        "cook" in norm || "a0c662e6" in norm -> Res.drawable.service_category_home_cooks
        "elder" in norm || "deaafeb3" in norm -> Res.drawable.service_category_elder_care
        "baby" in norm || "3a8db40a" in norm -> Res.drawable.service_category_babysitters
        "handy" in norm || "d4de5f95" in norm -> Res.drawable.service_category_handymen
        "garden" in norm || "66158753" in norm -> Res.drawable.service_category_gardening
        "tech" in norm || "4f82bd9d" in norm -> Res.drawable.service_category_tech_support
        "driver" in norm || "8fc2b708" in norm -> Res.drawable.service_category_drivers
        "car" in norm || "e1263471" in norm -> Res.drawable.service_category_rent_a_car
        "packer" in norm || "mover" in norm || "f5becbc4" in norm -> Res.drawable.service_category_packers_movers
        "tutor" in norm || "c68fd2ef" in norm -> Res.drawable.service_category_tutors
        "trainer" in norm || "2bdf6966" in norm -> Res.drawable.service_category_personal_trainers
        "laundry" in norm || "455c826c" in norm -> Res.drawable.service_category_laundry
        "saree" in norm || "a64c54a9" in norm -> Res.drawable.service_category_saree_draping
        "bridal" in norm || "makeup" in norm || "43aefb66" in norm -> Res.drawable.service_category_bridal_makeup
        "flower" in norm || "decor" in norm || "a0dd6cdb" in norm -> Res.drawable.service_category_flower_decorations
        else -> Res.drawable.service_category_handymen
    }
}

fun serviceSubCategoryDrawable(
    clusterOrTitle: String?,
    categoryNameOrSlug: String? = null,
    serviceNameOrId: String? = null,
): DrawableResource {
    val c = clusterOrTitle.orEmpty().lowercase()
    val s = serviceNameOrId.orEmpty().lowercase()
    val cat = categoryNameOrSlug.orEmpty().lowercase()
    val isPlumbing = "plumb" in cat || s.startsWith("svc_pl_") || "62a9c16f" in cat
    val isElectrical = "electric" in cat || s.startsWith("svc_el_") || "66fa0ddc" in cat
    val isCleaning = "clean" in cat || s.startsWith("svc_hc_") || "cmxd44spo" in cat

    // 1. Exact individual service photo mappings (unique studio photos per item)
    when (s) {
        "svc_el_sw_normal", "switch-install-normal" -> return Res.drawable.subcat_el_sw_normal_photo
        "svc_el_sw_power", "switch-install-power" -> return Res.drawable.subcat_el_sw_power_photo
        "svc_el_sw_smart", "switch-install-smart" -> return Res.drawable.subcat_el_sw_smart_photo
        "svc_el_socket" -> return Res.drawable.subcat_el_switch_socket_clean
        "svc_el_plug_2pin" -> return Res.drawable.subcat_el_plug_2pin
        "svc_el_plug_3pin", "svc_el_plug" -> return Res.drawable.subcat_el_plug_3pin
        "svc_el_switchboard" -> return Res.drawable.subcat_el_switchboard_photo
        "svc_el_fan_reg" -> return Res.drawable.subcat_el_fan_regulator_photo
        "svc_el_fan_repair" -> return Res.drawable.subcat_el_fan_repair_photo
        "svc_el_fan_ceiling" -> return Res.drawable.subcat_el_fan_clean
        "svc_el_fan_smart" -> return Res.drawable.subcat_el_smart_fan_photo
        "svc_el_fan_decorative" -> return Res.drawable.subcat_el_decorative_fan_photo
        "svc_el_fan_wall" -> return Res.drawable.subcat_el_fan_photo
        "svc_el_fan_exhaust" -> return Res.drawable.subcat_el_exhaust_fan_photo
        "svc_el_light_tube" -> return Res.drawable.subcat_el_tube_light
        "svc_el_light_ceiling" -> return Res.drawable.subcat_el_ceiling_light
        "svc_el_light_bulb" -> return Res.drawable.subcat_el_bulb_holder
        "svc_el_bulb_only" -> return Res.drawable.subcat_el_bulb_only_photo
        "svc_el_light_hanging_single", "svc_el_light_hanging_cluster", "svc_el_light_hanging_large" -> return Res.drawable.subcat_el_light_hanging_clean
        "svc_el_chandelier_small", "svc_el_chandelier_medium", "svc_el_chandelier_large" -> return Res.drawable.subcat_el_chandelier_photo
        "svc_el_mcb_79" -> return Res.drawable.subcat_el_mcb_1pole_photo
        "svc_el_mcb_99" -> return Res.drawable.subcat_el_mcb_2pole_photo
        "svc_el_mcb_119" -> return Res.drawable.subcat_el_mcb_3pole_photo
        "svc_el_mcb_149" -> return Res.drawable.subcat_el_mcb_4pole_photo
        "svc_el_mainboard" -> return Res.drawable.subcat_el_mainboard_photo
        "svc_el_submeter" -> return Res.drawable.subcat_el_submeter_photo
        "svc_el_festival" -> return Res.drawable.subcat_el_festival_lights_photo
        "svc_el_consult" -> return Res.drawable.subcat_consult_photo
        "svc_el_wire_nocasing", "svc_el_wire_casing", "svc_el_wire_internal" -> return Res.drawable.subcat_el_wiring_clean
        "svc_el_doorbell_reg" -> return Res.drawable.subcat_el_doorbell_clean
        "svc_el_doorbell_video" -> return Res.drawable.subcat_el_video_doorbell_photo
        "svc_el_cctv" -> return Res.drawable.subcat_el_cctv_photo
        "svc_el_inv_install", "svc_el_inv_repair", "svc_el_inv_service", "svc_el_stabiliser" -> return Res.drawable.subcat_el_inverter_stabiliser

        // Plumber items
        "svc_pl_consult", "svc_pl_drain_consult", "svc_pl_gen_consult" -> return Res.drawable.subcat_consult_photo
        "svc_pl_seat_cover" -> return Res.drawable.subcat_pl_seat_cover_photo
        "svc_pl_flush_tank", "svc_pl_flush_install", "svc_pl_flush_replace" -> return Res.drawable.subcat_pl_flush_tank_photo
        "svc_pl_jet_spray" -> return Res.drawable.subcat_pl_jet_spray_photo
        "svc_pl_indian_toilet", "svc_pl_indian_toilet_repair", "svc_pl_indian_toilet_install", "svc_pl_indian_toilet_replace",
        "svc_pl_western_toilet", "svc_pl_western_toilet_repair", "svc_pl_western_toilet_install", "svc_pl_western_toilet_replace" -> return Res.drawable.subcat_pl_toilet_photo
        "svc_pl_tap_repair", "svc_pl_tap_replace" -> return Res.drawable.subcat_pl_tap_mixer_photo
        "svc_pl_mixer_repair", "svc_pl_mixer_replace" -> return Res.drawable.subcat_pl_mixer_photo
        "svc_pl_shower_repair", "svc_pl_shower_replace" -> return Res.drawable.subcat_pl_bath_shower_photo
        "svc_pl_hand_shower_repair", "svc_pl_hand_shower_replace" -> return Res.drawable.subcat_pl_hand_shower_photo
        "svc_pl_geyser_conn" -> return Res.drawable.subcat_pl_geyser_photo
        "svc_pl_bath_accessories", "svc_pl_shelf_install", "svc_pl_towel_rack_install", "svc_pl_bath_fixtures" -> return Res.drawable.subcat_pl_accessories_photo
        "svc_pl_basin_install", "svc_pl_basin_replace", "svc_pl_basin_repair", "svc_pl_basin_leak", "svc_pl_sink_install", "svc_pl_sink_leak" -> return Res.drawable.subcat_pl_basin_sink_photo
        "svc_pl_drain_cover", "svc_pl_sink_coupling", "svc_pl_waste_coupling" -> return Res.drawable.subcat_pl_drain_cover_photo
        "svc_pl_pvc_leak" -> return Res.drawable.subcat_pl_pvc_pipe_photo
        "svc_pl_tank_install", "svc_pl_tank_repair", "svc_pl_tank_replace" -> return Res.drawable.subcat_pl_water_tank_photo
        "svc_pl_motor_install", "svc_pl_motor_replace", "svc_el_motor_consult" -> return Res.drawable.subcat_pl_water_motor_photo

        // House Cleaning items
        "svc_hc_full_home" -> return Res.drawable.subcat_hc_full_house_photo
        "svc_hc_dust_mop" -> return Res.drawable.subcat_hc_mop_bucket_photo
        "svc_hc_window_combo" -> return Res.drawable.subcat_hc_window_balcony_photo
        "svc_hc_bathroom" -> return Res.drawable.subcat_hc_bathroom_clean_photo
        "svc_hc_bath_deep" -> return Res.drawable.subcat_hc_bath_deep_photo
        "svc_hc_bath_complete" -> return Res.drawable.subcat_hc_bath_complete_photo
        "svc_hc_move_in" -> return Res.drawable.subcat_hc_bath_glass_photo
        "svc_hc_vessels_stove" -> return Res.drawable.subcat_hc_vessels_photo
        "svc_hc_kitchen_appl" -> return Res.drawable.subcat_hc_microwave_photo
        "svc_hc_full_kitchen" -> return Res.drawable.subcat_hc_gas_stove_photo
        "svc_hc_tank_1000", "svc_hc_conc_tank_1000", "svc_hc_sump_5000" -> return Res.drawable.subcat_pl_water_tank_photo
    }

    // 2. Sub-category cluster / title mappings
    return when {
        "consult" in c || "consult" in s -> Res.drawable.subcat_consult_photo

        // Electrical sub-categories
        "normal" in s && "switch" in s -> Res.drawable.subcat_el_sw_normal_photo
        "power" in s && "switch" in s -> Res.drawable.subcat_el_sw_power_photo
        "smart" in s && "switch" in s -> Res.drawable.subcat_el_sw_smart_photo
        "2 pin" in s || "two-pin" in s -> Res.drawable.subcat_el_plug_2pin
        "3 pin" in s || "three-pin" in s || "plug" in s || "bracket" in s -> Res.drawable.subcat_el_plug_3pin
        "switchboard" in s -> Res.drawable.subcat_el_switchboard_photo
        "switch" in c || "socket" in c -> Res.drawable.subcat_el_switch_socket_photo
        "regulator" in s -> Res.drawable.subcat_el_fan_regulator_photo
        "fan" in c || "fan" in s -> Res.drawable.subcat_el_fan_clean
        "festival" in c || "festival" in s -> Res.drawable.subcat_el_festival_lights_photo
        "tube" in s -> Res.drawable.subcat_el_tube_light
        "bulb" in s -> Res.drawable.subcat_el_bulb_holder
        "ceiling light" in s -> Res.drawable.subcat_el_ceiling_light
        "hanging" in s -> Res.drawable.subcat_el_light_hanging_clean
        "light" in c || "chandelier" in s -> Res.drawable.subcat_el_lights_photo
        "wiring" in c || "wire" in s -> Res.drawable.subcat_el_wiring_clean
        "doorbell" in c || "security" in c || "cctv" in s -> Res.drawable.subcat_el_doorbell_clean
        "submeter" in s -> Res.drawable.subcat_el_submeter_photo
        "mainboard" in s -> Res.drawable.subcat_el_mainboard_photo
        "mcb" in c || "fuse" in s -> Res.drawable.subcat_el_mcb_clean
        "inverter" in c || "stabilis" in c || "ups" in c -> Res.drawable.subcat_el_inverter_stabiliser

        // Plumbing sub-categories
        "seat cover" in s -> Res.drawable.subcat_pl_seat_cover_photo
        "flush" in s -> Res.drawable.subcat_pl_flush_tank_photo
        "jet spray" in s -> Res.drawable.subcat_pl_jet_spray_photo
        "toilet" in c || "toilet" in s -> Res.drawable.subcat_pl_toilet_photo
        "tap" in s || "mixer" in s -> Res.drawable.subcat_pl_tap_mixer_photo
        "bath" in c || "shower" in c || "geyser" in s -> Res.drawable.subcat_pl_bath_shower_photo
        "drain" in s || "coupling" in s -> Res.drawable.subcat_pl_drain_cover_photo
        "pipeline" in s || "pvc" in s -> Res.drawable.subcat_pl_pvc_pipe_photo
        "basin" in c || "sink" in c -> Res.drawable.subcat_pl_basin_sink_photo
        ("water tank" in c && (isPlumbing || "clean" !in cat && "clean" !in s && "sump" !in s)) ||
            "tank" in s && isPlumbing -> Res.drawable.subcat_pl_water_tank_photo
        "motor" in c || "motor" in s -> Res.drawable.subcat_pl_water_motor_photo

        // House Cleaning sub-categories
        "tank cleaning" in c || "sump" in s -> Res.drawable.subcat_pl_water_tank_photo
        "bathroom" in c || "bathroom" in s -> Res.drawable.subcat_hc_bathroom_clean_photo
        "fridge" in s -> Res.drawable.subcat_hc_fridge_photo
        "microwave" in s || "appliances" in s -> Res.drawable.subcat_hc_microwave_photo
        "vessels" in s -> Res.drawable.subcat_hc_vessels_photo
        "kitchen" in c || "kitchen" in s || "stove" in s -> Res.drawable.subcat_hc_gas_stove_photo
        "window" in s || "balcony" in s -> Res.drawable.subcat_hc_window_balcony_photo
        "dust" in s || "mop" in s -> Res.drawable.subcat_hc_mop_bucket_photo
        "home cleaning" in c || "full house" in s -> Res.drawable.subcat_hc_full_house_photo

        isElectrical -> Res.drawable.service_category_electrical
        isPlumbing -> Res.drawable.service_category_plumbing
        isCleaning -> Res.drawable.service_category_cleaning
        else -> serviceCategoryDrawable(categoryNameOrSlug)
    }
}

@Composable
fun ServiceVisualThumbnail(
    drawable: DrawableResource,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    cornerRadius: Dp = 14.dp,
    highlighted: Boolean = false,
) {
    Surface(
        modifier = modifier.size(size),
        shape = RoundedCornerShape(cornerRadius),
        color = Color(0xFFF7F7F7),
        border = BorderStroke(
            width = if (highlighted) 1.5.dp else 1.dp,
            color = if (highlighted) BookAmigoColors.NightNavyPrimary else BookAmigoBrandColors.BorderSubtle.copy(alpha = 0.7f),
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(cornerRadius)),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(drawable),
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
fun BookAmigoQuantityStepper(
    value: Int,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    minValue: Int = 1,
    maxValue: Int = 20,
    compact: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val buttonSize = if (compact) 28.dp else 32.dp
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = Color(0xFFF7F8FA),
        border = BorderStroke(1.dp, BookAmigoBrandColors.BorderSubtle),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(buttonSize)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (value > minValue) Color.White else Color.Transparent)
                    .clickable(enabled = value > minValue, onClick = onDecrement),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.Remove,
                    contentDescription = "Decrease quantity",
                    tint = if (value > minValue) BookAmigoColors.NightNavyPrimary else BookAmigoBrandColors.BorderSubtle,
                    modifier = Modifier.size(16.dp),
                )
            }
            Text(
                text = value.toString(),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = BookAmigoColors.NightNavyPrimary,
                textAlign = TextAlign.Center,
                modifier = Modifier.defaultMinSize(minWidth = if (compact) 18.dp else 22.dp),
            )
            Box(
                modifier = Modifier
                    .size(buttonSize)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (value < maxValue) BookAmigoColors.NightNavyPrimary else Color.Transparent)
                    .clickable(enabled = value < maxValue, onClick = onIncrement),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Increase quantity",
                    tint = if (value < maxValue) BookAmigoColors.GoldenYellowAccent else BookAmigoBrandColors.BorderSubtle,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}
