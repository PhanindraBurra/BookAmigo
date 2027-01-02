package com.bookamigo.shared.model

data class ServiceScopePolicy(
    val title: String,
    val estimatedTime: String? = null,
    val whatsIncluded: List<String>,
    val whatsNotIncluded: List<String>,
)

object ServiceCatalogPolicies {
    val switchInstallationPolicy = ServiceScopePolicy(
        title = "Switch Installation & Replacement",
        whatsIncluded = listOf(
            "Removal of the faulty switch and installation/replacement of the selected switch (Normal, Power, or Smart).",
            "Safe terminal wiring connection inside the existing compatible switchboard.",
            "Post-installation testing of switch operation, indicator LED, and load continuity.",
            "Securing and wiping the switchboard faceplate.",
        ),
        whatsNotIncluded = listOf(
            "Full switchboard replacement or new concealed/surface electrical wiring (book Wiring or Full Switchboard separately).",
            "Cost of switches, regulators, sockets, faceplates, or additional spare materials (charged separately if supplied).",
            "Switchboard frame cutting, wall chiseling, plastering, or electrical load upgrades.",
            "Resolving upstream mainboard/MCB short-circuit faults outside the target switch.",
        ),
    )

    val bracketReplacementPolicy = ServiceScopePolicy(
        title = "Bracket Replacement (2 Pin or Regular)",
        whatsIncluded = listOf(
            "Removal of the damaged plug and installation of the selected 2-Pin or Regular 3-Pin plug.",
            "Strip, insulation sleeving, and terminal screw tightening on the appliance/extension cord.",
            "Earthing terminal check (for Regular 3-Pin plugs) and live operational safety test.",
        ),
        whatsNotIncluded = listOf(
            "Cost of the replacement plug top, extension board, or power cable.",
            "Wall socket replacement or internal appliance motor/PCB repairs.",
            "Rewiring long extension cords beyond the plug termination.",
        ),
    )

    val ceilingFanGroupPolicy = ServiceScopePolicy(
        title = "Ceiling Fan Installation & Replacement",
        whatsIncluded = listOf(
            "Dismantling the old fan (for replacement) and assembling blades & downrod of the chosen fan (Standard, Smart, or Decorative).",
            "Secure ceiling hook mounting, electrical wiring connection, and balance check.",
            "Testing speed settings, remote/smart pairing readiness (Customer Wi-Fi credentials), and noise-free rotation.",
        ),
        whatsNotIncluded = listOf(
            "Cost of fan unit, downrod extension, fan regulator, or false-ceiling anchor fasteners.",
            "False-ceiling reinforcement, heavy POP cutting, or new fan-point wiring.",
            "Internal motor rewinding or capacitor repair (covered under Fan Repair).",
        ),
    )

    val bulbAndHolderGroupPolicy = ServiceScopePolicy(
        title = "Bulb & Holder Installation / Replacement",
        whatsIncluded = listOf(
            "Replacement of fused bulb or installation of bulb & B22/E27 holder on the existing light point.",
            "Terminal wire connection, holder fixing onto the junction box, and switch-on test.",
        ),
        whatsNotIncluded = listOf(
            "Cost of LED bulb, smart bulb, or new holder (supplied by customer or billed as material).",
            "New electrical wiring or ceiling concealed point creation.",
            "High-altitude scaffolding above standard domestic ladder reach.",
        ),
    )

    val mcbFuseGroupPolicy = ServiceScopePolicy(
        title = "MCB / Fuse Replacement",
        whatsIncluded = listOf(
            "Isolation of power circuit and safe removal of tripped/burnt MCB or fuse unit.",
            "Installation and tightening of the selected MCB/fuse tier inside the existing distribution box.",
            "Circuit load & trip verification on the protected branch.",
        ),
        whatsNotIncluded = listOf(
            "Cost of new MCB, RCCB/ELCB, busbar, or distribution board enclosure.",
            "Rewiring short-circuited concealed house wiring (requires fault-tracing & wiring charges).",
            "Utility electricity board meter sealing or external pole/service-line work (subject to site conditions).",
        ),
    )

