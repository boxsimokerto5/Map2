package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Brand & Navigation Accents (Signature Orange #FD7C20)
val BrandOrange = Color(0xFFFD7C20)
val BrandOrangeLight = Color(0xFFFF9D52)
val BrandOrangeDeep = Color(0xFFD45B00)
val NeonMint = Color(0xFF00E676)
val AmberAlert = Color(0xFFFFB300)
val HazardRed = Color(0xFFFF4D6A)
val PoliceBlue = Color(0xFF3B82F6)
val RoadworkOrange = Color(0xFFFD7C20)

// Night Navigation Surfaces (Warm Obsidian + Orange)
val NightBackground = Color(0xFF140E0A)
val NightSurface = Color(0xFF1E1510)
val NightSurfaceElevated = Color(0xFF291D16)
val NightOutline = Color(0xFF473124)
val NightTextPrimary = Color(0xFFFFF8F3)
val NightTextSecondary = Color(0xFFCBB2A0)

// Day Navigation Surfaces (Crisp Warm Ivory + Orange)
val DayBackground = Color(0xFFFFF6EF)
val DaySurface = Color(0xFFFFFFFF)
val DaySurfaceElevated = Color(0xFFFFEFE3)
val DayOutline = Color(0xFFEBCDB8)
val DayTextPrimary = Color(0xFF1E120A)
val DayTextSecondary = Color(0xFF6B5040)

// Map 3D Canvas Palette Tokens
data class NavMapPalette(
    val skyTop: Color,
    val skyHorizon: Color,
    val ground: Color,
    val parkFill: Color,
    val parkBorder: Color,
    val waterFill: Color,
    val waterHighlight: Color,
    val roadAlleyCasing: Color,
    val roadAlleyFill: Color,
    val roadLocalCasing: Color,
    val roadLocalFill: Color,
    val roadArterialCasing: Color,
    val roadArterialFill: Color,
    val roadHighwayCasing: Color,
    val roadHighwayFill: Color,
    val roadLaneStripe: Color,
    val buildingRoof: Color,
    val buildingSideFront: Color,
    val buildingSideShade: Color,
    val buildingOutline: Color,
    val landmarkRoof: Color,
    val landmarkSide: Color,
    val routeGlow: Color,
    val routePrimary: Color,
    val routeAlternate: Color,
    val routeChevron: Color,
    val vehicleBody: Color,
    val vehicleTrim: Color,
    val hudGlass: Color,
    val hudBorder: Color,
    val streetLabelBg: Color,
    val streetLabelText: Color
)

val NightMapPalette = NavMapPalette(
    skyTop = Color(0xFF0D0805),
    skyHorizon = Color(0xFF29170D),
    ground = Color(0xFF17110D),
    parkFill = Color(0xFF122C21),
    parkBorder = Color(0xFF1E4B38),
    waterFill = Color(0xFF0D2842),
    waterHighlight = Color(0xFF184870),
    roadAlleyCasing = Color(0xFF1C1510),
    roadAlleyFill = Color(0xFF2B211A),
    roadLocalCasing = Color(0xFF241B15),
    roadLocalFill = Color(0xFF33261E),
    roadArterialCasing = Color(0xFF3E291A),
    roadArterialFill = Color(0xFF4F3727),
    roadHighwayCasing = Color(0xFF7C390B),
    roadHighwayFill = Color(0xFF5D402C),
    roadLaneStripe = Color(0xFF9E7B64),
    buildingRoof = Color(0xFF2C221C),
    buildingSideFront = Color(0xFF211914),
    buildingSideShade = Color(0xFF18120E),
    buildingOutline = Color(0xFF47362C),
    landmarkRoof = Color(0xFF3D291C),
    landmarkSide = Color(0xFF2A1C13),
    routeGlow = Color(0x55FD7C20),
    routePrimary = BrandOrange,
    routeAlternate = Color(0xFF8C7362),
    routeChevron = Color(0xFFFFFFFF),
    vehicleBody = BrandOrange,
    vehicleTrim = Color(0xFFFFFFFF),
    hudGlass = Color(0xEB1E1510),
    hudBorder = Color(0xFF4D3322),
    streetLabelBg = Color(0xDD1A120D),
    streetLabelText = Color(0xFFFFF3E8)
)

val DayMapPalette = NavMapPalette(
    skyTop = Color(0xFFFFC799),
    skyHorizon = Color(0xFFFFEAD9),
    ground = Color(0xFFFBF3EC),
    parkFill = Color(0xFFCBEBD6),
    parkBorder = Color(0xFF9AD2B0),
    waterFill = Color(0xFFA2D2F7),
    waterHighlight = Color(0xFFC4E3FC),
    roadAlleyCasing = Color(0xFFE7D8CC),
    roadAlleyFill = Color(0xFFF6ECE4),
    roadLocalCasing = Color(0xFFE0CFC2),
    roadLocalFill = Color(0xFFFFFFFF),
    roadArterialCasing = Color(0xFFD9B89C),
    roadArterialFill = Color(0xFFFFF4E6),
    roadHighwayCasing = Color(0xFFFD7C20),
    roadHighwayFill = Color(0xFFFFDDA8),
    roadLaneStripe = Color(0xFFB38D72),
    buildingRoof = Color(0xFFFFFFFF),
    buildingSideFront = Color(0xFFECDDD0),
    buildingSideShade = Color(0xFFD9C5B4),
    buildingOutline = Color(0xFFD1BAAB),
    landmarkRoof = Color(0xFFFFE5D1),
    landmarkSide = Color(0xFFF6CBA9),
    routeGlow = Color(0x44FD7C20),
    routePrimary = BrandOrange,
    routeAlternate = Color(0xFFA69080),
    routeChevron = Color(0xFFFFFFFF),
    vehicleBody = BrandOrange,
    vehicleTrim = Color(0xFFFFFFFF),
    hudGlass = Color(0xF5FFFFFF),
    hudBorder = Color(0xFFEBCBB4),
    streetLabelBg = Color(0xEEFFFFFF),
    streetLabelText = Color(0xFF1E120A)
)
