package com.bookamigo.shared.model

data class ServiceScopePolicy(
    val title: String,
    val estimatedTime: String? = null,
    val whatsIncluded: List<String>,
    val whatsNotIncluded: List<String>,
)

object ServiceCatalogPolicies {
    val switchInstallationPolicy = ServiceScopePolicy(
        title = "Switches",
        whatsIncluded = listOf(
            "Replacement of existing switches.",
            "Installation of switches at existing points.",
            "Basic connection checking and testing.",
        ),
        whatsNotIncluded = listOf(
            "New wiring or switchboard installation.",
            "Wall cutting or concealed wiring.",
            "Switch and material costs unless specified.",
        ),
    )

    val switchboardPolicy = ServiceScopePolicy(
        title = "Switchboard",
        whatsIncluded = listOf(
            "Replacement or installation of a switchboard at an existing location.",
            "Fitting switches and sockets.",
            "Basic internal connection and testing.",
        ),
        whatsNotIncluded = listOf(
            "New concealed wiring.",
            "Major wall cutting or plastering.",
            "Main electrical board installation.",
        ),
    )

    val bracketReplacementPolicy = ServiceScopePolicy(
        title = "Plugs",
        whatsIncluded = listOf(
            "Replacement of damaged plugs.",
            "Installation of new plugs.",
            "Basic connection testing.",
        ),
        whatsNotIncluded = listOf(
            "Appliance repair.",
            "Cable replacement for appliances.",
            "New electrical point creation.",
        ),
    )

    val ceilingFanGroupPolicy = ServiceScopePolicy(
        title = "Fans",
        whatsIncluded = listOf(
            "Ceiling fan installation or replacement.",
            "Basic fan connection and testing.",
            "Basic troubleshooting of fan operation.",
        ),
        whatsNotIncluded = listOf(
            "Motor rewinding.",
            "New electrical point creation.",
            "Ceiling reinforcement or major drilling.",
            "Fan and spare-part costs.",
        ),
    )

    val bulbAndHolderGroupPolicy = ServiceScopePolicy(
        title = "Bulb & Holder",
        whatsIncluded = listOf(
            "Bulb and holder installation or replacement.",
            "Basic connection checking.",
            "Lighting test.",
        ),
        whatsNotIncluded = listOf(
            "New wiring.",
            "Ceiling modifications.",
            "Decorative light installation.",
        ),
    )

    val mcbFuseGroupPolicy = ServiceScopePolicy(
        title = "MCB / Fuse Replacement",
        whatsIncluded = listOf(
            "Replacement of existing MCB or fuse.",
            "Basic connection checking.",
            "Testing after replacement.",
        ),
        whatsNotIncluded = listOf(
            "Complete distribution board replacement.",
            "Major electrical fault diagnosis.",
            "Main cable replacement.",
            "Supply of MCBs or fuses unless specified.",
        ),
    )

    val hangingLightGroupPolicy = ServiceScopePolicy(
        title = "Hanging Lamps",
        whatsIncluded = listOf(
            "Installation or replacement of hanging lamps at existing points.",
            "Basic mounting and electrical connections.",
            "Lighting test.",
        ),
        whatsNotIncluded = listOf(
            "Ceiling reinforcement.",
            "New wiring.",
            "High-ceiling scaffolding or specialised lifting equipment.",
        ),
    )

    val chandelierGroupPolicy = ServiceScopePolicy(
        title = "Chandelier Light",
        whatsIncluded = listOf(
            "Installation or replacement of a chandelier at an existing suitable point.",
            "Basic mounting and electrical connection.",
            "Lighting test.",
        ),
        whatsNotIncluded = listOf(
            "Heavy ceiling reinforcement.",
            "New wiring.",
            "Specialised scaffolding or lifting equipment.",
            "Chandelier supply.",
        ),
    )

    val doorbellGroupPolicy = ServiceScopePolicy(
        title = "Regular Doorbell – Replacement / Installation",
        whatsIncluded = listOf(
            "Replacement or installation of a regular doorbell.",
            "Connection to existing wiring.",
            "Basic bell operation testing.",
        ),
        whatsNotIncluded = listOf(
            "New concealed wiring.",
            "Long-distance wiring.",
            "Video doorbell installation.",
            "Door or wall modifications.",
        ),
    )

    val inverterGroupPolicy = ServiceScopePolicy(
        title = "Inverter Installation – ₹229",
        whatsIncluded = listOf(
            "Placement and installation of an inverter at an accessible location.",
            "Basic battery and inverter connections.",
            "Basic output testing.",
        ),
        whatsNotIncluded = listOf(
            "Battery supply.",
            "New house wiring.",
            "Heavy-duty cable installation.",
            "Wall drilling or structural modifications.",
            "Battery repair.",
        ),
    )

    val flushTankGroupPolicy = ServiceScopePolicy(
        title = "Flush Tank Repair & Replacement",
        whatsIncluded = listOf(
            "Inspection of the existing flush tank.",
            "Repair of minor water leakage.",
            "Repair of flush button or handle issues.",
            "Float valve and water-level adjustment.",
            "Minor flushing mechanism troubleshooting.",
            "Testing water filling and flushing.",
        ),
        whatsNotIncluded = listOf(
            "Complete flush tank replacement.",
            "Major tank body damage.",
            "Complete internal mechanism replacement.",
            "Concealed pipeline repairs.",
            "Spare parts and additional materials.",
        ),
    )

    val toiletGroupPolicy = ServiceScopePolicy(
        title = "Toilet Repair, Installation & Replacement",
        whatsIncluded = listOf(
            "Repair: Inspection of existing toilet, minor fitting/flushing issues, loose fittings & accessible leak repair.",
            "Installation / Replacement: Removal (if replacing), installation at suitable location, water/drainage connections & leakage testing.",
        ),
        whatsNotIncluded = listOf(
            "New drainage pipeline installation.",
            "Floor/wall breaking, tile reconstruction, waterproofing & major modifications.",
            "Toilet ceramic supply, spare parts & additional materials.",
        ),
    )

    val tapGroupPolicy = ServiceScopePolicy(
        title = "Tap Repair & Replacement",
        whatsIncluded = listOf(
            "Repair of minor tap leakage, tightening loose connections, minor water-flow fixes OR compatible new tap installation.",
            "Water-flow and leakage testing.",
        ),
        whatsNotIncluded = listOf(
            "New water pipeline installation.",
            "Concealed plumbing repairs and wall/tile modifications.",
            "Tap supply, spare parts and additional materials.",
        ),
    )

    val showerGroupPolicy = ServiceScopePolicy(
        title = "Shower Repair & Replacement",
        whatsIncluded = listOf(
            "Minor shower leakage repair, tightening & cleaning outlet blockages OR compatible new showerhead replacement.",
            "Basic sealing and water-flow testing.",
        ),
        whatsNotIncluded = listOf(
            "New shower pipeline installation & concealed plumbing repairs.",
            "Wall or tile modifications.",
            "Showerhead supply, spare parts and additional materials.",
        ),
    )