    val hangingLightGroupPolicy = ServiceScopePolicy(
        title = "Hanging Light Installation & Replacement",
        whatsIncluded = listOf(
            "Assembly and secure mounting of Single Lamp, Cluster (2–5 lamps), or Large (>10 lamps) hanging fixture.",
            "Canopy plate fixing, height cord/chain adjustment, and live circuit wiring check.",
        ),
        whatsNotIncluded = listOf(
            "Cost of hanging light fixture, canopy hardware, bulbs, or extra suspension cables.",
            "Double-height scaffolding, false-ceiling structural framing, or concealed wiring (requires site inspection).",
        ),
    )

    val chandelierGroupPolicy = ServiceScopePolicy(
        title = "Chandelier / Decorative Candle Light Installation",
        whatsIncluded = listOf(
            "Careful assembly, ceiling hook/anchor mounting, and electrical connection of Small, Medium (up to 6 lights), or Large (6+ lights) chandelier.",
            "Verification of multi-circuit switching and fixture stability.",
        ),
        whatsNotIncluded = listOf(
            "Cost of chandelier unit, decorative candle/LED bulbs, or heavy metal truss reinforcement.",
            "Scaffolding above 12 feet ceiling height or POP gypsum cut-out carpentry.",
        ),
    )

    val doorbellGroupPolicy = ServiceScopePolicy(
        title = "Doorbell Installation & Replacement",
        whatsIncluded = listOf(
            "Mounting outdoor bell push/video doorbell camera bracket and indoor chime unit.",
            "Low-voltage bell wire termination or battery/Wi-Fi smart doorbell setup check.",
        ),
        whatsNotIncluded = listOf(
            "Cost of doorbell/video doorbell hardware, chimes, or adapter/battery.",
            "Long-distance concealed trenching or masonry drilling through RCC pillars (subject to site inspection).",
        ),
    )

    val inverterGroupPolicy = ServiceScopePolicy(
        title = "Inverter Installation, Repair & Servicing",
        whatsIncluded = listOf(
            "Inverter & battery terminal connection, AC input/output wiring check, or fault diagnosis based on chosen service.",
            "Battery distilled-water check, lug cleaning, backup load test, and voltage verification.",
        ),
        whatsNotIncluded = listOf(
            "Cost of inverter unit, tubular battery, battery water, changeover switch, or spare PCBs.",
            "Whole-home dedicated inverter-phase separation rewiring across rooms.",
            "Company warranty replacement decisions (handled with manufacturer).",
        ),
    )

    val flushTankGroupPolicy = ServiceScopePolicy(
        title = "Flush Tank Repair & Replacement",
        whatsIncluded = listOf(
            "Flush Tank Repair: Inspection and repair of siphon valve, float/ballcock, flush handle/button, and cistern leak.",
            "Flush Tank Replacement: Safe dismantling of old cistern tank, mounting new cistern, inlet/flush-pipe alignment & leak test.",
        ),
        whatsNotIncluded = listOf(
            "Cost of new cistern tank, internal siphon kit, flush bend pipe, angle valve, or silicone sealant.",
            "Breaking tiles for concealed cistern frames or major bathroom wall masonry.",
        ),
    )

    val toiletGroupPolicy = ServiceScopePolicy(
        title = "Toilet Repair & Installation",
        whatsIncluded = listOf(
            "Repair: Resolving flush/inlet leaks, seal tightening, and pan outlet joint sealing.",
            "Installation: Floor pan or commode alignment, wax-ring/mortar bed fixing, inlet & soil-pipe connection, and leak test.",
        ),
        whatsNotIncluded = listOf(
            "Cost of WC pan/commode, seat cover, wax ring, white cement, or plumbing fittings.",
            "Major floor tile breaking, waterproof membrane laying, or municipal sewer line excavation.",
        ),
    )

    val tapGroupPolicy = ServiceScopePolicy(
        title = "Tap Repair & Replacement",
        whatsIncluded = listOf(
            "Shutting off water valve and repairing dripping spindle/aerator OR replacing the tap with Teflon sealing.",
            "Pressure & drip-free test on completion.",
        ),
        whatsNotIncluded = listOf(
            "Cost of new tap, cartridge spindle, brass extension nipple, or flange.",
            "Concealed pipe wall-breaking if threaded socket inside wall is rusted/cracked.",
        ),
    )

