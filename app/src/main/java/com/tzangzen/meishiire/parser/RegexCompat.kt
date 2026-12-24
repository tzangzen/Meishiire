package com.tzangzen.meishiire.parser

// WB matches Android (ICU) Unicode word boundaries: use native \b on Android (Dalvik) where lookarounds are very slow,
// and equivalent Unicode lookarounds elsewhere (JVM tests/eval). AWB is ASCII-only (for URLs).
val WB = if (System.getProperty("java.vm.name") == "Dalvik") {
    """\b"""
} else {
    """(?:(?<![\p{L}\p{M}\p{Nd}_])(?=[\p{L}\p{M}\p{Nd}_])|(?<=[\p{L}\p{M}\p{Nd}_])(?![\p{L}\p{M}\p{Nd}_]))"""
}
const val AWB = """(?:(?<![A-Za-z0-9_])(?=[A-Za-z0-9_])|(?<=[A-Za-z0-9_])(?![A-Za-z0-9_]))"""
