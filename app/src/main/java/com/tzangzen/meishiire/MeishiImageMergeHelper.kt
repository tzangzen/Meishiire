package com.tzangzen.meishiire

/**
 * Apply new-card image priority on top of a field-merged card:
 * front and back are independent; prefer incoming image if present, otherwise keep existing.
 */
internal fun applyIncomingImagePriority(merged: Meishi, incoming: Meishi): Meishi {
    val front = incoming.imagePath.ifBlank { merged.imagePath }
    val back = incoming.backImagePath.ifBlank { merged.backImagePath }
    return merged.copy(
        imagePath = front,
        backImagePath = back
    )
}