    val showerGroupPolicy = ServiceScopePolicy(
        title = "Shower Repair & Replacement",
        whatsIncluded = listOf(
            "Cleaning clogged nozzles, tightening shower arm leaks, OR installing a new overhead shower head.",
        ),
        whatsNotIncluded = listOf(
            "Cost of shower head, shower arm, flange, or concealed diverter cartridge.",
            "Concealed tile breaking or pressure pump installation.",
        ),
    )

    val mixerGroupPolicy = ServiceScopePolicy(
        title = "Hot & Cold Mixer Repair & Replacement",
        whatsIncluded = listOf(
            "Replacing worn cartridges/seals or mounting wall hot & cold mixer onto existing inlet legs.",
            "Hot/cold flow and diverter leak check.",
        ),
        whatsNotIncluded = listOf(
            "Cost of mixer unit, spindle/cartridge spare parts, or leg bend adapters.",
            "Concealed piping changes or tile cutting to shift hot/cold pipeline spacing.",
        ),
    )

    val handShowerGroupPolicy = ServiceScopePolicy(
        title = "Hand Shower Repair & Replacement",
        whatsIncluded = listOf(
            "Flexible hose washer replacement/repair or installation of hand shower wand, hose, and wall hook.",
        ),
        whatsNotIncluded = listOf(
            "Cost of hand shower set, flexible steel hose, or diverter valve.",
            "Concealed wall plumbing repair behind the outlet point.",
        ),
    )

    val basinGroupPolicy = ServiceScopePolicy(
        title = "Wash Basin Repair & Installation",
        whatsIncluded = listOf(
            "Repair: Fixing bottle-trap/waste-pipe drips, tightening wall brackets, and resealing rim joints.",
            "Installation: Drilling wall rag-bolts, mounting wash basin, connecting outlet waste pipe & inlet tap.",
        ),
        whatsNotIncluded = listOf(
            "Cost of wash basin, pedestal, bottle trap, angle valve, or silicone sealant.",
            "Granite countertop cut-outs or concealed wall pipe relocation.",
        ),
    )

    val waterTankPlumbingGroupPolicy = ServiceScopePolicy(
        title = "Overhead Water Tank Repair & Installation",
        whatsIncluded = listOf(
            "Repair: Sealing minor tank inlet/outlet nipple leaks, float valve adjustment, and joint tightening.",
            "Installation: Positioning plastic tank on prepared flat platform and connecting inlet, outlet & overflow pipes.",
        ),
        whatsNotIncluded = listOf(
            "Cost of water tank, tank nipples, ballcock float valve, PVC/CPVC pipes, or lifting crane if required.",
            "Civil platform/slab construction or tank interior sludge cleaning (book Water Tank Cleaning separately).",
        ),
    )

    val waterMotorGroupPolicy = ServiceScopePolicy(
        title = "Water Motor Installation & Replacement",
        whatsIncluded = listOf(
            "Mounting domestic water motor pump, connecting suction/delivery union joints, priming, and leak check.",
        ),
        whatsNotIncluded = listOf(
            "Cost of water pump/motor, non-return valve (NRV), unions, PVC pipes, or dedicated starter switch.",
            "Motor coil rewinding or underground borewell extraction.",
        ),
    )

