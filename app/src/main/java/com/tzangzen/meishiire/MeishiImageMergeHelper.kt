package com.tzangzen.meishiire

/**
 * 在逐项合并生成的名片基础上，应用保存新名片场景下的图像覆盖规则：
 * 正面图与背面图各自独立处理，新拍摄的名片如果有图则优先采用新图，若无新图则保留已有名片的图像。
 */
internal fun applyIncomingImagePriority(merged: Meishi, incoming: Meishi): Meishi {
    val front = incoming.imagePath.ifBlank { merged.imagePath }
    val back = incoming.backImagePath.ifBlank { merged.backImagePath }
    return merged.copy(
        imagePath = front,
        backImagePath = back
    )
}
