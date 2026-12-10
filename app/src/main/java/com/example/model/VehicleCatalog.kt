package com.example.model

enum class AssetLoadStatus {
    PENDING,
    VERIFYING,
    VERIFIED,
    LOADING,
    LOADED,
    FAILED
}

data class BoundingDimensions(
    val width: Double,
    val height: Double,
    val length: Double
)

data class AssetSpec(
    val id: String,
    val name: String,
    val category: String,
    val gridCells: Int,
    val capacity: Int,
    val isVehicle: Boolean,
    val url: String
)

data class AssetTelemetry(
    val spec: AssetSpec,
    val status: AssetLoadStatus = AssetLoadStatus.PENDING,
    val httpStatus: Int = 0,
    val errorMessage: String? = null,
    val rawSize: BoundingDimensions? = null,
    val scaledSize: BoundingDimensions? = null,
    val scaleFactor: Double = 1.0,
    val meshCount: Int = 0
)

data class SelectedVehicleInfo(
    val id: String,
    val modelId: String,
    val name: String,
    val category: String,
    val gridCells: Int,
    val arrowDir: String,
    val scaledSize: BoundingDimensions?,
    val scaleFactor: Double
)

object VehicleCatalog {
    const val MAIN_ASSET_WEBSITE = "https://vehicle-game-assets.netlify.app/"

    /**
     * Strict 7-colour solid palette shared across vehicles and passengers.
     */
    val COLOR_PALETTE_HEX: Map<String, String> = linkedMapOf(
        "BLUE" to "#0878E8",
        "RED" to "#E92738",
        "YELLOW" to "#FFC928",
        "BLACK" to "#172D49",
        "PINK" to "#EC3AA8",
        "SILVER" to "#D6E1EE",
        "GREEN" to "#13C957"
    )

    /**
     * 7 vehicle types mapped across 5 distinct GLB silhouettes (lengths 2 or 3, capacities 2/4/6/8),
     * plus maple_trees scenery.
     */
    val allAssets: List<AssetSpec> = listOf(
        AssetSpec(
            id = "hotrod",
            name = "Small Sports Car",
            category = "Sports Car",
            gridCells = 2,
            capacity = 2,
            isVehicle = true,
            url = "https://vehicle-game-assets.netlify.app/models/hotrod.glb"
        ),
        AssetSpec(
            id = "sedan",
            name = "Regular Car",
            category = "Sedan",
            gridCells = 2,
            capacity = 4,
            isVehicle = true,
            url = "https://vehicle-game-assets.netlify.app/models/sedan.glb"
        ),
        AssetSpec(
            id = "military_vehicle",
            name = "SUV",
            category = "SUV",
            gridCells = 2,
            capacity = 6,
            isVehicle = true,
            url = "https://vehicle-game-assets.netlify.app/models/military_vehicle.glb"
        ),
        AssetSpec(
            id = "van",
            name = "Passenger Van",
            category = "Van",
            gridCells = 2,
            capacity = 6,
            isVehicle = true,
            url = "https://vehicle-game-assets.netlify.app/models/volkswagen_bus.glb"
        ),
        AssetSpec(
            id = "delivery_van",
            name = "Delivery Van",
            category = "Delivery Van",
            gridCells = 2,
            capacity = 6,
            isVehicle = true,
            url = "https://vehicle-game-assets.netlify.app/models/ice_cream_truck.glb"
        ),
        AssetSpec(
            id = "ice_cream_truck",
            name = "Minibus",
            category = "Minibus",
            gridCells = 3,
            capacity = 8,
            isVehicle = true,
            url = "https://vehicle-game-assets.netlify.app/models/ice_cream_truck.glb"
        ),
        AssetSpec(
            id = "volkswagen_bus",
            name = "Airport Bus",
            category = "Airport Bus",
            gridCells = 3,
            capacity = 8,
            isVehicle = true,
            url = "https://vehicle-game-assets.netlify.app/models/volkswagen_bus.glb"
        ),
        AssetSpec(
            id = "maple_trees",
            name = "Maple Trees",
            category = "Scenery",
            gridCells = 0,
            capacity = 0,
            isVehicle = false,
            url = "https://vehicle-game-assets.netlify.app/models/maple_trees.glb"
        )
    )

    val vehicleAssets: List<AssetSpec> = allAssets.filter { it.isVehicle }

    val byId: Map<String, AssetSpec> = allAssets.associateBy { it.id }
}
