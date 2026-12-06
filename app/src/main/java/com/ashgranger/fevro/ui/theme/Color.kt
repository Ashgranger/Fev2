package com.ashgranger.fevro.ui.theme

import androidx.compose.ui.graphics.Color

// Core Neutrals — Light ("Frost Alabaster" crisp daylight browser surfaces)
val LightCanvas = Color(0xFFF6F8FC)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFEDF1F7)
val LightSurfaceContainer = Color(0xFFF1F4F9)
val LightSurfaceContainerHigh = Color(0xFFE9EEF6)
val LightInk = Color(0xFF0F172A)
val LightInkMuted = Color(0xFF475569)
val LightOutline = Color(0xFFCBD5E1)
val LightOutlineSubtle = Color(0xFFE2E8F0)

// Core Neutrals — Dark ("Carbon Obsidian" refined dark browser palette)
val DarkCanvas = Color(0xFF0C0E14)
val DarkSurface = Color(0xFF151922)
val DarkSurfaceVariant = Color(0xFF1F2432)
val DarkSurfaceContainer = Color(0xFF181C27)
val DarkSurfaceContainerHigh = Color(0xFF23293A)
val DarkInk = Color(0xFFF4F6FA)
val DarkInkMuted = Color(0xFF98A2B6)
val DarkOutline = Color(0xFF343C4F)
val DarkOutlineSubtle = Color(0xFF252B3B)

// Pure AMOLED Black
val AmoledCanvas = Color(0xFF000000)
val AmoledSurface = Color(0xFF0C0E14)
val AmoledSurfaceVariant = Color(0xFF171B26)

// Shield & Telemetry Semantic Accents
val ShieldEmerald = Color(0xFF10B981)
val ShieldEmeraldDark = Color(0xFF34D399)
val WarningAmber = Color(0xFFF59E0B)
val DangerCrimson = Color(0xFFEF4444)

// Incognito Velvet-Indigo Palette
val IncognitoCanvas = Color(0xFF0D0A14)
val IncognitoSurface = Color(0xFF171224)
val IncognitoSurfaceVariant = Color(0xFF231B38)
val IncognitoPrimary = Color(0xFFC490FF)
val IncognitoOnPrimary = Color(0xFF21073B)
val IncognitoPrimaryContainer = Color(0xFF3A225C)
val IncognitoOnPrimaryContainer = Color(0xFFF4EBFF)
val IncognitoInk = Color(0xFFF6F3FF)
val IncognitoInkMuted = Color(0xFFA89BC7)
val IncognitoOutline = Color(0xFF433264)

// 10 Curated Accent Presets (Dark Obsidian at top + vibrant daylight/jewel tones)
enum class AccentPreset(
    val displayName: String,
    val swatchColor: Color,
    val lightPrimary: Color,
    val lightContainer: Color,
    val lightOnContainer: Color,
    val darkPrimary: Color,
    val darkContainer: Color,
    val darkOnContainer: Color
) {
    OBSIDIAN(
        displayName = "Obsidian Dark",
        swatchColor = Color(0xFF1A202E),
        lightPrimary = Color(0xFF1E2433),
        lightContainer = Color(0xFFE2E8F0),
        lightOnContainer = Color(0xFF0F172A),
        darkPrimary = Color(0xFFD0D9E8),
        darkContainer = Color(0xFF252C3D),
        darkOnContainer = Color(0xFFF1F5F9)
    ),
    COBALT(
        displayName = "Sapphire",
        swatchColor = Color(0xFF2563EB),
        lightPrimary = Color(0xFF2563EB),
        lightContainer = Color(0xFFDBEAFE),
        lightOnContainer = Color(0xFF172F75),
        darkPrimary = Color(0xFF6EA8FE),
        darkContainer = Color(0xFF1B346E),
        darkOnContainer = Color(0xFFDCEBFF)
    ),
    SUNSET(
        displayName = "Sunset Coral",
        swatchColor = Color(0xFFEA580C),
        lightPrimary = Color(0xFFEA580C),
        lightContainer = Color(0xFFFFEDD5),
        lightOnContainer = Color(0xFF7C2D12),
        darkPrimary = Color(0xFFFB923C),
        darkContainer = Color(0xFF6B2810),
        darkOnContainer = Color(0xFFFFEDD5)
    ),
    CRIMSON(
        displayName = "Velvet Rose",
        swatchColor = Color(0xFFE11D48),
        lightPrimary = Color(0xFFE11D48),
        lightContainer = Color(0xFFFFE4E6),
        lightOnContainer = Color(0xFF881337),
        darkPrimary = Color(0xFFFB7185),
        darkContainer = Color(0xFF7A1434),
        darkOnContainer = Color(0xFFFFE4E6)
    ),
    ORCHID(
        displayName = "Neon Orchid",
        swatchColor = Color(0xFFC026D3),
        lightPrimary = Color(0xFFC026D3),
        lightContainer = Color(0xFFFAE8FF),
        lightOnContainer = Color(0xFF701A75),
        darkPrimary = Color(0xFFE879F9),
        darkContainer = Color(0xFF5D1769),
        darkOnContainer = Color(0xFFFAE8FF)
    ),
    VIOLET(
        displayName = "Electric Indigo",
        swatchColor = Color(0xFF6D28D9),
        lightPrimary = Color(0xFF6D28D9),
        lightContainer = Color(0xFFEDE9FE),
        lightOnContainer = Color(0xFF4C1D95),
        darkPrimary = Color(0xFFA78BFA),
        darkContainer = Color(0xFF3E1C7A),
        darkOnContainer = Color(0xFFEDE9FE)
    ),
    SKY(
        displayName = "Arctic Sky",
        swatchColor = Color(0xFF0284C7),
        lightPrimary = Color(0xFF0284C7),
        lightContainer = Color(0xFFE0F2FE),
        lightOnContainer = Color(0xFF0C4A6E),
        darkPrimary = Color(0xFF38BDF8),
        darkContainer = Color(0xFF0D4466),
        darkOnContainer = Color(0xFFE0F2FE)
    ),
    TEAL(
        displayName = "Glacial Teal",
        swatchColor = Color(0xFF0891B2),
        lightPrimary = Color(0xFF0891B2),
        lightContainer = Color(0xFFCFFAFE),
        lightOnContainer = Color(0xFF164E63),
        darkPrimary = Color(0xFF22D3EE),
        darkContainer = Color(0xFF13485C),
        darkOnContainer = Color(0xFFCFFAFE)
    ),
    EMERALD(
        displayName = "Mint Emerald",
        swatchColor = Color(0xFF059669),
        lightPrimary = Color(0xFF059669),
        lightContainer = Color(0xFFD1FAE5),
        lightOnContainer = Color(0xFF064E3B),
        darkPrimary = Color(0xFF34D399),
        darkContainer = Color(0xFF06543E),
        darkOnContainer = Color(0xFFD1FAE5)
    ),
    AMBER(
        displayName = "Royal Gold",
        swatchColor = Color(0xFFD97706),
        lightPrimary = Color(0xFFD97706),
        lightContainer = Color(0xFFFEF3C7),
        lightOnContainer = Color(0xFF78350F),
        darkPrimary = Color(0xFFFBBF24),
        darkContainer = Color(0xFF6B320E),
        darkOnContainer = Color(0xFFFEF3C7)
    )
}
