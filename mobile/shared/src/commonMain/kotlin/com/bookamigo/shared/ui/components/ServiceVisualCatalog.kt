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
import bookamigo.shared.generated.resources.subcat_el_consultation
import bookamigo.shared.generated.resources.subcat_el_doorbell_security
import bookamigo.shared.generated.resources.subcat_el_fan
import bookamigo.shared.generated.resources.subcat_el_festival_lights
import bookamigo.shared.generated.resources.subcat_el_inverter_stabiliser
import bookamigo.shared.generated.resources.subcat_el_lights
import bookamigo.shared.generated.resources.subcat_el_mcb_submeter
import bookamigo.shared.generated.resources.subcat_el_switch_socket
import bookamigo.shared.generated.resources.subcat_el_wiring
import bookamigo.shared.generated.resources.subcat_hc_bathroom_cleaning
import bookamigo.shared.generated.resources.subcat_hc_home_cleaning
import bookamigo.shared.generated.resources.subcat_hc_kitchen_cleaning
import bookamigo.shared.generated.resources.subcat_hc_water_tank_cleaning
import bookamigo.shared.generated.resources.subcat_pl_basin_sink
import bookamigo.shared.generated.resources.subcat_pl_bath_shower
import bookamigo.shared.generated.resources.subcat_pl_consultation
import bookamigo.shared.generated.resources.subcat_pl_toilet
import bookamigo.shared.generated.resources.subcat_pl_water_motor
import bookamigo.shared.generated.resources.subcat_pl_water_tank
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

    return when {
        "consult" in c || "consult" in s ->
            if (isPlumbing) Res.drawable.subcat_pl_consultation else Res.drawable.subcat_el_consultation

        // Electrical sub-categories
        "switch" in c || "socket" in c || "switchboard" in s || "plug" in s || "svc_el_sw" in s ->
            Res.drawable.subcat_el_switch_socket
        "fan" in c || "fan" in s ->
            Res.drawable.subcat_el_fan
        "festival" in c || "diwali" in s || "christmas" in s || "festival" in s ->
            Res.drawable.subcat_el_festival_lights
        "light" in c || "bulb" in s || "tube" in s || "chandelier" in s || "strip" in s ->
            Res.drawable.subcat_el_lights
        "wiring" in c || "wire" in s ->
            Res.drawable.subcat_el_wiring
        "doorbell" in c || "security" in c || "cctv" in s || "camera" in s || "bell" in s ->
            Res.drawable.subcat_el_doorbell_security
        "mcb" in c || "submeter" in c || "mainboard" in s || "fuse" in s ->
            Res.drawable.subcat_el_mcb_submeter
        "inverter" in c || "stabilis" in c || "ups" in c || "stabiliz" in s ->
            Res.drawable.subcat_el_inverter_stabiliser

        // Plumbing sub-categories
        "toilet" in c || "toilet" in s || "flush" in s || "jet spray" in s || "seat cover" in s ->
            Res.drawable.subcat_pl_toilet
        "bath" in c || "shower" in c || "geyser" in s || "mixer" in s || "tap" in s ->
            Res.drawable.subcat_pl_bath_shower
        "basin" in c || "sink" in c || "drain" in c || "coupling" in s ->
            Res.drawable.subcat_pl_basin_sink
        ("water tank" in c && (isPlumbing || "clean" !in cat && "clean" !in s && "sump" !in s)) ||
            "svc_pl_tank" in s || "pipeline" in s ->
            Res.drawable.subcat_pl_water_tank
        "motor" in c || "motor" in s ->
            Res.drawable.subcat_pl_water_motor

        // House Cleaning sub-categories
        "tank cleaning" in c || "sump" in s || "1000l" in s || "5000l" in s || ("tank" in s && isCleaning) ->
            Res.drawable.subcat_hc_water_tank_cleaning
        "bathroom" in c || "bathroom" in s || "move-in" in s ->
            Res.drawable.subcat_hc_bathroom_cleaning
        "kitchen" in c || "kitchen" in s || "vessels" in s || "stove" in s ->
            Res.drawable.subcat_hc_kitchen_cleaning
        "home cleaning" in c || "full house" in s || "dust & mop" in s || "window" in s ->
            Res.drawable.subcat_hc_home_cleaning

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
        color = Color(0xFFFFFCF2),
        border = BorderStroke(
            width = if (highlighted) 1.5.dp else 1.dp,
            color = if (highlighted) BookAmigoColors.GoldenYellowAccent else Color(0xFFE7DFC8),
        ),
    ) {
        Image(
            painter = painterResource(drawable),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(cornerRadius)),
        )
    }
}

@Composable
fun BookAmigoQuantityStepper(
    value: Int,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier,
    minValue: Int = 0,
    maxValue: Int = 20,
    compact: Boolean = false,
) {
    val active = value > minValue
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = if (active) Color(0xFFFFF6DB) else Color(0xFFF7F4EA),
        border = BorderStroke(
            width = 1.dp,
            color = if (active) BookAmigoColors.GoldenYellowAccent else BookAmigoBrandColors.BorderSubtle,
        ),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 4.dp),
            modifier = Modifier.padding(horizontal = if (compact) 4.dp else 6.dp, vertical = if (compact) 2.dp else 4.dp),
        ) {
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = if (compact) 28.dp else 32.dp, minHeight = if (compact) 28.dp else 32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (value > minValue) Color.White else Color.Transparent)
                    .clickable(enabled = value > minValue, onClick = onDecrement),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.Remove,
                    contentDescription = "Decrease quantity",
                    tint = if (value > minValue) BookAmigoColors.NightNavyPrimary else BookAmigoBrandColors.SecondaryText.copy(alpha = 0.45f),
                    modifier = Modifier.size(if (compact) 15.dp else 17.dp),
                )
            }
            Text(
                text = value.toString(),
                style = if (compact) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = BookAmigoColors.NightNavyPrimary,
                textAlign = TextAlign.Center,
                modifier = Modifier.defaultMinSize(minWidth = if (compact) 20.dp else 26.dp),
            )
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = if (compact) 28.dp else 32.dp, minHeight = if (compact) 28.dp else 32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(BookAmigoColors.NightNavyPrimary.copy(alpha = if (value < maxValue) 0.10f else 0.04f))
                    .clickable(enabled = value < maxValue, onClick = onIncrement),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Increase quantity",
                    tint = if (value < maxValue) BookAmigoColors.NightNavyPrimary else BookAmigoBrandColors.SecondaryText.copy(alpha = 0.45f),
                    modifier = Modifier.size(if (compact) 15.dp else 17.dp),
                )
            }
        }
    }
}