    private val exactPolicies = mapOf(
        // ==================== ELECTRICIANS ====================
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
            title = "Socket Replacement/Installation",
            whatsIncluded = listOf(
                "Removal of burnt/loose socket and installation of 6A/16A socket module with live/neutral/earth check.",
                "Testing socket power output with load tester.",
            ),
            whatsNotIncluded = listOf(
                "Cost of socket module, switchboard box replacement, or extra wiring.",
                "Mainboard earthing rod installation.",
            ),
        ),
        "svc_el_switchboard" to switchInstallationPolicy,
        "svc_el_sw_normal" to switchInstallationPolicy,
        "svc_el_sw_power" to switchInstallationPolicy,
        "svc_el_sw_smart" to switchInstallationPolicy,
        "svc_el_plug_2pin" to bracketReplacementPolicy,
        "svc_el_plug_3pin" to bracketReplacementPolicy,
        "svc_el_plug" to bracketReplacementPolicy,
        "svc_el_fan_ceiling" to ceilingFanGroupPolicy,
        "svc_el_fan_smart" to ceilingFanGroupPolicy,
        "svc_el_fan_decorative" to ceilingFanGroupPolicy,
        "svc_el_fan_wall" to ServiceScopePolicy(
            title = "Wall Fan Replacement/Installation",
            whatsIncluded = listOf(
                "Drilling wall bracket screws, mounting wall fan, connecting nearby socket/point, and oscillation check.",
            ),
            whatsNotIncluded = listOf(
                "Cost of wall fan, wall plugs, or adding a new extension socket point far from the bracket.",
            ),
        ),
        "svc_el_fan_exhaust" to ServiceScopePolicy(
            title = "Exhaust / Pedestal / Tower Fan Installation",
            whatsIncluded = listOf(
                "Mounting exhaust fan in prepared vent opening (or assembling pedestal/tower fan) and wiring connection.",
                "Airflow & vibration check.",
            ),
            whatsNotIncluded = listOf(
                "Cost of fan, wall/glass cutting for vent opening, or external louver frame.",
            ),
        ),
        "svc_el_fan_reg" to ServiceScopePolicy(
            title = "Fan Regulator Replacement/Installation",
            whatsIncluded = listOf(
                "Replacing faulty rotary/step fan regulator inside existing switchboard and verifying smooth speed steps.",
            ),
            whatsNotIncluded = listOf(
                "Cost of step regulator module, fan capacitor, or fan motor repair.",
            ),
        ),
        "svc_el_fan_repair" to ServiceScopePolicy(
            title = "Fan Repair",
            whatsIncluded = listOf(
                "Diagnosis of slow speed, humming, or non-starting fan, capacitor check, and internal terminal tightening.",
            ),
            whatsNotIncluded = listOf(
                "Cost of spare capacitor/bearings or full stator coil rewinding (quoted upon inspection).",
            ),
        ),
        "svc_el_light_tube" to ServiceScopePolicy(
            title = "Tube Lights Replacement/Installation",
            whatsIncluded = listOf(
                "Removing old tube fixture/batten, fixing clips onto wall/ceiling, connecting wiring, and glow check.",
            ),
            whatsNotIncluded = listOf(
                "Cost of LED batten/tube light, starter/choke, or concealed wiring extension.",
            ),
        ),
        "svc_el_light_ceiling" to ServiceScopePolicy(
            title = "Ceiling Lights Replacement/Installation",
            whatsIncluded = listOf(
                "Replacing/installing surface or recessed LED panel ceiling light in existing cut-out and testing illumination.",
            ),
            whatsNotIncluded = listOf(
                "Cost of LED panel/driver, false-ceiling POP gypsum cutting, or new junction wiring.",
            ),
        ),
        "svc_el_light_bulb" to bulbAndHolderGroupPolicy,
        "svc_el_bulb_only" to bulbAndHolderGroupPolicy,
        "svc_el_light_hanging_single" to hangingLightGroupPolicy,
        "svc_el_light_hanging_cluster" to hangingLightGroupPolicy,
        "svc_el_light_hanging_large" to hangingLightGroupPolicy,
        "svc_el_chandelier_small" to chandelierGroupPolicy,
        "svc_el_chandelier_medium" to chandelierGroupPolicy,
        "svc_el_chandelier_large" to chandelierGroupPolicy,
        "svc_el_wire_nocasing" to ServiceScopePolicy(
            title = "New Wiring without Casing (per 5 m)",
            whatsIncluded = listOf(
                "Running surface cable up to 5 metres with clips, neat routing, and end point connection.",
            ),
            whatsNotIncluded = listOf(
                "Cost of copper wire/clips (unless provided), PVC casing, switches, or runs exceeding 5 metres (priced per 5 m).",
            ),
        ),
        "svc_el_wire_casing" to ServiceScopePolicy(
            title = "New Wiring with Casing (per 5 m)",
            whatsIncluded = listOf(
                "Fixing PVC casing-capping channel up to 5 metres, laying wire inside, and end-point termination.",
            ),
            whatsNotIncluded = listOf(
                "Cost of PVC casing channel/wire/screws or wall-chasing concealed civil work.",
            ),
        ),
        "svc_el_wire_internal" to ServiceScopePolicy(
            title = "New Internal Wiring (per 5 m)",
            whatsIncluded = listOf(
                "Pulling replacement/new wire through existing concealed PVC wall conduits (up to 5 m) and termination.",
            ),
            whatsNotIncluded = listOf(
                "Cost of copper cable or wall chiseling/plastering if existing concealed conduit is blocked.",
            ),
        ),
        "svc_el_doorbell_reg" to doorbellGroupPolicy,
        "svc_el_doorbell_video" to doorbellGroupPolicy,
        "svc_el_cctv" to ServiceScopePolicy(
            title = "Wireless CCTV Installation",
            whatsIncluded = listOf(
                "Wall/ceiling mounting of 1 wireless Wi-Fi CCTV camera, power adapter routing near point, and mobile app pairing test.",
            ),
            whatsNotIncluded = listOf(
                "Cost of camera unit, microSD card, power extension cable beyond 2 m, or NVR trenching.",
            ),
        ),
        "svc_el_mcb_79" to mcbFuseGroupPolicy,
        "svc_el_mcb_99" to mcbFuseGroupPolicy,
        "svc_el_mcb_119" to mcbFuseGroupPolicy,
        "svc_el_mcb_149" to mcbFuseGroupPolicy,
        "svc_el_mainboard" to ServiceScopePolicy(
            title = "Mainboard Replacement/Installation",
            whatsIncluded = listOf(
                "Mounting single/3-phase distribution mainboard enclosure, dressing incoming/outgoing circuit wires, and load check.",
            ),
            whatsNotIncluded = listOf(
                "Cost of DB box, MCBs/RCCBs, isolator, or utility meter seal breaking.",
            ),
        ),
        "svc_el_submeter" to ServiceScopePolicy(
            title = "Submeter Installation",
            whatsIncluded = listOf(
                "Mounting indoor submeter board and connecting single-phase input/output supply lines with reading test.",
            ),
            whatsNotIncluded = listOf(
                "Cost of digital submeter unit, extra service cable, or government EB main meter work.",
            ),
        ),
        "svc_el_inv_install" to inverterGroupPolicy,
        "svc_el_inv_repair" to inverterGroupPolicy,
        "svc_el_inv_service" to inverterGroupPolicy,
        "svc_el_stabiliser" to ServiceScopePolicy(
            title = "Stabiliser Installation",
            whatsIncluded = listOf(
                "Wall mounting or shelf placement of voltage stabiliser and input/output connection to appliance (AC/TV/Fridge).",
            ),
            whatsNotIncluded = listOf(
                "Cost of voltage stabiliser, 16A power top/socket, or appliance internal repair.",
            ),
        ),
        "svc_el_festival" to ServiceScopePolicy(
            title = "Festival Lights Installation (Per String)",
            whatsIncluded = listOf(
                "Safe outdoor/balcony hanging, clipping, and plug connection per decorative LED string light.",
            ),
            whatsNotIncluded = listOf(
                "Cost of fairy/pixel light strings, weatherproof extension boards, or unsafe high-rise exterior hanging.",
            ),
        ),