    val mixerGroupPolicy = ServiceScopePolicy(
        title = "Hot & Cold Mixer Repair & Replacement",
        whatsIncluded = listOf(
            "Mixer inspection, minor leakage repair OR compatible wall mixer replacement on hot and cold water connections.",
            "Hot and cold water-flow testing.",
        ),
        whatsNotIncluded = listOf(
            "New hot/cold pipeline installation & concealed plumbing repairs.",
            "Wall or tile reconstruction.",
            "Mixer supply, spare parts and additional materials.",
        ),
    )

    val handShowerGroupPolicy = ServiceScopePolicy(
        title = "Hand Shower Repair & Replacement",
        whatsIncluded = listOf(
            "Minor leakage repair, hose & connection check OR compatible new hand shower kit installation.",
            "Basic leakage and water-flow testing.",
        ),
        whatsNotIncluded = listOf(
            "New water pipeline installation & concealed plumbing repairs.",
            "Wall modifications.",
            "Hand shower supply, spare parts and additional materials.",
        ),
    )

    val bathroomAccessoriesGroupPolicy = ServiceScopePolicy(
        title = "Bathroom Accessories",
        whatsIncluded = listOf(
            "Removal of an existing soap holder, shelf, or towel rack, if replacing.",
            "Installation of a new accessory with basic drilling and mounting on a suitable wall.",
            "Alignment and fixing.",
        ),
        whatsNotIncluded = listOf(
            "Major wall or tile reconstruction, waterproofing & structural wall repairs.",
            "Accessory supply (soap holder / shelf / towel rack) unless specified.",
        ),
    )

    val basinGroupPolicy = ServiceScopePolicy(
        title = "Wash Basin Repair, Installation & Replacement",
        whatsIncluded = listOf(
            "Repair: Inspection, minor leakage & drain adjustments OR Installation/Replacement at suitable location with inlet/drainage connections & leakage test.",
        ),
        whatsNotIncluded = listOf(
            "New water or drainage pipeline creation, countertop construction & waterproofing/tile cutting.",
            "Washbasin supply, spare parts and additional materials.",
        ),
    )

    val waterTankPlumbingGroupPolicy = ServiceScopePolicy(
        title = "Overhead Water Tank Repair, Installation & Replacement",
        whatsIncluded = listOf(
            "Repair: Accessible tank fitting leaks & joint tightening. Installation/Replacement: Positioning tank and connecting existing inlet & outlet pipelines with leak testing.",
        ),
        whatsNotIncluded = listOf(
            "Construction or modification of tank platforms, structural roof modifications & new pipeline creation.",
            "Crane or heavy/specialised lifting equipment.",
            "Water tank and additional materials.",
        ),
    )

    val waterMotorGroupPolicy = ServiceScopePolicy(
        title = "Water Motor Installation & Replacement",
        whatsIncluded = listOf(
            "Installation or compatible replacement of a water motor connected to existing inlet and outlet water pipelines.",
            "Basic fitting, leakage and motor operation/water-flow testing.",
        ),
        whatsNotIncluded = listOf(
            "Motor rewinding or internal repair & borewell motor extraction requiring special equipment.",
            "New electrical wiring & new/major pipeline modifications.",
            "Motor and additional materials.",
        ),
    )

