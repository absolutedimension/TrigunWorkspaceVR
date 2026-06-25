package com.example.spatial

data class BodyPart(
    val label: String,
    val glbLayer: String?,     // null = not yet available
    val category: String,
    val emoji: String = ""
)

val BODY_CATEGORIES = listOf("Skeletal", "Muscular", "Cardiovascular", "Nervous", "Digestive")

val ALL_BODY_PARTS = listOf(
    // Skeletal
    BodyPart("Full Body", "cc5/abusha-256.glb", "Skeletal", "🧍"),
    BodyPart("Skull", null, "Skeletal", "💀"),
    BodyPart("Spine", null, "Skeletal", "🫀"),
    BodyPart("Rib Cage", null, "Skeletal", "🦷"),
    BodyPart("Pelvis", null, "Skeletal", "🦼"),

    // Muscular
    BodyPart("Full Muscles", null, "Muscular", "💪"),
    BodyPart("Biceps", null, "Muscular", "🏋️"),
    BodyPart("Quadriceps", null, "Muscular", "🦵"),
    BodyPart("Deltoids", null, "Muscular", "🤸"),
    BodyPart("Abdominals", null, "Muscular", "🧘"),

    // Cardiovascular
    BodyPart("Heart & Vessels", "organs.glb", "Cardiovascular", "❤️"),
    BodyPart("Vessels", "vessels.glb", "Cardiovascular", "🩸"),
    BodyPart("Aorta", null, "Cardiovascular", "🔴"),
    BodyPart("Veins", null, "Cardiovascular", "🟣"),

    // Nervous
    BodyPart("Brain", null, "Nervous", "🧠"),
    BodyPart("Spinal Cord", null, "Nervous", "⚡"),
    BodyPart("Peripheral Nerves", null, "Nervous", "🔆"),

    // Digestive
    BodyPart("Skin (Exterior)", "skin.glb", "Digestive", "🫁"),
    BodyPart("Stomach", null, "Digestive", "🫙"),
    BodyPart("Intestines", null, "Digestive", "🌀"),
    BodyPart("Liver", null, "Digestive", "🟤"),
)
