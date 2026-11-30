package dev.kevin.kit.save

/** Empreinte FNV-1a 32 bits sur les unités UTF-16 (identique à la version web), en hexadécimal sur 8 chiffres. */
fun fnv1a(text: String): String {
    var h = 0x811c9dc5.toInt()
    for (c in text) {
        h = h xor c.code
        h *= 0x01000193
    }
    return h.toUInt().toString(16).padStart(8, '0')
}