    private val exactPolicies = mapOf(
        // ==================== ELECTRICIANS (26-Page Document Pages 1-10) ====================
        "svc_el_consult" to ServiceScopePolicy(
            title = "Electrical Consultation",
            whatsIncluded = listOf(
                "On-site electrical inspection, load/fault troubleshooting, and safety evaluation.",
                "Transparent itemized repair/installation quote — ₹100 consultation fee is adjusted in the final repair quote.",
            ),
            whatsNotIncluded = listOf(
                "Execution of full wiring, board replacement, or component installation beyond initial inspection.",
                "Spare parts, cables, switches, or consumables.",
            ),
        ),
        "svc_el_socket" to ServiceScopePolicy(
            title = "Sockets",
            whatsIncluded = listOf(
                "Replacement of existing sockets.",
                "Installation at existing electrical points.",
                "Basic connection testing.",
            ),
            whatsNotIncluded = listOf(
                "New electrical point creation.",
                "Concealed wiring.",
                "Wall cutting or switchboard modifications.",
            ),
        ),
        "svc_el_switchboard" to switchboardPolicy,
        "svc_el_sw_normal" to switchInstallationPolicy,
        "svc_el_sw_power" to switchInstallationPolicy,
        "svc_el_sw_smart" to switchInstallationPolicy,
        "svc_el_plug_2pin" to bracketReplacementPolicy,
        "svc_el_plug_3pin" to bracketReplacementPolicy,
        "svc_el_plug" to bracketReplacementPolicy,
        "svc_el_fan_ceiling" to ceilingFanGroupPolicy,
        "svc_el_fan_smart" to ceilingFanGroupPolicy,
        "svc_el_fan_decorative" to ceilingFanGroupPolicy,
        "svc_el_fan_wall" to ceilingFanGroupPolicy,
        "svc_el_fan_exhaust" to ceilingFanGroupPolicy,
        "svc_el_fan_repair" to ceilingFanGroupPolicy,
        "svc_el_fan_reg" to ServiceScopePolicy(
            title = "Regulator",
            whatsIncluded = listOf(
                "Replacement of existing fan regulators.",
                "Installation at existing switchboards.",
                "Basic speed-control testing.",
            ),
            whatsNotIncluded = listOf(
                "Fan motor repair.",
                "New switchboard installation.",
                "New wiring.",
            ),
        ),
        "svc_el_bulb_only" to ServiceScopePolicy(
            title = "Bulb",
            whatsIncluded = listOf(
                "Bulb replacement.",
                "Installation in existing holders.",
                "Basic lighting check.",
            ),
            whatsNotIncluded = listOf(
                "Holder replacement.",
                "New wiring or electrical points.",
                "Fixture repairs.",
            ),
        ),
        "svc_el_light_bulb" to bulbAndHolderGroupPolicy,
        "svc_el_light_tube" to ServiceScopePolicy(
            title = "Tube Light",
            whatsIncluded = listOf(
                "Tube light installation or replacement at an existing point.",
                "Basic connection checking.",
                "Lighting test.",
            ),
            whatsNotIncluded = listOf(
                "New wiring.",
                "Fixture modifications.",
                "Major electrical fault repairs.",
            ),
        ),
        "svc_el_light_ceiling" to ServiceScopePolicy(
            title = "Ceiling Light",
            whatsIncluded = listOf(
                "Installation or replacement of ceiling lights at existing points.",
                "Basic wiring connection.",
                "Lighting test.",
            ),
            whatsNotIncluded = listOf(
                "False ceiling modifications.",
                "New electrical point creation.",
                "Major ceiling repairs.",
            ),
        ),
        "svc_el_light_hanging_single" to hangingLightGroupPolicy,
        "svc_el_light_hanging_cluster" to hangingLightGroupPolicy,
        "svc_el_light_hanging_large" to hangingLightGroupPolicy,
        "svc_el_chandelier_small" to chandelierGroupPolicy,
        "svc_el_chandelier_medium" to chandelierGroupPolicy,
        "svc_el_chandelier_large" to chandelierGroupPolicy,
        "svc_el_festival" to ServiceScopePolicy(
            title = "Festival Light",
            whatsIncluded = listOf(
                "Installation of decorative festival lights.",
                "Basic connection to existing power points.",
                "Arrangement and testing of lights in accessible areas.",
            ),
            whatsNotIncluded = listOf(
                "Permanent outdoor wiring.",
                "High-rise or unsafe-height installation.",
                "Structural drilling or major modifications.",
                "Festival light supply.",
            ),
        ),
        "svc_el_wire_nocasing" to ServiceScopePolicy(
            title = "New Wiring Without Casing",
            whatsIncluded = listOf(
                "Installation of exposed electrical wiring.",
                "Wire routing along accessible surfaces.",
                "Basic connection and testing.",
            ),
            whatsNotIncluded = listOf(
                "Casing and capping.",
                "Concealed wiring.",
                "Wall cutting and plastering.",
                "Main electrical panel upgrades.",
            ),
        ),
        "svc_el_wire_casing" to ServiceScopePolicy(
            title = "New Wiring With Casing",
            whatsIncluded = listOf(
                "Installation of electrical wires with casing and capping.",
                "Fixing along accessible wall surfaces.",
                "Basic electrical connections and testing.",
            ),
            whatsNotIncluded = listOf(
                "Concealed wiring.",
                "Wall cutting and plastering.",
                "Major electrical panel modifications.",
                "Painting after installation.",
            ),
        ),
        "svc_el_wire_internal" to ServiceScopePolicy(
            title = "New Internal Wiring",
            whatsIncluded = listOf(
                "Installation of concealed electrical wiring.",
                "Wire routing through existing conduits.",
                "Basic connection and testing.",
            ),
            whatsNotIncluded = listOf(
                "Wall chasing or major wall cutting unless separately quoted.",
                "Plastering and painting.",
                "Complete house rewiring unless specified.",
                "Main electrical panel upgrades.",
            ),
        ),
        "svc_el_doorbell_reg" to doorbellGroupPolicy,
        "svc_el_doorbell_video" to ServiceScopePolicy(
            title = "Video Doorbell – Replacement / Installation",
            whatsIncluded = listOf(
                "Installation or replacement of a video doorbell.",
                "Basic power connection.",
                "Basic device setup and testing.",
            ),
            whatsNotIncluded = listOf(
                "Wi-Fi router installation or repair.",
                "New electrical wiring.",
                "Mobile phone repair.",
                "Advanced network troubleshooting.",
            ),
        ),
        "svc_el_cctv" to ServiceScopePolicy(
            title = "Wireless CCTV Installation",
            whatsIncluded = listOf(
                "Installation of wireless CCTV cameras.",
                "Basic mounting at accessible locations.",
                "Power connection.",
                "Basic camera setup and functionality testing.",
            ),
            whatsNotIncluded = listOf(
                "Wired CCTV installation.",
                "Network cabling.",
                "Internet connection or router configuration beyond basic pairing.",
                "High-rise installation requiring special equipment.",
                "Camera and storage device supply.",
            ),
        ),
        "svc_el_mcb_79" to mcbFuseGroupPolicy,
        "svc_el_mcb_99" to mcbFuseGroupPolicy,
        "svc_el_mcb_119" to mcbFuseGroupPolicy,
        "svc_el_mcb_149" to mcbFuseGroupPolicy,
        "svc_el_mainboard" to ServiceScopePolicy(
            title = "Mainboard Replacement / Installation",
            whatsIncluded = listOf(
                "Replacement or installation of an electrical mainboard at an existing suitable location.",
                "Basic connections.",
                "Functional testing.",
            ),
            whatsNotIncluded = listOf(
                "Complete house rewiring.",
                "Major wall modifications.",
                "Meter or utility-side electrical work.",
                "Additional circuit creation unless separately quoted.",
            ),
        ),
        "svc_el_submeter" to ServiceScopePolicy(
            title = "Submeter Installation",
            whatsIncluded = listOf(
                "Installation of a submeter at an existing suitable location.",
                "Basic electrical connections.",
                "Meter functionality testing.",
            ),
            whatsNotIncluded = listOf(
                "Electricity board approval or utility-side work.",
                "New major wiring.",
                "Main panel replacement.",
                "Supply of submeter unless specified.",
            ),
        ),
        "svc_el_inv_install" to inverterGroupPolicy,
        "svc_el_inv_repair" to ServiceScopePolicy(
            title = "Inverter Repair – ₹179",
            whatsIncluded = listOf(
                "Basic inspection of inverter operation.",
                "Checking accessible connections.",
                "Identifying common inverter issues.",
                "Basic repair where possible.",
            ),
            whatsNotIncluded = listOf(
                "Battery replacement.",
                "Major circuit-board repairs unless separately quoted.",
                "Spare parts and component costs.",
                "New wiring installation.",
            ),
        ),
        "svc_el_inv_service" to ServiceScopePolicy(
            title = "Inverter Checkup / Servicing – ₹119",
            whatsIncluded = listOf(
                "Checking inverter operating condition.",
                "Inspecting accessible battery connections.",
                "Checking charging and output status.",
                "Basic external cleaning.",
            ),
            whatsNotIncluded = listOf(
                "Battery replacement.",
                "Internal component repairs.",
                "Battery water top-up unless specifically included.",
                "Spare parts and major repairs.",
            ),
        ),
        "svc_el_stabiliser" to ServiceScopePolicy(
            title = "Stabiliser Installation – ₹99",
            whatsIncluded = listOf(
                "Installation of a stabiliser at an existing suitable power point.",
                "Basic input and output connection.",
                "Functional testing.",
            ),
            whatsNotIncluded = listOf(
                "Stabiliser repair.",
                "New electrical point creation.",
                "New wiring.",
                "Stabiliser supply.",
            ),
        ),
        "svc_el_motor_consult" to ServiceScopePolicy(
            title = "Water Motor Consultation – Electrician",
            whatsIncluded = listOf(
                "Inspect the water motor and its electrical connections.",
                "Check the power supply to the motor.",
                "Check the starter, capacitor and wiring for visible issues.",
                "Identify possible electrical faults.",
                "Check whether the motor is receiving power and operating properly.",
                "Explain the issue and recommend the required repair or replacement.",
                "Provide an estimated repair cost before starting any additional work.",
            ),
            whatsNotIncluded = listOf(
                "Actual motor repair or replacement.",
                "Motor rewinding or internal mechanical repairs.",
                "Replacement of capacitors, starters, wiring or other spare parts.",
                "New electrical wiring or installation of a new power point.",
                "Plumbing work, pipeline leakage repair or water tank work.",
                "Dismantling or removing the motor for workshop inspection.",
                "Any additional repair work not included in the consultation.",
            ),
        ),

        // ==================== PLUMBERS (26-Page Document Pages 10-26) ====================
        "svc_pl_consult" to ServiceScopePolicy(
            title = "Plumbing Consultation – ₹149",
            whatsIncluded = listOf(
                "Inspection of the plumbing issue.",
                "Identification of leakage, blockage or fitting problems.",
                "Checking accessible pipes and connections.",
                "Recommending suitable repair or replacement.",
                "Providing an estimated repair quotation (Consultation fee will be adjusted in the final repair quote).",
            ),
            whatsNotIncluded = listOf(
                "Actual repair or installation work.",
                "Spare parts and materials.",
                "Concealed pipeline inspection requiring wall breaking.",
                "Major plumbing work.",
            ),
        ),
        "svc_pl_drain_consult" to ServiceScopePolicy(
            title = "Drainage & Blockage Solution Consultation",
            whatsIncluded = listOf(
                "Inspection of choked sink, floor trap, or outlet pipe line and clear remediation plan.",
            ),
            whatsNotIncluded = listOf(
                "Jetting machine hire, acid/chemical consumables, or main municipal drain excavation (subject to site inspection).",
            ),
        ),
        "svc_pl_gen_consult" to ServiceScopePolicy(
            title = "General Repair & Maintenance Consultation",
            whatsIncluded = listOf(
                "Comprehensive walkthrough for leaky taps, running flush, water overflow, and jet spray faults.",
            ),
            whatsNotIncluded = listOf(
                "Spare fittings or extensive concealed pipe replacements.",
            ),
        ),
        "svc_pl_seat_cover" to ServiceScopePolicy(
            title = "Toilet Seat Cover Replacement – ₹89",
            whatsIncluded = listOf(
                "Removal of the existing seat cover.",
                "Installation of a compatible new seat cover.",
                "Tightening and alignment.",
                "Checking the fitting.",
            ),
            whatsNotIncluded = listOf(
                "Complete toilet replacement.",
                "Toilet ceramic repair.",
                "Seat cover supply unless specified.",
                "Major modifications to mounting points.",
            ),
        ),
        "svc_pl_flush_tank" to flushTankGroupPolicy,
        "svc_pl_flush_install" to ServiceScopePolicy(
            title = "Flush Tank Installation – ₹299",
            whatsIncluded = listOf(
                "Installation of a new flush tank at an existing suitable location.",
                "Fixing and alignment.",
                "Connecting existing water inlet and flush outlet.",
                "Basic sealing and fitting.",
                "Water filling and flushing test.",
            ),
            whatsNotIncluded = listOf(
                "Removal of an existing flush tank.",
                "New water pipeline installation.",
                "Concealed plumbing modifications.",
                "Wall breaking and tile reconstruction.",
                "Flush tank and additional materials.",
            ),
        ),
        "svc_pl_flush_replace" to ServiceScopePolicy(
            title = "Flush Tank Replacement – ₹299",
            whatsIncluded = listOf(
                "Removal of the existing flush tank.",
                "Installation of a new compatible flush tank.",
                "Connecting existing water inlet and flush outlet.",
                "Basic sealing and alignment.",
                "Water filling and flushing test.",
            ),
            whatsNotIncluded = listOf(
                "New water pipeline installation.",
                "Concealed plumbing modifications.",
                "Wall breaking and tile reconstruction.",
                "Flush tank and additional materials.",
            ),
        ),
        "svc_pl_indian_toilet_repair" to ServiceScopePolicy(
            title = "Indian Toilet Repair – ₹500",
            whatsIncluded = listOf(
                "Inspection of the existing Indian toilet.",
                "Repair of minor fitting issues.",
                "Repair of minor leakage around accessible connections.",
                "Fixing loose fittings.",
                "Basic water-flow and drainage testing.",
            ),
            whatsNotIncluded = listOf(
                "Complete toilet replacement.",
                "Major ceramic cracks or structural damage.",
                "New drainage pipeline installation.",
                "Floor breaking and tile reconstruction.",
                "Waterproofing.",
                "Spare parts and additional materials.",
            ),
        ),
        "svc_pl_indian_toilet_install" to ServiceScopePolicy(
            title = "Indian Toilet Installation – ₹1,500",
            whatsIncluded = listOf(
                "Installation of a new Indian toilet at an existing suitable location.",
                "Connecting existing water and drainage connections.",
                "Basic fixing and alignment.",
                "Sealing around the toilet.",
                "Water-flow and drainage testing.",
            ),
            whatsNotIncluded = listOf(
                "Removal of an existing toilet.",
                "New drainage pipeline creation.",
                "Floor breaking and reconstruction.",
                "Waterproofing and tile finishing.",
                "Toilet supply and additional materials.",
            ),
        ),
        "svc_pl_indian_toilet_replace" to ServiceScopePolicy(
            title = "Indian Toilet Replacement – ₹1,500",
            whatsIncluded = listOf(
                "Removal of the existing Indian toilet.",
                "Installation of a new compatible Indian toilet.",
                "Connecting existing water and drainage connections.",
                "Basic sealing and alignment.",
                "Water-flow and drainage testing.",
            ),
            whatsNotIncluded = listOf(
                "New drainage pipeline installation.",
                "Major floor modifications.",
                "Waterproofing and tile work.",
                "Toilet supply and additional materials.",
            ),
        ),
        "svc_pl_western_toilet_repair" to ServiceScopePolicy(
            title = "Western Toilet Repair – ₹600",
            whatsIncluded = listOf(
                "Inspection of the existing Western toilet.",
                "Repair of minor flushing-related issues.",
                "Fixing loose fittings.",
                "Repair of minor leakage around accessible connections.",
                "Basic flushing and leakage testing.",
            ),
            whatsNotIncluded = listOf(
                "Complete toilet replacement.",
                "Major ceramic cracks or structural damage.",
                "New drainage pipeline installation.",
                "Floor breaking or reconstruction.",
                "Waterproofing.",
                "Spare parts and additional materials.",
            ),
        ),
        "svc_pl_western_toilet_install" to ServiceScopePolicy(
            title = "Western Toilet Installation – ₹1,600",
            whatsIncluded = listOf(
                "Installation of a new Western toilet at an existing suitable location.",
                "Connecting existing water inlet and drainage connections.",
                "Basic fixing and alignment.",
                "Sealing around the toilet.",
                "Flush and leakage testing.",
            ),
            whatsNotIncluded = listOf(
                "Removal of an existing toilet.",
                "New drainage pipeline creation.",
                "Floor breaking and tile reconstruction.",
                "Waterproofing.",
                "Toilet supply and additional materials.",
            ),
        ),
        "svc_pl_western_toilet_replace" to ServiceScopePolicy(
            title = "Western Toilet Replacement – ₹1,600",
            whatsIncluded = listOf(
                "Removal of the existing Western toilet.",
                "Installation of a new compatible Western toilet.",
                "Connecting existing water and drainage connections.",
                "Basic sealing and alignment.",
                "Flush and leakage testing.",
            ),
            whatsNotIncluded = listOf(
                "New drainage pipeline installation.",
                "Major floor or wall modifications.",
                "Waterproofing and tile work.",
                "Toilet supply and additional materials.",
            ),
        ),
        "svc_pl_jet_spray" to ServiceScopePolicy(
            title = "Jet Spray Repair / Replacement – ₹49",
            whatsIncluded = listOf(
                "Replacing leaking washers/hose or installing health faucet gun, braided hose, and wall holder.",
            ),
            whatsNotIncluded = listOf(
                "Cost of health faucet kit, 2-way angle cock, or concealed wall socket replacement.",
            ),
        ),
        "svc_pl_tap_repair" to ServiceScopePolicy(
            title = "Tap Repair – ₹99",
            whatsIncluded = listOf(
                "Repair of minor tap leakage.",
                "Tightening loose connections.",
                "Fixing minor water-flow issues.",
                "Basic water-flow testing.",
            ),
            whatsNotIncluded = listOf(
                "Complete tap replacement.",
                "New pipeline installation.",
                "Concealed pipe leakage repairs.",
                "Wall or tile breaking.",
                "Spare parts and additional materials.",
            ),
        ),
        "svc_pl_tap_replace" to ServiceScopePolicy(
            title = "Tap Replacement – ₹149",
            whatsIncluded = listOf(
                "Removal of the existing tap.",
                "Installation of a compatible new tap.",
                "Connecting existing water connections.",
                "Basic sealing and tightening.",
                "Water-flow and leakage testing.",
            ),
            whatsNotIncluded = listOf(
                "New water pipeline installation.",
                "Concealed plumbing repairs.",
                "Wall and tile modifications.",
                "Tap supply and additional materials.",
            ),
        ),
        "svc_pl_shower_repair" to ServiceScopePolicy(
            title = "Shower Repair – ₹99",
            whatsIncluded = listOf(
                "Repair of minor shower leakage.",
                "Tightening loose shower connections.",
                "Cleaning accessible shower outlet blockages.",
                "Basic water-flow testing.",
            ),
            whatsNotIncluded = listOf(
                "Complete shower replacement.",
                "New pipeline installation.",
                "Concealed plumbing repairs.",
                "Wall or tile modifications.",
                "Spare parts and additional materials.",
            ),
        ),
        "svc_pl_shower_replace" to ServiceScopePolicy(
            title = "Shower Replacement – ₹149",
            whatsIncluded = listOf(
                "Removal of the existing showerhead.",
                "Installation of a compatible new showerhead.",
                "Connecting existing shower fittings.",
                "Basic sealing and water-flow testing.",
            ),
            whatsNotIncluded = listOf(
                "New shower pipeline installation.",
                "Concealed plumbing repairs.",
                "Wall or tile modifications.",
                "Showerhead supply and additional materials.",
            ),
        ),
        "svc_pl_mixer_repair" to ServiceScopePolicy(
            title = "Hot & Cold Mixer Repair – ₹99",
            whatsIncluded = listOf(
                "Inspection of mixer operation.",
                "Repair of minor leakage.",
                "Tightening loose connections.",
                "Basic checking of hot and cold water flow.",
            ),
            whatsNotIncluded = listOf(
                "Complete mixer replacement.",
                "New hot and cold water pipeline installation.",
                "Concealed plumbing repairs.",
                "Wall or tile breaking.",
                "Spare parts and additional materials.",
            ),
        ),
        "svc_pl_mixer_replace" to ServiceScopePolicy(
            title = "Hot & Cold Mixer Replacement – ₹149",
            whatsIncluded = listOf(
                "Removal of the existing mixer.",
                "Installation of a compatible new mixer.",
                "Connecting existing hot and cold water connections.",
                "Basic sealing and fitting.",
                "Hot and cold water-flow testing.",
            ),
            whatsNotIncluded = listOf(
                "New pipeline installation.",
                "Concealed plumbing modifications.",
                "Wall and tile reconstruction.",
                "Mixer supply and additional materials.",
            ),
        ),
        "svc_pl_hand_shower_repair" to ServiceScopePolicy(
            title = "Hand Shower Repair – ₹99",
            whatsIncluded = listOf(
                "Repair of minor leakage.",
                "Checking hose and accessible connections.",
                "Tightening loose fittings.",
                "Basic water-flow testing.",
            ),
            whatsNotIncluded = listOf(
                "Complete hand shower replacement.",
                "New pipeline installation.",
                "Concealed plumbing repairs.",
                "Spare parts and additional materials.",
            ),
        ),
        "svc_pl_hand_shower_replace" to ServiceScopePolicy(
            title = "Hand Shower Replacement – ₹149",
            whatsIncluded = listOf(
                "Removal of the existing hand shower.",
                "Installation of a compatible hand shower.",
                "Connecting the existing hose and fittings.",
                "Basic leakage and water-flow testing.",
            ),
            whatsNotIncluded = listOf(
                "New water pipeline installation.",
                "Concealed plumbing repairs.",
                "Wall modifications.",
                "Hand shower and additional materials.",
            ),
        ),
        "svc_pl_bath_accessories" to ServiceScopePolicy(
            title = "Soap Holder Replacement / Installation",
            whatsIncluded = listOf(
                "Removal of an existing soap holder, if replacing.",
                "Installation of a new soap holder.",
                "Basic drilling and mounting on a suitable wall.",
                "Alignment and fixing.",
            ),
            whatsNotIncluded = listOf(
                "Major tile replacement.",
                "Wall reconstruction.",
                "Waterproofing.",
                "Soap holder supply unless specified.",
            ),
        ),
        "svc_pl_shelf_install" to ServiceScopePolicy(
            title = "Shelf Replacement / Installation",
            whatsIncluded = listOf(
                "Removal of an existing shelf, if replacing.",
                "Installation of a new bathroom shelf.",
                "Basic drilling and mounting.",
                "Alignment and fixing.",
            ),
            whatsNotIncluded = listOf(
                "Major wall modifications.",
                "Tile replacement.",
                "Structural wall repairs.",
                "Shelf supply unless specified.",
            ),
        ),
        "svc_pl_towel_rack_install" to ServiceScopePolicy(
            title = "Towel Rack Replacement / Installation",
            whatsIncluded = listOf(
                "Removal of an existing towel rack, if replacing.",
                "Installation of a new towel rack.",
                "Basic drilling and mounting.",
                "Alignment and fixing.",
            ),
            whatsNotIncluded = listOf(
                "Major wall or tile reconstruction.",
                "Structural wall repairs.",
                "Towel rack supply unless specified.",
            ),
        ),
        "svc_pl_geyser_conn" to ServiceScopePolicy(
            title = "Geyser Connection – ₹199",
            whatsIncluded = listOf(
                "Connecting the geyser to existing suitable water inlet and outlet points.",
                "Fitting accessible water connectors.",
                "Checking connections for leakage.",
                "Basic water-flow testing.",
            ),
            whatsNotIncluded = listOf(
                "Electrical wiring and electrical connection.",
                "New water pipeline installation.",
                "Concealed plumbing work.",
                "Major wall modifications.",
                "Geyser and additional materials.",
            ),
        ),
        "svc_pl_basin_repair" to ServiceScopePolicy(
            title = "Wash Basin Repair – ₹249",
            whatsIncluded = listOf(
                "Inspection of existing basin fittings.",
                "Repair of minor leakage.",
                "Tightening loose connections.",
                "Minor drain connection adjustments.",
                "Basic leakage testing.",
            ),
            whatsNotIncluded = listOf(
                "Complete basin replacement.",
                "Major ceramic cracks.",
                "New water or drainage pipeline installation.",
                "Wall cutting and tile reconstruction.",
                "Spare parts and additional materials.",
            ),
        ),
        "svc_pl_basin_install" to ServiceScopePolicy(
            title = "Wash Basin Installation – ₹399",
            whatsIncluded = listOf(
                "Installation of a new washbasin at an existing suitable location.",
                "Connecting existing water inlet and drainage outlets.",
                "Basic fixing and alignment.",
                "Sealing and leakage testing.",
            ),
            whatsNotIncluded = listOf(
                "Removal of an existing basin.",
                "New pipeline creation.",
                "Countertop construction.",
                "Wall cutting and tile finishing.",
                "Washbasin and additional materials.",
            ),
        ),
        "svc_pl_basin_replace" to ServiceScopePolicy(
            title = "Wash Basin Replacement – ₹399",
            whatsIncluded = listOf(
                "Removal of the existing washbasin.",
                "Installation of a compatible new washbasin.",
                "Connecting existing water and drainage connections.",
                "Basic fixing, sealing and alignment.",
                "Leakage testing.",
            ),
            whatsNotIncluded = listOf(
                "New pipeline installation.",
                "Countertop construction.",
                "Major wall modifications.",
                "Tile reconstruction.",
                "Washbasin and additional materials.",
            ),
        ),
        "svc_pl_basin_leak" to basinGroupPolicy,
        "svc_pl_sink_install" to ServiceScopePolicy(
            title = "Sink Installation (Kitchen)",
            whatsIncluded = listOf(
                "Setting stainless-steel/granite kitchen sink into prepared counter cut-out, sealing edges & connecting waste coupling.",
            ),
            whatsNotIncluded = listOf(
                "Cost of sink, waste pipe, silicone sealant, or marble/granite slab cutting.",
            ),
        ),
        "svc_pl_sink_leak" to ServiceScopePolicy(
            title = "Sink Leakage Repair",
            whatsIncluded = listOf(
                "Checking and sealing underside kitchen sink waste-pipe, bottle trap, and coupling leaks.",
            ),
            whatsNotIncluded = listOf(
                "Cost of new coupling/trap parts or carpentry repair of water-damaged cabinets.",
            ),
        ),
        "svc_pl_waste_coupling" to ServiceScopePolicy(
            title = "Waste Coupling Replacement",
            whatsIncluded = listOf(
                "Removal of the existing waste coupling.",
                "Installation of a compatible replacement.",
                "Sealing and connection checking.",
                "Basic leakage testing.",
            ),
            whatsNotIncluded = listOf(
                "Complete sink or basin replacement.",
                "Drainage pipeline replacement.",
                "Major plumbing modifications.",
                "Waste coupling supply unless specified.",
            ),
        ),
        "svc_pl_sink_coupling" to ServiceScopePolicy(
            title = "Kitchen Waste Coupling Replacement",
            whatsIncluded = listOf(
                "Removal of the existing kitchen sink waste coupling.",
                "Installation of a compatible replacement coupling.",
                "Sealing and fitting.",
                "Basic leakage testing.",
            ),
            whatsNotIncluded = listOf(
                "Complete sink replacement.",
                "Drainage pipeline replacement.",
                "Sink cabinet modifications.",
                "Waste coupling supply unless specified.",
            ),
        ),
        "svc_pl_drain_cover" to ServiceScopePolicy(
            title = "Drain Cover Installation",
            whatsIncluded = listOf(
                "Removal of an existing drain cover, if required.",
                "Installation of a compatible drain cover.",
                "Proper fitting and alignment.",
                "Basic drainage-flow checking.",
            ),
            whatsNotIncluded = listOf(
                "Drainage blockage removal.",
                "Drainpipe replacement.",
                "Floor tile cutting or reconstruction.",
                "Drain cover supply unless specified.",
            ),
        ),
        "svc_pl_pvc_leak" to ServiceScopePolicy(
            title = "External PVC Pipeline Leakage Repair – ₹199",
            whatsIncluded = listOf(
                "Inspection of accessible external PVC pipes.",
                "Repair of minor leakage in exposed pipelines.",
                "Replacement of minor pipe connectors, if required.",
                "Basic water leakage testing.",
            ),
            whatsNotIncluded = listOf(
                "Concealed pipeline leakage repair.",
                "Complete pipeline replacement.",
                "Underground pipeline repairs.",
                "Wall breaking and reconstruction.",
                "Pipe and spare-part costs unless specified.",
            ),
        ),
        "svc_pl_tank_repair" to ServiceScopePolicy(
            title = "Overhead Water Tank Repair – ₹99",
            whatsIncluded = listOf(
                "Inspection of accessible tank connections.",
                "Repair of minor leakage around accessible fittings.",
                "Tightening loose pipe connections.",
                "Basic leakage testing.",
            ),
            whatsNotIncluded = listOf(
                "Complete tank replacement.",
                "Major tank body cracks or structural damage.",
                "Waterproofing.",
                "New pipeline installation.",
                "Spare parts and additional materials.",
            ),
        ),
        "svc_pl_tank_install" to ServiceScopePolicy(
            title = "Overhead Water Tank Installation – ₹299",
            whatsIncluded = listOf(
                "Installation of a new water tank at an existing suitable location.",
                "Connecting existing inlet and outlet pipelines.",
                "Basic fitting and connection checking.",
                "Water leakage testing.",
            ),
            whatsNotIncluded = listOf(
                "Removal of an existing tank.",
                "Construction of a tank platform.",
                "Structural support or roof modifications.",
                "New pipeline creation.",
                "Crane or heavy lifting equipment.",
                "Water tank and additional materials.",
            ),
        ),
        "svc_pl_tank_replace" to ServiceScopePolicy(
            title = "Overhead Water Tank Replacement (Quote)",
            whatsIncluded = listOf(
                "Removal of the existing water tank.",
                "Installation of a compatible new tank.",
                "Reconnection of existing inlet and outlet pipelines.",
                "Basic fitting and alignment.",
                "Water leakage testing.",
            ),
            whatsNotIncluded = listOf(
                "New pipeline installation.",
                "Construction or modification of tank platforms.",
                "Structural roof modifications.",
                "Crane or specialised lifting equipment.",
                "Water tank and additional materials.",
            ),
        ),
        "svc_pl_motor_install" to ServiceScopePolicy(
            title = "Motor Installation – ₹199",
            whatsIncluded = listOf(
                "Installation of a new water motor at an existing suitable location.",
                "Connection to existing water inlet and outlet pipelines.",
                "Basic fitting and connection checking.",
                "Testing motor operation and water flow.",
            ),
            whatsNotIncluded = listOf(
                "Removal of an existing motor.",
                "New electrical wiring.",
                "New pipeline installation.",
                "Borewell motor installation requiring extraction equipment.",
                "Motor and additional materials.",
            ),
        ),
        "svc_pl_motor_replace" to ServiceScopePolicy(
            title = "Motor Replacement – ₹299",
            whatsIncluded = listOf(
                "Removal of the existing accessible water motor.",
                "Installation of a compatible replacement motor.",
                "Reconnecting existing water pipelines.",
                "Basic leakage and operation testing.",
            ),
            whatsNotIncluded = listOf(
                "Motor rewinding or internal repair.",
                "New electrical wiring.",
                "Major pipeline modifications.",
                "Borewell motor extraction requiring special equipment.",
                "New motor and additional materials.",
            ),
        ),

        // ==================== HOUSE CLEANING (Complete Verbatim from Document Pages 7-15) ====================
        "svc_hc_full_home" to ServiceScopePolicy(
            title = "Full House Cleaning (except kitchen and bathroom)",
            estimatedTime = "1 BHK: 1-1.5 hrs · 2 BHK: 1.5-2 hrs · 3 BHK: 2-2.5 hrs · 4 BHK: 2.5-3 hrs",
            whatsIncluded = listOf(
                "Sweeping & mopping of floors.",
                "Furniture and surface dusting.",
                "Tables, chairs and sofas (exterior).",
                "TV units, shelves and racks.",
                "Wardrobes and cabinets (exterior).",
                "Photo frames and decorative items.",
                "Ceiling fan cleaning.",
                "Door and door-frame dusting.",
                "Window sill cleaning.",
                "Cobweb removal from accessible corners.",
                "Switchboard exterior dusting (dry cloth only).",
                "AC exterior surface cleaning.",
                "Mirror surface cleaning.",
            ),
            whatsNotIncluded = listOf(
                "Kitchen and bathroom cleaning.",
                "Internal wardrobe and cabinet cleaning.",
                "Sofa and mattress deep cleaning.",
                "Curtain washing.",
                "Wall washing and stain removal.",
                "AC filter and internal vent cleaning.",
                "AC servicing or repairs.",
                "High-rise exterior window cleaning.",
                "Cleaning at unsafe heights.",
            ),
        ),
        "svc_hc_dust_mop" to ServiceScopePolicy(
            title = "Dust & Mop Combo (Floor & Dust Combo)",
            estimatedTime = "1 BHK: 45-60 min · 2 BHK: 1-1.5 hrs · 3 BHK: 1.5-2 hrs · 4 BHK: 2-2.5 hrs",
            whatsIncluded = listOf(
                "Sweeping of all accessible floors.",
                "Mopping of all accessible floors.",
                "Dusting of tables and chairs.",
                "Dusting of accessible furniture surfaces.",
                "Dusting of TV units and shelves.",
                "Dusting of window sills.",
                "Dust removal from accessible decorative items.",
            ),
            whatsNotIncluded = listOf(
                "Ceiling fan cleaning.",
                "AC exterior cleaning.",
                "Door and wall washing.",
                "Window glass cleaning.",
                "Balcony deep cleaning.",
                "Cobweb removal.",
                "Switchboard cleaning.",
                "Sofa and mattress cleaning.",
                "Kitchen and bathroom cleaning.",
                "Internal cabinet and wardrobe cleaning.",
            ),
        ),
        "svc_hc_window_combo" to ServiceScopePolicy(
            title = "Window Refresh Combo (Window & Balcony Refresh)",
            estimatedTime = "1 BHK: 45-60 min · 2 BHK: 1-1.5 hrs · 3 BHK: 1.5-2 hrs · 4 BHK: 2-2.5 hrs",
            whatsIncluded = listOf(
                "Window Cleaning: Cleaning accessible window glass.",
                "Window Cleaning: Dusting window frames.",
                "Window Cleaning: Cleaning window sills.",
                "Window Cleaning: Removing visible dust and light marks.",
                "Balcony Cleaning: Sweeping balcony floors.",
                "Balcony Cleaning: Mopping balcony floors.",
                "Balcony Cleaning: Dusting accessible balcony railings.",
                "Balcony Cleaning: Removing visible cobwebs from accessible corners.",
            ),
            whatsNotIncluded = listOf(
                "High-rise exterior window cleaning.",
                "Cleaning exterior windows requiring special equipment.",
                "Removal of stubborn stains, paint or cement marks.",
                "Pressure washing.",
                "Balcony furniture deep cleaning.",
                "Washing balcony walls.",
                "Cleaning ceiling or exterior areas at unsafe heights.",
                "Curtain washing.",
                "Window glass repairs.",
            ),
        ),
        "svc_hc_bathroom" to ServiceScopePolicy(
            title = "Basic Bathroom Cleaning",
            estimatedTime = "20-30 min",
            whatsIncluded = listOf(
                "Floor sweeping and scrubbing.",
                "Floor and wall tile cleaning.",
                "Toilet bowl and seat cleaning.",
                "Washbasin and tap cleaning.",
                "Shower area cleaning.",
                "Mirror cleaning.",
                "Drain cover cleaning (exterior).",
                "Removal of visible soap stains and watermarks.",
                "Cleaning of bathroom doors and handles (exterior).",
            ),
            whatsNotIncluded = listOf(
                "Removal of permanent hard-water stains.",
                "Removal of severe rust and cement stains.",
                "Plumbing repairs and drain blockage removal.",
                "Ceiling and exhaust fan deep cleaning.",
                "Cleaning inside concealed plumbing.",
                "Replacement of bathroom fittings.",
                "Waterproofing and leakage repairs.",
            ),
        ),
        "svc_hc_bath_deep" to ServiceScopePolicy(
            title = "Deep Bathroom Cleaning",
            estimatedTime = "40-60 min",
            whatsIncluded = listOf(
                "Toilet bowl, seat and exterior cleaning.",
                "Washbasin and countertop scrubbing.",
                "Mirror cleaning.",
                "Tap and faucet cleaning.",
                "Floor scrubbing (including corners and grout lines).",
                "Wall tile cleaning.",
                "Shower area cleaning.",
                "Removal of everyday soap scum and light watermarks.",
                "Drain cover exterior cleaning.",
            ),
            whatsNotIncluded = listOf(
                "Permanent hard-water stain removal.",
                "Severe rust and cement stain removal.",
                "Plumbing repairs.",
                "Drain blockage removal.",
                "Exhaust fan dismantling.",
                "Bathroom cabinet interior cleaning.",
                "Waterproofing and leakage repairs.",
            ),
        ),
        "svc_hc_bath_complete" to ServiceScopePolicy(
            title = "Complete Bathroom Cleaning",
            estimatedTime = "60-75 min",
            whatsIncluded = listOf(
                "Everything in Deep Bathroom Cleaning, plus:",
                "Shower glass cleaning (both accessible sides).",
                "Bathroom door and door-frame cleaning.",
                "Exhaust fan exterior dusting.",
                "Bathroom cabinet exterior cleaning.",
                "Bathroom shelves and racks cleaning.",
                "Bathroom accessories cleaning.",
                "Ventilation grill exterior dusting.",
                "Detailed cleaning of accessible corners and edges.",
            ),
            whatsNotIncluded = listOf(
                "Exhaust fan dismantling or internal cleaning.",
                "Plumbing repairs.",
                "Drain blockage removal.",
                "Permanent hard-water stain restoration.",
                "Severe rust, cement and paint stain removal.",
                "Waterproofing and leakage repairs.",
                "Ceiling repairs or painting.",
            ),
        ),
        "svc_hc_move_in" to ServiceScopePolicy(
            title = "Move-in Cleaning",
            estimatedTime = "60-75 min",
            whatsIncluded = listOf(
                "Comprehensive deep floor, wall-tile, commode, washbasin, glass & exterior cabinet sanitization before moving in.",
                "Detailed corner, grout-line, and bathroom fixture degreasing.",
            ),
            whatsNotIncluded = listOf(
                "Plumbing repairs.",
                "Drain unblocking.",
                "Exhaust fan dismantling.",
                "Paint or cement scraping.",
                "Waterproofing or structural leakage repairs.",
            ),
        ),
        "svc_hc_full_kitchen" to ServiceScopePolicy(
            title = "Full Kitchen Cleaning",
            estimatedTime = "60-90 min",
            whatsIncluded = listOf(
                "Kitchen platform and countertop cleaning.",
                "Kitchen sink and faucet cleaning.",
                "Gas stove surface cleaning.",
                "Kitchen wall tiles and backsplash cleaning.",
                "Exterior cabinet cleaning.",
                "Kitchen floor sweeping and mopping.",
                "External chimney surface cleaning.",
            ),
            whatsNotIncluded = listOf(
                "Interior cabinet cleaning.",
                "Chimney filter and internal cleaning.",
                "Gas stove dismantling or servicing.",
                "Refrigerator and microwave cleaning.",
                "Removal of stubborn grease and permanent stains.",
                "Plumbing and electrical repairs.",
                "Pest control.",
            ),
        ),
        "svc_hc_vessels_stove" to ServiceScopePolicy(
            title = "Vessels & Stove Combo",
            estimatedTime = "30-45 min",
            whatsIncluded = listOf(
                "Washing and cleaning of kitchen vessels.",
                "Gas stove surface cleaning.",
                "Kitchen platform and countertop cleaning.",
                "Kitchen sink cleaning.",
            ),
            whatsNotIncluded = listOf(
                "Heavy burnt-on grease removal.",
                "Chimney cleaning.",
                "Kitchen wall tile cleaning.",
                "Cabinet cleaning.",
                "Refrigerator and microwave cleaning.",
                "Large cookware requiring specialized cleaning.",
            ),
        ),
        "svc_hc_kitchen_appl" to ServiceScopePolicy(
            title = "Kitchen Appliances Cleaning",
            estimatedTime = "60-90 min",
            whatsIncluded = listOf(
                "Refrigerator Cleaning: Interior cleaning of removable shelves and drawers.",
                "Refrigerator Cleaning: Interior surface wiping.",
                "Refrigerator Cleaning: Exterior body cleaning.",
                "Refrigerator Cleaning: Door and handle cleaning.",
                "Microwave Cleaning: Interior surface cleaning.",
                "Microwave Cleaning: Turntable plate cleaning.",
                "Microwave Cleaning: Exterior body cleaning.",
                "Microwave Cleaning: Door and handle cleaning.",
                "Gas Stove Cleaning: Surface cleaning.",
                "Gas Stove Cleaning: Removal of everyday food spills and light grease.",
                "Gas Stove Cleaning: Cleaning around accessible burner areas.",
            ),
            whatsNotIncluded = listOf(
                "Refrigerator or microwave dismantling.",
                "Electrical repairs.",
                "Gas stove servicing.",
                "Deep chimney cleaning.",
                "Gas leakage repairs.",
                "Removal of stubborn burnt-on grease.",
                "Defrosting or freezer ice removal.",
            ),
        ),
        "svc_hc_tank_1000" to ServiceScopePolicy(
            title = "Overhead Water Tank Cleaning (1000L base)",
            whatsIncluded = listOf(
                "Draining remaining water, sludge removal, high-pressure inner wall scrubbing & disinfectant rinse for plastic overhead tank (base 1000L).",
            ),
            whatsNotIncluded = listOf(
                "Capacities above 1000L (+₹100 per additional 1000L), plumbing valve replacement, or structural tank lid cracks.",
            ),
        ),
        "svc_hc_conc_tank_1000" to ServiceScopePolicy(
            title = "Overhead Concrete Water Tank Cleaning (1000L base)",
            whatsIncluded = listOf(
                "Draining, sediment descaling, cement wall/floor scrubbing, and disinfection wash for overhead concrete tank (base 1000L).",
            ),
            whatsNotIncluded = listOf(
                "Capacities above 1000L (+₹100 per additional 1000L), waterproofing mortar work, or broken manhole cover masonry.",
            ),
        ),
        "svc_hc_sump_5000" to ServiceScopePolicy(
            title = "Underground Sump Cleaning (5000L base)",
            whatsIncluded = listOf(
                "Dewatering, bottom silt extraction, side-wall pressure cleaning & sanitization for underground sump (base 5000L).",
            ),
            whatsNotIncluded = listOf(
                "Capacities above 5000L (+₹100 per additional 1000L), foot-valve/motor plumbing repairs, or sump structural waterproofing.",
            ),
        ),
    )

    fun policyForService(serviceId: String?, cluster: String? = null): ServiceScopePolicy? {
        val id = serviceId.orEmpty()
        exactPolicies[id]?.let { return it }
        val c = cluster.orEmpty().lowercase()
        return when {
            "switch" in c -> switchInstallationPolicy
            "fan" in c -> ceilingFanGroupPolicy
            "light" in c -> bulbAndHolderGroupPolicy
            "mcb" in c -> mcbFuseGroupPolicy
            "doorbell" in c -> doorbellGroupPolicy
            "inverter" in c -> inverterGroupPolicy
            "toilet" in c -> toiletGroupPolicy
            "bath" in c -> tapGroupPolicy
            "basin" in c -> basinGroupPolicy
            "motor" in c -> waterMotorGroupPolicy
            "tank" in c -> waterTankPlumbingGroupPolicy
            else -> ServiceScopePolicy(
                title = cluster ?: "Service Details",
                whatsIncluded = listOf(
                    "Standard inspection, installation, or service execution for the selected item.",
                    "Post-service safety and operational check.",
                ),
                whatsNotIncluded = listOf(
                    "Spare parts, consumables, or additional structural/wiring modifications (subject to site inspection and customer approval).",
                ),
            )
        }
    }
}