        // ==================== PLUMBERS ====================
        "svc_pl_consult" to ServiceScopePolicy(
            title = "Plumbing Consultation",
            whatsIncluded = listOf(
                "Thorough inspection of leaks, pressure loss, or fixture faults and itemized repair estimate.",
                "₹149 consultation fee is adjusted in your final repair quote upon approval.",
            ),
            whatsNotIncluded = listOf(
                "Major pipe replacement, bathroom fittings, or civil tile breaking.",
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
            title = "Toilet Seat Cover Replacement",
            whatsIncluded = listOf(
                "Removing old hinges/seat cover and fixing new toilet seat cover aligned to commode bowl.",
            ),
            whatsNotIncluded = listOf(
                "Cost of new toilet seat cover or rusted broken bolt extraction from inaccessible skirts.",
            ),
        ),
        "svc_pl_flush_tank" to flushTankGroupPolicy,
        "svc_pl_flush_replace" to flushTankGroupPolicy,
        "svc_pl_indian_toilet_repair" to toiletGroupPolicy,
        "svc_pl_indian_toilet_install" to toiletGroupPolicy,
        "svc_pl_western_toilet_repair" to toiletGroupPolicy,
        "svc_pl_western_toilet_install" to toiletGroupPolicy,
        "svc_pl_jet_spray" to ServiceScopePolicy(
            title = "Jet Spray Repair/Installation",
            whatsIncluded = listOf(
                "Replacing leaking washers/hose or installing health faucet gun, braided hose, and wall holder.",
            ),
            whatsNotIncluded = listOf(
                "Cost of health faucet kit, 2-way angle cock, or concealed wall socket replacement.",
            ),
        ),
        "svc_pl_tap_repair" to tapGroupPolicy,
        "svc_pl_tap_replace" to tapGroupPolicy,
        "svc_pl_shower_repair" to showerGroupPolicy,
        "svc_pl_shower_replace" to showerGroupPolicy,
        "svc_pl_mixer_repair" to mixerGroupPolicy,
        "svc_pl_mixer_replace" to mixerGroupPolicy,
        "svc_pl_hand_shower_repair" to handShowerGroupPolicy,
        "svc_pl_hand_shower_replace" to handShowerGroupPolicy,
        "svc_pl_bath_accessories" to ServiceScopePolicy(
            title = "Soap Holder / Shelf / Towel Rack",
            whatsIncluded = listOf(
                "Measuring, drilling wall plugs, and mounting soap dish, glass/SS bathroom shelf, or towel rack.",
            ),
            whatsNotIncluded = listOf(
                "Cost of bathroom accessory hardware or granite/toughened-glass special core bits.",
            ),
        ),
        "svc_pl_geyser_conn" to ServiceScopePolicy(
            title = "Geyser Connection",
            whatsIncluded = listOf(
                "Connecting cold inlet & hot outlet flexible pipes, non-return safety valve, and leak testing.",
            ),
            whatsNotIncluded = listOf(
                "Cost of geyser unit, braided pipes, angle valves, or 16A electrical power point wiring.",
            ),
        ),
        "svc_pl_basin_repair" to basinGroupPolicy,
        "svc_pl_basin_install" to basinGroupPolicy,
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
        "svc_pl_sink_coupling" to ServiceScopePolicy(
            title = "Waste Coupling (Kitchen)",
            whatsIncluded = listOf(
                "Removing jammed/corroded sink strainer coupling and fitting new waste coupling & pipe.",
            ),
            whatsNotIncluded = listOf(
                "Cost of SS waste coupling basket or flexible discharge pipe.",
            ),
        ),
        "svc_pl_waste_coupling" to ServiceScopePolicy(
            title = "Waste Coupling Replacement",
            whatsIncluded = listOf(
                "Replacing leaking wash-basin pop-up or standard waste coupling with Teflon/putty sealing.",
            ),
            whatsNotIncluded = listOf(
                "Cost of replacement coupling or bottle trap.",
            ),
        ),
        "svc_pl_drain_cover" to ServiceScopePolicy(
            title = "Drain Cover Installation",
            whatsIncluded = listOf(
                "Removing broken floor jali cover and fitting/grouting new stainless-steel or cockroach-trap drain cover.",
            ),
            whatsNotIncluded = listOf(
                "Cost of new floor trap/cover, white cement, or floor tile breaking.",
            ),
        ),
        "svc_pl_pvc_leak" to ServiceScopePolicy(
            title = "External PVC Pipeline Leakage Repair",
            whatsIncluded = listOf(
                "Cutting damaged external exposed PVC pipe section and solvent-cement joining new coupling/elbow with pressure check.",
            ),
            whatsNotIncluded = listOf(
                "Cost of PVC pipe, couplings, solvent cement, or high exterior scaffolding above 1st floor.",
            ),
        ),
        "svc_pl_tank_install" to waterTankPlumbingGroupPolicy,
        "svc_pl_tank_repair" to waterTankPlumbingGroupPolicy,
        "svc_pl_motor_install" to waterMotorGroupPolicy,
        "svc_pl_motor_replace" to waterMotorGroupPolicy,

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
